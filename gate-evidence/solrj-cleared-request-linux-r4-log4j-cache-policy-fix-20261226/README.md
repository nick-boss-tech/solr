# SolrJ J1 gate — r4 Log4j cache-policy fix

**Job:** `solrj-cleared-request-linux-r4-log4j-cache-policy-fix-20261226`  
**Source:** `nick-boss-tech/solr`, branch `solrj-cleared-request-regression-log4j-cache-policy-fix`  
**Head:** `54a4b61532db66936f30349cf62fdb6fe985c31a` (parent `cd7dd7608925088642bedb7d1c8979a00ee67d41`)

## Outcome

The formatting leg passed (exit 0). The controls command also exited 0 and ran exactly `ClearedUpdateRequestTest.testClearControls`: one testcase, zero failures, errors, or skips. The test XML shows Log4j's SLF4J factory and all four expected `PRIOR` rows. The separate post-run review validates both writers with and without a cleared map, including the cleared-map JavaBin empty iterator control.

The runner stopped after that command because its `PRIOR` parser used `\S+` for the writer name and rejected the valid XML content type `application/xml; charset=UTF-8` at the semicolon. This is a runner validation defect, not a failed test. The original run-state remains unchanged and records the parser error. The delivery-seed legs 3 and 4 were not run, so this attempt provides no delivery observation or regression conclusion.

The prior `SimpleLoggerContext` to Log4j Core `LoggerContext` class-cast failure did not recur. `ErrorLogMuter` initialized, and the control test completed successfully. The r4 preflight verified that `gradle.cache.dir` is wired from `GradleUserHome/caches.toRealPath()` and that its expected value is `/workspace/gradle-home/caches`, matching the per-job cache symlink's real path; the policy grants read access only to that resolved cache subtree.

## Execution controls

The run used Linux, JDK 21.0.12.1, and Gradle 9.7.0. The exact source branch/head, sole parent, clean worktree, two-file delta, and remote branch readback are recorded in `meta/preflight.json`; `meta/postflight.json` confirms the source stayed unchanged and no Gradle process or shared-cache lock owner remained after cleanup. Both required host locks were held. Free inodes were 19.3% at preflight and 18.7% after cleanup, above the 15% stop floor. Docker was not used.

Antora site-build and dependent link-check tasks were excluded. Root check and tidy are outside this J1 gate. No source edits were made during this gate.

## Evidence files

- [`run-state.json`](run-state.json) — actual runner classifications and unrun legs
- [`run_gate.py`](run_gate.py) — exact runner used for r4
- [`meta/preflight.json`](meta/preflight.json) and [`meta/postflight.json`](meta/postflight.json)
- [`logs/leg-01-spotless-java-check.log`](logs/leg-01-spotless-java-check.log)
- [`logs/leg-02-test-clear-controls-DEC25C01.log`](logs/leg-02-test-clear-controls-DEC25C01.log)
- [`xml/leg-02-test-clear-controls-DEC25C01.xml`](xml/leg-02-test-clear-controls-DEC25C01.xml)
- [`rows/leg-02-prior-manual-review.json`](rows/leg-02-prior-manual-review.json) — supplemental content-type-aware validation of the four XML rows
- `heartbeats/` and `board-records/` — live coordination records used for this attempt

The r2 and r3 attempts remain released/inconclusive and unchanged. The Log4j runtime fix was independently reviewed and published on the source branch; this r4 gate confirms the prior test-JVM initialization blocker is cleared, but does not establish that the reported delivery regression is fixed.
