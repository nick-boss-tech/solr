#!/usr/bin/env python3
"""Run the exact SolrJ J1 r2 gate, preserving evidence and enforcing stop rules."""
from __future__ import annotations

import fcntl
import json
import os
import platform
import re
import shutil
import signal
import socket
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from datetime import datetime, timedelta, timezone
from pathlib import Path

JOB = "solrj-cleared-request-linux-r2-20261226"
HEAD = "1c4092429d24508ab0048121505c45a3999ccc6a"
BASE = "004522363321349776d0082f0573027d718d536b"
BRANCH = "solrj-cleared-request-regression"
TARGET = "solr/core/src/test/org/apache/solr/cloud/ClearedUpdateRequestTest.java"
TARGET_BLOB = "8b670f0f0c3c39f2ff44bd8858e6fb74a9e7f249"
ROOT = Path(f"/workspace/worktrees/{JOB}")
EVIDENCE = Path(f"/workspace/gates/{JOB}")
GRADLE_HOME = EVIDENCE / "gradle-home"
SHARED_GRADLE_HOME = Path("/workspace/gradle-home")
BOARD = Path("/tmp/coordination-v3-board.py")
LOCKS = [
    Path("/workspace/tools/.gradle-cue-gate-sandbox.lock"),
    Path("/workspace/tools/.gradle-phone-agent-2.lock"),
]
COMMANDS = [
    "./gradlew :solr:core:spotlessJavaCheck --console=plain",
    "./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25C01 --tests org.apache.solr.cloud.ClearedUpdateRequestTest.testClearControls",
    "./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25C01 --tests org.apache.solr.cloud.ClearedUpdateRequestTest.testIteratorAfterClear",
    "./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false --tests org.apache.solr.cloud.ClearedUpdateRequestTest.testIteratorAfterClear -Ptests.seed=DEC25C02",
]
# Leg 4 is rewritten below to preserve the exact gate argument order.
COMMANDS[3] = "./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25C02 --tests org.apache.solr.cloud.ClearedUpdateRequestTest.testIteratorAfterClear"
NAMES = ["spotless-java-check", "test-clear-controls-DEC25C01", "iterator-after-clear-DEC25C01", "iterator-after-clear-DEC25C02"]
TIMEOUTS = [1800, 5400, 5400, 5400]
HEARTBEAT_SECONDS = 300
MONITOR_SECONDS = 30
INODE_FLOOR = 0.15
EXPECTED_MISSING = [
    "HTTP-JavaBinRequestWriter-reuse",
    "CLOUD_GENERAL-JavaBinRequestWriter-reuse",
    "CLOUD_ROUTING-JavaBinRequestWriter-reuse",
]
EXPECTED_DELIVERY_IDS = {
    f"{path}-{writer}-{variant}"
    for path in ("HTTP", "CLOUD_GENERAL", "CLOUD_ROUTING")
    for writer in ("JavaBinRequestWriter", "XMLRequestWriter")
    for variant in ("fresh", "reuse")
}


def utcnow() -> datetime:
    return datetime.now(timezone.utc).replace(microsecond=0)


def stamp(value: datetime | None = None) -> str:
    return (value or utcnow()).isoformat().replace("+00:00", "Z")


def write_json(path: Path, obj: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, sort_keys=True) + "\n")


def inode_state() -> tuple[int, int, float]:
    st = os.statvfs("/workspace")
    available, total = st.f_favail, st.f_files
    return available, total, available / total if total else 0.0


def run_capture(args: list[str], *, cwd: Path | None = None, env: dict | None = None, timeout: int = 60) -> dict:
    cp = subprocess.run(args, cwd=cwd, env=env, text=True, capture_output=True, timeout=timeout)
    return {"command": args, "exit_code": cp.returncode, "stdout": cp.stdout, "stderr": cp.stderr}


def safe_env() -> dict[str, str]:
    env = os.environ.copy()
    for key in ("BOARD_TOKEN", "GITHUB_TOKEN", "GH_TOKEN", "OPENAI_API_KEY"):
        env.pop(key, None)
    env["GRADLE_USER_HOME"] = str(GRADLE_HOME)
    temp_root = str(EVIDENCE / "tmp")
    env["TMPDIR"] = temp_root
    env["TMP"] = temp_root
    env["TEMP"] = temp_root
    java_opts = env.get("JAVA_TOOL_OPTIONS", "").strip()
    option = f"-Djava.io.tmpdir={temp_root}"
    if option not in java_opts:
        env["JAVA_TOOL_OPTIONS"] = f"{java_opts} {option}".strip()
    return env


def host_lock_state() -> list[dict]:
    rows = []
    for path in LOCKS:
        if not path.exists():
            rows.append({"path": str(path), "exists": False})
            continue
        rows.append({
            "path": str(path),
            "exists": True,
            "stat": run_capture(["stat", "-c", "%n size=%s mtime=%y inode=%i", str(path)]),
            "fuser": run_capture(["fuser", "-v", str(path)]),
            "lsof": run_capture(["lsof", "-Fpcn", str(path)]),
        })
    return rows


