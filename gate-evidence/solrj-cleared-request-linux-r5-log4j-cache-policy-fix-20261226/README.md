# SolrJ J1 gate — r5 Log4j cache-policy fix

**Job:** `solrj-cleared-request-linux-r5-log4j-cache-policy-fix-20261226`  
**Source:** `nick-boss-tech/solr`, branch `solrj-cleared-request-regression-log4j-cache-policy-fix`  
**Head:** `54a4b61532db66936f30349cf62fdb6fe985c31a` (parent `cd7dd7608925088642bedb7d1c8979a00ee67d41`)

## Outcome

R5 is **inconclusive**. Formatting passed. The `testClearControls` leg passed with one testcase, zero failures/errors/skips, and all four `PRIOR` rows, including the valid `application/xml; charset=UTF-8` writer value. `ErrorLogMuter` initialized under Log4j Core; the earlier `SimpleLoggerContext` cast failure did not recur.

The first delivery leg, `testIteratorAfterClear` with seed `DEC25C01`, exited 1 with one actual test failure. The server rejected `HTTP-JavaBinRequestWriter-fresh` as a numeric `id` while building `LongPointField`; the test's shared `TEST_COLL1_CONF()` schema copies `id` into numeric fields. The test failed before emitting any `DELIVERY` rows. The runner recorded `expected 12 DELIVERY rows; found 0`, stopped at this first unexpected result, and left seed `DEC25C02` unrun. This attempt therefore provides no validated delivery result or regression conclusion. No leg was retried.

## Execution controls

The run used Linux, JDK 21.0.12.1, and Gradle 9.7.0. It ran at the exact published source head with a clean worktree and no source edits. Both required host locks were held for the run. The shared Gradle cache lock-owner inspection after cleanup found no owners, and no Gradle processes remained. The 15% free-inode stop threshold was loaded; free inodes were 17.4% after leg 3, so no inode stop occurred. Docker was not used.

Antora site-build and dependent link-check tasks were excluded. Root check and tidy are outside this J1 gate.

## Evidence

- `run-state.json` — executed classifications, commands, and the unrun fourth leg
- `run_gate.py` — exact r5 runner, including the corrected content-type-aware `PRIOR` parser
- `meta/preflight.json` and `meta/postflight.json` — source, lock, process, cache, and inode checks
- `logs/`, `xml/`, and `rows/` — complete logs/XML for executed legs and validated `PRIOR` observations
- `heartbeats/` and `board-records/` — assignment, gate, claim, and heartbeat records
- `SHA256SUMS` — per-file digests; `evidence.tar.gz.sha256` — archive digest

The r2–r4 records remain unchanged. The Log4j provider-discovery fix is confirmed by the passing controls leg, but this r5 result does not establish that the cleared-request delivery regression is fixed.