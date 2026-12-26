# SolrJ J1 gate — R6, cloud-minimal fixture, 10% inode floor

**Job:** `solrj-cleared-request-linux-r6-cloud-minimal-fixture-fix-10pct-20261226`  
**Source:** [`nick-boss-tech/solr` branch `solrj-cleared-request-regression-cloud-minimal-fixture-fix-20261226`](https://github.com/nick-boss-tech/solr/tree/solrj-cleared-request-regression-cloud-minimal-fixture-fix-20261226)  
**Head:** [`84f5d2326a9901ebbacc1e3c691f76dcdd79e378`](https://github.com/nick-boss-tech/solr/commit/84f5d2326a9901ebbacc1e3c691f76dcdd79e378), parent `54a4b61532db66936f30349cf62fdb6fe985c31a`

## Outcome

R6 is **inconclusive**. Formatting passed, and `testClearControls` passed with one test, zero failures/errors/skips, and all four `PRIOR` rows. The corrected `cloud-minimal` fixture let `testIteratorAfterClear` with seed `DEC25C01` reach and emit all 12 `DELIVERY` rows.

That seed produced the expected final assertion for JavaBin reuse on `HTTP`, `CLOUD_GENERAL`, and `CLOUD_ROUTING`: the update succeeded but the new iterator ID was omitted after `clear()`. The runner marked the leg incomplete because the JUnit failure message began with `java.lang.AssertionError: ` before the exact expected assertion text. A separate read-only validation removed only that standard prefix, then checked the exact message and all 12 row invariants; it confirmed the expected omission for this seed. The original runner classification and validation error remain preserved in `run-state.json`.

The runner stopped after leg 3. Seed `DEC25C02` was **not run**. One validated seed is not enough for a two-seed J1 conclusion, and this result does not show the delivery regression is fixed.

## Commands and results

1. `:solr:core:spotlessJavaCheck` — passed, exit 0.
2. `testClearControls` with seed `DEC25C01` — passed, one test, zero failures/errors/skips, four valid `PRIOR` rows.
3. `testIteratorAfterClear` with seed `DEC25C01` — one test, one expected omission failure, zero errors/skips; all 12 `DELIVERY` rows were independently validated after prefix normalization. The runner stopped on its exact-message comparison mismatch.
4. `testIteratorAfterClear` with seed `DEC25C02` — unrun after the stop rule.

No leg was retried within this attempt.

## Execution controls

The run used Linux, JDK 21.0.12.1, and Gradle 9.7.0 at the exact published source head with a clean worktree and no source edits. Both required host locks were held from `06:14:03Z` through `06:17:56Z`. Preflight found no competing Gradle process or actual shared-cache lock owner. Postflight found no Gradle process or cache-lock owner, and the worktree remained unchanged. The 10% free-inode stop floor was honored; postflight free inodes were 15.08%. Docker was not used.

Antora site-build and dependent link-check tasks were excluded. Root check and tidy are outside this J1 gate.

## Evidence

- `run-state.json` — exact command results, runner classification, and unrun fourth leg
- `run_gate.py` — exact runner used for R6, including the strict failure-message comparison
- `meta/preflight.json`, `meta/postflight.json` — source, lock-owner, process, and inode checks
- `meta/leg-03-independent-validation.json` — read-only review of the existing XML/logs with all 12 validated delivery rows and the prefix normalization recorded
- `logs/`, `xml/`, and `rows/` — command logs, fresh test XML, and validated control/delivery observations
- `heartbeats/` and `board-records/` — lease heartbeats and the posted assignment, gate, and claim
- `SHA256SUMS` and `evidence.tar.gz.sha256` — file and archive digests

The separate 15% setup-only R6 record was released before any gate command ran after the owner changed the fresh R6 threshold to 10%. R2–R5 remain preserved and unchanged.