def cache_lock_state() -> list[dict]:
    candidates = [
        SHARED_GRADLE_HOME / "caches/journal-1/journal-1.lock",
        SHARED_GRADLE_HOME / "caches/modules-2/modules-2.lock",
        SHARED_GRADLE_HOME / "caches/jars-9/jars-9.lock",
        SHARED_GRADLE_HOME / "daemon/9.7.0/registry.bin.lock",
    ]
    rows = []
    proc_locks = Path("/proc/locks").read_text(errors="replace").splitlines()
    for path in candidates:
        if not path.exists():
            rows.append({"path": str(path), "exists": False})
            continue
        inode = path.stat().st_ino
        rows.append({
            "path": str(path),
            "exists": True,
            "inode": inode,
            "stat": run_capture(["stat", "-c", "%n size=%s mtime=%y inode=%i", str(path)]),
            "fuser": run_capture(["fuser", "-v", str(path)]),
            "lsof": run_capture(["lsof", "-Fpcn", str(path)]),
            "proc_locks_matching_inode": [line for line in proc_locks if re.search(rf"(?<!\d){inode}(?!\d)", line)],
        })
    return rows


def gradle_processes() -> list[str]:
    cp = subprocess.run(["ps", "-eo", "pid,ppid,lstart,stat,args"], text=True, capture_output=True, timeout=20)
    lines = [line for line in cp.stdout.splitlines() if re.search(r"[g]radle|[G]radleDaemon", line)]
    return lines


def acquire_locks() -> list[int]:
    held: list[int] = []
    try:
        for path in LOCKS:
            path.parent.mkdir(parents=True, exist_ok=True)
            fd = os.open(path, os.O_CREAT | os.O_RDWR, 0o600)
            try:
                fcntl.flock(fd, fcntl.LOCK_EX | fcntl.LOCK_NB)
            except BlockingIOError:
                os.close(fd)
                raise RuntimeError(f"required host lock is busy: {path}")
            held.append(fd)
        return held
    except Exception:
        release_locks(held)
        raise


def release_locks(held: list[int]) -> None:
    for fd in reversed(held):
        try:
            fcntl.flock(fd, fcntl.LOCK_UN)
        finally:
            os.close(fd)


def post_heartbeat(leg: int, phase: str) -> None:
    now = utcnow()
    record = {
        "id": JOB,
        "type": "heartbeat",
        "created_utc": stamp(now),
        "author_host": socket.gethostname(),
        "job": JOB,
        "lease_expires_utc": stamp(now + timedelta(minutes=30)),
        "leg": f"{leg:02d}/{len(COMMANDS)} {NAMES[leg-1]} ({phase})",
        "note": "J1 r2 exact-head Linux gate; host locks held, shared cache owner checked, no source edits.",
    }
    path = EVIDENCE / "heartbeats" / f"{now.strftime('%Y%m%dT%H%M%SZ')}-leg-{leg:02d}-{phase}.json"
    write_json(path, record)
    env = os.environ.copy()
    if not env.get("BOARD_TOKEN"):
        raise RuntimeError("BOARD_TOKEN missing; cannot renew gate claim")
    cp = subprocess.run(
        [sys.executable, str(BOARD), "post", str(path)],
        env=env,
        text=True,
        capture_output=True,
        timeout=60,
    )
    with (EVIDENCE / "heartbeats" / "board-post.log").open("a") as out:
        out.write(f"{stamp()} leg={leg} phase={phase} rc={cp.returncode}\n")
        out.write(cp.stdout)
        out.write(cp.stderr)
    if cp.returncode != 0:
        raise RuntimeError(f"heartbeat post failed ({cp.returncode}): {cp.stderr[-800:]}")
    print(f"HEARTBEAT leg={leg:02d} phase={phase} lease={record['lease_expires_utc']}", flush=True)


def terminate_group(proc: subprocess.Popen, grace: int = 20) -> None:
    if proc.poll() is not None:
        return
    try:
        os.killpg(proc.pid, signal.SIGTERM)
    except ProcessLookupError:
        return
    try:
        proc.wait(timeout=grace)
    except subprocess.TimeoutExpired:
        try:
            os.killpg(proc.pid, signal.SIGKILL)
        except ProcessLookupError:
            pass
        proc.wait()


def tail(path: Path, lines: int = 2) -> str:
    try:
        data = path.read_text(errors="replace").splitlines()
    except FileNotFoundError:
        return ""
    return " | ".join(data[-lines:])[-600:]


