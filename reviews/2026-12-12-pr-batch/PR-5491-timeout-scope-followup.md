# Follow-up review: shard term timeout scope

PR: https://github.com/apache/solr/pull/5491
Reviewed head: e5a3f0683958299a8688ac2d0bd2821a83816798
Earlier review: https://github.com/nick-boss-tech/solr/blob/f7498a884d1d9ad152244546bc41142a7f1d9cba/reviews/2026-12-12-pr-batch/PR-5491-review.md

## Scope decision

The private waitFor helper is used by testParticipationOfReplicas, testRegisterTerm, testCoreTermWatcher, testReplicaCanBecomeLeader, testSetTermEqualsToLeader and testSetHighestTerms. The change widens every call to 30 seconds; waits return early once their predicate matches. The PR body already discloses that scope, but does not solicit a decision about it. The shared budget benefits other slow propagation waits, at the cost of an extra 20 seconds before a given genuinely failing wait aborts and weaker sensitivity to delays between 10 and 30 seconds. No evidence establishes that these other tests require the increase.

testRegisterTerm also has a separate 10-second polling loop for both instances' term maps to converge. It is not changed by the shared-helper timeout, even though it checks a related watcher behavior. Consider consistent eventual-propagation budgets only if maintainers want that; no evidence establishes that loop is flaky. The separate 10-second loop in testRaceConditionOnUpdates is a fixed-duration exercise rather than a timeout waiting for eventual success, so it is not automatically a candidate for widening.

Suggested one-sentence PR discussion draft, not posted:

> The shared helper now allows 30 seconds across several tests, while `testRegisterTerm` still has a separate 10-second wait for both watchers to converge; would you prefer a consistent budget for those propagation checks, or keep the broader increase limited to the shared helper for now?

## Prioritization and evidence

The earlier review found a more fundamental uncertainty: the reported failing predicate reads the same leaderTerms instance that calls ensureHighestTerms. A successful write normally installs its terms on that instance before returning; the call can also be a no-op. The 10.100-second failure shows the original deadline expired but not that the desired state would arrive within 30 seconds. This is not proof of the failure's root cause. Favor investigation over describing the longer timeout as a confirmed fix; cleanup independently handles the observed failure-path leak.

On board snapshot 0f0fd13236b31addf4328463ba96e6ab4a907f74, the existing review-shard-term-timeout-linux-r1 investigation was claimed by vm5, with a heartbeat saying the unmodified seed run passed and an instrumented rerun was in progress; no final receipt or report was present at that snapshot. A passing control alone does not establish the cause or effectiveness of the timeout.

The PR body already notes that five other tests use manual cleanup; they can be converted in this PR or separately, but this is not evidence that the current cleanup change is defective. The public reply's claim that analytics confirm the fix is stronger than the evidence and should be reconsidered when the investigation results are available.

No tests or formatting were run in this follow-up, and no upstream comment or code change was made. Two SonarCloud checks were passing on the PR; those are not runtime proof.
