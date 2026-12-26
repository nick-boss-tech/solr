# Disposable Solr 9 to 10 Cloud fixture

## Four-document preservation input

For the independent copy-field comparison, run the following from this clean
fixture checkout under the Linux prerequisites and limits below. Set `ROOT`
to a new private direct child of `/tmp` and `SOLR9_ARCHIVE` to the local slim
archive. Only the producer port and its derived ports are used.

```bash
umask 077
python3 -B dev-tools/real-upgrade/cloud-fixture.py preservation \
  --root "$ROOT" --solr9 "$SOLR9_ARCHIVE"
```

This command supplies both original lists and omits both copy destinations.
It verifies the four stored sequences and the sorted distinct DocValues
readback at ingest, takes a backup and stops the producer and watchdog.
Keep the printed hashes and the private `ingest.json`, `producer-segments.json`,
`provenance.json` and `backup-manifest.json`. Use the separate preservation
test checkout to stage and restore this input. On failure check the process
state before using the cleanup command below. The Solr 10 archive, workload
client and live descriptor steps below apply only to `launch`.

## Original workload fixture

This is an **unexecuted development handoff**, not a passing test. It makes a
synthetic Solr 9.11.0 Cloud collection, backs it up, stops that producer, then
restores the same backup into one shard with two NRT replicas on the exact
Solr 10 candidate. It publishes a private descriptor only if process identity,
loopback listeners, active replicas, genuine live 9.x segments, positive
check-only counts and the old document values are all observed. It never
targets an existing Solr service or uses production data. Stop on any failure;
do not substitute synthetic segment metadata.

The launcher checks PID, start tick, user, nonce, working directory, network
namespace, CPU affinity, `-Xmx384m` and loopback listener ownership. Solr and
embedded ZooKeeper must bind only to loopback. All HTTP destinations are
literal `127.0.0.1` and process identity is rechecked before requests. These
are snapshots in a **shared** network namespace, not atomic fencing.

The root is a fresh caller-owned mode-0700 direct child of `/tmp`. There is no
privileged mount or cgroup requirement. A nonce-tagged helper monitors a
1.5-GiB stop threshold every two seconds, requires at least 512 MiB free and
1000 free inodes, and stops only the recorded, revalidated JVMs on a breach or
after 30 minutes. A 1-GiB per-file limit is inherited by launched processes.
The shared filesystem is **not** quota-controlled: writes may overshoot between
checks. CPU affinity limits placement to at most two available CPUs; it does
not impose a CPU-time quota or bound native memory. Both optional JFR files
count toward the monitored threshold. The launcher never deletes the root.

