"""Per-leg evidence capture for the December SolrJ diagnostic gates. Linux, Python 3.9+."""

import gzip
import hashlib
import json
import os
import platform
import re
import shlex
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from datetime import datetime, timezone
from pathlib import Path


def now():
    return datetime.now(timezone.utc).isoformat()


def require(condition, reason):
    if not condition:
        raise SystemExit(reason)


def digest(path):
    h = hashlib.sha256()
    with path.open("rb") as src:
        for block in iter(lambda: src.read(1024 * 1024), b""):
            h.update(block)
    return h.hexdigest()


def save(path, data):
    with path.open("x") as out:
        json.dump(data, out, indent=2)
        out.write("\n")


def git(root, *args):
    return subprocess.check_output(["git", "-C", root, *args], text=True).strip()


def check(root, head):
    require(Path(git(root, "rev-parse", "--show-toplevel")).resolve() == root, "Wrong root")
    require(re.fullmatch("[0-9a-f]{40}", head) and git(root, "rev-parse", "HEAD") == head,
            "Unexpected head")
    require(not git(root, "status", "--porcelain"), "Dirty checkout")


def launcher(root, arg):
    if arg == "./gradlew":
        return root / "gradlew"
    path = Path(arg)
    require(path.is_absolute() and path.name == "gradle", "Use the wrapper or an absolute Gradle binary")
    return path.resolve(strict=True)


def init(out, job, control, candidate):
    roots = {}
    for role in ("control", "candidate"):
        path = Path(os.environ["SOLRJ_" + role.upper() + "_CHECKOUT"])
        require(path.is_absolute(), "Expected absolute checkout paths")
        roots[role] = path.resolve(strict=True)
    for a, b in ((roots["control"], roots["candidate"]), *[(out, p) for p in roots.values()]):
        require(a != b and a not in b.parents and b not in a.parents, "Overlapping paths")
    out.mkdir()
    arg = os.environ["SOLRJ_GRADLE"]
    heads = {"control": control, "candidate": candidate}
    info = dict(job=job, started=now(), host=platform.node(), platform=platform.platform(),
                free=shutil.disk_usage(out).free, launcher=arg, trees={}, script=digest(Path(__file__)))
    for role, root in roots.items():
        check(root, heads[role])
        binary = launcher(root, arg)
        info["trees"][role] = dict(root=str(root), head=heads[role], binary=str(binary),
                                  sha256=digest(binary), parents=git(root, "show", "-s", "--format=%P"))
    save(out / "start.json", info)
    for name, cmd in (("git", ["git", "--version"]), ("jdk", ["java", "-version"]),
                      ("gradle", [arg, "--version"])):
        with (out / (name + ".stdout")).open("xb") as stdout, (out / (name + ".stderr")).open("xb") as stderr:
            code = subprocess.call(cmd, cwd=roots["control"], stdout=stdout, stderr=stderr)
        save(out / (name + ".json"), dict(argv=cmd, exit_code=code, ended=now()))
        require(code == 0, name + " setup failed")
    require(re.search(r'version "21[."]', (out / "jdk.stderr").read_text()), "Expected JDK 21")
    require(re.search(r'(?m)^Gradle 9\.7\.0\s*$', (out / "gradle.stdout").read_text()), "Expected Gradle 9.7.0")
    save(out / "ready.json", info)
    print(job, "ready", arg)


def snapshots(build):
    # Only this task and module. Remember inode and times even if a file's size stays the same.
    found = {}
    for pattern in ("test-results/test/TEST-*.xml", "**/OUTPUT-*.txt"):
        for file in build.glob(pattern):
            if file.is_file() and not file.is_symlink() and build.resolve() in file.resolve().parents:
                stat = file.stat()
                found[file] = (stat.st_ino, stat.st_mtime_ns, stat.st_ctime_ns, stat.st_size)
    return found


