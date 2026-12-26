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
from datetime import datetime, timezone
from pathlib import Path

REPO = os.environ.get("BOARD_REPO", "nick-boss-tech/solr-coordination")
BRANCH = os.environ.get("BOARD_BRANCH", "main")
API = "https://api.github.com"
TYPES = ["assignment", "claim", "gate", "receipt", "report", "release", "heartbeat"]
ROOT = Path(__file__).resolve().parents[1]
SCHEMA_DIR = ROOT / "docs" / "schema"
PRIVATE_REPO = "nick-boss-tech/solr-coordination"
TEST_BRANCH_PREFIX = "cutover/client-test-"
ACTIVATION_PATH = "docs/board-activation.json"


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
    """Map record type -> record path ids present on the configured branch."""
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
            key = m.group(2)
            if m.group(1) == "receipt" and key.endswith("-receipt"):
                key = key[: -len("-receipt")]
            out[m.group(1)].append(key)
    return out


def fetch_record(rtype: str, key: str):
    name = f"{key}-receipt.json" if rtype == "receipt" else f"{key}.json"
    status, data = api(
        "GET", f"/repos/{REPO}/contents/records/{rtype}/{name}?ref={BRANCH}"
    )
    if status != 200:
        return None
    return json.loads(base64.b64decode(data["content"]))


def load_records(paths: dict[str, list[str]], rtypes: list[str]) -> dict[str, list[tuple[str, dict]]]:
    records: dict[str, list[tuple[str, dict]]] = {rtype: [] for rtype in rtypes}
    for rtype in rtypes:
        for key in paths.get(rtype, []):
            record = fetch_record(rtype, key)
            if record is not None:
                records[rtype].append((key, record))
    return records


def record_job(rtype: str, key: str, record: dict) -> str:
    if rtype == "assignment":
        return record.get("id", key)
    return record.get("job", record.get("id", key))


def grouped_records(records: list[tuple[str, dict]], rtype: str) -> dict[str, list[tuple[str, dict]]]:
    grouped: dict[str, list[tuple[str, dict]]] = {}
    for key, record in records:
        grouped.setdefault(record_job(rtype, key, record), []).append((key, record))
    return grouped


def parse_ts(s: str) -> datetime:
    return datetime.fromisoformat(s.replace("Z", "+00:00"))


def claim_is_live(claim: dict, claim_count: int, heartbeat_rows: list[tuple[str, dict]], now: datetime) -> bool:
    expiries = [parse_ts(claim["lease_expires_utc"])] if claim.get("lease_expires_utc") else []
    if claim_count == 1:
        matching = [heartbeat for _, heartbeat in heartbeat_rows]
    else:
        matching = [
            heartbeat for _, heartbeat in heartbeat_rows
            if heartbeat.get("author_host") == claim.get("author_host")
        ]
    expiries.extend(parse_ts(record["lease_expires_utc"]) for record in matching if record.get("lease_expires_utc"))
    return bool(expiries) and max(expiries) > now


def derive_state(
    paths: dict[str, list[str]],
    now: datetime,
    records: dict[str, list[tuple[str, dict]]] | None = None,
) -> dict[str, str]:
    if records is None:
        records = load_records(paths, ["claim", "heartbeat", "report", "receipt", "release"])
    assignment_jobs = set(paths["assignment"])
    claims = grouped_records(records.get("claim", []), "claim")
    heartbeats = grouped_records(records.get("heartbeat", []), "heartbeat")
    reports = grouped_records(records.get("report", []), "report")
    receipts = grouped_records(records.get("receipt", []), "receipt")
    releases = grouped_records(records.get("release", []), "release")
    states: dict[str, str] = {}
    for job in sorted(assignment_jobs):
        if job in releases:
            states[job] = "released"
        elif job in reports or job in receipts:
            states[job] = "reported"
        elif job in claims:
            live = any(
                claim_is_live(claim, len(claims[job]), heartbeats.get(job, []), now)
                for _, claim in claims[job]
            )
            states[job] = "claimed" if live else "stalled"
        else:
            states[job] = "open"
    return states


def consistency_problems(
    paths: dict[str, list[str]],
    now: datetime,
    records: dict[str, list[tuple[str, dict]]] | None = None,
) -> list[str]:
    if records is None:
        records = load_records(paths, ["claim", "heartbeat", "report", "receipt", "gate"])
    assignment_jobs = set(paths["assignment"])
    claims = grouped_records(records.get("claim", []), "claim")
    heartbeats = grouped_records(records.get("heartbeat", []), "heartbeat")
    problems: list[str] = []

    for job in sorted(claims):
        if job not in assignment_jobs:
            problems.append(f"claim without assignment: {job}")
        live_claims = 0
        for _, claim in claims[job]:
            if claim_is_live(claim, len(claims[job]), heartbeats.get(job, []), now):
                live_claims += 1
        if live_claims > 1:
            problems.append(f"multiple live claims for {job}: {live_claims}")

    for job in sorted(grouped_records(records.get("report", []), "report")):
        if job not in claims:
            problems.append(f"report without claim: {job}")

    gates = grouped_records(records.get("gate", []), "gate")
    receipts = grouped_records(records.get("receipt", []), "receipt")
    for job, receipts_for_job in sorted(receipts.items()):
        gate_rows = gates.get(job, [])
        for _, receipt in receipts_for_job:
            commands = gate_rows[-1][1].get("commands") if gate_rows else None
            legs = receipt.get("legs")
            recorded = [leg.get("command") for leg in legs if isinstance(leg, dict)] if isinstance(legs, list) else None
            if not isinstance(commands, list) or recorded != commands:
                problems.append(f"receipt legs do not match gate commands: {job}")
                break
    return problems


