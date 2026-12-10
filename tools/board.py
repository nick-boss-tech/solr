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
        with urllib.request.urlopen(req) as resp:
            return resp.status, json.load(resp)
    except urllib.error.HTTPError as e:
        return e.code, json.load(e)


def record_paths() -> dict[str, list[str]]:
    """Map record type -> job ids present on the branch, from the tree."""
    status, ref = api("GET", f"/repos/{REPO}/git/ref/heads/{BRANCH}")
    if status != 200:
        raise SystemExit(f"board branch {BRANCH} not readable: {status}")
    sha = ref["object"]["sha"]
    status, tree = api("GET", f"/repos/{REPO}/git/trees/{sha}?recursive=1")
    if status != 200:
        raise SystemExit(f"board tree not readable: {status}")
    out: dict[str, list[str]] = {t: [] for t in TYPES}
    for entry in tree["tree"]:
        m = re.fullmatch(r"records/(\w+)/(.+)\.json", entry["path"])
        if m and m.group(1) in out:
            job = m.group(2)
            if m.group(1) == "receipt" and job.endswith("-receipt"):
                job = job[: -len("-receipt")]
            out[m.group(1)].append(job)
    return out


def fetch_record(rtype: str, job: str):
    name = f"{job}-receipt.json" if rtype == "receipt" else f"{job}.json"
    status, data = api(
        "GET", f"/repos/{REPO}/contents/records/{rtype}/{name}?ref={BRANCH}"
    )
    if status != 200:
        return None
    return json.loads(base64.b64decode(data["content"]))


def parse_ts(s: str) -> datetime:
    return datetime.fromisoformat(s.replace("Z", "+00:00"))


def derive_state(paths: dict[str, list[str]], now: datetime) -> dict[str, str]:
    jobs = set(paths["assignment"])
    states = {}
    for job in sorted(jobs):
        if job in paths["release"]:
            states[job] = "released"
        elif job in paths["report"] or job in paths["receipt"]:
            states[job] = "reported"
        elif job in paths["claim"]:
            claim = fetch_record("claim", job) or {}
            lease = claim.get("lease_expires_utc")
            hb = fetch_record("heartbeat", job) if job in paths["heartbeat"] else None
            if hb and hb.get("lease_expires_utc"):
                lease = max(lease or "", hb["lease_expires_utc"])
            live = lease is not None and parse_ts(lease) > now
            states[job] = "claimed" if live else "stalled"
        else:
            states[job] = "open"
    return states


def census() -> int:
    paths = record_paths()
    states = derive_state(paths, datetime.now(timezone.utc))
    counts: dict[str, int] = {}
    for s in states.values():
        counts[s] = counts.get(s, 0) + 1
    print(f"board {BRANCH}: {len(states)} jobs", dict(sorted(counts.items())))
    for job, state in states.items():
        if state in ("open", "stalled"):
            print(f"  {state}: {job}")
    # Consistency checks: report, never repair.
    problems = []
    for job in paths["claim"]:
        if job not in paths["assignment"]:
            problems.append(f"claim without assignment: {job}")
    for p in problems:
        print(f"  INCONSISTENT: {p}", file=sys.stderr)
    return 1 if problems else 0


def show(job: str) -> int:
    paths = record_paths()
    found = False
    for rtype in TYPES:
        if job in paths[rtype]:
            print(f"--- {rtype} ---")
            print(json.dumps(fetch_record(rtype, job), indent=2, sort_keys=True))
            found = True
    if not found:
        print(f"no records for {job}", file=sys.stderr)
        return 1
    return 0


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


def post(path: str) -> int:
    record = json.loads(Path(path).read_text())
    validate(record)
    rtype, job = record["type"], record.get("job", record["id"])
    paths = record_paths()
    now = datetime.now(timezone.utc)
    if rtype == "claim":
        states = derive_state(paths, now)
        if states.get(job) == "claimed":
            raise SystemExit(f"{job} already has a live claim")
        if states.get(job) == "stalled" and "supersedes" not in record:
            raise SystemExit(f"{job} is stalled; claim must name the lapsed claim in supersedes")
    name = f"{job}-receipt.json" if rtype == "receipt" else f"{job}.json"
    target = f"records/{rtype}/{name}"
    body = {
        "message": f"board: add {rtype} record {job}",
        "content": base64.b64encode(
            (json.dumps(record, indent=2, sort_keys=True) + "\n").encode()
        ).decode(),
        "branch": BRANCH,
    }
    if rtype == "heartbeat":
        status, cur = api("GET", f"/repos/{REPO}/contents/{target}?ref={BRANCH}")
        if status == 200:
            body["sha"] = cur["sha"]
    status, resp = api("PUT", f"/repos/{REPO}/contents/{target}", body)
    if status not in (200, 201):
        raise SystemExit(f"post refused: {status} {resp.get('message')}")
    print(f"posted {target} at {resp['commit']['sha'][:12]}")
    return 0


def handoff(gate_id: str) -> int:
    gate = fetch_record("gate", gate_id)
    if gate is None:
        print(f"no gate record {gate_id}", file=sys.stderr)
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