def preflight() -> dict:
    env = safe_env()
    git_head = run_capture(["git", "rev-parse", "HEAD"], cwd=ROOT)
    parent = run_capture(["git", "rev-list", "--parents", "-n1", HEAD], cwd=ROOT)
    status = run_capture(["git", "status", "--porcelain"], cwd=ROOT)
    remote = run_capture(["git", "ls-remote", "origin", f"refs/heads/{BRANCH}"], cwd=ROOT, env=env, timeout=90)
    branch_head = remote["stdout"].split()[0] if remote["exit_code"] == 0 and remote["stdout"].split() else None
    diff_names = run_capture(["git", "diff", "--name-only", BASE, HEAD], cwd=ROOT)
    target_blob = run_capture(["git", "rev-parse", f"{HEAD}:{TARGET}"], cwd=ROOT)
    java = run_capture(["java", "-version"], cwd=ROOT, env=env)
    gradle = run_capture(["./gradlew", "--version"], cwd=ROOT, env=env, timeout=180)
    source_ok = (
        git_head["exit_code"] == 0 and git_head["stdout"].strip() == HEAD
        and parent["exit_code"] == 0 and len(parent["stdout"].split()) == 2
        and parent["stdout"].split()[1] == BASE
        and status["exit_code"] == 0 and status["stdout"] == ""
        and remote["exit_code"] == 0 and branch_head == HEAD
        and diff_names["exit_code"] == 0 and diff_names["stdout"].splitlines() == [TARGET]
        and target_blob["exit_code"] == 0 and target_blob["stdout"].strip() == TARGET_BLOB
    )
    free, total, pct = inode_state()
    snapshot = {
        "captured_utc": stamp(),
        "job": JOB,
        "host": socket.gethostname(),
        "platform": platform.platform(),
        "source": {
            "repository": "nick-boss-tech/solr",
            "branch": BRANCH,
            "head": git_head["stdout"].strip(),
            "parents": parent["stdout"].split()[1:],
            "expected_base": BASE,
            "remote_head": branch_head,
            "remote_readback": remote,
            "worktree_status_porcelain": status["stdout"],
            "worktree_status_exit": status["exit_code"],
            "diff_names_from_base": diff_names["stdout"].splitlines(),
            "expected_only_delta": TARGET,
            "target_blob": target_blob["stdout"].strip(),
            "expected_target_blob": TARGET_BLOB,
            "verified": source_ok,
        },
        "jdk": java,
        "gradle_wrapper_version": gradle,
        "gradle_user_home": str(GRADLE_HOME),
        "gradle_caches_realpath": str((GRADLE_HOME / "caches").resolve()),
        "gradle_wrapper_realpath": str((GRADLE_HOME / "wrapper").resolve()),
        "temp_root": str(EVIDENCE / "tmp"),
        "host_lock_files_before_acquire": host_lock_state(),
        "gradle_cache_lock_owners_before_build": cache_lock_state(),
        "gradle_processes_before_build": gradle_processes(),
        "inodes_available": free,
        "inodes_total": total,
        "free_inode_fraction": pct,
        "disk_df_h": run_capture(["df", "-h", "/workspace"]),
        "disk_df_i": run_capture(["df", "-i", "/workspace"]),
        "docker_used": False,
        "source_edits": False,
    }
    write_json(EVIDENCE / "meta" / "preflight.json", snapshot)
    if not source_ok:
        raise RuntimeError("source preflight failed: branch head, parent, tree delta, blob, or clean status mismatch")
    if java["exit_code"] != 0 or "21" not in (java["stderr"] + java["stdout"]):
        raise RuntimeError("JDK 21 preflight failed")
    if gradle["exit_code"] != 0 or "Gradle 9.7.0" not in (gradle["stdout"] + gradle["stderr"]):
        raise RuntimeError("Gradle wrapper preflight failed or did not resolve to 9.7.0")
    if (GRADLE_HOME / "caches").resolve() != (SHARED_GRADLE_HOME / "caches").resolve():
        raise RuntimeError("per-job Gradle cache link does not resolve to the verified shared cache")
    if pct <= INODE_FLOOR:
        raise RuntimeError(f"free inodes {free}/{total} ({pct:.1%}) at or below stop floor")
    if gradle_processes():
        raise RuntimeError("Gradle process appeared before test execution; competing execution unresolved")
    for entry in snapshot["gradle_cache_lock_owners_before_build"]:
        if not entry.get("exists"):
            raise RuntimeError(f"expected cache lock file missing: {entry['path']}")
        if entry.get("fuser", {}).get("stdout", "").strip() or entry.get("fuser", {}).get("stderr", "").strip():
            raise RuntimeError(f"fuser reports an actual cache lock owner for {entry['path']}")
        if entry.get("lsof", {}).get("stdout", "").strip() or entry.get("lsof", {}).get("stderr", "").strip():
            raise RuntimeError(f"lsof reports an actual cache lock owner for {entry['path']}")
        if entry.get("proc_locks_matching_inode"):
            raise RuntimeError(f"/proc/locks reports an actual cache lock holder for {entry['path']}")
    return snapshot