def collect(build, before, dest, argv):
    cases, missing, stale = [], [], []
    with (dest / "observations.txt").open("x") as lines:
        for file, stamp in sorted(snapshots(build).items()):
            relative = file.relative_to(build)
            if before.get(file) == stamp:
                stale.append(str(relative))
                continue
            target = dest / "fresh" / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(file, target)
            if file.suffix != ".xml":
                continue
            tree = ET.parse(target)
            for case in tree.iter("testcase"):
                cases.append(dict(name=case.get("classname", "") + "." + case.get("name", ""),
                                  status=next((s for s in ("failure", "error", "skipped")
                                               if case.find(s) is not None), "pass")))
            for channel in ("system-out", "system-err"):
                for part in tree.iter(channel):
                    for line in (part.text or "").splitlines():
                        if re.search(r'\b(CLOUD_|DELIVERY_|HTTP_RECREATION|FAILOVER_|ROUTE_|RECOVERY_|RETRY_)', line):
                            print(file.name, line, file=lines)
    for i, arg in enumerate(argv):
        if arg == "--tests":
            wanted = argv[i + 1]
            if not any(re.split(r"[\s\[{(]", c["name"])[0] == wanted or
                       c["name"].startswith(wanted + ".") for c in cases):
                missing.append(wanted)
    return dict(cases=cases, missing=missing, stale_ignored=stale)


def workers(pid):
    # Restrict diagnostics to our --no-daemon invocation's descendants.
    proc = Path("/proc") / str(pid)
    children = set()
    for path in (proc / "task").glob("*/children"):
        try:
            children.update(path.read_text().split())
        except OSError:
            continue
    for child in children:
        child_path = Path("/proc") / child
        try:
            if child_path.stat().st_uid != os.getuid():
                continue
            if b"Gradle Test Executor" in (child_path / "cmdline").read_bytes():
                yield child
            else:
                yield from workers(child)
        except OSError:
            continue


def monitor(process, dest):
    # With this fixture each full leg has at least 260 seconds of workload.
    started, count = {}, 0
    while process.poll() is None:
        try:
            process.wait(timeout=5)
            break
        except subprocess.TimeoutExpired:
            pass
        for pid in workers(process.pid):
            tick = time.monotonic()
            age = tick - started.setdefault(pid, tick)
            if age < 240 or count >= 60:
                continue
            count += 1
            cmd = ["jcmd", pid, "Thread.print", "-l"]
            note = dict(utc=now(), monotonic=tick, worker_age=age, argv=cmd)
            with (dest / ("threads-%02d.txt" % count)).open("xb") as log:
                try:
                    note["exit_code"] = subprocess.call(cmd, stdout=log, stderr=subprocess.STDOUT, timeout=4)
                except (OSError, subprocess.TimeoutExpired) as exc:
                    note["error"] = str(exc)
            save(dest / ("threads-%02d.json" % count), note)
    return dict(worker_pids=list(started), dump_attempts=count)


def run(out, label, role, *argv):
    require(re.fullmatch(r"\d\d-[a-z0-9-]+", label), "Invalid leg name")
    info = json.loads((out / "ready.json").read_text())
    tree = info["trees"][role]
    root = Path(tree["root"])
    check(root, tree["head"])
    require(argv[0] == info["launcher"] and digest(launcher(root, argv[0])) == tree["sha256"],
            "Launcher changed")
    require(digest(Path(__file__)) == info["script"], "Helper changed")
    task = argv[1]
    require(re.fullmatch(r":solr:[a-z0-9-]+:(test|spotlessJavaCheck)", task), "Unknown task")
    require("--rerun" in argv and "--no-build-cache" in argv, "Need fresh results")
    dest = out / label
    dest.mkdir()
    meta = dict(leg=label, started=now(), role=role, argv=argv, **tree)
    save(dest / "command.json", meta)
    build = root / "solr" / task.split(":")[2] / "build"
    before = snapshots(build)
    with (dest / "stdout.log").open("xb") as stdout, (dest / "stderr.log").open("xb") as stderr:
        try:
            with subprocess.Popen(argv, cwd=root, stdout=stdout, stderr=stderr) as proc:
                if "--no-daemon" in argv and any(a.endswith(".CloudClientWorkloadTest") for a in argv):
                    meta.update(monitor(proc, dest))
                code = proc.wait()
        except OSError as exc:
            meta["setup_error"] = str(exc)
            code = 127
    meta.update(ended=now(), exit_code=code)
    save(dest / "exit.json", meta)
    if task.endswith(":test"):
        meta.update(collect(build, before, dest, argv))
    stdout = (dest / "stdout.log").read_text(errors="replace")
    meta["task_lines"] = [line for line in stdout.splitlines()
                          if re.match(r"^> Task " + re.escape(task) + r"(\s|$)", line)]
    meta["unexecuted"] = not meta["task_lines"] or any(
        re.search(r"UP-TO-DATE|FROM-CACHE|SKIPPED|NO-SOURCE", t) for t in meta["task_lines"])
    save(dest / "result.json", meta)
    print(label, "exit", code, "fresh cases", len(meta.get("cases", [])),
          "missing filters", meta.get("missing", []), "task lines", meta["task_lines"])
    return code


