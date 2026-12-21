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
import zipfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
OUT = Path(os.environ["ADMISSION_EVIDENCE"]).resolve()
JAVA = Path(os.environ["JAVA_HOME"]) / "bin"
GRADLE = os.environ.get("ADMISSION_GRADLE", "./gradlew")
TEST = "org.apache.solr.client.solrj.jetty.JettyAdmissionTimingTest"
RUNTIME = OUT.with_name(OUT.name + "-runtime")
AGENT = RUNTIME / "admission.jar"
ASM_JAR = Path(os.environ["ADMISSION_ASM_JAR"]).resolve()
SEEDS = ("AC04756118EE9E42", "A1242805599BA03C")
ARMS = ("baseline", "sham", "sample", "detail")
ORDER = ("forced",) + ARMS + tuple(reversed(ARMS))
LEGS = {f"{i:02d}-{mode}": (mode, SEEDS[0 if i <= 5 else 1])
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
    require(result.returncode == 0, f"{name} exit {result.returncode}")


def init(dest):
    execute(dest, "whitespace", ["git", "diff", "--check", "HEAD^", "HEAD"])
    execute(dest, "jdk", [JAVA / "java", "-version"])
    execute(dest, "gradle-version", [GRADLE, "--version"])
    require('version "21' in (dest / "jdk.log").read_text(), "need JDK 21")
    require('Gradle 9.7.0' in (dest / "gradle-version.log").read_text(), "need Gradle 9.7.0")
    RUNTIME.mkdir()
    classes = RUNTIME / "classes"
    classes.mkdir()
    require(ASM_JAR.name == "asm-9.11.1.jar" and ASM_JAR.is_file(), "need isolated org.ow2.asm 9.11.1 jar")
    execute(dest, "compile", [JAVA / "javac", "-cp", ASM_JAR, "-d", classes, HERE / "AdmissionAgent.java"])
    with zipfile.ZipFile(AGENT, "x") as jar:
        jar.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\nPremain-Class: AdmissionAgent\r\n\r\n")
        for path in sorted(classes.glob("*.class")):
            jar.write(path, path.name)
        with zipfile.ZipFile(ASM_JAR) as asm:
            for name in sorted(asm.namelist()):
                if name.startswith("org/objectweb/asm/") and name.endswith(".class"):
                    jar.writestr(name, asm.read(name))
    return {"agent": sha(AGENT), "asm": sha(ASM_JAR), "asm_version": "9.11.1", "platform": platform.platform(), "launcher": GRADLE}


def xmls():
    return list(ROOT.rglob("TEST-" + TEST + ".xml"))


def parse(dest, path, mode):
    suite = ET.parse(path).getroot()
    cases = suite.findall(".//testcase")
    require(len(cases) == 1 and cases[0].get("classname") == TEST
            and cases[0].get("name", "").startswith("testAdmission"), "wrong test or count")
    require(not any(suite.findall(".//" + tag) for tag in ("skipped", "error", "failure")),
            "skipped or failed test")
    output = "\n".join(x.text or "" for x in suite.iter("system-out"))
    require(output.count("ADMISSION_COMPLETE mode=" + mode) == 1, "missing completion marker")
    require(f"ADMISSION_VM mode={mode} runtime=21" in output, "unexpected test JVM")
    rows = []
    for line in output.splitlines():
        if "ADMISSION id=" in line:
            row = dict(word.split("=", 1) for word in line.split("ADMISSION ", 1)[1].split())
            rows.append(row)
    save(dest / "trials.json", rows)
    expected = (dict.fromkeys(["uncut", "eofFirst", "gap", "commitCut"], 5)
                if mode == "forced" else {"uncut": 20, "immediate": 200, "delayed": 50})
    ids = {f"{mode}-{kind}-{i}" for kind, n in expected.items() for i in range(n)}
    require({r["id"] for r in rows} == ids and len(rows) == len(ids), "incomplete or duplicate IDs")
    counts = {}
    for kind, n in expected.items():
        subset = [r for r in rows if r["kind"] == kind]
        require(len(subset) == n, "unexpected denominator")
        hits = [r for r in subset if r["admitted"] == "true" and r["input"] == "true"]
        if kind == "gap":
            require(len(hits) == n, "positive control failed")
        if kind in {"uncut", "eofFirst", "commitCut"} or mode == "sham":
            require(not hits, "negative control failed")
        counts[kind] = {
            "n": n,
            "committed": sum(int(r["commits"]) > 0 for r in subset),
            "reused": sum(r["reused"] == "true" for r in subset),
            "refused": sum(r["refused"] == "true" for r in subset),
            "marked": sum(r["marker"] == "true" for r in subset),
            "unmarked_shutdown": sum(r["marker"] == "false" and r["shutdown"] == "true"
                                     and r["closed"] == "true" for r in subset),
            "admitted": None if mode == "baseline" else sum(r["admitted"] == "true" for r in subset),
            "sampled": None if mode in {"baseline", "sham"} else
                sum(r["reused"] == "true" and int(r["stream"]) >= 0 for r in subset),
            "input_before_admission": None if mode in {"baseline", "sham"} else [r["id"] for r in hits],
            "input_before_admission_with_commit": None if mode in {"baseline", "sham"} else
                [r["id"] for r in hits if int(r["commits"]) > 0],
        }
    return {"counts": counts, "warm_failures": output.count("ADMISSION_WARM_FAILURE ")}


def run(dest, mode, seed, setup):
    require(sha(AGENT) == setup["agent"] and setup["launcher"] == GRADLE, "runner drift")
    args = ["-XX:TieredStopAtLevel=1", "-XX:+UseParallelGC", "-XX:ActiveProcessorCount=1",
            "-XX:ReservedCodeCacheSize=120m", "-Dadmission.mode=" + mode]
    if mode != "baseline":
        args.append("-javaagent:" + str(AGENT) + "=" + mode)
    cmd = [GRADLE, ":solr:solrj-jetty:test", "--rerun", "--console=plain", "--tests",
           TEST + ".testAdmission", "-Ptests.ssl=false", "-Ptests.seed=" + seed,
           "-Ptests.jvms=1", "-Ptests.jvmargs=" + " ".join(args), "--no-build-cache",
           "--no-configuration-cache"]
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
    complete = all(r["ok"] for r in results.values())
    if complete:
        metrics = ("unmarked_shutdown", "committed", "reused", "refused", "marked")
        deltas = {}
        for seed in SEEDS:
            by_mode = {r["mode"]: r["counts"]["immediate"] for r in results.values()
                       if r["mode"] != "forced" and r["seed"] == seed}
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
                        print(sha(p), " ", p.relative_to(OUT), sep="", file=f)


if __name__ == "__main__":
    main()
