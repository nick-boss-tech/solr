#!/usr/bin/env python3
# Licensed to the Apache Software Foundation (ASF) under one or more
# contributor license agreements. See the NOTICE file distributed with
# this work for additional information regarding copyright ownership.
# The ASF licenses this file to You under the Apache License, Version 2.0
# (the "License"); you may not use this file except in compliance with
# the License. You may obtain a copy of the License at
# http://www.apache.org/licenses/LICENSE-2.0
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
"""Create a disposable Solr 9 backup and restore it into two isolated Solr 10 nodes.

This deliberately fails closed. It never creates a namespace, mount or cgroup,
never contacts non-loopback hosts, and never deletes a directory or mount.
Loopback is shared; disk monitoring is a stop threshold, not a hard quota.
"""
import argparse
import errno
import hashlib
import http.client
import json
import os
from pathlib import Path
import re
import resource
import secrets
import shutil
import signal
import socket
import stat
import subprocess
import sys
import tarfile
import time
import urllib.parse

OLD_SHA512 = "a8b51207c898a2c59fbcde70ad5ba5cf48582d4c7bf44a0e3dbfc4cbfe70483a29b9246b1842ad0253484f663e27eef11757abd6f8fd264517bd7cbed70b3621"
GIB = 1024 ** 3
DISK_LIMIT = 2 * GIB
HERE = Path(__file__).resolve().parent
GUARD = {}
LIVE_CHILDREN = {}


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


