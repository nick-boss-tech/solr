#!/usr/bin/env python3
# Licensed to the Apache Software Foundation (ASF) under one or more
# contributor license agreements.  See the NOTICE file distributed with
# this work for additional information regarding copyright ownership.
# The ASF licenses this file to You under the Apache License, Version 2.0
# (the "License"); you may not use this file except in compliance with
# the License.  You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
"""Linux-only evidence capture for HttpJettyRealPeerTest, one board command per leg."""
import hashlib
import json
import os
from pathlib import Path
import platform
import shutil
import subprocess
import sys
import time
import traceback
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
OUT = Path(os.environ["PEER_EVIDENCE"]).resolve()
JAVA = Path(os.environ["JAVA_HOME"]) / "bin" / "java"
GRADLE = os.environ.get("PEER_GRADLE", "./gradlew")
TEST = "org.apache.solr.client.solrj.jetty.HttpJettyRealPeerTest"
SEEDS = {"01-seed-a": "AC04756118EE9E42", "02-seed-b": "A1242805599BA03C"}
FORMAT = "03-format"
MODES = ("ACCEPT", "EXCLUDED_GOAWAY", "IN_RANGE_GOAWAY", "IN_RANGE_EOF",
         "REFUSED_STREAM", "CONNECT_REFUSED", "UNAPPLIED_EOF", "APPLIED_EOF")
CALLS = ("DIRECT", "DIRECT_ASYNC", "LB_SYNC", "LB_ASYNC")
EXPECTED = {f"{mode}-{call}-materialized" for mode in MODES for call in CALLS}
EXPECTED.update(f"{mode}-{call}-iterator" for mode in ("EXCLUDED_GOAWAY", "REFUSED_STREAM")
                for call in ("LB_SYNC", "LB_ASYNC"))


def require(ok, message):
    if not ok:
        raise RuntimeError(message)


def save(path, obj):
    path.write_text(json.dumps(obj, sort_keys=True, indent=2) + "\n", encoding="utf-8")


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT, text=True).strip()


def execute(dest, name, args):
    record = {"argv": [str(arg) for arg in args], "start_ns": time.time_ns(), "exit": None}
    try:
        with (dest / (name + ".log")).open("xb") as log:
            record["exit"] = subprocess.run(args, cwd=ROOT, stdout=log, stderr=subprocess.STDOUT).returncode
    finally:
        record["end_ns"] = time.time_ns()
        save(dest / (name + ".json"), record)
    require(record["exit"] == 0, f"{name} exit {record['exit']}")


def init(dest):
    execute(dest, "whitespace", ["git", "diff", "--check", "HEAD^", "HEAD"])
    execute(dest, "jdk", [JAVA, "-version"])
    execute(dest, "gradle-version", [GRADLE, "--version"])
    require('version "21' in (dest / "jdk.log").read_text(), "need JDK 21")
    require("Gradle 9.7.0" in (dest / "gradle-version.log").read_text(), "need Gradle 9.7.0")
    return {"host": platform.node(), "os": platform.platform(), "cwd": str(ROOT),
            "jdk": str(JAVA), "launcher": GRADLE}


def parse(dest, xml):
    suite = ET.parse(xml).getroot()
    tests = suite.findall(".//testcase")
    output = "\n".join(x.text or "" for x in suite.iter("system-out"))
    rows, events = [], {}
    for line in output.splitlines():
        if "PEER_RESULT id=" in line:
            rows.append(dict(token.split("=", 1) for token in line.split("PEER_RESULT ", 1)[1].split()))
        elif "PEER_EVENT id=" in line:
            case, seq, ns, message = line.split("PEER_EVENT id=", 1)[1].split(" ", 3)
            events.setdefault(case, []).append({"seq": int(seq[4:]), "ns": int(ns[3:]), "event": message})
    for timeline in events.values():
        timeline.sort(key=lambda e: e["seq"])
    save(dest / "rows.json", rows)
    save(dest / "events.json", events)
    require(len(tests) == len(EXPECTED) and all(
        t.get("classname") == TEST and t.get("name", "").startswith("testPeer") for t in tests),
        "wrong JUnit test class, method or count")
    require(not any(suite.findall(".//" + tag) for tag in ("skipped", "error", "failure")),
            "skipped or failed test")
    require(len(rows) == len(EXPECTED) and {r["id"] for r in rows} == events.keys() == EXPECTED,
            "missing, duplicate or unexpected cases or events")
    for row in rows:
        case = row["id"]
        timeline = events[case]
        require([e["seq"] for e in timeline] == list(range(1, len(timeline) + 1)), case + " lost events")
        items = [e["event"] for e in timeline]
        def count(prefix):
            return sum(s.startswith(prefix) for s in items)
        require(count("complete ") == count("attached ") == int(row["attempts"]) > 0,
                case + " incomplete callbacks")
        require(count("commit ") == int(row["commits"]) and count("returned ") == 1,
                case + " missing commit or caller outcome")
        require(count("applied ") == int(row["primaryApplied"]) + int(row["alternateApplied"])
                == int(row["counter"]), case + " application mismatch")
        require(row["repeatable"] == str(case.endswith("-materialized")).lower(), case + " body")
        if case.startswith("CONNECT_REFUSED-"):
            require(count("refusalConfirmed ") == 1 and row["primaryStreams"] == "0", case + " refusal")
        else:
            require(count("warmResponse ") == count("body peer=primary ") == 1, case + " missing wire facts")
        if case.startswith(("EXCLUDED_GOAWAY-", "IN_RANGE_")):
            require(count("sent GOAWAY ") == 1, case + " missing GOAWAY")
        if case.startswith("REFUSED_STREAM-"):
            require(count("sent REFUSED_STREAM ") == 1, case + " missing reset")
    return {"cases": len(rows), "events": sum(map(len, events.values()))}


