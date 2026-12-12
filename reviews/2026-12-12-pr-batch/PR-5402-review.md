# Review: PR 5402 commitWithin and auto-commit deadlines

Reviewed 2026-12-12. **The proposed ordering matches the documented maxTime contract; the failing cloud CI needs investigation.** [PR](https://github.com/apache/solr/pull/5402), open, head `7492b090beb61809d52340d86a174f3dca3ae734`; base and merge base `bc28980b61ea4b7c89b1b9ab3db5c65e8e5d0e6e`.

## Premise and code

[CommitTracker](https://github.com/apache/solr/blob/7492b090beb61809d52340d86a174f3dca3ae734/solr/core/src/java/org/apache/solr/update/CommitTracker.java) now chooses the smaller positive `commitWithin` and tracker `maxTime`, preserving either when the other is disabled. The scheduler still keeps an already earlier pending commit. Previously a first update with a long positive commitWithin could choose that longer delay even when maxTime was configured shorter. The [reference guide](https://github.com/apache/solr/blob/7492b090beb61809d52340d86a174f3dca3ae734/solr/solr-ref-guide/modules/configuration-guide/pages/commits-transaction-logs.adoc) describes maxTime relative to the oldest uncommitted update, supporting the proposed behavior.

[DirectUpdateHandler2](https://github.com/apache/solr/blob/7492b090beb61809d52340d86a174f3dca3ae734/solr/core/src/java/org/apache/solr/update/DirectUpdateHandler2.java) routes commitWithin to the soft tracker by default, or to the hard tracker when configured and for TLOG cores. Both tracker types can therefore be affected. Deletes also schedule tracker deadlines separately in that caller, so they are not simply equivalent to the first-add case.

The earlier code is not a recent accidental change: blame traces the selection to the [2011 auto/soft commit tracker introduction](https://github.com/apache/solr/commit/b5be90974b28e59d6ee59b6cbfd24f68c7fc79f6), and the [2012 delete-query change](https://github.com/apache/solr/commit/d0e4e731d9bec9d12781d6f2fa17286af7513866) extracted the existing expression into a shared helper. Those commit summaries do not establish why commitWithin was given precedence. A caller could have relied on the longer effective interval to reduce commit work; the existing discussion raises that tradeoff. The documented deadline weighs in favor of the PR, but production reliance is unknown.

The new test sets the hard tracker maxTime to 100 ms, commitWithin to an hour, and waits up to 10 seconds for the tracker count to rise. The count increments just before the commit call, so it is evidence of scheduling, not proof of a completed durable commit. The test does not separately cover the soft tracker, shorter commitWithin, disabled maxTime, or a live TLOG replica. Those are coverage limits; the small selection expression and shared tracker path make them insufficient by themselves to establish a separate bug.

## CI and verification

The [cloud core job](https://github.com/apache/solr/actions/runs/46057368084/job/145739611655) failed `RecoveryAfterSoftCommitTest.test`: a request encountered an IOException/closed channel after the test created a network partition. The log summary reports 604 tests, one failed, 94 skipped. Since the change affects commit scheduling and the failing suite concerns recovery, its relationship to the change is **unknown**, not safely dismissible as unrelated; compare a matched base/head run or examine prior failures on a Linux host. The other listed core jobs, Gradle check and changelog check reported success.

No tests, compilation or formatting were run for this review on Windows; the PR's test outcomes and fail-before result were not independently reproduced. No upstream comment or approval was posted.