def xml_info(path: Path) -> dict:
    root = ET.parse(path).getroot()
    suites = [root] if root.tag == "testsuite" else list(root.iter("testsuite"))
    cases = [case for suite in suites for case in suite.findall("testcase")]
    failures = [child for case in cases for child in list(case) if child.tag == "failure"]
    errors = [child for case in cases for child in list(case) if child.tag == "error"]
    skipped = [child for case in cases for child in list(case) if child.tag == "skipped"]
    outputs = [node.text or "" for node in root.iter() if node.tag in ("system-out", "system-err")]
    texts = "\n".join(outputs)
    return {
        "testsuite_attrs": [suite.attrib for suite in suites],
        "testcases": [{"name": c.get("name"), "classname": c.get("classname")} for c in cases],
        "failure_count": len(failures),
        "failures": [{"message": f.get("message", ""), "type": f.get("type", ""), "text": (f.text or "")[:4000]} for f in failures],
        "error_count": len(errors),
        "errors": [{"message": e.get("message", ""), "type": e.get("type", ""), "text": (e.text or "")[:4000]} for e in errors],
        "skipped_count": len(skipped),
        "system_output": texts,
    }


def compact_list(value: str) -> str:
    return re.sub(r"\s+", "", value)


def parse_delivery_rows(text: str) -> list[dict]:
    pattern = re.compile(
        r"^DELIVERY id=(?P<id>\S+) old=(?P<old>\S+) routes=(?P<routes>\[[^\]]*\]) "
        r"queued=(?P<queued>\[[^\]]*\]) writer=(?P<writer>.*?) writes=(?P<writes>\d+) "
        r"reads=(?P<reads>\[[^\]]*\]) encoded=(?P<encoded>\[[^\]]*\]) status=(?P<status>-?\d+) "
        r"adds=(?P<adds>.*?) leader=(?P<leader>.*?) discarded=(?P<discarded>.*?)\s*$"
    )
    rows = []
    for line in text.splitlines():
        if not line.startswith("DELIVERY "):
            continue
        match = pattern.match(line.strip())
        if not match:
            raise RuntimeError(f"unparseable DELIVERY row: {line[:1200]}")
        row = match.groupdict()
        row["writes"] = int(row["writes"])
        row["status"] = int(row["status"])
        row["raw"] = line
        rows.append(row)
    return rows


def validate_prior_rows(text: str) -> dict:
    pattern = re.compile(
        r"^PRIOR writer=(?P<writer>\S+) withMap=(?P<with_map>true|false) "
        r"retained=(?P<retained>true|false) reads=(?P<reads>\[[^\]]*\]) encoded=(?P<encoded>\[[^\]]*\])\s*$"
    )
    rows = []
    for line in text.splitlines():
        if line.startswith("PRIOR "):
            match = pattern.match(line.strip())
            if not match:
                raise RuntimeError(f"unparseable PRIOR row: {line[:800]}")
            rows.append(match.groupdict() | {"raw": line})
    if len(rows) != 4:
        raise RuntimeError(f"expected exactly four PRIOR rows; found {len(rows)}")
    combinations = set()
    for row in rows:
        writer = row["writer"].lower()
        if "javabin" in writer:
            writer_kind = "JavaBinRequestWriter"
        elif "xml" in writer:
            writer_kind = "XMLRequestWriter"
        else:
            raise RuntimeError(f"unknown PRIOR writer content type: {row['writer']}")
        combinations.add((writer_kind, row["with_map"]))
        if compact_list(row["reads"]) != compact_list(row["encoded"]):
            raise RuntimeError(f"PRIOR iterator reads differ from encoded IDs: {row['raw']}")
        if "discarded" in row["encoded"]:
            raise RuntimeError(f"PRIOR row unexpectedly encoded a discarded ID: {row['raw']}")
        if row["with_map"] == "true" and writer_kind == "JavaBinRequestWriter" and row["encoded"] != "[]":
            raise RuntimeError(f"PRIOR cleared-map JavaBin control should encode no old iterator: {row['raw']}")
    expected = {(w, b) for w in ("JavaBinRequestWriter", "XMLRequestWriter") for b in ("true", "false")}
    if combinations != expected:
        raise RuntimeError(f"PRIOR rows do not cover both writers with/without map: {combinations}")
    return {"count": len(rows), "rows": rows, "combinations": sorted([list(x) for x in combinations])}


