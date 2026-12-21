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
"""Run a single isolated Linux gate leg. The board owns ordering, leases and publication."""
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

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
OUT = Path(os.environ["HEADERS_EVIDENCE"]).resolve()
JAVA = Path(os.environ["JAVA_HOME"]) / "bin"
GRADLE = os.environ.get("HEADERS_GRADLE", "./gradlew")
TEST = "org.apache.solr.client.solrj.jetty.JettyHeadersTimingTest"
BASE = "9f8635aa711fb8757bcf11a9311dd5cce3fe8052"
SEEDS = ("AC04756118EE9E42", "A1242805599BA03C")
ARMS = ("baseline", "sham", "sample")
ORDER = ("control",) + ARMS + tuple(reversed(ARMS))
LEGS = {f"{i:02d}-{mode}": (mode, SEEDS[0 if i <= 4 else 1])
        for i, mode in enumerate(ORDER, 1)}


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
    save(dest / (name + ".json"), [str(s) for s in args])
    with (dest / (name + ".log")).open("wb") as log:
        result = subprocess.run(args, cwd=ROOT, stdout=log, stderr=subprocess.STDOUT)
    save(dest / (name + "-exit.json"), {"exit": result.returncode})
    require(result.returncode == 0, f"{name} exit {result.returncode}")


def init(dest):
    execute(dest, "whitespace", ["git", "diff", "--check", "HEAD^", "HEAD"])
    execute(dest, "jdk", [JAVA / "java", "-version"])
    execute(dest, "gradle-version", [GRADLE, "--version"])
    require('version "21' in (dest / "jdk.log").read_text(), "need JDK 21")
    require('Gradle 9.7.0' in (dest / "gradle-version.log").read_text(), "need Gradle 9.7.0")
    require(git("rev-parse", "HEAD^") == BASE, "wrong base")
    return {"base": BASE, "platform": platform.platform(), "launcher": GRADLE,
            "jdk": str(JAVA.resolve()), "schedule": LEGS}


def counts(rows, mode):
    def flag(row, name):
        require(row[name] in ("true", "false"), f"bad {name}")
        return row[name] == "true"

    observed = []
    for row in rows:
        commits = int(row["commits"])
        headers = int(row["headers"])
        require(commits in (0, 1), "unexpected commit count")
        if mode == "baseline":
            require(headers == 0 and row["input"] == "absent", "baseline observed headers")
        eligible = flag(row, "reused") and flag(row, "sameHeaders")
        if eligible:
            require(int(row["begins"]) == headers == 1, "ambiguous connection")
            require(row["input"] in ({"sham"} if mode == "sham" else {"open", "shut"}),
                    "invalid sample")
            if commits:
                require(row["headersAtCommit"] == "1", "wrong order")
            observed.append(row)
        else:
            require(row["input"] == "absent", "misattributed input")
        if mode != "baseline" and commits and flag(row, "reused"):
            require(eligible, "missing headers on committed reuse")
        uncut = row["kind"] == "uncut"
        require(flag(row, "success") == flag(row, "present") == uncut, "unexpected effect")
        require(flag(row, "cutAtCommit") == (row["kind"] == "commitCut"), "wrong cut")
        if uncut or row["kind"] == "commitCut":
            require(commits == 1 and flag(row, "reused") and row["input"] != "shut",
                    "negative control failed")

    # Only sample and control read the flag. Null denotes an unobservable quantity.
    sampled = mode in {"sample", "control"}
    shut = [r for r in observed if r["input"] == "shut"]
    committed = [r for r in shut if r["commits"] == "1"]
    return {
        "n": len(rows),
        "reused": sum(flag(r, "reused") for r in rows),
        "refused": sum(flag(r, "refused") for r in rows),
        "committed": sum(int(r["commits"]) for r in rows),
        "committed_reuse": sum(int(r["commits"]) for r in rows if flag(r, "reused")),
        "marked": sum(flag(r, "marker") for r in rows),
        "unmarked_shutdown": sum(not flag(r, "marker") and flag(r, "shutdown")
                                 and flag(r, "closed") for r in rows),
        "present": sum(flag(r, "present") for r in rows),
        "no_headers": None if mode == "baseline" else sum(r["headers"] == "0" for r in rows),
        "matched_headers": None if mode == "baseline" else len(observed),
        "sampled": len(observed) if sampled else None,
        "sampled_commits": sum(int(r["commits"]) for r in observed) if sampled else None,
        "shut_ids": [r["id"] for r in shut] if sampled else None,
        "shut_then_commit_ids": [r["id"] for r in committed] if sampled else None,
        "shut_commit_unmarked_shutdown_ids": [
            r["id"] for r in committed if flag(r, "closed") and flag(r, "shutdown")
            and not flag(r, "marker") and r["responses"] == "0"
        ] if sampled else None,
    }


def xmls():
    return list(ROOT.rglob("TEST-" + TEST + ".xml"))


