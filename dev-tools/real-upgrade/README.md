# Real Solr 9 index smoke test

This opt-in test creates a tiny standalone Solr 9.11.0 index, copies its stopped
directory into a Solr 10 test core, and checks real Lucene segment metadata,
stored binary bytes, markers, DocValues and a delete. This fixture has no update
log or document versions, so the test requires the rewrite to be rejected and
checks that its old segments and documents remain intact. Enabling an update log
after indexing does not supply versions for those documents. Use the versioned
SolrCloud backup in `CLOUD-OVERLAP.md` to verify a genuine old-index rewrite.
This fixture uses no production data and does not exercise SolrCloud, concurrent
writes, recovery, or policy ownership. It is not a substitute for U6's cloud
proof. No prior execution result is implied by these instructions.

The producer downloads the official `solr-9.11.0-slim.tgz` into a new private
scratch directory and requires the SHA-512 published at
<https://archive.apache.org/dist/solr/solr/9.11.0/solr-9.11.0-slim.tgz.sha512>.
The hard-coded digest is also in the script. Use Java 21, `curl`, Python 3,
`tar`, `sha512sum`, `sha256sum`, `lsof`, Bash and a local port known to be free
(between 2024 and 55535, with the port 1000 lower also free). The producer
verifies the listener belongs to its isolated process, binds to loopback, stops it, and leaves an index
and file manifests in the scratch directory. Run as an unprivileged user. It
does not clean up scratch or use an existing service. The test copies the index
into a separate test directory; it never changes the producer directory.

Run from a clean Linux checkout at the exact assigned commit, with an approved
Gradle launcher and sufficient disk. Replace `EXPECTED_HEAD`, `SCRATCH` and
`PORT` with the handed-off full commit, an absolute **nonexistent** private
directory, and a free port. These steps are intended for a human-directed shell,
not an automated gate:

```bash
set -euo pipefail
EXPECTED_HEAD=REPLACE_WITH_FULL_HANDOFF_SHA
SCRATCH=/absolute/path/that/does/not/exist
PORT=18983
test "$(git rev-parse HEAD)" = "$EXPECTED_HEAD"
test -z "$(git status --porcelain)"
java -version
test ! -e "$SCRATCH-producer.log"
bash dev-tools/real-upgrade/produce-solr9.sh "$SCRATCH" "$PORT" 2>&1 | tee "$SCRATCH-producer.log"
cp "$SCRATCH-producer.log" "$SCRATCH/producer.log"
export SOLR_REAL_OLD_INDEX="$SCRATCH/home/fixture/data/index"
test -d "$SOLR_REAL_OLD_INDEX"
TEST_INPUT="$PWD/solr/core/build/real-upgrade-input"
test ! -e "$TEST_INPUT"
mkdir -p "$TEST_INPUT"
cp -a "$SOLR_REAL_OLD_INDEX/." "$TEST_INPUT/"
diff -r "$SOLR_REAL_OLD_INDEX" "$TEST_INPUT"
export SOLR_REAL_OLD_INDEX="$TEST_INPUT"
./gradlew --no-daemon :solr:core:test --rerun-tasks --no-build-cache --console=plain -Ptests.jvms=1 -Ptests.seed=5406DEC1 --tests org.apache.solr.handler.admin.RealOldIndexUpgradeTest --dry-run 2>&1 | tee "$SCRATCH/test-dry-run.log"
```

Inspect the complete dry-run graph; stop if reference-guide or Antora tasks
appear. Then run, recording the command, result and output:

```bash
./gradlew --no-daemon :solr:core:test --rerun-tasks --no-build-cache --console=plain -Ptests.jvms=1 -Ptests.seed=5406DEC1 --tests org.apache.solr.handler.admin.RealOldIndexUpgradeTest 2>&1 | tee "$SCRATCH/test.log"
cp solr/core/build/test-results/test/TEST-org.apache.solr.handler.admin.RealOldIndexUpgradeTest.xml "$SCRATCH/result.xml"
python3 - "$SCRATCH/result.xml" <<'PY'
import sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
assert root.attrib['name'] == 'org.apache.solr.handler.admin.RealOldIndexUpgradeTest'
assert int(root.attrib['tests']) == 1
assert all(int(root.attrib.get(k, '0')) == 0 for k in ('failures', 'errors', 'skipped'))
print('One test executed without failures, errors or skips')
PY
./gradlew :solr:core:spotlessJavaCheck --console=plain 2>&1 | tee "$SCRATCH/format.log"
test "$(git rev-parse HEAD)" = "$EXPECTED_HEAD"
git diff --exit-code
test -z "$(git status --porcelain)"
sha256sum "$SCRATCH"/*.log "$SCRATCH"/result.xml "$SCRATCH"/*sha256.txt > "$SCRATCH/evidence-sha256.txt"
```

The JUnit class assumes the environment variable is absent during ordinary
suite runs and skips in that situation. For this explicit proof, the environment
variable, exact XML class/count and zero skips are mandatory. The verified copy
under `solr/core/build` is necessary because the Java 21 test security policy
permits reads below the Solr checkout, but does not generally permit arbitrary
external scratch paths. The test copies this input again before opening it.
`--no-daemon` starts a fresh Gradle build with the exported environment.
Preserve the
producer archive checksum result, config/index manifests, JUnit XML and test log
with the logged segment IDs, codec, version, minimum version and live counts,
including the unchanged old segments after rejection. Capture the producer
console, actual host, Java version, checkout head,
commands and exits as well. A missing old segment after load, unsupported
schema/codec, producer startup failure, or assertion is a failed or blocked
probe, not a reason to replace the data with synthetic metadata. An unchanged
rerun does not repair a failure.