def seal(out):
    info = json.loads((out / "ready.json").read_text())
    for tree in info["trees"].values():
        check(Path(tree["root"]), tree["head"])
    save(out / "finish.json", dict(ended=now(), free=shutil.disk_usage(out).free))
    for f in sorted(out.rglob("*")):
        require(not f.is_symlink(), "Unexpected evidence symlink")
        if f.is_file() and f.stat().st_size > 8 * 1024 * 1024:
            with f.open("rb") as src, gzip.open(str(f) + ".gz", "xb") as dest:
                shutil.copyfileobj(src, dest)
            with gzip.open(str(f) + ".gz", "rb") as src:
                h = hashlib.sha256()
                for block in iter(lambda: src.read(1024 * 1024), b""):
                    h.update(block)
            require(h.hexdigest() == digest(f), "Compression mismatch")
            f.unlink()
    files = [p for p in sorted(out.rglob("*")) if p.is_file()]
    with (out / "SHA256SUMS").open("x") as sums:
        for path in files:
            print(digest(path), " " + str(path.relative_to(out)), file=sums)
    print(info["job"], len(files), "files sealed")


def receipt(out, gate_path, archive_sha, host, init_exit, seal_exit):
    # Offline draft only. The worker supplies the observed outer exits and verified archive SHA.
    require(init_exit == seal_exit == "0", "Write a partial receipt for setup or seal errors")
    require(re.fullmatch("[a-f0-9]{40}", archive_sha), "Expected the verified evidence commit")
    gate = json.loads(Path(gate_path).read_text())
    info = json.loads((out / "ready.json").read_text())
    trees = info["trees"]
    job = info["job"]
    require(gate["job"] == job and gate["type"] == "gate", "Gate mismatch")
    head = trees["candidate"]["head"]
    require(gate["source"]["head"] == head and gate["base"] == trees["control"]["head"],
            "Source mismatch")
    require((out / "SHA256SUMS").is_file(), "Archive unsealed")
    url = "https://github.com/nick-boss-tech/solr/tree/" + archive_sha + "/" + job
    legs = []
    for i, command in enumerate(gate["commands"]):
        args = shlex.split(command)
        require(args[:2] == ["python3", "$SOLRJ_CAPTURE"], "Unexpected invocation")
        label = args[2]
        if i == 0:
            require(args[2:] == ["init", job, gate["base"], head], "Wrong preflight")
            code, evidence = int(init_exit), "ready.json"
        elif i == len(gate["commands"]) - 1:
            require(args[2:] == ["seal"], "Wrong seal")
            code, evidence = int(seal_exit), "SHA256SUMS"
        else:
            require(re.fullmatch(r"\d\d-[a-z0-9-]+", label), "Bad leg")
            data = json.loads((out / label / "result.json").read_text())
            require(args[3:5] == [data["role"], "$SOLRJ_GRADLE"] and
                    [info["launcher"], *args[5:]] == data["argv"], "Unexpected command")
            code, evidence = data["exit_code"], label
        link = url.replace("/tree/", "/blob/") if label in ("init", "seal") else url
        legs.append(dict(name=label, command=command, exit_code=code, evidence=link + "/" + evidence))
    print(json.dumps(dict(id=job, type="receipt", job=job, created_utc=now(), author_host=host,
                          head=head, verdict="diagnostic-results-pending-review", legs=legs,
                          evidence_archive=url, notes="Launcher " + info["launcher"] +
                          ". Observed exits only. See per-leg XML, skipped cases and task lines."), indent=2))


def main():
    require(sys.platform == "linux", "Linux only")
    require(Path(os.environ["SOLRJ_EVIDENCE"]).is_absolute(), "Absolute evidence path required")
    out = Path(os.environ["SOLRJ_EVIDENCE"]).resolve()
    action = sys.argv[1]
    if action == "init":
        init(out, *sys.argv[2:])
    elif action == "seal":
        seal(out)
    elif action == "receipt":
        receipt(out, *sys.argv[2:])
    else:
        require(not (out / "SHA256SUMS").exists(), "Already sealed")
        return run(out, *sys.argv[1:])


if __name__ == "__main__":
    sys.exit(main())
