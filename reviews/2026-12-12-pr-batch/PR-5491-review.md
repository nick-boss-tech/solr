# Review: PR 5491 test cleanup and timeout

Reviewed 2026-12-12. Verdict: **cleanup is useful; the proposed explanation and timeout remedy for the reported failure are not established.** Investigate the failing state before presenting the longer wait as a confirmed fix. This is a source review, not a reproduced failure.

| Revision and state | Value |
| --- | --- |
| PR | https://github.com/apache/solr/pull/5491, open draft |
| Head | `e5a3f0683958299a8688ac2d0bd2821a83816798` |
| Base at capture | `83cce6688542a23d2a29a2d5bce0e5208108df32` |
| Merge base | `59b8570c3c312de0ce55dc622813aacd4f0559de` |
| Diff | One test file; 31 additions, 33 deletions |
| Discussion | Maintainer asked about analytics; Nick cited a 10.100s failure and retry. No reviews or inline comments at capture. |

## Finding: the reported failing assertion may not be a propagation timeout

The [PR body](https://github.com/apache/solr/pull/5491) identifies the failing assertion as the first wait after the **second** `ensureHighestTerms` call: `leaderTerms.canBecomeLeader("leader")`. See [test at head](https://github.com/apache/solr/blob/e5a3f0683958299a8688ac2d0bd2821a83816798/solr/core/src/test/org/apache/solr/cloud/ZkShardTermsTest.java#L368-L375).

The same `leaderTerms` object performs that call. On an actual successful ZooKeeper write, [saveTerms installs the new terms on that object before returning](https://github.com/apache/solr/blob/e5a3f0683958299a8688ac2d0bd2821a83816798/solr/core/src/java/org/apache/solr/cloud/ZkShardTerms.java#L352-L359); the leader's post-call check therefore does not normally need to await a watcher to see **that successful write**. Conversely, [mutate can return when the action returns null](https://github.com/apache/solr/blob/e5a3f0683958299a8688ac2d0bd2821a83816798/solr/core/src/java/org/apache/solr/cloud/ZkShardTerms.java#L298-L309), and [setHighestTerms can return null based on the currently visible terms](https://github.com/apache/solr/blob/e5a3f0683958299a8688ac2d0bd2821a83816798/solr/core/src/java/org/apache/solr/cloud/ShardTerms.java). A stale or unexpected state, no-op or another race is a possibility, not an established diagnosis.

The prior 10.100-second duration establishes that the old polling deadline expired; it does not show that the intended state would have arrived between 10 and 30 seconds. A larger budget could still help other waits which read separate instances or a delayed unrelated update. It also prolongs failures of all callers of this shared helper. The current evidence does not distinguish those possibilities for the reported assertion.

**Recommendation:** inspect the original failing log, term versions and values around both calls; determine whether the second operation wrote or was a no-op, and whether an update could later make the failed condition true. Reproduce or use targeted instrumentation on a Linux gate if practicable. Until then, describe the timeout as a mitigation of uncertain effectiveness, not a confirmed fix. The PR's explicit admission that the underlying delay is uninvestigated is valuable; the stronger wording in the [follow-up](https://github.com/apache/solr/pull/5491#issuecomment-7630167537) should be reassessed if the diagnosis changes.

## Code, fit and maintenance

Try-with-resources closes all successfully constructed objects on an assertion failure, and Java closes remaining resources even if one close throws. It preserves the test assertions and is already used elsewhere in this class. Closing in reverse order differs from the original manual order; the inspected `close()` clears each instance's own listeners and tracker state, so no order-dependent defect was identified. The change does not address cleanup in other manually closed tests, as the PR says. No production code or public API changes.

## Verification and limits

No tests, compilation or formatting were run for this review on Windows. The PR body reports 10 tests passing plus tidy and spotlessJavaCheck at the change, and passing baseline runs; the underlying gate receipt and raw results were not independently verified here. These passing runs do not reproduce the intermittent failure. At collection, two SonarCloud checks were successful; workflow runs awaiting approval reported `action_required`, not a failure or passing runtime proof. The original CI failure log and Develocity data were not independently inspected; the assertion location and duration above are based on the PR's description and discussion.

No GitHub comment, approval or code change was made. Recheck the live head and discussion before any follow-up.
