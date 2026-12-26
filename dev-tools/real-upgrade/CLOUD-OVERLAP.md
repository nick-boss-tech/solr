# Real Cloud rewrite overlap

For ordered or repeated copy-field values use the independent
[preservation comparison](PRESERVATION.md). It needs its own Solr 9 backup.

The overlap test restores the same Solr 9 backup into disposable one-shard
collections with two NRT replicas. It compares no upgrade, a paused leader
batch, an ordinary unpaused run and two lost-reply cases, including a failed
policy restore. All timing uses one JVM's monotonic clock. A second test
checks deferred cleanup while a child is still running.

## Prepare a trusted input

Use a retained, stopped synthetic fixture from
[the pinned producer](https://github.com/nick-boss-tech/solr/blob/a8bc206a7629add58349fe7308e5129c4a13a5e0/dev-tools/real-upgrade/CLOUD.md)
with 150,000 records and its independently recorded backup manifest SHA-256.
If unavailable, follow that protocol in a separate clean checkout at
`a8bc206a7629add58349fe7308e5129c4a13a5e0` with `--old-docs 150000`.
Wait for the successful restore check, record the digest of
`backup-manifest.json`, then run the fixture's cleanup and verify shutdown.
The producer uses the checksum-verified Solr 9.11.0 slim distribution.
Use only its synthetic backup. No private backup or service connection is
required. Never substitute a live index directory or simulated segment metadata.

The helper checks the historical restore smoke test's Solr 10 source and
archive independently of the new test checkout. Its defaults match the
original control. For a newly generated fixture, supply the verified smoke
test revision and archive SHA-256 with `--producer-check-head` and
`--producer-check-archive`. The helper checks the fixture revision, schema,
Solr configuration, corpus, named backup and every file hash. It stages a
new copy within the test security policy's checkout read boundary. The test
makes another copy in its allowed temporary directory. No wildcard path
permission or security override is needed.

## Run on the exact Linux candidate

Set `EXPECTED_HEAD` to the full candidate commit, `FIXTURE` to the absolute
stopped fixture root, `MANIFEST_SHA256` to the trusted digest and `EVIDENCE`
to a new private evidence directory outside the checkout. Use JDK 21,
Python 3, a clean worktree and adequate local disk. Run the checks in order
and inspect the dry-run graph before executing. Use a separate empty
checkout or staging target for a new input. Stop on a setup or test failure.

```bash
set -euo pipefail
umask 077
test "$(git rev-parse HEAD)" = "$EXPECTED_HEAD"
test -z "$(git status --porcelain)"
mkdir "$EVIDENCE"
python3 -B dev-tools/real-upgrade/stage-cloud-backup.py "$FIXTURE" \
  --manifest-sha256 "$MANIFEST_SHA256" | tee "$EVIDENCE/stage.log"
TEST_PACKAGE=org.apache.solr.handler.admin
COMMON=(:solr:core:test --rerun --no-build-cache --console=plain --max-workers=2
        -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC24061)
./gradlew "${COMMON[@]}" --tests "$TEST_PACKAGE.RewriteBatchWitnessTest" \
  --tests "$TEST_PACKAGE.RealCloudRewriteOverlapTest" --dry-run
```

```bash
./gradlew "${COMMON[@]}" --tests "$TEST_PACKAGE.RewriteBatchWitnessTest" 2>&1 | tee "$EVIDENCE/classifier.log"
cp "solr/core/build/test-results/test/TEST-$TEST_PACKAGE.RewriteBatchWitnessTest.xml" "$EVIDENCE/"
SOLR_REAL_CLOUD_BACKUP="$PWD/solr/core/build/real-cloud-backup" \
  ./gradlew --no-daemon "${COMMON[@]}" --tests "$TEST_PACKAGE.RealCloudRewriteOverlapTest" \
  2>&1 | tee "$EVIDENCE/real.log"
cp "solr/core/build/test-results/test/TEST-$TEST_PACKAGE.RealCloudRewriteOverlapTest.xml" "$EVIDENCE/"
python3 - "$EVIDENCE" <<'PY'
from pathlib import Path
import sys
from xml.etree import ElementTree
for name, count in (("RewriteBatchWitnessTest", 2), ("RealCloudRewriteOverlapTest", 2)):
    cls = "org.apache.solr.handler.admin." + name
    xml = ElementTree.parse(Path(sys.argv[1]) / ("TEST-" + cls + ".xml")).getroot()
    assert xml.get("name") == cls and len(xml.findall("testcase")) == count
    assert all(int(xml.get(k, "0")) == 0 for k in ("failures", "errors", "skipped"))
PY
./gradlew :solr:core:spotlessJavaCheck --console=plain
git diff --exit-code
test -z "$(git status --porcelain)"
```

The Cloud test is opt-in and skips if the environment variable is absent.
For this proof, require both classifier cases and both Cloud tests with zero
skips. Preserve fresh XML and full logs even on failure. Repeat in each
command mode when both are claimed, setting
`-Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=true` or `false` and keeping
each run's evidence separate. Also run the existing upgrade regression
suites, tidy with a clean diff and root check excluding tests on the same
head.

## Interpret the evidence

The writer sends 23 version-conditional marker changes to distinct old
documents and one conditional delete, requiring reported RF 2. A second
node observes the submitted V2 command twice at completion. Both local
searchers must contain all 149,999 expected IDs with the right stored
values, no deleted ID and matching versions. The upgraded copies must have
no eligible old segments. Check the original policy on each writer except
for the injected restoration failure, which must report failed cleanup.
The separate uncertain-child test requires deferred cleanup.

The leader trace expects one ordered pass over an entirely live Solr 9
index. It records returned re-add attempts and batch closes in two fixed
arrays (2.4 MB for this corpus). A returned attempt can be a dropped
version conflict. For movement the entire write must fit in one batch,
with a returned attempt inside the write and another after acknowledgement.
The pause alone establishes containment. For provenance the exact ID and
version must be live in a genuine 9.x segment in the pass reader, the
conditional write must succeed, and an earlier ordinal must still return
after acknowledgement. This inference depends on the isolated writer,
stable leader and protection from merges in this fixture.

Require at least one write meeting both criteria in the unpaused arm.
The `U6` log records joint counts and relative nanosecond samples when
INFO is enabled. A missing observer signal or no matching interval is
inconclusive and fails the opt-in proof. Investigate infrastructure,
assertion and timing failures separately. Success cannot establish
continuous CPU activity, sustained throughput, host-loss durability,
safe replay, or ownership recovery after a coordinator crash.