def validate_delivery(xml: dict, command_exit: int, xml_path: Path, console_path: Path) -> tuple[str, dict]:
    output = xml["system_output"]
    rows = parse_delivery_rows(output)
    if not rows:
        console = console_path.read_text(errors="replace")
        rows = parse_delivery_rows(console)
    if len(rows) != 12:
        raise RuntimeError(f"expected 12 DELIVERY rows; found {len(rows)}")
    by_id = {row["id"]: row for row in rows}
    if len(by_id) != 12 or set(by_id) != EXPECTED_DELIVERY_IDS:
        raise RuntimeError(f"DELIVERY row IDs mismatch: got {sorted(by_id)}")

    expected_routes = {"HTTP": "[]", "CLOUD_GENERAL": "[]", "CLOUD_ROUTING": "[fallback]"}
    negative_rows = []
    for row in rows:
        ident = row["id"]
        path_kind, writer_kind, variant = ident.split("-", 2)
        # The variant split is ambiguous because writer names contain no hyphen, but path kind does.
        if ident.startswith("CLOUD_GENERAL-"):
            path_kind = "CLOUD_GENERAL"
            tail = ident[len("CLOUD_GENERAL-"):]
        elif ident.startswith("CLOUD_ROUTING-"):
            path_kind = "CLOUD_ROUTING"
            tail = ident[len("CLOUD_ROUTING-"):]
        else:
            path_kind = "HTTP"
            tail = ident[len("HTTP-"):]
        if tail.endswith("-fresh"):
            writer_kind = tail[:-len("-fresh")]
            variant = "fresh"
        elif tail.endswith("-reuse"):
            writer_kind = tail[:-len("-reuse")]
            variant = "reuse"
        else:
            raise RuntimeError(f"unknown DELIVERY row variant: {ident}")
        if writer_kind not in ("JavaBinRequestWriter", "XMLRequestWriter"):
            raise RuntimeError(f"unknown DELIVERY writer: {ident}")
        if row["old"] != ident + "-discarded":
            raise RuntimeError(f"old/discarded control ID mismatch in {ident}: {row['old']}")
        if row["routes"] != expected_routes[path_kind]:
            raise RuntimeError(f"routing observation mismatch in {ident}: {row['routes']}")
        queued_body = row["queued"].strip()[1:-1].strip()
        queued_items = [] if not queued_body else [part.strip() for part in queued_body.split(",")]
        if len(queued_items) != 1 or not queued_items[0].endswith("/update"):
            raise RuntimeError(f"expected exactly one queued update in {ident}: {row['queued']}")
        writer_type = row["writer"].lower()
        if writer_kind == "JavaBinRequestWriter" and "javabin" not in writer_type:
            raise RuntimeError(f"writer type did not identify JavaBin for {ident}: {row['writer']}")
        if writer_kind == "XMLRequestWriter" and "xml" not in writer_type:
            raise RuntimeError(f"writer type did not identify XML for {ident}: {row['writer']}")
        if row["writes"] != 1:
            raise RuntimeError(f"expected one completed encoded writer body in {ident}: {row['writes']}")
        if row["status"] != 0:
            raise RuntimeError(f"update status was not 0 in {ident}: {row['status']}")
        if row["discarded"].strip() != "null":
            raise RuntimeError(f"discarded ID is visible in {ident}: {row['discarded']}")
        if row["old"] in row["encoded"] or row["old"] in row["adds"] or row["old"] in row["leader"]:
            raise RuntimeError(f"discarded ID leaked into delivery state in {ident}")

        is_expected_negative = ident in EXPECTED_MISSING
        reads = compact_list(row["reads"])
        encoded = compact_list(row["encoded"])
        if is_expected_negative:
            adds_empty = row["adds"].strip() in ("null", "[]", "[ ]")
            if reads != "[]" or encoded != "[]" or not adds_empty or row["leader"].strip() != "null":
                raise RuntimeError(f"expected omission observation absent in {ident}: {row['raw']}")
            negative_rows.append(ident)
        else:
            if reads != f"[{ident}]" or encoded != f"[{ident}]":
                raise RuntimeError(f"expected one read and encoded new ID in {ident}: {row['raw']}")
            add_match = re.search(re.escape(ident) + r"=(-?\d+)", row["adds"])
            leader_match = re.search(r"_version_\s*=\s*(-?\d+)", row["leader"])
            if not add_match or not leader_match:
                raise RuntimeError(f"cannot verify acknowledged add and direct leader RTG version in {ident}: {row['raw']}")
            if add_match.group(1) != leader_match.group(1):
                raise RuntimeError(f"acknowledged add version differs from direct leader RTG in {ident}: {row['raw']}")
    expected_missing_text = "Successful update omitted the new iterator ID after clear(): [" + ", ".join(EXPECTED_MISSING) + "]"
    if xml["failure_count"] == 0 and xml["error_count"] == 0 and xml["skipped_count"] == 0 and command_exit == 0:
        if negative_rows:
            raise RuntimeError("test passed despite rows classified as expected negatives")
        classification = "clean-pass"
    elif (xml["failure_count"] == 1 and xml["error_count"] == 0 and xml["skipped_count"] == 0
          and command_exit != 0 and negative_rows == EXPECTED_MISSING
          and len(xml["failures"]) == 1 and xml["failures"][0]["message"] == expected_missing_text):
        classification = "expected-negative-reproduced"
    else:
        raise RuntimeError(
            "delivery test was not a clean pass or the exact expected final omission assertion; "
            f"exit={command_exit}, failures={xml['failure_count']}, errors={xml['error_count']}, "
            f"skips={xml['skipped_count']}, negative_rows={negative_rows}, failure_messages={[f['message'] for f in xml['failures']]}"
        )
    return classification, {
        "test_xml": str(xml_path),
        "xml_counts": {"tests": len(xml["testcases"]), "failures": xml["failure_count"], "errors": xml["error_count"], "skipped": xml["skipped_count"]},
        "classification": classification,
        "expected_negative_ids": negative_rows,
        "rows": rows,
    }


