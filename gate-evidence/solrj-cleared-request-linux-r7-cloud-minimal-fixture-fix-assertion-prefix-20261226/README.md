# SolrJ J1 gate — R7, cloud-minimal fixture, corrected assertion verifier

**Job:** `solrj-cleared-request-linux-r7-cloud-minimal-fixture-fix-assertion-prefix-20261226`  
**Source:** [`nick-boss-tech/solr` branch `solrj-cleared-request-regression-cloud-minimal-fixture-fix-20261226`](https://github.com/nick-boss-tech/solr/tree/solrj-cleared-request-regression-cloud-minimal-fixture-fix-20261226)  
**Head:** [`84f5d2326a9901ebbacc1e3c691f76dcdd79e378`](https://github.com/nick-boss-tech/solr/commit/84f5d2326a9901ebbacc1e3c691f76dcdd79e378), sole parent `54a4b61532db66936f30349cf62fdb6fe985c31a`  
**Evidence branch:** `solrj-cleared-request-linux-r7-cloud-minimal-fixture-fix-assertion-prefix-evidence-20261226`

## Outcome

R7 completed all four recorded commands. Formatting and `testClearControls` passed. `testIteratorAfterClear` ran with both seeds, `DEC25C01` and `DEC25C02`; each run emitted all 12 `DELIVERY` rows and reproduced the same expected final `java.lang.AssertionError`: the successful JavaBin reuse update omitted the new iterator ID after `clear()` for HTTP, CLOUD_GENERAL, and CLOUD_ROUTING.

The verifier change was limited to stripping one leading literal `java.lang.AssertionError: ` before comparing the exact expected message. It kept the failure type, counts, exit code, all 12 row invariants, and the three expected negative IDs strict. A pre-run static check against R6’s saved XML accepted the standard prefix and rejected an unrelated prefix. Independent read-only checks of both R7 XML files and row JSON confirmed the exact message and all row invariants.

**Conclusion:** the delivery omission is reproducible at this source head with both seeds; it is not fixed. R7 changed no test source and made no source-branch commit. R5 and R6 remain preserved as inconclusive records.

## Commands and results

1. `:solr:core:spotlessJavaCheck` — passed, exit 0.
2. `testClearControls` with seed `DEC25C01` — passed, one test, zero failures/errors/skips, four valid `PRIOR` rows.
3. `testIteratorAfterClear` with seed `DEC25C01` — one expected omission assertion failure, zero errors/skips; all 12 `DELIVERY` rows validated.
4. `testIteratorAfterClear` with seed `DEC25C02` — same expected omission assertion failure, zero errors/skips; all 12 `DELIVERY` rows validated.

All four commands completed; no leg was retried and no command was unrun. Each delivery XML contains one executed test and the exact expected failure message after the one-prefix normalization.

## Execution controls

The run used Linux, JDK 21.0.12.1, and Gradle 9.7.0 with the clean exact-head worktree and unchanged test-file blob `6fe68537fb770ec5d530cb1242d38f84746ab07b`. Both required host locks were held from `06:24:52Z` through `06:29:44Z`. Preflight found no competing Gradle process or actual shared-cache lock owner. Postflight found no Gradle process or cache-lock owner and confirmed the source worktree remained clean. The 10% free-inode stop floor was honored; postflight free inodes were 13.29%. Docker was not used.

Antora site-build and dependent link-check tasks were excluded. Root check and tidy are outside this J1 gate.

## Record note

The four per-leg heartbeat notes inherited an R6 label from the reused runner; their job IDs, timestamps, leases, and gate results refer to R7. Those historical records are preserved unchanged. A finalization heartbeat with the accurate R7 note was posted before release; `meta/heartbeat-note-correction.json` records the discrepancy and correction.

## Evidence contents

- `run-state.json` — exact command results, classifications, exit codes, and source head.
- `run_gate.py` and `meta/runner-verifier-only.diff` — the runner used and the verifier-only change from R6.
- `meta/preflight.json`, `meta/postflight.json`, and `meta/source-and-coordination-verification.json` — source, board, lock-owner, process, and inode checks.
- `meta/verifier-self-check.json` and `meta/independent-delivery-validation.json` — saved-artifact validation; neither ran Gradle or tests.
- `logs/`, `xml/`, and `rows/` — all four command logs, fresh test XML, and validated controls/delivery observations.
- `heartbeats/` and `board-records/` — R7 claim heartbeats and the posted assignment, gate, and claim.
- `SHA256SUMS` and `evidence.tar.gz.sha256` — file and archive digests.
