#!/usr/bin/env python3
"""Own outer capture for solrj-admission-timing-linux-r1-20261221.

Runs the 11 literal gate commands serialized in the clean checkout,
full outer log per leg outside the sealed evidence dir, heartbeat
renewal before each leg and every 4 minutes, host queue flock held
for the whole run (fd non-inheritable, children close_fds).
Deviation disclosed in receipt: ADMISSION_GRADLE points at
solr-gradle.sh (isolated Gradle 9.7.0 + JDK21 + IPv4/proxy relay)
instead of ./gradlew, per Nick 2026-12-20 standing direction.
"""
import fcntl
import json
import os
import subprocess
import threading
import time
from datetime import datetime, timedelta, timezone
from pathlib import Path

JOB = "solrj-admission-timing-linux-r1-20261221"
BASE = Path.home() / "workspace/tools/gate-admission-timing-r1"
CHECKOUT = BASE / "checkout"
EVIDENCE = BASE / JOB
OUTER = BASE / "outer"
COMMANDS = [
    "python3 dev-tools/jetty-admission/run.py init 988f4f634688912e2c52d6bcc5f162706f8bc996",
    "python3 dev-tools/jetty-admission/run.py 01-forced",
    "python3 dev-tools/jetty-admission/run.py 02-baseline",
    "python3 dev-tools/jetty-admission/run.py 03-sham",
    "python3 dev-tools/jetty-admission/run.py 04-sample",
    "python3 dev-tools/jetty-admission/run.py 05-detail",
    "python3 dev-tools/jetty-admission/run.py 06-detail",
    "python3 dev-tools/jetty-admission/run.py 07-sample",
    "python3 dev-tools/jetty-admission/run.py 08-sham",
    "python3 dev-tools/jetty-admission/run.py 09-baseline",
    "python3 dev-tools/jetty-admission/run.py seal",
]
stop_hb = threading.Event()
current_leg = ["pre-init"]


def now():
    return datetime.now(timezone.utc)


def heartbeat(note):
    rec = {
        "id": JOB,
        "type": "heartbeat",
        "created_utc": now().strftime("%Y-%m-%dT%H:%M:%SZ"),
        "author_host": "phone-agent",
        "job": JOB,
        "lease_expires_utc": (now() + timedelta(minutes=30)).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "leg": current_leg[0],
        "note": note,
    }
    p = BASE / "heartbeat.json"
    p.write_text(json.dumps(rec, indent=2, sort_keys=True) + "\n")
    r = subprocess.run(
        ["python3", str(Path.home() / "workspace/tools/board.py"), "post", str(p)],
        capture_output=True, text=True, timeout=120)
    print(f"heartbeat {current_leg[0]} exit={r.returncode} {r.stdout.strip()} {r.stderr.strip()}", flush=True)
    return r.returncode


def hb_loop():
    while not stop_hb.wait(240):
        try:
            heartbeat("renewal during leg")
        except Exception as e:  # keep gate running; next leg renews again
            print(f"heartbeat loop error: {e}", flush=True)


def main():
    OUTER.mkdir(exist_ok=True)
    assert not EVIDENCE.exists(), f"evidence path exists: {EVIDENCE}"
    assert not Path(str(EVIDENCE) + "-runtime").exists(), "runtime sibling exists"
    lock_fd = os.open(Path.home() / "workspace/tools/.solr-test-queue.lock", os.O_RDWR)
    fcntl.flock(lock_fd, fcntl.LOCK_EX | fcntl.LOCK_NB)
    print(f"host lock acquired {now().isoformat()}", flush=True)
    env = dict(os.environ)
    jdk = str(Path.home() / "workspace/tools/jdk21/jdk-21.0.12.1+1")
    env["JAVA_HOME"] = jdk
    env["PATH"] = f"{jdk}/bin:" + env["PATH"]
    env["ADMISSION_EVIDENCE"] = str(EVIDENCE)
    env["ADMISSION_GRADLE"] = str(Path.home() / "workspace/tools/solr-gradle.sh")
    summary = []
    t = threading.Thread(target=hb_loop, daemon=True)
    t.start()
    try:
        for i, cmd in enumerate(COMMANDS, 1):
            leg = cmd.split()[-2] if "init" in cmd else cmd.split()[-1]
            if "init" in cmd:
                leg = "init"
            current_leg[0] = f"{i:02d}-{leg}"
            heartbeat("renewal before leg")
            log_path = OUTER / f"leg{i:02d}-{leg}.log"
            start = now()
            print(f"LEG {i} {cmd} start {start.isoformat()}", flush=True)
            with log_path.open("wb") as log:
                log.write(f"command: {cmd}\nstart_utc: {start.isoformat()}\n"
                          f"cwd: {CHECKOUT}\nJAVA_HOME={jdk}\n"
                          f"ADMISSION_EVIDENCE={EVIDENCE}\n"
                          f"ADMISSION_GRADLE={env['ADMISSION_GRADLE']}\n".encode())
                log.flush()
                r = subprocess.run(cmd.split(), cwd=CHECKOUT, env=env,
                                   stdout=log, stderr=subprocess.STDOUT)
                end = now()
                log.write(f"\nexit: {r.returncode}\nend_utc: {end.isoformat()}\n".encode())
            print(f"LEG {i} exit={r.returncode} end {end.isoformat()}", flush=True)
            summary.append({"leg": i, "label": leg, "command": cmd,
                            "exit": r.returncode, "start_utc": start.isoformat(),
                            "end_utc": end.isoformat(), "outer_log": str(log_path)})
            (OUTER / "summary.json").write_text(json.dumps(summary, indent=2) + "\n")
            if i == 1 and r.returncode != 0:
                print("init failed; stopping, remaining legs unrun", flush=True)
                for j, c2 in enumerate(COMMANDS[1:], 2):
                    summary.append({"leg": j, "label": c2.split()[-1], "command": c2,
                                    "exit": None, "not_run": "init failed"})
                (OUTER / "summary.json").write_text(json.dumps(summary, indent=2) + "\n")
                break
    finally:
        stop_hb.set()
        current_leg[0] = "post-run"
        try:
            heartbeat("gate legs finished, publishing evidence")
        except Exception as e:
            print(f"final heartbeat error: {e}", flush=True)
        fcntl.flock(lock_fd, fcntl.LOCK_UN)
        os.close(lock_fd)
    print(json.dumps(summary, indent=2), flush=True)


if __name__ == "__main__":
    main()