def copy_fresh_xml(leg_number: int, started: datetime) -> Path | None:
    source = ROOT / "solr/core/build/test-results/test/TEST-org.apache.solr.cloud.ClearedUpdateRequestTest.xml"
    if not source.is_file():
        return None
    if datetime.fromtimestamp(source.stat().st_mtime, timezone.utc) < started - timedelta(seconds=2):
        return None
    dest = EVIDENCE / "xml" / f"leg-{leg_number:02d}-{NAMES[leg_number-1]}.xml"
    shutil.copy2(source, dest)
    return dest


def run_leg(index: int) -> dict:
    number = index + 1
    command = COMMANDS[index]
    log_path = EVIDENCE / "logs" / f"leg-{number:02d}-{NAMES[index]}.log"
    log_path.parent.mkdir(parents=True, exist_ok=True)
    free, total, pct = inode_state()
    if pct <= INODE_FLOOR:
        raise RuntimeError(f"free inodes {free}/{total} ({pct:.1%}) reached stop floor before leg {number}")
    post_heartbeat(number, "start")

    xml_source = ROOT / "solr/core/build/test-results/test/TEST-org.apache.solr.cloud.ClearedUpdateRequestTest.xml"
    if index in (1, 2, 3) and xml_source.exists():
        # This is a generated result created by this isolated worktree, already copied after its prior leg.
        xml_source.unlink()
    env = safe_env()
    start = utcnow()
    timeout = TIMEOUTS[index]
    with log_path.open("w") as log:
        log.write(f"job={JOB}\nleg={number}/{len(COMMANDS)} name={NAMES[index]}\ncommand={command}\n")
        log.write(f"started_utc={stamp(start)}\ntimeout_seconds={timeout}\nGRADLE_USER_HOME={GRADLE_HOME}\n")
        log.write(f"TMPDIR={EVIDENCE / 'tmp'}\njava.io.tmpdir={EVIDENCE / 'tmp'}\ncache_link={GRADLE_HOME / 'caches'} -> {SHARED_GRADLE_HOME / 'caches'}\n--- output ---\n")
        log.flush()
        proc = subprocess.Popen(
            ["bash", "-c", command],
            cwd=ROOT,
            env=env,
            stdout=log,
            stderr=subprocess.STDOUT,
            start_new_session=True,
        )
        started_mono = time.monotonic()
        last_hb = started_mono
        last_monitor = started_mono
        timed_out = False
        inode_stop = False
        heartbeat_error = None
        try:
            while proc.poll() is None:
                elapsed = time.monotonic() - started_mono
                free, total, pct = inode_state()
                if pct <= INODE_FLOOR:
                    inode_stop = True
                    terminate_group(proc)
                    break
                now_mono = time.monotonic()
                if now_mono - last_hb >= HEARTBEAT_SECONDS:
                    try:
                        post_heartbeat(number, "running")
                    except Exception as exc:
                        heartbeat_error = f"{type(exc).__name__}: {exc}"
                        terminate_group(proc)
                        break
                    last_hb = now_mono
                if elapsed >= timeout:
                    timed_out = True
                    terminate_group(proc)
                    break
                if now_mono - last_monitor >= MONITOR_SECONDS:
                    print(
                        f"MONITOR leg={number:02d} elapsed={int(elapsed)}s exit=running "
                        f"inodes={free}/{total} ({pct:.1%}) tail={tail(log_path)}",
                        flush=True,
                    )
                    last_monitor = now_mono
                time.sleep(10)
        finally:
            if proc.poll() is None:
                terminate_group(proc)
            rc = proc.wait()
        end = utcnow()
        log.write(
            f"\nended_utc={stamp(end)}\nexit_code={rc}\ntimed_out={str(timed_out).lower()}\n"
            f"inode_stop={str(inode_stop).lower()}\nheartbeat_error={heartbeat_error or ''}\n"
        )

    result = {
        "leg": number,
        "name": NAMES[index],
        "command": command,
        "started_utc": stamp(start),
        "ended_utc": stamp(end),
        "exit_code": rc,
        "timeout_seconds": timeout,
        "timed_out": timed_out,
        "inode_stop": inode_stop,
        "heartbeat_error": heartbeat_error,
        "log": str(log_path),
        "inode_free_after": inode_state()[0],
        "inode_free_fraction_after": inode_state()[2],
    }
    if heartbeat_error:
        result["classification"] = "incomplete-heartbeat-failure"
    elif timed_out:
        result["classification"] = "incomplete-timeout"
    elif inode_stop:
        result["classification"] = "incomplete-inode-stop"
    elif index == 0:
        result["classification"] = "passed" if rc == 0 else "failed-stop"
    else:
        xml_path = copy_fresh_xml(number, start)
        result["xml"] = str(xml_path) if xml_path else None
        if xml_path is None:
            result["classification"] = "incomplete-missing-fresh-xml"
        else:
            parsed = xml_info(xml_path)
            result["xml_counts"] = {"tests": len(parsed["testcases"]), "failures": parsed["failure_count"], "errors": parsed["error_count"], "skipped": parsed["skipped_count"]}
            result["testcases"] = parsed["testcases"]
            if len(parsed["testcases"]) != 1 or parsed["skipped_count"] != 0:
                result["classification"] = "incomplete-test-not-executed-or-skipped"
            elif index == 1:
                if rc != 0 or parsed["failure_count"] or parsed["error_count"]:
                    result["classification"] = "failed-stop"
                else:
                    try:
                        prior = validate_prior_rows(parsed["system_output"] or log_path.read_text(errors="replace"))
                        write_json(EVIDENCE / "rows" / "leg-02-prior.json", prior)
                        result["prior_rows"] = str(EVIDENCE / "rows" / "leg-02-prior.json")
                        result["classification"] = "passed"
                    except Exception as exc:
                        result["classification"] = "incomplete-missing-prior-observation"
                        result["validation_error"] = f"{type(exc).__name__}: {exc}"
            else:
                try:
                    classification, details = validate_delivery(parsed, rc, xml_path, log_path)
                    row_path = EVIDENCE / "rows" / f"leg-{number:02d}-delivery.json"
                    write_json(row_path, details)
                    result.update({"classification": classification, "rows": str(row_path), "expected_negative_ids": details["expected_negative_ids"]})
                except Exception as exc:
                    result["classification"] = "incomplete-delivery-observation-or-unexpected-result"
                    result["validation_error"] = f"{type(exc).__name__}: {exc}"
    with (EVIDENCE / "logs" / "leg-summary.jsonl").open("a") as out:
        out.write(json.dumps(result, sort_keys=True) + "\n")
    print(
        f"END leg={number:02d} rc={rc} timeout={timed_out} inode_stop={inode_stop} "
        f"class={result['classification']} log={log_path}",
        flush=True,
    )
    return result


