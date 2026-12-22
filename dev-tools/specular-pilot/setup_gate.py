#!/usr/bin/env python3
# Licensed to the Apache Software Foundation (ASF) under one or more
# contributor license agreements. See the NOTICE file distributed with
# this work for additional information regarding copyright ownership.
# The ASF licenses this file to You under the Apache License, Version 2.0
# (the "License"). You may not use this file except in compliance with
# the License. You may obtain a copy of the License at
#
#     https://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
"""Linux gate for the Specular tools. Does not invoke a coding agent or build Solr."""

import argparse
import hashlib
import os
import platform
import re
import shutil
import subprocess
import sys
import urllib.request
import venv
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[1]
BASE = "6cc87d2fdef8dabaf26fdb34991a39de90af71bf"
WHEEL = (
    "https://files.pythonhosted.org/packages/fc/a4/ff32fae570af86e036025706a6b35f3f35cde0a29c6e101758d923d7a741/specular_cli-1.7.1-py3-none-any.whl"
    "#sha256=391d246391417bd9e387ef87a2765bcb2ed050ddeef1eff10f1964db558707f5"
)
MAVEN = "https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.11/apache-maven-3.9.11-bin.zip"
MAVEN_SHA512 = (
    "03e2d65d4483a3396980629f260e25cac0d8b6f7f2791e4dc20bc83f9514db8d"
    "0f05b0479e699a5f34679250c49c8e52e961262ded468a20de0be254d8207076"
)


def git(*args):
    return subprocess.check_output(["git", *args], cwd=REPO, text=True).strip()


def run(*args, cwd, expected=0, timeout=120):
    print("Running", *args, flush=True)
    proc = subprocess.run(args, cwd=cwd, stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
                          stderr=subprocess.STDOUT, text=True, timeout=timeout)
    print(proc.stdout, end="", flush=True)
    print("Exit", proc.returncode, flush=True)
    if proc.returncode != expected:
        raise SystemExit(f"Expected exit {expected}, got {proc.returncode}")
    return proc.stdout


def install(root):
    print("Linux", platform.release(), "Python", platform.python_version(),
          "CPUs", os.cpu_count(), "free MiB", shutil.disk_usage(root).free // 2**20)
    print("Agent CLI present:", bool(shutil.which("codex")), "gh present:", bool(shutil.which("gh")))
    for tool in ("bash", "git", "java", "javac"):
        run(tool, "--version", cwd=root)
    if not shutil.which("mvn"):
        print("Installing private Maven 3.9.11")
        with urllib.request.urlopen(MAVEN, timeout=90) as response:
            data = response.read()
        if hashlib.sha512(data).hexdigest() != MAVEN_SHA512:
            raise SystemExit("Maven checksum mismatch")
        archive = root / "maven.zip"
        archive.write_bytes(data)
        with zipfile.ZipFile(archive) as bundle:
            bundle.extractall(root)
        (root / "apache-maven-3.9.11/bin/mvn").chmod(0o755)
    run("mvn", "--version", cwd=root)
    venv.create(root / "cli", with_pip=True)
    run(root / "cli/bin/python", "-m", "pip", "install", "--disable-pip-version-check",
        "--only-binary=:all:", WHEEL, cwd=root, timeout=300)
    run(root / "cli/bin/python", "-m", "pip", "check", cwd=root)


def controls(root):
    jars = list((root / "data/runtime").glob("*/lib/tla2tools.jar"))
    if len(jars) != 1:
        raise SystemExit(f"Expected one TLC jar, found {len(jars)}")
    print("TLC SHA256", hashlib.sha256(jars[0].read_bytes()).hexdigest())
    for limit, code in ((1, 0), (2, 12)):
        work = root / f"limit-{limit}"
        work.mkdir()
        shutil.copyfile(HERE / "Delivery.tla", work / "Delivery.tla")
        (work / "Delivery.cfg").write_text(
            f"CONSTANT Limit = {limit}\nINIT Init\nNEXT Next\nINVARIANT AtMostOnce\n"
        )
        output = run("java", "-Xmx256m", "-cp", jars[0], "tlc2.TLC", "-workers", "1",
                     "-config", "Delivery.cfg", "Delivery.tla", cwd=work, expected=code)
        if limit == 1:
            if "2 distinct states" not in output or "No error has been found" not in output:
                raise SystemExit("Missing completed two-state control")
        elif ("Invariant AtMostOnce is violated" not in output
              or re.findall(r"\bdeliveries = (\d+)", output) != ["0", "1", "2"]):
            raise SystemExit("Expected AtMostOnce counterexample with deliveries 0, 1, 2")
    print("Verified clean case and deliberate duplicate in the synthetic model only.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("phase", choices=("install", "tools", "check", "controls"))
    parser.add_argument("head")
    args = parser.parse_args()
    if not sys.platform.startswith("linux") or sys.version_info < (3, 10):
        parser.error("Use Linux and Python 3.10+")
    if git("rev-parse", "HEAD") != args.head or git("rev-parse", "HEAD^") != BASE:
        parser.error("Unexpected gate head or parent")
    if git("status", "--porcelain"):
        parser.error("Gate checkout must be clean")
    os.umask(0o077)
    root = Path(os.environ.get("SOLR_SPECULAR_DIR", ""))
    if not root.is_absolute() or ":" in str(root) or root.resolve().is_relative_to(REPO):
        parser.error("Set SOLR_SPECULAR_DIR to a fresh, absolute path outside the repo without ':'")
    root = root.resolve()
    print("Gate", args.head, "phase", args.phase, "directory", root, flush=True)
    if args.phase == "install":
        root.mkdir(parents=True)
        (root / "source-head").write_text(args.head)
    elif (root / "source-head").read_text() != args.head:
        parser.error("Wrong installation directory")
    os.environ["SPECULAR_HOME"] = str(root / "data")
    os.environ["PATH"] = str(root / "apache-maven-3.9.11/bin") + os.pathsep + os.environ["PATH"]
    if args.phase == "install":
        install(root)
    cli = root / "cli/bin/specular"
    if run(cli, "--version", cwd=root).strip() != "specular 1.7.1":
        raise SystemExit("Unexpected Specular version")
    if args.phase == "tools":
        run(cli, "setup", "--tools-only", cwd=root, timeout=1200)
    elif args.phase == "check":
        run(cli, "setup", "--check", cwd=root, timeout=300)
    elif args.phase == "controls":
        controls(root)
    if git("status", "--porcelain") or git("rev-parse", "HEAD") != args.head:
        raise SystemExit("Gate checkout changed")


if __name__ == "__main__":
    main()
