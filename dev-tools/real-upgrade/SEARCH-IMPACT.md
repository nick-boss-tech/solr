# U6b search impact after a historical rewrite

This separate diagnostic uses the writable U6 consumer and the pinned
Solr 9 producer `a55cb392dc6a74dade493649bfdf49f0f8935758` on branch
`writable-upgrade-u6b-solr9-input`. It never changes the U6 fixture or
product code. The producer supplies four source-only documents, then proves
the initial term frequencies and frequency-filter membership on indexed,
unstored targets before creating and stopping the historical backup.

The Java test restores the backup to an untouched control, a rewrite candidate
and a full-reingest control, with two NRT replicas per collection. It checks
both raw Lucene postings and independent local Solr queries for ordinary `z`
membership, exact term frequency and membership with frequency at least two.
The stored-source twin, duplicate-free ID, all original values and full
reingest are controls. The upgrade candidate must use the original command,
complete validation and cleanup, retain conditional versions on all four
reconstructed adds, and move each live document from a 9.x to a 10.x segment
with a changed version. Queries and postings are checked after commit and
searcher reopen on both replicas. All comparisons and control assertions run
before the final outcome assertion.

## Required Linux gate

Use an eligible unprivileged Linux executor, JDK 21, Python with
`tarfile.data_filter`, Git, `lsof`, isolated loopback resources and an Apache
Solr 9.11.0 slim archive whose SHA-512 the producer verifies. A fresh clean
producer and consumer checkout, separate per-job home, Gradle home and temp
root, and the approved host lock are required. No Solr 8, external cluster,
shared TEST, production changes, source edits or unreviewed reruns.

Set absolute `PRODUCER`, `SOLR9_ARCHIVE`, `FIXTURE` (a nonexistent direct child
of `/tmp`) and `EVIDENCE` (a fresh directory outside both checkouts). The gate
record supplies the consumer's full `EXPECTED_HEAD`; the producer must match
the head above. Record exact versions, commands, UTC times, exits, clean status
and both fork refs before and after. Run the following separately and stop on
any setup, integrity or unrelated failure. Save outputs and fresh XML before
another leg can overwrite them.

```bash
./gradlew :solr:core:validateSourcePatterns :solr:core:spotlessJavaCheck --console=plain
./gradlew tidy --console=plain
python3 -B "$PRODUCER/dev-tools/real-upgrade/cloud-fixture.py" search-impact --root "$FIXTURE" --solr9 "$SOLR9_ARCHIVE"
python3 -B dev-tools/real-upgrade/stage-cloud-backup.py "$FIXTURE" --search-impact --manifest-sha256 "$MANIFEST_SHA256"
```

Capture the producer output separately. Confirm its producer and watchdog are
stopped, its original input and ingest readback are correct, and its baseline
contains both frequency and filter controls. Take `MANIFEST_SHA256` from its
output and verify the backup manifest independently before staging. The stage
script checks exact producer, source corpus, schema, ingest, search baseline,
Solr archive and manifest digests and copies into a fresh staging directory.

Set `SOLR_SEARCH_IMPACT_BACKUP` to the absolute consumer checkout path
`solr/core/build/search-impact-backup`, then run each test command separately:

```bash
./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC26006 --tests org.apache.solr.handler.admin.RealCloudCopyFieldSearchImpactTest.testSearchImpactAfterUpgrade -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=true
./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC26006 --tests org.apache.solr.handler.admin.RealCloudCopyFieldSearchImpactTest.testSearchImpactAfterUpgrade -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=false
./gradlew check -x test --console=plain
```

Each mode must execute one fresh method with no skips or errors. Preserve
`U6B reconstructed`, `U6B validated`, `U6B stored-and-postings`, `U6B frequency`
and `U6B membership` lines and the fresh JUnit XML. Require actual
`distributed=false` then `distributed=true`, four unique reconstructed IDs,
original conditional versions, absent target input, completed validation and
cleanup, and the two replicas' matching data. Confirm untouched restore and
full reingest, twin and sorted controls on both nodes. A returned add alone
does not prove a rewrite.

The predicted diagnostic failure is the sole final assertion
`U6B search frequency changed after upgrade:` with `both` changing from two
to one and its `atLeastTwo` membership from true to false, with every control
intact. Preserve the nonzero exit. A fully exercised pass in both modes is a
valid agreement result. Continue from the first test only for a complete pass
or the precise predicted assertion; a missing observation, unrelated failure,
different outcome or broken control is inconclusive and stops. If the modes
disagree, report the discrepancy. Run the root check only after both modes are
conclusive. A clean result does not establish safety for other schemas, scoring,
concurrent writes, or real-world prevalence; no automatic repair follows.
