#!/usr/bin/env python3
"""Coordination v3 board interface: census, show, post, handoff.

Reads and writes the board branch through the GitHub API. No checkout
of the branch is required or wanted. Token: BOARD_TOKEN env, or the
classic PAT in ~/.git-credentials-github.
"""

import base64
import json
import os
import re
import sys
import urllib.error
import urllib.request
from datetime import datetime, timedelta, timezone
from pathlib import Path

REPO = os.environ.get("BOARD_REPO", "nick-boss-tech/solr")
BRANCH = os.environ.get("BOARD_BRANCH", "coordination-v3")
API = "https://api.github.com"
TYPES = ["assignment", "claim", "gate", "receipt", "report", "release", "heartbeat"]
LEASE = timedelta(minutes=30)


def token() -> str:
    if os.environ.get("BOARD_TOKEN"):
        return os.environ["BOARD_TOKEN"]
    text = Path.home().joinpath(".git-credentials-github").read_text()
    m = re.search(r"://[^:]*:([^@]*)@github\.com", text)
    if not m:
        raise SystemExit("no board token available")
    return m.group(1)


def api(method: str, path: str, body=None):
    req = urllib.request.Request(
        API + path,
        method=method,
        data=json.dumps(body).encode() if body is not None else None,
        headers={
            "Authorization": f"Bearer {token()}",
            "Accept": "application/vnd.github+json",
            "Content-Type": "application/json",
        },
    )
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            return resp.status, json.load(resp)
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.load(e)
        except ValueError:
            return e.code, {}


class Unreadable(ValueError):
    """A listed record could not be verified at this snapshot."""


def record_paths() -> tuple[str, dict[str, list[str]]]:
    """Map record type -> job ids present on the branch, from the tree."""
    status, ref = api("GET", f"/repos/{REPO}/git/ref/heads/{BRANCH}")
    if status != 200:
        raise SystemExit(f"board branch {BRANCH} not readable: {status}")
    sha = ref["object"]["sha"]
    status, tree = api("GET", f"/repos/{REPO}/git/trees/{sha}?recursive=1")
    if status != 200:
        raise SystemExit(f"board tree not readable: {status}")
    if tree.get("truncated") or not isinstance(tree.get("tree"), list):
        raise SystemExit("incomplete board tree; cannot establish missing records")
    out: dict[str, list[str]] = {t: [] for t in TYPES}
    for entry in tree["tree"]:
        m = re.fullmatch(r"records/(\w+)/(.+)\.json", entry["path"])
        if m and m.group(1) in out:
            job = m.group(2)
            if m.group(1) == "receipt" and job.endswith("-receipt"):
                job = job[: -len("-receipt")]
            out[m.group(1)].append(job)
    return sha, out


def fetch_record(rtype: str, job: str, sha: str):
    name = f"{job}-receipt.json" if rtype == "receipt" else f"{job}.json"
    try:
        status, data = api(
            "GET", f"/repos/{REPO}/contents/records/{rtype}/{name}?ref={sha}"
        )
        if status != 200:
            raise Unreadable(f"{rtype} for {job}: HTTP {status}")
        raw = "".join(data["content"].split())
        record = json.loads(base64.b64decode(raw, validate=True))
        if not isinstance(record, dict) or record.get("type") != rtype:
            raise ValueError("record type mismatch")
        if rtype in ("claim", "heartbeat"):
            if record.get("job") != job or not record.get("id") or not record.get("author_host"):
                raise ValueError("invalid lease identity")
            if parse_ts(record.get("created_utc")) >= parse_ts(record.get("lease_expires_utc")):
                raise ValueError("invalid lease interval")
        return record
    except Unreadable:
        raise
    except (OSError, KeyError, TypeError, ValueError, AttributeError) as error:
        raise Unreadable(f"{rtype} for {job}: failed read or malformed data") from error


def parse_ts(s: str) -> datetime:
    if not isinstance(s, str):
        raise ValueError("missing timestamp")
    ts = datetime.fromisoformat(s.replace("Z", "+00:00"))
    if ts.tzinfo is None:
        raise ValueError("timestamp must have a timezone")
    return ts.astimezone(timezone.utc)


