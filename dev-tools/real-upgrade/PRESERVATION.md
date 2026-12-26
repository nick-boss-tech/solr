# Does an index upgrade preserve stored copy-field sequences?

This diagnostic uses the writable 6D implementation and an independent
[Solr 9 generator](https://github.com/nick-boss-tech/solr/blob/bf99dd2d5583fdb53e089b14291755ff722f2c5c/dev-tools/real-upgrade/CLOUD.md#four-document-preservation-input).
It never writes to the accepted [overlap fixture](CLOUD-OVERLAP.md).
No production change or runtime verdict is included.

Each full add supplies an ID and two multivalued string fields. Both have
DocValues. Only `twin` is stored. Each feeds its own stored, multivalued
copy destination with DocValues disabled. Neither destination is supplied.

| ID | Original input and both stored copies at ingest | Source read through DocValues |
| --- | --- | --- |
| both | z, a, z | a, z |
| order | z, a | a, z |
| repeat | a, a, z | a, z |
| sorted | a, z | a, z |

The generator reads the four documents before backup. The Cloud test restores
two collections with two NRT replicas each. One stays untouched. In the other,
a test observer temporarily wraps the leader's logging processor and records
each reconstructed add before distribution. It delegates to the original chain
and restores the factory in a finally block. No concurrent client edits run.
A returned add alone cannot establish a rewrite. Require old segment membership,
the original conditional version on each add, new versions on both replicas and
live documents in current segments after commit and searcher reopen.

## Linux gate inputs

Use an authorized, unprivileged Linux host with an isolated clean checkout
for each revision, the host execution lock, a usable Gradle cache, JDK 21,
Python 3 with `tarfile.data_filter`, Git, lsof, a private absolute temp area
and loopback only. Keep normal test security enabled. Follow the generator's
port, disk, process and shutdown checks. Obtain the Apache Solr 9.11.0 slim
archive in advance. The generator checks its pinned SHA-512. No running Solr,
external cluster, Solr 10 distribution archive or existing backup is needed.

Run from the consumer checkout. Set `EXPECTED_HEAD` from the gate,
`PRODUCER` to the separate clean generator checkout, `SOLR9_ARCHIVE` to the
local archive, `FIXTURE` to a nonexistent direct child of /tmp and `EVIDENCE`
to a fresh private path outside both trees. All paths must be absolute.
Capture command, UTC times, actual exit and output for every leg. Stop on any
setup error. Never reuse an existing staging directory.

```bash
set -euo pipefail
umask 077
test "$(git rev-parse HEAD)" = "$EXPECTED_HEAD"
test "$(git -C "$PRODUCER" rev-parse HEAD)" = "bf99dd2d5583fdb53e089b14291755ff722f2c5c"
test -z "$(git status --porcelain)"
test -z "$(git -C "$PRODUCER" status --porcelain)"
mkdir "$EVIDENCE"
./gradlew :solr:core:validateSourcePatterns :solr:core:spotlessJavaCheck --console=plain
./gradlew tidy --console=plain
test -z "$(git status --porcelain)"
python3 -B "$PRODUCER/dev-tools/real-upgrade/cloud-fixture.py" preservation \
  --root "$FIXTURE" --solr9 "$SOLR9_ARCHIVE" | tee "$EVIDENCE/producer.log"
```

Verify that the producer and watchdog stopped and the original inputs and
observed values in `ingest.json` match the table. Preserve the printed
provenance separately. Set `MANIFEST_SHA256` from the captured producer output.
Check the file against that digest before staging. The consumer pins the
producer revision, schema, config, inputs and ingest readback, checks the
backup inventory against the manifest and verifies the staged bytes.

```bash
test "$(sha256sum "$FIXTURE/backup-manifest.json" | cut -d' ' -f1)" = "$MANIFEST_SHA256"
python3 -B dev-tools/real-upgrade/stage-cloud-backup.py "$FIXTURE" \
  --preservation --manifest-sha256 "$MANIFEST_SHA256"
export SOLR_PRESERVATION_BACKUP="$PWD/solr/core/build/preservation-backup"
CLASS=org.apache.solr.handler.admin.RealCloudCopyFieldPreservationTest
COMMON=(--no-daemon :solr:core:test --rerun --no-build-cache --console=plain
        --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC26006
        --tests "$CLASS.testStoredCopiesAfterUpgrade")
```

Run the two commands **individually**. Save the console log and fresh
`solr/core/build/test-results/test/TEST-$CLASS.xml` for each mode before
continuing. Preserve the nonzero exit on a predicted failure. Continue to
the second mode only after a verified pass or the precise diagnostic failure
below. Run the final root check separately after both conclusive legs.

```bash
./gradlew "${COMMON[@]}" -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=true
```

```bash
./gradlew "${COMMON[@]}" -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=false
```

```bash
./gradlew check -x test --console=plain
test "$(git rev-parse HEAD)" = "$EXPECTED_HEAD"
test -z "$(git status --porcelain)"
```

## Decision

Require one executed method per mode, zero skips and no unrelated failures.
Check the actual `U6 validated distributed=` marker (false, then true), four
reconstructed IDs with both copy targets absent, and 32 stored rows plus
32 local API rows per mode. Require both replicas to agree. The original
lists must survive on both restores before upgrade, on the untouched restore
afterwards and on every stored twin and twin copy. The sorted case must stay
unchanged everywhere.

* The predicted sole assertion is `Stored copy changed after upgrade:` with
  both, order and repeat ending at [a, z]. Preserve exact observed changes.
  Agreement in both modes supports a restriction or preservation discussion.
  It does not establish a contract or authorize a fix.
* A clean pass on both exercised paths closes this particular comparison.
* Other assertions, different changes, missing rows, a failed control or
  disagreement between modes need investigation. Do not retry in place.
  Archive sanitized observations and checksums with both heads and exclusions.

Only simple StrField inputs participate. Generated poly-field components,
atomic updates, concurrent edits, performance, replay and coordinator loss
are outside this comparison. Do not infer that re-adding a stored destination
is safe. A copy rule could generate it a second time.