def census() -> int:
    paths = record_paths()
    records = load_records(paths, ["claim", "heartbeat", "report", "receipt", "release", "gate"])
    now = datetime.now(timezone.utc)
    states = derive_state(paths, now, records)
    counts: dict[str, int] = {}
    for state in states.values():
        counts[state] = counts.get(state, 0) + 1
    print(f"board {BRANCH}: {len(states)} jobs", dict(sorted(counts.items())))
    for job, state in states.items():
        if state in ("open", "stalled"):
            print(f"  {state}: {job}")
    problems = consistency_problems(paths, now, records)
    for problem in problems:
        print(f"  INCONSISTENT: {problem}", file=sys.stderr)
    return 1 if problems else 0


def show(job: str) -> int:
    paths = record_paths()
    found = False
    for rtype in TYPES:
        if job in paths[rtype]:
            record = fetch_record(rtype, job)
            if record is not None:
                print(f"--- {rtype} ---")
                print(json.dumps(record, indent=2, sort_keys=True))
                found = True
    if not found:
        print(f"no records for {job}", file=sys.stderr)
        return 1
    return 0


def schema_fields(rtype: str) -> tuple[list[str], list[str]]:
    path = SCHEMA_DIR / f"{rtype}.json"
    try:
        schema = json.loads(path.read_text())
    except (OSError, json.JSONDecodeError) as exc:
        raise SystemExit(f"cannot load {rtype} schema from {path}: {exc}")
    if not isinstance(schema, dict) or schema.get("type") != rtype:
        raise SystemExit(f"invalid {rtype} schema: type does not match filename")
    required = schema.get("required")
    optional = schema.get("optional")
    if not isinstance(required, list) or not isinstance(optional, list):
        raise SystemExit(f"invalid {rtype} schema: required and optional must be lists")
    if any(not isinstance(field, str) for field in required + optional):
        raise SystemExit(f"invalid {rtype} schema: field names must be strings")
    if len(set(required)) != len(required) or len(set(optional)) != len(optional) or set(required) & set(optional):
        raise SystemExit(f"invalid {rtype} schema: fields must be unique and non-overlapping")
    return required, optional


def validate(record: dict) -> None:
    if not isinstance(record, dict):
        raise SystemExit("record must be a JSON object")
    rtype = record.get("type")
    if not isinstance(rtype, str) or rtype not in TYPES:
        raise SystemExit(f"unknown record type: {rtype!r}")
    required, optional = schema_fields(rtype)
    missing = [field for field in required if field not in record]
    if missing:
        raise SystemExit(f"{rtype} record missing fields: {missing}")
    unknown = [field for field in record if field not in required + optional]
    if unknown:
        raise SystemExit(f"{rtype} record has unknown fields: {unknown}")
    if re.search(r"#\d|github\.com/\S+/(issues|pull)/", json.dumps(record.get("summary", ""))):
        raise SystemExit("summary carries an autolinked reference; write PR NNNN")


def private_main_active() -> bool:
    if REPO != PRIVATE_REPO or BRANCH != "main":
        return False
    status, data = api("GET", f"/repos/{REPO}/contents/{ACTIVATION_PATH}?ref={BRANCH}")
    if status != 200:
        return False
    try:
        marker = json.loads(base64.b64decode(data["content"]))
    except (KeyError, TypeError, ValueError, json.JSONDecodeError):
        return False
    return (
        marker.get("status") == "active"
        and marker.get("repository") == PRIVATE_REPO
        and marker.get("branch") == "main"
        and marker.get("cutover_assignment") == "private-board-cutover-20261226"
        and re.fullmatch(r"[0-9a-f]{40}", str(marker.get("public_v3_snapshot", ""))) is not None
    )


def require_write_target() -> None:
    if REPO != PRIVATE_REPO:
        raise SystemExit("private board writer is restricted to the private coordination repository")
    if BRANCH == "main":
        if not private_main_active():
            raise SystemExit("private main writes are blocked until the cutover activation marker is active")
        return
    if not BRANCH.startswith(TEST_BRANCH_PREFIX):
        raise SystemExit("writer is restricted to private main or an isolated cutover/client-test-* branch")
    if os.environ.get("BOARD_TEST_WRITE_ENABLED") != "1":
        raise SystemExit("test writes are disabled; set BOARD_TEST_WRITE_ENABLED=1 for the isolated test branch")


def post(path: str) -> int:
    require_write_target()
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
    job = gate.get("job", gate_id)
    print(f"Gate handoff: {gate_id}")
    print(f"  assignment: records/assignment/{job}.json")
    print(f"  gate record: records/gate/{gate_id}.json")
    print(f"  claim path: records/claim/{job}.json")
    source = gate["source"]
    print(f"  source: {source['repository']} branch {source['branch']}")
    print(f"  head: {source['head']}")
    print(f"  base: {gate['base']}")
    print(f"  receipt path: records/receipt/{job}-receipt.json")
    return 0


if __name__ == "__main__":
    cmd, args = sys.argv[1], sys.argv[2:]
    sys.exit({"census": lambda: census(), "show": lambda: show(args[0]),
              "post": lambda: post(args[0]), "handoff": lambda: handoff(args[0])}[cmd]())