def outputs():
    for pattern in ("TEST-" + TEST + ".xml", "OUTPUT-" + TEST + "*.txt"):
        for path in ROOT.rglob(pattern):
            yield path


def run(dest, leg):
    flags = ["--rerun", "--console=plain", "--no-build-cache", "--no-configuration-cache"]
    if leg == FORMAT:
        execute(dest, "format", [GRADLE, ":solr:solrj-jetty:spotlessJavaCheck", *flags])
        return {}
    seed = SEEDS[leg]
    cmd = [GRADLE, ":solr:solrj-jetty:test", *flags, "--tests", TEST,
           "-Ptests.ssl=false", "-Ptests.seed=" + seed, "-Ptests.jvms=1"]
    before = {p: (p.stat().st_mtime_ns, sha(p)) for p in outputs()}
    start = time.time_ns()
    fresh = []
    try:
        execute(dest, "gradle", cmd)
    finally:
        command_failed = sys.exc_info()[0] is not None
        for p in outputs():
            stamp = (p.stat().st_mtime_ns, sha(p))
            if stamp != before.get(p) and stamp[0] >= start:
                target = dest / p.name
                require(not target.exists(), f"ambiguous output {p}")
                shutil.copyfile(p, target)
                if p.suffix == ".xml":
                    fresh.append(target)
        # Retain all available rows even when Gradle exits nonzero.
        if len(fresh) == 1:
            try:
                counts = parse(dest, fresh[0])
            except Exception:
                (dest / "validation-error.txt").write_text(traceback.format_exc())
                if not command_failed:
                    raise
    require(len(fresh) == 1, "missing, ambiguous or stale test XML")
    return {"seed": seed, **counts}


def seal(dest, head):
    legs = {}
    for leg in (*SEEDS, FORMAT):
        path = OUT / leg / "result.json"
        legs[leg] = json.loads(path.read_text()) if path.exists() else {"ok": False}
    save(dest / "legs.json", legs)
    complete = all(r["ok"] and r.get("head") == head for r in legs.values())
    if complete:
        outcomes = {case: {} for case in sorted(EXPECTED)}
        for leg, seed in SEEDS.items():
            require(legs[leg]["seed"] == seed, "wrong seed")
            for row in json.loads((OUT / leg / "rows.json").read_text()):
                outcomes[row["id"]][seed] = row
        require(all(len(values) == len(SEEDS) for values in outcomes.values()), "missing pair")
        save(dest / "comparison.json", outcomes)
    return {"complete": complete}


def main():
    leg = sys.argv[1]
    require(sys.platform == "linux" and Path.cwd().resolve() == ROOT, "Linux, checkout root only")
    require(OUT != ROOT and ROOT not in OUT.parents,
            "use a dedicated evidence path outside the checkout")
    require(leg in {"init", "seal", FORMAT, *SEEDS}, "unknown leg")
    if leg == "init":
        OUT.mkdir(parents=True, exist_ok=False)
    dest = OUT / leg
    dest.mkdir()
    meta = {"step": leg, "start_ns": time.time_ns(), "ok": False}
    try:
        meta.update(head=git("rev-parse", "HEAD"), dirty=git("status", "--porcelain"))
        require(not meta["dirty"], "dirty checkout")
        if leg == "init":
            require(meta["head"] == sys.argv[2], "wrong head")
            meta.update(init(dest))
        else:
            setup = json.loads((OUT / "init" / "result.json").read_text())
            require(setup["ok"] and meta["head"] == setup["head"], "invalid setup or head drift")
            require(setup["launcher"] == GRADLE and setup["jdk"] == str(JAVA), "launcher drift")
            if leg == "seal":
                meta.update(seal(dest, meta["head"]))
                require(meta["complete"], "incomplete observations")
            else:
                meta.update(run(dest, leg))
        require(git("rev-parse", "HEAD") == meta["head"] and not git("status", "--porcelain"),
                "checkout changed during leg")
        meta["ok"] = True
    except Exception:
        (dest / "failure.txt").write_text(traceback.format_exc())
        raise
    finally:
        meta["end_ns"] = time.time_ns()
        save(dest / "result.json", meta)
        print(json.dumps(meta))
        if leg == "seal":
            with (OUT / "SHA256SUMS").open("x", encoding="utf-8") as f:
                for p in sorted(OUT.rglob("*")):
                    if p.is_file() and p != OUT / "SHA256SUMS":
                        print(sha(p), " ", p.relative_to(OUT), sep="", file=f)


if __name__ == "__main__":
    main()
