#!/usr/bin/env python3
"""Run the exact v3 r12 successor gate; retain logs/state and renew its lease."""
from __future__ import annotations

import fcntl
import json
import os
import signal
import subprocess
import sys
import time
from datetime import datetime, timedelta, timezone
from pathlib import Path

JOB = "solr-16398-core-recovery-linux-r12-phone-agent-2-20261225"
ROOT = Path("/workspace/worktrees/solr-16398-core-recovery-linux-r12-20261225")
EVIDENCE = Path("/workspace/gates") / JOB
GATE_JSON = Path("/tmp/r12-successor-payloads/gate.json")
BOARD = Path("/tmp/coordination-v3-board.py")
LOCKS = [
    Path("/workspace/tools/.gradle-cue-gate-sandbox.lock"),
    Path("/workspace/tools/.gradle-phone-agent-2.lock"),
]
NAMES = [
    "source-head-clean-base-ancestry",
    "tidy",
    "tidy-diff-clean",
    "openapi-and-errorprone-compilation",
    "nine-class-candidate-tests",
    "solr-module-checks",
    "root-check-excluding-tests-and-refguide",
    "create-control-worktree",
    "restore-previous-implementation-file",
    "verify-control-single-file-diff",
    "control-negative-test",
]
# All limits are finite; the longest root check is capped at 2 hours.
TIMEOUTS = [120, 1800, 120, 2700, 5400, 3600, 7200, 600, 120, 120, 5400]
HEARTBEAT_SECONDS = 300
INODE_FLOOR = 0.15
CONTROL = ROOT.parent / "solr-16398-core-recovery-linux-r12-20261225-control"
CONTROL_FILE = "solr/core/src/java/org/apache/solr/handler/admin/api/PrepareCoreRecovery.java"


def utcnow() -> datetime:
    return datetime.now(timezone.utc).replace(microsecond=0)


def stamp(dt: datetime | None = None) -> str:
    return (dt or utcnow()).isoformat().replace("+00:00", "Z")


def inode_state() -> tuple[int, int, float]:
    st = os.statvfs("/workspace")
    free, total = st.f_favail, st.f_files
    pct = free / total if total else 0.0
    return free, total, pct


def write_json(path: Path, obj: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, sort_keys=True) + "\n")


def post_heartbeat(leg: int, phase: str) -> None:
    now = utcnow()
    record = {
        "id": JOB,
        "type": "heartbeat",
        "created_utc": stamp(now),
        "author_host": "phone-agent-2",
        "job": JOB,
        "lease_expires_utc": stamp(now + timedelta(minutes=30)),
        "leg": f"{leg:02d}/{len(NAMES)} {NAMES[leg-1]} ({phase})",
        "note": "Successor r12 gate; serial run, no source edits or upstream writes.",
    }
    path = EVIDENCE / "heartbeats" / f"{now.strftime('%Y%m%dT%H%M%SZ')}-leg-{leg:02d}-{phase}.json"
    write_json(path, record)
    env = os.environ.copy()
    if not env.get("BOARD_TOKEN"):
        raise RuntimeError("BOARD_TOKEN missing; cannot renew claim")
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
                raise RuntimeError(f"required host lock busy: {path}")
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


def tail(path: Path, lines: int = 3) -> str:
    try:
        data = path.read_text(errors="replace").splitlines()
    except FileNotFoundError:
        return ""
    return " | ".join(data[-lines:])[-700:]


