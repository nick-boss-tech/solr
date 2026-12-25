"""Read-only structural checks on a fetched v3 commit. Never claims work.

Run from the Solr-issues workspace after the verified census. Pass the full
board SHA. Results are review leads. Use board.py show for current records.
"""

import argparse
import collections
import io
import json
import os
import re
import subprocess
import tarfile
from datetime import datetime, timezone
from pathlib import Path


def read_snapshot(sha):
    if not re.fullmatch(r"[0-9a-f]{40}", sha):
        raise ValueError("expected a full fetched coordination-v3 commit")
    git = (Path(os.environ["LOCALAPPDATA"]) / "Programs/Git/cmd/git.exe"
           if os.name == "nt" else "git")
    command = [git, "-C", "source"]
    subprocess.run(command + ["merge-base", "--is-ancestor", sha, "origin/coordination-v3"],
                   check=True)
    raw = subprocess.check_output(command + ["archive", "--format=tar", sha, "records"])
    jobs = collections.defaultdict(dict)
    with tarfile.open(fileobj=io.BytesIO(raw), mode="r:") as archive:
        for entry in archive:
            if not entry.isfile() or not entry.name.endswith(".json"):
                continue
            _, kind, filename = entry.name.split("/")
            key = filename[:-5]
            if kind == "receipt":
                key = key.removesuffix("-receipt")
            if kind in jobs[key]:
                raise ValueError(f"ambiguous record {entry.name}")
            jobs[key][kind] = json.load(archive.extractfile(entry))
    if not jobs:
        raise ValueError("no records in snapshot")
    return jobs


def instant(value):
    stamp = datetime.fromisoformat(value.replace("Z", "+00:00"))
    if stamp.tzinfo is None:
        raise ValueError("missing timezone")
    return stamp.astimezone(timezone.utc)


def audit(jobs, now):
    alerts = collections.defaultdict(list)
    groups = collections.defaultdict(list)
    for job, records in sorted(jobs.items()):
        for kind, record in records.items():
            if record.get("job", record.get("id")) != job or record.get("type") != kind:
                alerts["check_record_key"].append(f"{kind}/{job}")
        if "claim" in records and "assignment" not in records:
            alerts["claim_without_assignment"].append(job)
        if "assignment" not in records:
            alerts["without_assignment"].append(job)
        if "claim" not in records and ("report" in records or "heartbeat" in records):
            alerts["report_or_heartbeat_without_claim"].append(job)
        gate = records.get("gate")
        receipt = records.get("receipt")
        if gate:
            source = gate.get("source") or {}
            if not receipt and records.get("report", {}).get("verdict") == "gate-green":
                alerts["green_without_same_key_receipt"].append(job)
            if receipt:
                if not source.get("head") or receipt.get("head") != source["head"]:
                    alerts["receipt_head_mismatch"].append(job)
                if [leg.get("command") for leg in receipt.get("legs", [])] != gate.get("commands"):
                    alerts["check_command_differences"].append(job)
        if records.keys() & {"release", "report", "receipt"}:
            continue
        if "claim" in records:
            try:
                claim = records["claim"]
                if claim["job"] != job:
                    raise ValueError("claim key differs")
                expiry = instant(claim["lease_expires_utc"])
                if "heartbeat" in records:
                    hb = records["heartbeat"]
                    if hb["author_host"] != claim["author_host"] or hb["job"] != job:
                        raise ValueError("mismatched heartbeat")
                    expiry = max(expiry, instant(hb["lease_expires_utc"]))
                if expiry <= now:
                    alerts["expired_check_execution"].append(job)
            except (KeyError, TypeError, ValueError, AttributeError):
                alerts["lease_unknown"].append(job)
        if gate and source.get("head") and gate.get("commands"):
            key = (source.get("repository"), source["head"], tuple(gate["commands"]))
            groups[key].append(job)
    for names in groups.values():
        if len(names) > 1:
            alerts["same_head_and_commands_check_supersession"].append(names)
    return dict(sorted(alerts.items()))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("sha")
    parser.add_argument("--as-of", type=instant, default=datetime.now(timezone.utc))
    args = parser.parse_args()
    jobs = read_snapshot(args.sha)
    print(json.dumps(dict(snapshot=args.sha, as_of=args.as_of.isoformat(),
                          keys=len(jobs), review=audit(jobs, args.as_of)), indent=2))