def current_lease(sha, paths, job):
    claim = fetch_record("claim", job, sha)
    expiry = parse_ts(claim.get("lease_expires_utc"))
    if job in paths["heartbeat"]:
        hb = fetch_record("heartbeat", job, sha)
        renewed = parse_ts(hb.get("lease_expires_utc"))
        # The expired heartbeat remains visible until the new owner's first tick.
        # It cannot renew a replacement. A late legacy tick is ambiguous.
        if "supersedes" in claim and hb.get("id") != claim["id"]:
            if renewed > parse_ts(claim.get("created_utc")):
                raise Unreadable(f"heartbeat for another claim on {job}")
        elif hb["author_host"] != claim["author_host"]:
            raise Unreadable(f"heartbeat host mismatch for {job}")
        else:
            expiry = max(expiry, renewed)
    return claim, expiry


def job_state(sha, paths, job, now):
    if job in paths["release"]:
        return "released"
    if job in paths["report"] or job in paths["receipt"]:
        return "reported"
    if job not in paths["claim"]:
        return "unknown" if job in paths["heartbeat"] else "open"
    try:
        _, expiry = current_lease(sha, paths, job)
    except ValueError as error:
        print(f"unknown lease for {job}: {error}", file=sys.stderr)
        return "unknown"
    return "claimed" if expiry > now else "stalled"


def census() -> int:
    sha, paths = record_paths()
    now = datetime.now(timezone.utc)
    states = {j: job_state(sha, paths, j, now) for j in sorted(paths["assignment"])}
    counts: dict[str, int] = {}
    for s in states.values():
        counts[s] = counts.get(s, 0) + 1
    print(f"board {BRANCH}: {len(states)} jobs", dict(sorted(counts.items())))
    for job, state in states.items():
        if state in ("open", "stalled", "unknown"):
            print(f"  {state}: {job}")
    # Consistency checks: report, never repair.
    problems = []
    for job in paths["claim"]:
        if job not in paths["assignment"]:
            problems.append(f"claim without assignment: {job}")
    for p in problems:
        print(f"  INCONSISTENT: {p}", file=sys.stderr)
    return 1 if problems or counts.get("unknown") else 0


def show(job: str) -> int:
    sha, paths = record_paths()
    found = failed = False
    for rtype in TYPES:
        if job in paths[rtype]:
            found = True
            try:
                value = fetch_record(rtype, job, sha)
            except Unreadable as error:
                print(error, file=sys.stderr)
                failed = True
                continue
            print(f"--- {rtype} ---")
            print(json.dumps(value, indent=2, sort_keys=True))
    if not found:
        print(f"no records for {job}", file=sys.stderr)
        return 1
    return int(failed)


SCHEMAS = {
    "assignment": (["id", "type", "created_utc", "author_host", "summary"],
                   ["source", "base", "tags", "phase", "implementation_assignment", "origin", "notes"]),
    "claim": (["id", "type", "created_utc", "author_host", "job", "owner", "lease_expires_utc"],
              ["head", "scope", "supersedes", "note"]),
    "gate": (["id", "type", "created_utc", "author_host", "job", "source", "base", "commands", "requirements"],
             ["environment", "phase", "origin"]),
    "receipt": (["id", "type", "created_utc", "author_host", "job", "head", "verdict", "legs"],
                ["evidence_archive", "exclusions", "notes"]),
    "report": (["id", "type", "created_utc", "author_host", "job", "verdict", "summary"],
               ["evidence", "limits", "notes"]),
    "release": (["id", "type", "created_utc", "author_host", "job"], ["note"]),
    "heartbeat": (["id", "type", "created_utc", "author_host", "job", "lease_expires_utc"],
                  ["leg", "note"]),
}


def validate(record: dict) -> None:
    rtype = record.get("type")
    if rtype not in SCHEMAS:
        raise SystemExit(f"unknown record type: {rtype!r}")
    required, optional = SCHEMAS[rtype]
    missing = [f for f in required if f not in record]
    if missing:
        raise SystemExit(f"{rtype} record missing fields: {missing}")
    unknown = [f for f in record if f not in required + optional]
    if unknown:
        raise SystemExit(f"{rtype} record has unknown fields: {unknown}")
    if re.search(r"#\d|github\.com/\S+/(issues|pull)/", json.dumps(record.get("summary", ""))):
        raise SystemExit("summary carries an autolinked reference; write PR NNNN")