def digest(path, algorithm):
    h = hashlib.new(algorithm)
    with open(path, "rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def canonical(obj):
    return json.dumps(obj, sort_keys=True, separators=(",", ":"), allow_nan=False).encode("utf-8")


def save(path, obj):
    # Only the owner may inspect or replace mutable fixture state.
    data = canonical(obj)
    temporary = path.with_suffix(".tmp")
    fd = os.open(temporary, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(fd, "wb") as stream:
        stream.write(data)
        stream.flush()
        os.fsync(stream.fileno())
    os.replace(temporary, path)


def run(argv, *, env=None, timeout=60, log=None, separate_stderr=False):
    result = subprocess.run(argv, env=env, stdout=subprocess.PIPE,
                            stderr=subprocess.PIPE if separate_stderr else subprocess.STDOUT,
                            text=True, timeout=timeout, check=False)
    if log is not None:
        with open(log, "a", encoding="utf-8") as output:
            output.write("$ " + repr(argv) + "\n" + result.stdout + "\n")
            if separate_stderr:
                output.write("[stderr]\n" + result.stderr + "\n")
    require(result.returncode == 0, f"command failed ({result.returncode}): {argv[0]}; see {log}")
    return result.stdout.strip()


def mountpoints():
    # Root names are restricted below, so proc mount escaping cannot obscure a match.
    points = []
    for line in Path("/proc/self/mountinfo").read_text().splitlines():
        points.append(line.split()[4].replace("\\040", " ").replace("\\134", "\\"))
    return points


def check_root(root, empty, needs_space=True):
    require(root.is_absolute() and root.parent == Path("/tmp"), "root must be a direct /tmp child")
    require(re.fullmatch(r"[A-Za-z0-9._-]+", root.name) is not None, "unsafe root name")
    if empty:
        require(not root.exists() and not root.is_symlink(), "root must not exist")
        root.mkdir(mode=0o700)
    require(root.resolve() == root and root.is_dir(), "root must exist without symlinks")
    info = root.stat()
    require(info.st_uid == os.getuid() and stat.S_IMODE(info.st_mode) == 0o700,
            "root must be owned by caller and mode 0700")
    points = mountpoints()
    require(not any(p.startswith(str(root) + "/") for p in points), "nested mount in root")
    fs = os.statvfs(root)
    if needs_space:
        require(fs.f_bavail * fs.f_frsize >= 512 * 1024 ** 2 and fs.f_favail >= 1000,
                "fixture needs 512 MiB and 1000 free inodes")
    if empty:
        require(not any(root.iterdir()), "fixture mount must be empty")


def set_affinity():
    allowed = sorted(os.sched_getaffinity(0))
    require(allowed, "no CPUs available")
    selected = set(allowed[:2])
    os.sched_setaffinity(0, selected)
    require(os.sched_getaffinity(0) == selected, "unable to set CPU affinity")
    return sorted(selected)


def start_ticks(pid):
    value = Path(f"/proc/{pid}/stat").read_text()
    return int(value[value.rfind(")") + 2:].split()[19])


def identity(pid, ticks, root, nonce, cpus, netns):
    proc = Path(f"/proc/{pid}")
    try:
        return (proc.stat().st_uid == os.getuid() and start_ticks(pid) == ticks
                and Path(os.readlink(proc / "cwd")).is_relative_to(root)
                and os.readlink(proc / "ns/net") == netns
                and bool(os.sched_getaffinity(pid)) and os.sched_getaffinity(pid).issubset(set(cpus))
                and ("SOLR_DISPOSABLE_FIXTURE=" + nonce).encode() in (proc / "environ").read_bytes().split(b"\0"))
    except (OSError, ValueError):
        return False


def require_thread_affinity(pid, cpus):
    threads = list(Path(f"/proc/{pid}/task").iterdir())
    require(0 < len(threads) <= 2048, "unexpected thread count")
    for thread in threads:
        try:
            require(os.sched_getaffinity(int(thread.name)).issubset(set(cpus)),
                    f"thread {thread.name} escaped the CPU affinity")
        except ProcessLookupError:
            pass


def stop_owned(processes, root, nonce, cpus, netns):
    unresolved = []
    for process in reversed(processes):
        pid, ticks = process["pid"], process["start_ticks"]
        if pid in LIVE_CHILDREN and LIVE_CHILDREN[pid].poll() is not None:
            continue
        if not Path(f"/proc/{pid}").exists():
            continue
        if not identity(pid, ticks, root, nonce, cpus, netns):
            unresolved.append(pid)
            continue
        os.kill(pid, signal.SIGTERM)
        deadline = time.monotonic() + 30
        while time.monotonic() < deadline and Path(f"/proc/{pid}").exists():
            if pid in LIVE_CHILDREN and LIVE_CHILDREN[pid].poll() is not None:
                break
            time.sleep(0.2)
        if Path(f"/proc/{pid}").exists():
            unresolved.append(pid)
    if unresolved:
        raise RuntimeError(f"Processes not proven stopped, inspect manually: {unresolved}")


def extract(archive, destination):
    # The data filter was backported to maintained older Python releases.
    require(hasattr(tarfile, "data_filter"), "Python with tarfile data_filter is required")
    destination.mkdir(mode=0o700)
    with tarfile.open(archive, "r:gz") as tar:
        entries = tar.getmembers()
        require(entries and len(entries) < 100000, "invalid archive member count")
        require(sum(x.size for x in entries) < GIB, "archive expands beyond budget")
        roots = {Path(x.name).parts[0] for x in entries if Path(x.name).parts}
        require(len(roots) == 1 and all(not x.name.startswith("/") and ".." not in Path(x.name).parts
                                        for x in entries), "archive must have one safe root")
        tar.extractall(destination, filter="data")
    dist = destination / next(iter(roots))
    require((dist / "bin/solr").is_file() and (dist / "server/solr/solr.xml").is_file(),
            "archive missing Solr binaries or solr.xml")
    return dist


def request(port, path, params=None, data=None, timeout=30):
    require(path.startswith("/solr/"), "invalid Solr path")
    watcher = GUARD.get("watchdog")
    require(watcher is not None and identity(watcher["pid"], watcher["start_ticks"], GUARD["root"],
            GUARD["nonce"], GUARD["cpus"], GUARD["netns"]), "disk watchdog is not running")
    node = GUARD.get(port)
    require(node is not None, "no owned process registered for local request")
    require(identity(node["pid"], node["start_ticks"], GUARD["root"], GUARD["nonce"],
                     GUARD["cpus"], GUARD["netns"]), "local node identity changed")
    require_listener(node["pid"], port)
    if params:
        path += "?" + urllib.parse.urlencode(params)
    body = None if data is None else json.dumps(data, separators=(",", ":")).encode()
    conn = http.client.HTTPConnection("127.0.0.1", port, timeout=timeout)
    try:
        conn.request("GET" if body is None else "POST", path, body,
                     {"Content-Type": "application/json"} if body is not None else {})
        response = conn.getresponse()
        payload = response.read(4 * 1024 * 1024 + 1)
        require(response.status == 200 and len(payload) <= 4 * 1024 * 1024,
                f"local Solr response {response.status} at {path}")
        obj = json.loads(payload)
        require(obj.get("responseHeader", {}).get("status", 0) == 0, f"Solr error at {path}")
        return obj
    finally:
        conn.close()


def wait_system(port, pid, ticks, root, nonce, cpus, netns):
    deadline = time.monotonic() + 90
    last_error = None
    last_listener = "owned listener not observed"
    while time.monotonic() < deadline:
        require(identity(pid, ticks, root, nonce, cpus, netns), "node identity changed during startup")
        listener = subprocess.run(["lsof", "-nP", "-a", "-p", str(pid), f"-iTCP:{port}",
                                   "-sTCP:LISTEN", "-t"], capture_output=True, text=True, check=False)
        if str(pid) in listener.stdout.splitlines():
            try:
                return request(port, "/solr/admin/info/system", {"wt": "json"}, timeout=3)
            except (OSError, ValueError, RuntimeError) as error:
                last_error = f"{type(error).__name__}: {error}"
        else:
            last_listener = f"owned listener not observed (lsof exit {listener.returncode})"
        time.sleep(1)
    raise RuntimeError(f"node {port} did not become ready; last error: {last_error or last_listener}")


def node_env(root, nonce, label):
    home = root / (label + "-home")
    pids = root / (label + "-pids")
    logs = root / (label + "-logs")
    temp = root / (label + "-tmp")
    for p in (home, pids, logs, temp):
        p.mkdir(mode=0o700)
    env = {"HOME": str(root), "PATH": os.environ["PATH"], "SOLR_INCLUDE": "/dev/null",
           "SOLR_PID_DIR": str(pids), "SOLR_LOGS_DIR": str(logs), "TMPDIR": str(temp),
           "SOLR_JETTY_HOST": "127.0.0.1", "SOLR_HOST": "127.0.0.1",
           "SOLR_HOST_BIND": "127.0.0.1", "SOLR_HOST_ADVERTISE": "127.0.0.1",
           "SOLR_DISPOSABLE_FIXTURE": nonce, "SOLR_TOOL_OPTS": "-Xmx128m"}
    if os.environ.get("JAVA_HOME"):
        env["JAVA_HOME"] = os.environ["JAVA_HOME"]
    return home, pids, env


def start_node(dist, label, port, zk, state, statefile, root, cpus, netns, jfr=False):
    home, pids, env = node_env(root, state["fixture_id"], label)
    shutil.copyfile(dist / "server/solr/solr.xml", home / "solr.xml")
    opts = (f"-Dsolr.allowPaths={root} -Dsolr.security.allow.paths={root} -Djava.net.preferIPv4Stack=true "
            "-Dsolr.zk.embedded.host=127.0.0.1 -Dsolr.zookeeper.embedded.host=127.0.0.1")
    if jfr:
        opts += f" -XX:StartFlightRecording=filename={root}/{label}.jfr,settings=profile,maxsize=64m,dumponexit=true"
    cmd = [str(dist / "bin/solr"), "start", "-f"]
    if label == "old":
        cmd.extend(["-c", "-s", str(home), "-p", str(port), "-m", "384m", "-a", opts])
    else:
        cmd.extend(["--solr-home", str(home), "-p", str(port), "-m", "384m", "--jvm-opts", opts])
    if zk:
        cmd.extend(["-z", zk])
    with open(root / (label + ".log"), "ab") as output:
        child = subprocess.Popen(cmd, cwd=root, env=env, stdout=output, stderr=output, start_new_session=True)
    LIVE_CHILDREN[child.pid] = child
    try:
        ticks = start_ticks(child.pid)
    except OSError:
        print(f"Cannot record child PID {child.pid}; inspect manually if it remains alive", file=sys.stderr)
        raise
    proc = {"pid": child.pid, "start_ticks": ticks, "port": port}
    state["processes"].append(proc)
    save(statefile, state)
    require(identity(child.pid, ticks, root, state["fixture_id"], cpus, netns),
            f"unverified PID {child.pid}; do not signal without inspection")
    GUARD[port] = proc
    system = wait_system(port, proc["pid"], proc["start_ticks"], root, state["fixture_id"], cpus, netns)
    require_heap(proc["pid"])
    return proc, system, env


def check_ports(ports):
    all_ports = [q for p in ports for q in (p, p - 1000, p + 1000, p + 10000)]
    require(all(1024 <= p <= 65535 for p in all_ports) and len(all_ports) == len(set(all_ports)),
            "ports and derived stop, ZooKeeper and JMX ports must be distinct and unprivileged")
    for port in all_ports:
        with socket.socket() as s:
            s.bind(("127.0.0.1", port))


def backup_manifest(root):
    return {str(p.relative_to(root)): digest(p, "sha256") for p in sorted(root.rglob("*")) if p.is_file()}


def check_tree_links(root):
    for parent, directories, files in os.walk(root, followlinks=False):
        for name in directories + files:
            path = Path(parent) / name
            if path.is_symlink():
                target = os.readlink(path)
                require(not os.path.isabs(target) and path.resolve(strict=True).is_relative_to(root),
                        f"unsafe or dangling fixture symlink: {path}")


def disk_bytes(root):
    total = 0
    for parent, directories, files in os.walk(root, followlinks=False):
        for name in directories + files:
            info = (Path(parent) / name).lstat()
            if stat.S_ISREG(info.st_mode):
                total += max(info.st_size, info.st_blocks * 512)
    return total


def watch(args):
    root = Path(args.root)
    state = json.loads((root / "state.json").read_text())
    require(os.environ.get("SOLR_DISPOSABLE_FIXTURE") == state["fixture_id"], "watchdog nonce mismatch")
    deadline = time.monotonic() + 1800
    while True:
        reason = None
        try:
            check_root(root, empty=False)
            if disk_bytes(root) >= DISK_LIMIT - 512 * 1024 ** 2:
                reason = "monitored 1.5 GiB stop threshold reached"
            elif time.monotonic() >= deadline:
                reason = "30-minute fixture lifetime reached"
        except (OSError, ValueError, RuntimeError) as error:
            reason = f"monitoring failed: {error}"
        if reason:
            latest = json.loads((root / "state.json").read_text())
            try:
                stop_owned(latest["processes"], root, latest["fixture_id"], latest["cpus"], latest["netns"])
                save(root / "watchdog-result.json", {"reason": reason, "stopped": True})
            except Exception as error:
                save(root / "watchdog-result.json", {"reason": reason, "stopped": False, "error": str(error)})
            return
        time.sleep(2)


def require_listener(pid, port):
    listener = subprocess.run(["lsof", "-nP", "-a", "-p", str(pid), f"-iTCP:{port}",
                               "-sTCP:LISTEN", "-t"], capture_output=True, text=True, check=False)
    require(str(pid) in listener.stdout.splitlines(), f"owned process {pid} does not listen on {port}")
    owned = set()
    for fd in Path(f"/proc/{pid}/fd").iterdir():
        try:
            link = os.readlink(fd)
            if link.startswith("socket:["):
                owned.add(link[8:-1])
        except FileNotFoundError:
            pass
    active = {"01", "02", "03", "0A"}
    for family in ("tcp", "tcp6"):
        try:
            lines = Path(f"/proc/net/{family}").read_text().splitlines()[1:]
        except FileNotFoundError:
            if family != "tcp6":
                raise
            try:
                probe = socket.socket(socket.AF_INET6, socket.SOCK_STREAM)
            except OSError as error:
                if error.errno == errno.EAFNOSUPPORT:
                    continue
                raise
            else:
                probe.close()
                raise
        for line in lines:
            row = line.split()
            if row[9] not in owned or row[3] not in active:
                continue
            require(family == "tcp" and row[1].startswith("0100007F:")
                    and (row[3] == "0A" or row[2].startswith("0100007F:")),
                    f"process {pid} has a non-IPv4-loopback active TCP socket")


def require_heap(pid):
    args = Path(f"/proc/{pid}/cmdline").read_bytes().split(b"\0")
    require(b"-Xmx384m" in args, f"process {pid} does not have the expected heap bound")


def wait_empty_cluster(port, expected):
    deadline = time.monotonic() + 90
    while True:
        status = request(port, "/solr/admin/collections", {"action": "CLUSTERSTATUS", "wt": "json"})
        cluster = status["cluster"]
        live = set(cluster["live_nodes"])
        require(not cluster["collections"] and live.issubset(expected),
                "new ZooKeeper contains unexpected nodes or collections")
        if live == expected:
            return
        require(time.monotonic() < deadline, "expected nodes did not join the private cluster")
        time.sleep(1)


def preservation_inputs():
    for key, values in (("both", ["z", "a", "z"]), ("order", ["z", "a"]),
                        ("repeat", ["a", "a", "z"]), ("sorted", ["a", "z"])):
        yield {"id": key, "dv": values, "twin": values}


def check_ingest(port, core, root):
    response = request(port, f"/solr/{core}/select",
                       {"q": "*:*", "rows": 4, "sort": "id asc", "distrib": "false",
                        "fl": "id,dv,twin,dv_copy,twin_copy", "wt": "json"})["response"]
    expected = [{**doc, "dv": sorted(set(doc["dv"])), "dv_copy": doc["dv"],
                 "twin_copy": doc["twin"]} for doc in preservation_inputs()]
    save(root / "ingest.json", {"input": list(preservation_inputs()), "observed": response["docs"]})
    require(response["numFound"] == len(expected) and response["docs"] == expected,
            "source or stored copy differs at ingest, see ingest.json")


def check_search_baseline(port, core, root):
    # Read the indexed, unstored targets on the Solr 9 producer before backup.
    expected = {"both": 2, "order": 1, "repeat": 1, "sorted": 1}
    evidence = {}
    for field in ("dv_search", "twin_search"):
        base = {"rows": 4, "sort": "id asc", "distrib": "false", "wt": "json"}
        response = request(port, f"/solr/{core}/select", {
            **base, "q": "*:*", "fl": f"id,tf:termfreq({field},'z')"})["response"]
        frequencies = {doc["id"]: doc["tf"] for doc in response["docs"]}
        require(response["numFound"] == 4 and frequencies == expected,
                f"unexpected producer term frequencies for {field}")
        ids = {}
        for label, query in (("ordinary", {"q": f"{field}:z"}),
                             ("at_least_two", {"q": "*:*", "fq": f"{{!frange l=2}}termfreq({field},'z')"})):
            result = request(port, f"/solr/{core}/select", {**base, **query, "fl": "id"})["response"]
            ids[label] = [doc["id"] for doc in result["docs"]]
            require(result["numFound"] == len(ids[label]), "incomplete producer query")
        require(ids["ordinary"] == sorted(expected) and ids["at_least_two"] == ["both"],
                f"unexpected producer membership for {field}")
        evidence[field] = {"frequencies": expected, **ids}
    save(root / "search-baseline.json", evidence)


def build(args):
    search_impact = args.command == "search-impact"
    preservation = args.command in ("preservation", "search-impact")
    root = Path(args.root)
    require(os.geteuid() != 0, "launch must run as an unprivileged user")
    if not preservation:
        require(20 <= args.old_docs <= 150000, "old-docs must be between 20 and 150000")
    check_root(root, empty=True)
    for tool in ("lsof", "git"):
        require(shutil.which(tool), f"missing tool: {tool}")
    require(os.environ.get("JAVA_HOME"), "JAVA_HOME must name the JDK 21 used for all fixture JVMs")
    java_home = Path(os.environ["JAVA_HOME"]).resolve(strict=True)
    for name in ("java", "javac", "jar"):
        require((java_home / "bin" / name).is_file(), f"JAVA_HOME lacks {name}")
    java_env = {"HOME": str(root), "PATH": os.environ["PATH"], "JAVA_HOME": str(java_home)}
    require(re.search(r'"21(?:[.\"]|$)', run([str(java_home / "bin/java"), "-Xmx128m", "-version"], env=java_env)),
            "JAVA_HOME must provide Java 21")
    ports = (args.producer_port,) if preservation else (args.producer_port, args.node1_port, args.node2_port)
    check_ports(ports)
    require(digest(args.solr9, "sha512") == OLD_SHA512, "Solr 9 archive checksum mismatch")
    if not preservation:
        require(re.fullmatch(r"[0-9a-f]{64}", args.candidate_sha256), "candidate SHA-256 required")
        require(re.fullmatch(r"[0-9a-f]{40}", args.runtime_head), "full runtime source SHA required")
        require(digest(args.solr10, "sha256") == args.candidate_sha256, "Solr 10 archive checksum mismatch")
    fixture_checkout = HERE.parent.parent
    fixture_head = run(["git", "-C", str(fixture_checkout), "rev-parse", "HEAD"])
    require(re.fullmatch(r"[0-9a-f]{40}", fixture_head), "fixture checkout lacks full source identity")
    require(not run(["git", "-C", str(fixture_checkout), "status", "--porcelain"]),
            "fixture checkout must be clean")
    if not preservation:
        require(run(["git", "-C", args.candidate_checkout, "rev-parse", "HEAD"]) == args.runtime_head,
                "candidate checkout must be the exact runtime head")
        require(not run(["git", "-C", args.candidate_checkout, "status", "--porcelain"]),
                "candidate checkout must be clean")
    cpus = set_affinity()
    # This is a per-file limit, not an aggregate filesystem quota.
    resource.setrlimit(resource.RLIMIT_FSIZE, (GIB, GIB))
    netns = os.readlink("/proc/self/ns/net")
    nonce = secrets.token_hex(16)
    java_env["SOLR_DISPOSABLE_FIXTURE"] = nonce
    statefile = root / "state.json"
    state = {"fixture_id": nonce, "root": str(root), "cpus": cpus, "java_home": str(java_home),
             "runtime_head": args.runtime_head,
             "netns": netns, "processes": []}
    save(statefile, state)
    GUARD.update({"root": root, "nonce": nonce, "cpus": cpus, "netns": netns})
    watchdog = None
    try:
        watchdog_env = {"HOME": str(root), "PATH": os.environ["PATH"],
                        "SOLR_DISPOSABLE_FIXTURE": nonce}
        with open(root / "watchdog.log", "ab") as log:
            child = subprocess.Popen([sys.executable, str(Path(__file__).resolve()), "watch", "--root", str(root)],
                                     cwd=root, env=watchdog_env, stdout=log, stderr=log, start_new_session=True)
        LIVE_CHILDREN[child.pid] = child
        try:
            ticks = start_ticks(child.pid)
        except OSError:
            print(f"Cannot record watchdog PID {child.pid}; inspect manually if it remains alive", file=sys.stderr)
            raise
        watchdog = {"pid": child.pid, "start_ticks": ticks,
                    "kind": "helper", "heap_bytes": 0}
        state["watchdog"] = watchdog
        save(statefile, state)
        require(identity(child.pid, watchdog["start_ticks"], root, nonce, cpus, netns),
                f"unverified watchdog PID {child.pid}; inspect manually")
        GUARD["watchdog"] = watchdog
        olddist = extract(args.solr9, root / "solr9")
        require(olddist.name == "solr-9.11.0-slim", "unexpected Solr 9 archive root")
        if not preservation:
            newdist = extract(args.solr10, root / "solr10")
            lib = newdist / "server/solr-webapp/webapp/WEB-INF/lib"
            require(len(list(lib.glob("lucene-core-*.jar"))) == 1
                    and len(list(lib.glob("lucene-backward-codecs-*.jar"))) == 1,
                    "candidate distribution lacks required Lucene jars")
            classes = root / "inspector-classes"
            classes.mkdir(mode=0o700)
            run([str(java_home / "bin/javac"), "-J-Xmx128m", "--release", "21", "-cp", str(lib / "*"), "-d", str(classes),
                 str(HERE / "OldSegmentInspector.java")], env=java_env, timeout=60, log=root / "inspector-build.log")
            inspector = root / "old-segment-inspector.jar"
            run([str(java_home / "bin/jar"), "-J-Xmx128m", "--create", "--file", str(inspector), "-C", str(classes), "."],
                env=java_env, timeout=30, log=root / "inspector-build.log")
            inspector_sha256 = digest(inspector, "sha256")
            state["solr10_dist"] = str(newdist)
            save(statefile, state)
        backup = root / "backup"
        backup.mkdir(mode=0o700)
        old, system9, env9 = start_node(olddist, "old", ports[0], None, state, statefile, root, cpus, netns)
        require_listener(old["pid"], ports[0] + 1000)
        require("9.11.0" in system9["lucene"]["solr-impl-version"], "producer is not Solr 9.11.0")
        config = HERE / "cloud-conf"
        if preservation:
            config = root / "preservation-conf"
            config.mkdir(mode=0o700)
            schema = "search-impact-schema.xml" if search_impact else "preservation-schema.xml"
            shutil.copyfile(HERE / schema, config / "schema.xml")
            shutil.copyfile(HERE / "cloud-conf/solrconfig.xml", config / "solrconfig.xml")
        run([str(olddist / "bin/solr"), "zk", "upconfig", "-z", f"127.0.0.1:{ports[0]+1000}",
             "-n", "fixtureconf", "-d", str(config)], env=env9, timeout=90, log=root / "producer.log")
        collection = "fixture_" + nonce
        oldnode = f"127.0.0.1:{ports[0]}_solr"
        wait_empty_cluster(ports[0], {oldnode})
        request(ports[0], "/solr/admin/collections", {"action": "CREATE", "name": collection,
                "numShards": 1, "nrtReplicas": 1, "collection.configName": "fixtureconf", "wt": "json"}, timeout=180)
        oldstatus = request(ports[0], "/solr/admin/collections", {"action": "CLUSTERSTATUS",
                            "collection": collection, "wt": "json"})
        oldshards = oldstatus["cluster"]["collections"][collection]["shards"]
        oldreplicas = list(oldshards["shard1"]["replicas"].values())
        require(set(oldstatus["cluster"]["live_nodes"]) == {oldnode}
                and len(oldreplicas) == 1 and oldreplicas[0]["state"] == "active"
                and oldreplicas[0]["node_name"] == oldnode, "producer replica is not isolated and active")
        oldcore = oldreplicas[0]["core"]
        require(re.fullmatch(r"fixture_[A-Za-z0-9_]+", oldcore), "unsafe producer core name")
        core_status = request(ports[0], "/solr/admin/cores", {"action": "STATUS", "core": oldcore, "wt": "json"})
        require(Path(core_status["status"][oldcore]["instanceDir"]).resolve().is_relative_to(root),
                "producer core is outside private root")
        if preservation:
            witnesses = [{"id": doc["id"], "fields": doc} for doc in preservation_inputs()]
        else:
            witnesses = []
            for n in range(20):
                doc = {"id": f"old_{n:04d}", "load_marker_s": "old", "load_payload_s": f"old-{n}", "load_count_l": n}
                witnesses.append({"id": doc["id"], "fields": doc})
        corpus_hash = hashlib.sha256()
        for start in range(0, args.old_docs, 500):
            batch = []
            end = min(start + 500, args.old_docs)
            for n in range(start, end):
                doc = (witnesses[n]["fields"] if n < len(witnesses) else
                       {"id": f"filler_{n:08d}", "load_marker_s": "filler",
                        "load_payload_s": f"filler-{n}", "load_count_l": n})
                corpus_hash.update(canonical(doc) + b"\n")
                batch.append(doc)
            params = {"wt": "json"}
            if end == args.old_docs:
                params["commit"] = "true"
            request(ports[0], f"/solr/{collection}/update", params, batch, timeout=90)
        producer_count = request(ports[0], f"/solr/{oldcore}/select",
                                 {"q": "*:*", "rows": 0, "distrib": "false", "wt": "json"})
        require(producer_count["response"]["numFound"] == args.old_docs,
                "producer committed count differs from requested corpus")
        old_corpus_sha256 = corpus_hash.hexdigest()
        if preservation:
            check_ingest(ports[0], oldcore, root)
            if search_impact:
                check_search_baseline(ports[0], oldcore, root)
        oldstatus = request(ports[0], "/solr/admin/collections", {"action": "CLUSTERSTATUS",
                            "collection": collection, "wt": "json"})
        oldshards = oldstatus["cluster"]["collections"][collection]["shards"]
        oldreplicas = list(oldshards["shard1"]["replicas"].values())
        require(len(oldreplicas) == 1 and oldreplicas[0]["state"] == "active"
                and oldreplicas[0]["node_name"] == oldnode and oldreplicas[0]["core"] == oldcore,
                "producer must have exactly one active replica")
        producer_segments = request(ports[0], f"/solr/{oldcore}/admin/segments", {"wt": "json"})
        require(any(str(s.get("version", "")).startswith("9.")
                    and s.get("size", 0) - s.get("delCount", 0) - s.get("softDelCount", 0) > 0
                    for s in producer_segments["segments"].values()),
                "producer has no live Solr 9 segment")
        save(root / "producer-segments.json", producer_segments)
        request(ports[0], "/solr/admin/collections", {"action": "BACKUP", "collection": collection,
                "name": "fixture_backup", "location": backup.as_uri(), "wt": "json"}, timeout=180)
        manifest = backup_manifest(backup)
        require(manifest, "backup contains no files")
        save(root / "backup-manifest.json", manifest)
        stop_owned([old], root, nonce, cpus, netns)
        state["processes"].remove(old)
        GUARD.pop(ports[0], None)
        save(statefile, state)

        if preservation:
            check_root(root, empty=False)
            check_tree_links(root)
            require(identity(child.pid, ticks, root, nonce, cpus, netns), "disk watchdog stopped")
            stop_owned([watchdog], root, nonce, cpus, netns)
            state.pop("watchdog")
            save(statefile, state)
            provenance = {"fixture_source": fixture_head, "solr9_sha512": OLD_SHA512,
                          "old_doc_count": args.old_docs, "old_corpus_sha256": old_corpus_sha256,
                          "schema_sha256": digest(config / "schema.xml", "sha256"),
                          "solrconfig_sha256": digest(config / "solrconfig.xml", "sha256"),
                          "ingest_sha256": digest(root / "ingest.json", "sha256"),
                          "backup_manifest_sha256": digest(root / "backup-manifest.json", "sha256")}
            if search_impact:
                provenance["search_baseline_sha256"] = digest(root / "search-baseline.json", "sha256")
            save(root / "provenance.json", provenance)
            print("Solr 9 producer stopped", canonical(provenance).decode())
            return

        first, system1, _ = start_node(newdist, "node1", ports[1], None, state, statefile, root, cpus, netns, args.jfr)
        require_listener(first["pid"], ports[1] + 1000)
        second, system2, _ = start_node(newdist, "node2", ports[2], f"127.0.0.1:{ports[1]+1000}",
                                       state, statefile, root, cpus, netns, args.jfr)
        versions = [x["lucene"]["solr-impl-version"] for x in (system1, system2)]
        require(versions[0] == versions[1] and versions[0].startswith("10.")
                and args.runtime_head in versions[0], "runtime version/source mismatch")
        expected_nodes = {f"127.0.0.1:{ports[1]}_solr", f"127.0.0.1:{ports[2]}_solr"}
        wait_empty_cluster(ports[1], expected_nodes)
        request(ports[1], "/solr/admin/collections", {"action": "RESTORE", "name": "fixture_backup",
                "collection": collection, "location": backup.as_uri(), "nrtReplicas": 2, "wt": "json"}, timeout=240)
        require(backup_manifest(backup) == manifest, "backup changed during restore")
        deadline = time.monotonic() + 120
        while True:
            status = request(ports[1], "/solr/admin/collections", {"action": "CLUSTERSTATUS", "collection": collection, "wt": "json"})
            cluster = status["cluster"]
            shards = cluster["collections"][collection]["shards"]
            replicas = list(shards.get("shard1", {}).get("replicas", {}).values())
            if (list(shards) == ["shard1"] and shards["shard1"]["state"] == "active"
                    and set(cluster["live_nodes"]) == expected_nodes and len(replicas) == 2
                    and all(r["state"] == "active" for r in replicas)):
                break
            require(time.monotonic() < deadline, "two ACTIVE replicas did not converge")
            time.sleep(1)
        nodes = []
        proof = {}
        for port, proc, version in ((ports[1], first, versions[0]), (ports[2], second, versions[1])):
            name = f"127.0.0.1:{port}_solr"
            matches = [r for r in replicas if r["node_name"] == name]
            require(len(matches) == 1 and matches[0]["state"] == "active"
                    and matches[0].get("type") == "NRT"
                    and matches[0].get("base_url") == f"http://127.0.0.1:{port}/solr",
                    f"{name} replica is not the expected ACTIVE NRT")
            core = matches[0]["core"]
            require(re.fullmatch(r"fixture_[A-Za-z0-9_]+", core), "unsafe core name")
            cs = request(port, "/solr/admin/cores", {"action": "STATUS", "core": core, "wt": "json"})
            instance = Path(cs["status"][core]["instanceDir"]).resolve()
            require(instance.is_relative_to(root), "core instance outside private root")
            seg = request(port, f"/solr/{core}/admin/segments", {"wt": "json"})
            old_segments = [s for s in seg["segments"].values()
                            if str(s.get("version", "")).startswith("9.")
                            and str(s.get("minVersion", "")).startswith("9.")
                            and s.get("size", 0) - s.get("delCount", 0) - s.get("softDelCount", 0) > 0]
            require(old_segments, f"{core} has no live genuine 9.x segment")
            check = request(port, "/solr/admin/cores", {"action": "UPGRADEINDEX", "core": core,
                            "checkOnly": "true", "wt": "json"})
            require(check.get("indexUpgraded") is False and check.get("numSegmentsEligibleForUpgrade", 0) > 0,
                    f"{core} has no eligible segment")
            count = request(port, f"/solr/{core}/select", {"q": "*:*", "rows": 0,
                            "distrib": "false", "wt": "json"})
            require(count["response"]["numFound"] == args.old_docs, f"old corpus count mismatch on {core}")
            for witness in witnesses:
                got = request(port, f"/solr/{core}/get", {"id": witness["id"], "distrib": "false", "wt": "json"})["doc"]
                require(got is not None and all(got.get(k) == v for k, v in witness["fields"].items()),
                        f"old witness mismatch on {core}")
            proof[core] = {"segments": seg, "checkOnly": check, "document_count": args.old_docs}
            nodes.append({**proc, "core": core, "node_name": name, "build_version": version,
                          "heap_bytes": 384 * 1024 ** 2})
        require(len({n["core"] for n in nodes}) == 2, "expected two distinct replica cores")
        require(sum(r.get("leader") in (True, "true") for r in replicas) == 1, "expected one leader")
        save(root / "old-segments.json", proof)
        descriptor = {"version": 1, "fixture_id": nonce, "root": str(root), "source": args.runtime_head,
                      "collection": collection, "seed": 42, "population": 1000, "operations": 20,
                      "old_doc_count": args.old_docs, "old_corpus_sha256": old_corpus_sha256,
                      "old_witnesses": witnesses, "limits": {"seconds": 180, "requests": 1000,
                      "workers": 2, "per_second": 10, "disk_bytes": DISK_LIMIT, "cpu_cores": 2},
                      "nodes": nodes, "services": [watchdog], "inspector_sha256": inspector_sha256}
        descriptor_path = root / "fixture.json"
        save(root / "provenance.json", {"source": args.runtime_head, "fixture_source": fixture_head,
             "solr9_sha512": OLD_SHA512,
             "solr10_sha256": args.candidate_sha256, "inspector_sha256": inspector_sha256,
             "old_doc_count": args.old_docs, "old_corpus_sha256": old_corpus_sha256,
             "schema_sha256": digest(config / "schema.xml", "sha256"),
             "solrconfig_sha256": digest(config / "solrconfig.xml", "sha256"),
             "backup_manifest_sha256": digest(root / "backup-manifest.json", "sha256")})
        check_root(root, empty=False)
        check_tree_links(root)
        for node in nodes:
            require(identity(node["pid"], node["start_ticks"], root, nonce, cpus, netns),
                    "node identity changed before descriptor publication")
            require_thread_affinity(node["pid"], cpus)
            require_listener(node["pid"], node["port"])
            require_heap(node["pid"])
        require_listener(first["pid"], ports[1] + 1000)
        require(identity(watchdog["pid"], watchdog["start_ticks"], root, nonce, cpus, netns),
                "disk watchdog stopped before descriptor publication")
        require_thread_affinity(watchdog["pid"], cpus)
        save(descriptor_path, descriptor)
        print(f"descriptor={descriptor_path} sha256={digest(descriptor_path, 'sha256')}")
        print(f"state={statefile}; services remain running for the bounded client")
    except BaseException:
        try:
            stop_owned(state["processes"], root, nonce, cpus, netns)
            if watchdog:
                stop_owned([watchdog], root, nonce, cpus, netns)
        except Exception as error:
            print(f"Cleanup incomplete: {error}; state retained at {statefile}", file=sys.stderr)
        raise


def cleanup(args):
    root = Path(args.root)
    check_root(root, empty=False, needs_space=False)
    state = json.loads((root / "state.json").read_text())
    require(state["root"] == str(root) and re.fullmatch(r"[0-9a-f]{32}", state["fixture_id"]),
            "invalid state identity")
    require(os.readlink("/proc/self/ns/net") == state["netns"], "cleanup must use the original network namespace")
    stop_owned(state["processes"], root, state["fixture_id"], state["cpus"], state["netns"])
    if state.get("watchdog"):
        stop_owned([state["watchdog"]], root, state["fixture_id"], state["cpus"], state["netns"])
    print("Owned processes stopped; files were retained")


def proof(args):
    root = Path(args.root)
    check_root(root, empty=False)
    check_tree_links(root)
    state = json.loads((root / "state.json").read_text())
    descriptor_path = root / "fixture.json"
    require(not descriptor_path.is_symlink() and descriptor_path.stat().st_uid == os.getuid()
            and stat.S_IMODE(descriptor_path.stat().st_mode) == 0o600,
            "descriptor ownership or mode is invalid")
    require(re.fullmatch(r"[0-9a-f]{64}", args.descriptor_sha256)
            and digest(descriptor_path, "sha256") == args.descriptor_sha256,
            "descriptor digest mismatch")
    descriptor = json.loads(descriptor_path.read_text())
    nonce = state["fixture_id"]
    require(state["root"] == str(root) and descriptor["fixture_id"] == nonce
            and descriptor["root"] == str(root) and descriptor["source"] == state["runtime_head"]
            and re.fullmatch(r"[0-9a-f]{40}", state["runtime_head"]),
            "descriptor identity mismatch")
    require(os.readlink("/proc/self/ns/net") == state["netns"], "proof must use fixture network namespace")
    os.sched_setaffinity(0, set(state["cpus"]))
    resource.setrlimit(resource.RLIMIT_FSIZE, (64 * 1024 ** 2, 64 * 1024 ** 2))
    GUARD.update({"root": root, "nonce": nonce, "cpus": state["cpus"], "netns": state["netns"]})
    watchdog = state["watchdog"]
    require(identity(watchdog["pid"], watchdog["start_ticks"], root, nonce, state["cpus"], state["netns"]),
            "disk watchdog is not running")
    GUARD["watchdog"] = watchdog
    jar = root / "old-segment-inspector.jar"
    require(digest(jar, "sha256") == descriptor["inspector_sha256"], "inspector digest mismatch")
    lib = Path(state["solr10_dist"]) / "server/solr-webapp/webapp/WEB-INF/lib"
    require(lib.resolve(strict=True).is_relative_to(root), "Lucene jars outside fixture")
    ids = [w["id"] for w in descriptor["old_witnesses"]]
    require(len(ids) == len(set(ids)) == 20 and all(re.fullmatch(r"old_[0-9]{4}", x) for x in ids),
            "unexpected old witness IDs")
    started = time.monotonic()
    started_utc_ns = time.time_ns()
    copies = {}
    inspector_env = {"PATH": os.environ["PATH"], "HOME": str(root), "SOLR_DISPOSABLE_FIXTURE": nonce}
    java_home = Path(state["java_home"]).resolve(strict=True)
    inspector_env["JAVA_HOME"] = str(java_home)
    for node in descriptor["nodes"]:
        port, core = node["port"], node["core"]
        require(any(p["pid"] == node["pid"] and p["start_ticks"] == node["start_ticks"]
                    and p["port"] == port for p in state["processes"]), "node absent from owned state")
        GUARD[port] = node
        seg = request(port, f"/solr/{core}/admin/segments", {"coreInfo": "true", "wt": "json"})
        index = Path(seg["info"]["core"]["indexDir"]).resolve(strict=True)
        require(index.is_relative_to(root), "index directory outside fixture")
        check = request(port, "/solr/admin/cores", {"action": "UPGRADEINDEX", "core": core,
                        "checkOnly": "true", "wt": "json"})
        require(check.get("indexUpgraded") is False and check.get("numSegmentsEligibleForUpgrade", 0) > 0,
                "no old segment remains on core")
        lines = run([str(java_home / "bin/java"), "-Xmx128m", "-cp", str(jar) + ":" + str(lib / "*"), "OldSegmentInspector",
                     str(index), *ids], env=inspector_env, timeout=8, log=root / "inspector.log",
                    separate_stderr=True).splitlines()
        require(len(lines) == len(ids), "inspector returned wrong row count")
        rows = []
        for expected, line in zip(ids, lines):
            parts = line.split("\t")
            require(len(parts) == 4 and parts[0] == expected and re.fullmatch(r"[0-9a-f]{32}", parts[1])
                    and parts[2:] == ["9", "9"], "invalid inspector output")
            rows.append({"id": expected, "segment_id": parts[1], "version_major": 9,
                         "min_version_major": 9, "live": True})
        copies[core] = rows
    require(len(copies) == 2 and time.monotonic() - started < 12,
            "inspector proof is incomplete or took too long")
    for node in descriptor["nodes"]:
        require(identity(node["pid"], node["start_ticks"], root, nonce, state["cpus"], state["netns"]),
                "node changed during proof")
    require(identity(watchdog["pid"], watchdog["start_ticks"], root, nonce, state["cpus"], state["netns"]),
            "watchdog stopped during proof")
    finished_utc_ns = time.time_ns()
    require(0 <= finished_utc_ns - started_utc_ns <= 12_000_000_000,
            "wall clock changed or proof exceeded 12 seconds")
    evidence = {"version": 1, "fixture_id": nonce, "source": state["runtime_head"],
                "collection": descriptor["collection"], "inspector_sha256": descriptor["inspector_sha256"],
                "started_utc_ns": started_utc_ns, "observed_utc_ns": finished_utc_ns, "copies": copies}
    save(root / "old-segment-proof.json", evidence)
    print(f"proof={root / 'old-segment-proof.json'} sha256={digest(root / 'old-segment-proof.json', 'sha256')}")


def main():
    parser = argparse.ArgumentParser()
    subs = parser.add_subparsers(dest="command", required=True)
    launch = subs.add_parser("launch")
    for name in ("root", "solr9", "solr10", "candidate-checkout", "candidate-sha256", "runtime-head"):
        launch.add_argument("--" + name, required=True)
    launch.add_argument("--jfr", action="store_true", help="record up to 64 MiB JFR per Solr 10 node")
    launch.add_argument("--old-docs", type=int, default=20,
                        help="deterministic old documents, 20 through 150000")
    for name, default in (("producer-port", 18083), ("node1-port", 18183), ("node2-port", 18283)):
        launch.add_argument("--" + name, type=int, default=default)
    preservation = subs.add_parser("preservation", help="produce a stopped four-document Solr 9 backup")
    preservation.add_argument("--root", required=True)
    preservation.add_argument("--solr9", required=True)
    preservation.add_argument("--producer-port", type=int, default=18083)
    preservation.set_defaults(old_docs=4, runtime_head=None)
    search_impact = subs.add_parser("search-impact", help="produce a stopped Solr 9 search-impact backup")
    search_impact.add_argument("--root", required=True)
    search_impact.add_argument("--solr9", required=True)
    search_impact.add_argument("--producer-port", type=int, default=18083)
    search_impact.set_defaults(old_docs=4, runtime_head=None)
    finish = subs.add_parser("cleanup")
    finish.add_argument("--root", required=True)
    witness = subs.add_parser("proof")
    witness.add_argument("--root", required=True)
    witness.add_argument("--descriptor-sha256", required=True)
    monitor = subs.add_parser("watch")
    monitor.add_argument("--root", required=True)
    args = parser.parse_args()
    try:
        {"launch": build, "preservation": build, "search-impact": build, "cleanup": cleanup,
         "proof": proof, "watch": watch}[args.command](args)
    except (OSError, ValueError, KeyError, RuntimeError, subprocess.SubprocessError) as error:
        print(f"fixture stopped: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