Prerequisites: unprivileged Linux, `JAVA_HOME` pointing to a complete JDK 21, Python with
`tarfile.data_filter`, `git`, `lsof`, `taskset`, `sha256sum`, `sha512sum`, and
at least 512 MiB free in `/tmp`. Prefetch the Apache Solr 9.11.0 slim archive
outside the fixture; the script verifies the published SHA-512
`a8b51207c898a2c59fbcde70ad5ba5cf48582d4c7bf44a0e3dbfc4cbfe70483a29b9246b1842ad0253484f663e27eef11757abd6f8fd264517bd7cbed70b3621`
from [Apache's checksum](https://archive.apache.org/dist/solr/solr/9.11.0/solr-9.11.0-slim.tgz.sha512).
The launcher does not download anything. Use only a 10 slim archive built from
the clean, explicitly selected candidate checkout. Pass its full 40-character
commit as `--runtime-head`; the launcher verifies that checkout and the archive
SHA-256, then requires both nodes' reported implementation version to contain
that same full head. The archive digest is an operator-provided build output,
not an independent cryptographic attestation of the build.

Build the candidate using the user's authorized shell lane. For example, from
the clean candidate checkout, inspect the graph before executing:

```bash
set -euo pipefail
RUNTIME_HEAD=REPLACE_WITH_FULL_VERIFIED_CANDIDATE_SHA
test "$(git rev-parse HEAD)" = "$RUNTIME_HEAD"
test -z "$(git status --porcelain)"
./gradlew :solr:packaging:slimDistTar -Prefguide.include=false --dry-run
# Stop if the graph schedules Antora or reference-guide tasks.
./gradlew :solr:packaging:slimDistTar -Prefguide.include=false
test "$(git rev-parse HEAD)" = "$RUNTIME_HEAD"
test -z "$(git status --porcelain)"
```

Record the actual output archive path and SHA-256; do not infer a successful
build from the filename. In a separate clean checkout of this fixture branch,
set the variables below to local absolute paths. The fixture root must not
exist. The three ports and each derived stop/ZooKeeper/JMX port must be free;
the defaults are 18083, 18183 and 18283. `--jfr` is optional and records only
the two disposable Solr 10 nodes, at most 64 MiB each, with `dumponexit=true`.
`--old-docs` is bounded to 20–150000. Use 20 for a smoke check, and 50000 or
150000 for longer rehearsals. These are workload sizes, not an overlap guarantee.

```bash
set -euo pipefail
umask 077
CANDIDATE=/absolute/path/to/clean/candidate-checkout
RUNTIME_HEAD=REPLACE_WITH_THE_SAME_FULL_CANDIDATE_SHA
SOLR9_ARCHIVE=/absolute/path/to/solr-9.11.0-slim.tgz
SOLR10_ARCHIVE=/absolute/path/to/candidate-slim.tgz
ROOT=/tmp/disposable-solr-example
test ! -e "$ROOT"
SOLR10_SHA256=$(sha256sum "$SOLR10_ARCHIVE" | cut -d' ' -f1)
python3 -B dev-tools/real-upgrade/cloud-fixture.py launch \
  --root "$ROOT" --solr9 "$SOLR9_ARCHIVE" --solr10 "$SOLR10_ARCHIVE" \
  --candidate-checkout "$CANDIDATE" --candidate-sha256 "$SOLR10_SHA256" --runtime-head "$RUNTIME_HEAD" \
  --old-docs 20 --jfr
```

Capture the printed descriptor SHA-256. `ROOT/fixture.json` is canonical JSON
mode 0600; `provenance.json`, `backup-manifest.json`, producer and restored
segment observations, process state and logs are private. Embedded ZooKeeper
runs in the first Solr JVM, not a separate service. The disk watcher appears in
the descriptor as a helper. There are 20 old witnesses followed by deterministic
filler documents up to `old_doc_count`. `old_corpus_sha256` hashes the compact,
sorted-key UTF-8 JSON of each generated document, in generation order, followed
by one LF per document; it excludes Solr's `_version_`. The producer's committed
count and each restored core's count must equal `old_doc_count`. That hash binds
the intended dataset, not a complete runtime readback. The launcher's optional
JFR output is `node1.jfr` and `node2.jfr` under `ROOT` and may be finalized only
at shutdown.

The independently developed workload client must be from its verified pinned
branch. Use the same effective CPU set and nonce as the fixture. Run **control**
and **v2** in separate fresh roots, never concurrently on the same ports:

```bash
DESC_SHA=$(sha256sum "$ROOT/fixture.json" | cut -d' ' -f1)
FIXTURE_ID=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["fixture_id"])' "$ROOT/fixture.json")
CPUS=$(python3 -c 'import json,sys; print(",".join(map(str,json.load(open(sys.argv[1]))["cpus"])))' "$ROOT/state.json")
WORKLOAD=/absolute/path/to/verified/workload.py
taskset -c "$CPUS" env SOLR_DISPOSABLE_FIXTURE="$FIXTURE_ID" python3 -B "$WORKLOAD" \
  --descriptor "$ROOT/fixture.json" --sha256 "$DESC_SHA" \
  --source "$RUNTIME_HEAD" --mode control
```

When the client records `await_old_segment_proof` in
`ROOT/workload-events.jsonl` after its population hard commit, run the following
promptly in a second shell on the same host and network namespace. The client
waits at most 30 seconds. The helper rechecks process ownership, obtains each
core's current index directory, checks old segments, and invokes the pinned
inspector on both committed indexes. It atomically publishes a mode-0600 proof
only if every witness ID is live in a Lucene 9 writer/minimum-version segment
on both cores and both observations finish within 12 seconds:

```bash
python3 -B dev-tools/real-upgrade/cloud-fixture.py proof \
  --root "$ROOT" --descriptor-sha256 "$DESC_SHA"
```

The client verifies the proof's age and inspector digest. The two snapshots
are not simultaneous, can become stale, and do not establish a write overlapped
an individual upgrade batch. For v2, repeat the whole process with a new root
and change only `--mode v2`; preserve each run's separate descriptor, backup
manifest, observations, client events, results and logs. Do not claim a real
old-document race or batch overlap without an independent event witness.
Each launch currently creates a separate Solr 9 backup. Equal corpus hashes
bind the intended logical records, but backup bytes and segment IDs or layouts
may differ. These runs are not a byte-identical-backup comparison; assess their
observed starting layouts before drawing comparative conclusions.

After each run, in the **same network namespace**, use the fixture checkout:

```bash
python3 -B dev-tools/real-upgrade/cloud-fixture.py cleanup --root "$ROOT"
```

Cleanup signals only processes whose PID, start tick, owner, nonce, cwd,
affinity and namespace still match the recorded fixture. It leaves all files
in place and reports any process it cannot prove stopped; inspect it manually.
Do not unmount or delete the root while a process remains. Report actual
archive hashes, source heads, commands, duration, output, node/core identities,
backup and old-segment evidence, monitor result, JFR paths if enabled, and any
remaining processes or failure. Treat resource interruption, missing old
segments, backup incompatibility and assertion failures as distinct outcomes.