def parse(dest, path, mode):
    suite = ET.parse(path).getroot()
    cases = suite.findall(".//testcase")
    require(len(cases) == 1 and cases[0].get("classname") == TEST
            and cases[0].get("name", "").startswith("testHeadersTiming"), "wrong test or count")
    require(not any(suite.findall(".//" + tag) for tag in ("skipped", "error", "failure")),
            "skipped or failed test")
    output = "\n".join(x.text or "" for x in suite.iter("system-out"))
    require(output.count("HEADERS_COMPLETE mode=" + mode) == 1, "missing completion marker")
    require(f"HEADERS_VM mode={mode} runtime=21" in output, "unexpected test JVM")
    rows = []
    for line in output.splitlines():
        if "HEADERS id=" in line:
            row = dict(word.split("=", 1) for word in line.split("HEADERS ", 1)[1].split())
            rows.append(row)
    save(dest / "trials.json", rows)
    expected = ({"uncut": 5, "commitCut": 5} if mode == "control" else
                {"uncut": 20, "immediate": 200, "delayed": 50})
    ids = {f"{mode}-{kind}-{i}": kind for kind, n in expected.items() for i in range(n)}
    require({r["id"]: r["kind"] for r in rows} == ids and len(rows) == len(ids),
            "incomplete, mislabelled or duplicate IDs")
    if mode == "control":
        for i in range(5):
            require(output.count(f"HEADERS_AFTER_CUT id=control-commitCut-{i} input=shut") == 1,
                    "missing post-cut observation")
    return {"counts": {kind: counts([r for r in rows if r["kind"] == kind], mode)
                       for kind in expected},
            "warm_failures": output.count("HEADERS_WARM_FAILURE ")}


def run(dest, mode, seed, setup):
    require(setup["launcher"] == GRADLE and setup["jdk"] == str(JAVA.resolve()), "runner drift")
    args = ["-XX:TieredStopAtLevel=1", "-XX:+UseParallelGC", "-XX:ActiveProcessorCount=1",
            "-XX:ReservedCodeCacheSize=120m", "-Dheaders.mode=" + mode]
    cmd = [GRADLE, ":solr:solrj-jetty:test", "--rerun", "--console=plain", "--tests",
           TEST + ".testHeadersTiming", "-Ptests.ssl=false", "-Ptests.seed=" + seed,
           "-Ptests.jvms=1", "-Ptests.useSecurityManager=true", "-Ptests.jvmargs=" + " ".join(args),
           "--no-build-cache", "--no-configuration-cache"]
    before = {p: (p.stat().st_mtime_ns, sha(p)) for p in xmls()}
    started = time.time_ns()
    fresh = []
    try:
        execute(dest, "gradle", cmd)
    finally:
        for p in xmls():
            fingerprint = (p.stat().st_mtime_ns, sha(p))
            if before.get(p) != fingerprint and fingerprint[0] >= started:
                target = dest / f"raw-{len(fresh)}.xml"
                shutil.copyfile(p, target)
                fresh.append(target)
    require(len(fresh) == 1, "missing, stale or ambiguous test XML")
    return {"seed": seed, "mode": mode, **parse(dest, fresh[0], mode)}


def seal(dest):
    results = {}
    for leg in LEGS:
        path = OUT / leg / "result.json"
        results[leg] = json.loads(path.read_text()) if path.exists() else {"ok": False}
    save(dest / "comparison.json", results)
    head = git("rev-parse", "HEAD")
    complete = all(r["ok"] and r["head"] == head and r["step"] == leg
                   and (r["mode"], r["seed"]) == LEGS[leg]
                   for leg, r in results.items())
    if complete:
        metrics = ("unmarked_shutdown", "committed", "committed_reuse", "reused", "refused", "marked")
        deltas = {}
        for seed in SEEDS:
            by_mode = {r["mode"]: r["counts"]["immediate"] for r in results.values()
                       if r["mode"] != "control" and r["seed"] == seed}
            require(set(by_mode) == set(ARMS), "missing observer arm")
            for left, right in zip(ARMS, ARMS[1:]):
                deltas[f"{seed} {right} minus {left} per 200"] = {
                    k: by_mode[right][k] - by_mode[left][k] for k in metrics
                }
        save(dest / "observer-deltas.json", deltas)
    return {"complete": complete}


def main():
    leg = sys.argv[1]
    require(sys.platform == "linux" and Path.cwd().resolve() == ROOT, "Linux, checkout root only")
    require(Path(os.environ["HEADERS_EVIDENCE"]).is_absolute(), "absolute evidence path required")
    require(OUT != ROOT and ROOT not in OUT.parents and not any(c.isspace() for c in str(OUT)),
            "use a dedicated evidence path outside the checkout without whitespace")
    require(leg in {"init", "seal", *LEGS}, "unknown leg")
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
            if leg == "seal":
                meta.update(seal(dest))
                require(meta["complete"], "incomplete observations")
            else:
                meta.update(run(dest, *LEGS[leg], setup))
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
                        print(sha(p), "  ", p.relative_to(OUT), sep="", file=f)


if __name__ == "__main__":
    main()