def check_lease_write(record, sha, paths, now):
    job = record["job"]
    if job not in paths["assignment"] or any(
        job in paths[t] for t in ("release", "report", "receipt")
    ):
        raise ValueError("assignment missing or already finished")
    created = parse_ts(record["created_utc"])
    expiry = parse_ts(record["lease_expires_utc"])
    if not created <= now < expiry or expiry - created > LEASE:
        raise ValueError("expected a current lease of at most 30 minutes")
    if not record["id"] or not record["author_host"]:
        raise ValueError("missing lease identity")
    if job not in paths["claim"]:
        if job in paths["heartbeat"] or record["type"] != "claim" or "supersedes" in record:
            raise ValueError("no matching claim")
        return
    prior, until = current_lease(sha, paths, job)
    if record["type"] == "heartbeat":
        if record["author_host"] != prior["author_host"]:
            raise ValueError("heartbeat host differs from claim")
        if "supersedes" in prior and record["id"] != prior["id"]:
            raise ValueError("heartbeat must identify the replacement claim")
        if expiry < until:
            raise ValueError("heartbeat shortens the lease")
        return
    if until > now or created < until:
        raise ValueError("predecessor lease was live at claim time")
    if record.get("supersedes") != prior["id"]:
        raise ValueError("supersedes must name the current expired claim")
    # Use a distinct, monotonically dated ID even on repeated takeovers.
    new_id = job + created.strftime("-%Y%m%dT%H%M%SZ")
    if record["id"] != new_id or new_id == prior["id"]:
        raise ValueError(f"replacement claim must use id {new_id}")


def commit_lease(sha, target, body):
    # A Contents PUT checking only the claim blob cannot detect a heartbeat
    # committed on its own path. Compare the parent of the whole commit.
    mutation = """
      mutation($input: CreateCommitOnBranchInput!) {
        createCommitOnBranch(input: $input) { commit { oid } }
      }
    """
    change = {
        "branch": {"repositoryNameWithOwner": REPO, "refName": BRANCH},
        "expectedHeadOid": sha,
        "message": {"headline": body["message"]},
        "fileChanges": {"additions": [{"path": target, "contents": body["content"]}]},
    }
    status, response = api(
        "POST", "/graphql", {"query": mutation, "variables": {"input": change}}
    )
    if status != 200 or response.get("errors"):
        raise SystemExit("lease post unconfirmed; inspect the live job before any retry")
    try:
        return response["data"]["createCommitOnBranch"]["commit"]["oid"]
    except (KeyError, TypeError) as error:
        raise SystemExit("lease outcome unknown; inspect the live job") from error


def post(path: str) -> int:
    record = json.loads(Path(path).read_text())
    validate(record)
    rtype, job = record["type"], record.get("job", record["id"])
    if not isinstance(job, str) or not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_.-]*", job):
        raise SystemExit("invalid job ID")
    if rtype in ("claim", "heartbeat"):
        sha, paths = record_paths()
        try:
            check_lease_write(record, sha, paths, datetime.now(timezone.utc))
        except ValueError as error:
            raise SystemExit(f"lease post refused: {error}") from error
    name = f"{job}-receipt.json" if rtype == "receipt" else f"{job}.json"
    target = f"records/{rtype}/{name}"
    body = {
        "message": f"board: add {rtype} record {job}",
        "content": base64.b64encode(
            (json.dumps(record, indent=2, sort_keys=True) + "\n").encode()
        ).decode(),
        "branch": BRANCH,
    }
    if rtype in ("claim", "heartbeat"):
        commit = commit_lease(sha, target, body)
    else:
        status, resp = api("PUT", f"/repos/{REPO}/contents/{target}", body)
        if status not in (200, 201):
            raise SystemExit(f"post refused: {status} {resp.get('message')}")
        commit = resp["commit"]["sha"]
    print(f"posted {target} at {commit[:12]}")
    return 0


def handoff(gate_id: str) -> int:
    sha, paths = record_paths()
    if gate_id not in paths["gate"]:
        print(f"no gate record {gate_id}", file=sys.stderr)
        return 1
    try:
        gate = fetch_record("gate", gate_id, sha)
    except Unreadable as error:
        print(error, file=sys.stderr)
        return 1
    print(f"Gate handoff: {gate_id}")
    print(f"  assignment: records/assignment/{gate_id}.json")
    print(f"  gate record: records/gate/{gate_id}.json")
    print(f"  claim path: records/claim/{gate_id}.json")
    print(f"  source: {gate['source']['repository']} branch {gate['source']['branch']}")
    print(f"  head: {gate['source']['head']}")
    print(f"  base: {gate['base']}")
    print(f"  receipt path: records/receipt/{gate_id}-receipt.json")
    return 0


if __name__ == "__main__":
    cmd, args = sys.argv[1], sys.argv[2:]
    sys.exit({"census": lambda: census(), "show": lambda: show(args[0]),
              "post": lambda: post(args[0]), "handoff": lambda: handoff(args[0])}[cmd]())