def stop_own_daemons() -> dict | None:
    # The only non-no-daemon gate leg may leave a daemon in this job's isolated Gradle home.
    env = safe_env()
    output_path = EVIDENCE / "logs" / "gradle-stop.log"
    try:
        cp = subprocess.run(["./gradlew", "--stop"], cwd=ROOT, env=env, text=True, capture_output=True, timeout=180)
        output_path.write_text(cp.stdout + cp.stderr)
        return {"command": "./gradlew --stop (cleanup only; job-local GRADLE_USER_HOME)", "exit_code": cp.returncode, "output": cp.stdout + cp.stderr}
    except Exception as exc:
        output_path.write_text(f"{type(exc).__name__}: {exc}\n")
        return {"command": "./gradlew --stop (cleanup only; job-local GRADLE_USER_HOME)", "exit_code": None, "error": f"{type(exc).__name__}: {exc}"}


def postflight() -> dict:
    env = safe_env()
    remote = run_capture(["git", "ls-remote", "origin", f"refs/heads/{BRANCH}"], cwd=ROOT, env=env, timeout=90)
    status = run_capture(["git", "status", "--porcelain"], cwd=ROOT)
    head = run_capture(["git", "rev-parse", "HEAD"], cwd=ROOT)
    free, total, pct = inode_state()
    record = {
        "captured_utc": stamp(),
        "job": JOB,
        "head": head["stdout"].strip(),
        "remote_branch_readback": remote,
        "worktree_status_porcelain": status["stdout"],
        "worktree_status_exit": status["exit_code"],
        "gradle_processes_after_cleanup": gradle_processes(),
        "cache_lock_owners_after_cleanup": cache_lock_state(),
        "inode_free": free,
        "inode_total": total,
        "free_inode_fraction": pct,
        "disk_df_h": run_capture(["df", "-h", "/workspace"]),
        "disk_df_i": run_capture(["df", "-i", "/workspace"]),
        "source_unchanged": head["stdout"].strip() == HEAD and status["stdout"] == "",
    }
    write_json(EVIDENCE / "meta" / "postflight.json", record)
    return record