def run_leg(index: int, command: str) -> dict:
    number = index + 1
    log_path = EVIDENCE / "logs" / f"leg-{number:02d}-{NAMES[index]}.log"
    log_path.parent.mkdir(parents=True, exist_ok=True)
    free, total, pct = inode_state()
    if pct <= INODE_FLOOR:
        raise RuntimeError(f"free inodes {free}/{total} ({pct:.1%}) reached stop floor before leg {number}")

    post_heartbeat(number, "start")
    log = log_path.open("w")
    start = utcnow()
    log.write(f"job={JOB}\nleg={number}/{len(NAMES)} name={NAMES[index]}\ncommand={command}\ntimeout_seconds={TIMEOUTS[index]}\nstarted_utc={stamp(start)}\n")
    log.write("--- output ---\n")
    log.flush()

    gradle = "./gradlew" in command
    held = acquire_locks() if gradle else []
    env = os.environ.copy()
    # The claim token is only for board writes; never pass secrets into Gradle or tests.
    for key in ("BOARD_TOKEN", "GITHUB_TOKEN", "GH_TOKEN", "OPENAI_API_KEY"):
        env.pop(key, None)
    proc = subprocess.Popen(
        ["bash", "-lc", command],
        cwd=ROOT,
        env=env,
        stdout=log,
        stderr=subprocess.STDOUT,
        start_new_session=True,
    )
    started = time.monotonic()
    last_hb = started
    last_monitor = started
    timeout = TIMEOUTS[index]
    timed_out = False
    inode_stop = False
    try:
        while proc.poll() is None:
            elapsed = time.monotonic() - started
            free, total, pct = inode_state()
            if pct <= INODE_FLOOR:
                inode_stop = True
                terminate_group(proc)
                break
            now_mono = time.monotonic()
            if now_mono - last_hb >= HEARTBEAT_SECONDS:
                post_heartbeat(number, "running")
                last_hb = now_mono
            if elapsed >= timeout:
                timed_out = True
                terminate_group(proc)
                break
            if now_mono - last_monitor >= 30:
                print(f"MONITOR leg={number:02d} elapsed={int(elapsed)}s exit=running inodes={free}/{total} ({pct:.1%}) tail={tail(log_path)}", flush=True)
                last_monitor = now_mono
            time.sleep(10)
    finally:
        if proc.poll() is None:
            terminate_group(proc)
        rc = proc.wait()
        if held:
            release_locks(held)

    end = utcnow()
    log.write(f"\nended_utc={stamp(end)}\nexit_code={rc}\ntimed_out={str(timed_out).lower()}\ninode_stop={str(inode_stop).lower()}\n")
    log.close()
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
        "log": str(log_path),
        "inode_free_after": inode_state()[0],
        "inode_free_fraction_after": inode_state()[2],
    }

    if number == 10:
        output = log_path.read_text(errors="replace").split("--- output ---\n", 1)[1]
        output = output.split("\nended_utc=", 1)[0]
        names = [line.strip() for line in output.splitlines() if line.strip() and not line.lstrip().startswith("warning:")]
        result["control_diff_names"] = names
        result["control_diff_validation_passed"] = names == [CONTROL_FILE]

    # The final leg must exit non-zero; its exact assertion still requires review.
    if number == 11:
        result["classification"] = "pending expected-negative-control assertion review" if rc != 0 and not timed_out and not inode_stop else "unexpected negative-control result"
    elif number == 10 and not result["control_diff_validation_passed"]:
        result["classification"] = "unexpected failure; control diff was not exactly one required file"
    elif rc != 0 or timed_out or inode_stop:
        result["classification"] = "unexpected failure; remaining legs unrun"
    else:
        result["classification"] = "passed"

    state_path = EVIDENCE / "run-state.json"
    state = json.loads(state_path.read_text()) if state_path.exists() else {"job": JOB, "legs": []}
    state["legs"].append(result)
    state["last_updated_utc"] = stamp()
    write_json(state_path, state)
    print(f"END leg={number:02d} rc={rc} timeout={timed_out} inode_stop={inode_stop} class={result['classification']} log={log_path}", flush=True)
    return result


def main() -> int:
    EVIDENCE.mkdir(parents=True, exist_ok=True)
    (EVIDENCE / "logs").mkdir(exist_ok=True)
    (EVIDENCE / "heartbeats").mkdir(exist_ok=True)
    gate = json.loads(GATE_JSON.read_text())
    commands = gate["commands"]
    if len(commands) != 11 or len(commands) != len(NAMES):
        raise RuntimeError("gate command count mismatch")
    if os.environ.get("BOARD_TOKEN") is None:
        raise RuntimeError("BOARD_TOKEN missing")
    state_path = EVIDENCE / "run-state.json"
    if state_path.exists():
        raise RuntimeError(f"run-state already exists; inspect before any retry: {state_path}")
    write_json(state_path, {"job": JOB, "gate": str(GATE_JSON), "source_head": gate["source"]["head"], "started_utc": stamp(), "gate_command_count": len(commands), "legs": []})

    rc_overall = 0
    for i, command in enumerate(commands):
        result = run_leg(i, command)
        if i < 10 and (result["exit_code"] != 0 or result["timed_out"] or result["inode_stop"]):
            rc_overall = 1
            break
        if i == 9 and not result.get("control_diff_validation_passed", False):
            rc_overall = 1
            break
        if i == 10 and result["exit_code"] == 0:
            rc_overall = 1
            break
        if i == 10 and (result["timed_out"] or result["inode_stop"]):
            rc_overall = 1
            break

    state = json.loads(state_path.read_text())
    completed = len(state["legs"])
    if completed < len(commands):
        for j in range(completed, len(commands)):
            state["legs"].append({"leg": j + 1, "name": NAMES[j], "command": commands[j], "exit_code": None, "classification": "unrun after stop-on-failure"})
    state["runner_finished_utc"] = stamp()
    state["runner_exit_code"] = rc_overall
    state["overall"] = "awaiting final negative-control assertion review" if rc_overall == 0 else "incomplete or unexpected failure"
    write_json(state_path, state)
    print(f"RUNNER_DONE completed={completed}/11 exit={rc_overall} overall={state['overall']}", flush=True)
    return rc_overall


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as exc:
        print(f"RUNNER_ERROR {type(exc).__name__}: {exc}", file=sys.stderr, flush=True)
        raise
