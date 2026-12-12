# Review: PR 5450 rolling-restart test

Reviewed 2026-12-12. **The current head fails the required Gradle check in its new test source.** The test also has deliberate fidelity and verification limits discussed below. [PR](https://github.com/apache/solr/pull/5450), open, head `fd98fe7ad538e360e7660606a3895c8b78206433`; base `26fa20dff92d650b9fbf992d024f52286e8be388`; merge base `51bb3a6ed782fba09c1430992296cb6014943f7f`.

## CI failure in changed file

The [Gradle precommit job](https://github.com/apache/solr/actions/runs/47547850830/job/145760453973) fails `:solr:core:validateLogCalls` with four violations in the new [TestGracefulJettyRollingRestart](https://github.com/apache/solr/blob/fd98fe7ad538e360e7660606a3895c8b78206433/solr/core/src/test/org/apache/solr/cloud/TestGracefulJettyRollingRestart.java), lines 120, 122, 124 and 137. The validator reports method calls in logging arguments needing the project's guarded/parameterized form. The failure is in the proposed file, not a merely pending check. Adjust the calls according to the validator and rerun the check. I did not run Gradle here.

## Test premise and coverage

The test starts a real mini cloud cluster with graceful shutdown enabled, generates parallel CloudSolrClient queries while bouncing nodes sequentially, waits for recovery, and records exceptions, nonzero status and partial results. The author explicitly says the test currently passes only sporadically and asks whether to fix the underlying client behavior first or defer/disable it. The class is `@Nightly`, so successful ordinary core CI does not by itself establish this test passed. It should not be merged as a reliable signal until that known instability and the failed check are addressed.

The existing [review comment](https://github.com/apache/solr/pull/5450#discussion_r4820587267) already notes that fast queries may not exercise a request held across shutdown; do not duplicate it. In addition, the test verifies response status and partial-results flag but does not verify returned hits against the committed fixture. For the selected ID or field query at least one document is expected, and `*:*‌` has a known total; a complete-looking empty or wrong response would pass. Whether to add those content assertions depends on whether the intended scope includes result correctness in addition to exceptions/retries. This is a test-coverage observation, not evidence of a client defect.

`isPartial` also treats the `partialResults=omitted` marker as false; the default test requests do not explicitly disallow partial results, so I have not established that marker is reachable in this fixture. An existing complete-results helper distinguishes it if that configuration is added.

## Verification and limits

The author has not claimed a stable passing run; the listed regular core jobs are green but do not prove this nightly test. No tests, compilation or formatting were run for this review. No upstream review or comment was posted.