def main() -> int:
    EVIDENCE.mkdir(parents=True, exist_ok=True)
    (EVIDENCE / "logs").mkdir(exist_ok=True)
    (EVIDENCE / "xml").mkdir(exist_ok=True)
    (EVIDENCE / "rows").mkdir(exist_ok=True)
    (EVIDENCE / "heartbeats").mkdir(exist_ok=True)
    state_path = EVIDENCE / "run-state.json"
    if state_path.exists():
        raise RuntimeError(f"run-state exists; inspect it, no retries: {state_path}")
    if not os.environ.get("BOARD_TOKEN"):
        raise RuntimeError("BOARD_TOKEN missing; cannot maintain claim lease")
    if not ROOT.is_dir() or not BOARD.is_file():
        raise RuntimeError("isolated checkout or coordination-v3 writer is missing")
    if len(COMMANDS) != 4:
        raise RuntimeError("gate command count mismatch")

    state = {
        "job": JOB,
        "gate": f"records/gate/{JOB}.json",
        "source_head": HEAD,
        "gate_command_count": len(COMMANDS),
        "started_utc": stamp(),
        "legs": [],
        "host_lock_files": [str(path) for path in LOCKS],
        "gradle_user_home": str(GRADLE_HOME),
        "shared_cache": str(SHARED_GRADLE_HOME / "caches"),
        "cache_serialization": "per-job Gradle user-home and daemon registry; verified shared dependency cache serialized under both host flock locks",
    }
    write_json(state_path, state)
    held: list[int] = []
    runner_error = None
    cleanup = None
    try:
        snapshot = preflight()
        state["preflight"] = str(EVIDENCE / "meta" / "preflight.json")
        state["preflight_verified"] = True
        write_json(state_path, state)
        held = acquire_locks()
        state["host_locks_acquired_utc"] = stamp()
        state["host_locks_acquired"] = True
        write_json(state_path, state)
        free, total, pct = inode_state()
        if pct <= INODE_FLOOR:
            raise RuntimeError(f"free inodes {free}/{total} ({pct:.1%}) reached stop floor after locks")
        for index in range(len(COMMANDS)):
            result = run_leg(index)
            state["legs"].append(result)
            write_json(state_path, state)
            acceptable = result["classification"] in ("passed", "clean-pass", "expected-negative-reproduced")
            if not acceptable:
                state["stop_reason"] = f"stop-on-first-unexpected-result: {result['classification']}"
                break
        # If both delivery seeds ran but differ, preserve the mixed result for review.
        classifications = [leg.get("classification") for leg in state["legs"] if leg.get("leg") in (3, 4)]
        if len(state["legs"]) == 4 and classifications == ["expected-negative-reproduced", "expected-negative-reproduced"]:
            state["overall"] = "complete: expected omission reproduced on both seeds"
            state["diagnostic_verdict"] = "failed"
        elif len(state["legs"]) == 4 and classifications == ["clean-pass", "clean-pass"]:
            state["overall"] = "complete: expected omission not reproduced on either seed"
            state["diagnostic_verdict"] = "non-reproduced"
        elif len(state["legs"]) == 4:
            state["overall"] = "complete commands, mixed delivery outcomes require review"
            state["diagnostic_verdict"] = "incomplete"
        else:
            state["overall"] = "stopped incomplete at first failure, skip, setup issue, or missing observation"
            state["diagnostic_verdict"] = "incomplete"
    except Exception as exc:
        runner_error = f"{type(exc).__name__}: {exc}"
        state["runner_error"] = runner_error
        state["overall"] = "stopped incomplete before or during gate execution"
        state["diagnostic_verdict"] = "incomplete"
    finally:
        if any(leg.get("leg") == 1 for leg in state["legs"]):
            cleanup = stop_own_daemons()
            state["gradle_daemon_cleanup"] = cleanup
        if held:
            release_locks(held)
            state["host_locks_released_utc"] = stamp()
        state["runner_finished_utc"] = stamp()
        completed = {leg["leg"] for leg in state["legs"]}
        for idx, command in enumerate(COMMANDS, start=1):
            if idx not in completed:
                state["legs"].append({
                    "leg": idx,
                    "name": NAMES[idx-1],
                    "command": command,
                    "exit_code": None,
                    "classification": "unrun after stop-on-failure or setup failure",
                    "evidence": [],
                })
        state["legs"].sort(key=lambda leg: leg["leg"])
        state["runner_exit_code"] = 2 if runner_error else (0 if state.get("diagnostic_verdict") in ("failed", "non-reproduced") else 1)
        write_json(state_path, state)
        try:
            postflight()
        except Exception as exc:
            state["postflight_error"] = f"{type(exc).__name__}: {exc}"
            state["overall"] = "gate ended but postflight was incomplete"
            state["diagnostic_verdict"] = "incomplete"
            state["runner_exit_code"] = 2
            write_json(state_path, state)
    print(f"RUNNER_DONE completed={sum(1 for leg in state['legs'] if leg.get('exit_code') is not None)}/4 verdict={state.get('diagnostic_verdict')} overall={state.get('overall')}", flush=True)
    if runner_error:
        print(f"RUNNER_ERROR {runner_error}", file=sys.stderr, flush=True)
    return int(state.get("runner_exit_code", 2))


if __name__ == "__main__":
    raise SystemExit(main())
