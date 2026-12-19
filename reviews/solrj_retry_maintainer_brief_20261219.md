# When can SolrJ repeat a split update?

**Review brief · 19 December 2026 · AI-assisted · Proposal under test**

A client sends one increment to each of two shards. Shard A applies its
increment. Shard B fails before sending. A retry of the original batch can
return success with A at 2 and B at 1. The caller sees success and has
no reason to check for the extra increment.

**Proposed rule.** Before repeating the entire update, account for every
route that might have run. Evidence that B was never sent only settles B.
Keep endpoint failover available when it is safe. If A may have run, return
the failure and preserve the causes. The caller needs to reconcile partial
work before resubmitting.

**Recommendation.** Keep the PR on hold. The controlled duplicate is a
reason to fix the replay decision. The stale-route failures are a reason to
revise the current implementation. Review the cache change separately on
its own evidence before deciding whether to include it.

## Evidence a reviewer can check in two minutes

| Observation | What it supports | Limit |
| --- | --- | --- |
| The [sequential](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L3086-L3097) and [parallel](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L1001-L1012) baselines returned success with A=2 and B=1. | The original retry can repeat a completed write. | Real increments, controlled B failure at the load balancer, one endpoint per route. No estimate of production frequency. |
| [Removing the sequential check](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/mutation.log#L549-L560) brought back A=2 and caller success. | The counter assertion detects that specific mistake. | This mutation used an earlier build. It says nothing about other guards. |
| [r6 route traces](https://github.com/nick-boss-tech/solr/blob/0c7c09a1bb47068cccf2c15be05be1b2d40a3532/traces/ROUTE_OBSERVATION.txt) show A=1, B=0 and an error for partial failure. | The guard prevented a duplicate in those runs. | B remained incomplete. Neither rollback nor automatic repair occurred. |
| The [paired TLS run](https://github.com/nick-boss-tech/solr/blob/acf6a10799cfbb735b82eef4e9e0c7c40abb2bf2/records/receipt/solrj-taskmgmt-404-paired-linux-r7-20261219-receipt.json) failed five of nine setups on r6. Its parent passed all nine. | The guard also blocked useful recovery after collection recreation. | The original full check had [15 reported failures](solrj_r6_gate_receipt_review_20261219.md). Only this group has the paired diagnosis. |

## Why the two upstream tests matter

[PR 5098](https://github.com/apache/solr/pull/5098) steered post-cut writes to leaders so a recovery
test could reach its assertions. [David Smiley's objection](https://github.com/apache/solr/pull/5098#issuecomment-7776975230)
was that random selection can expose real client failures. The direct
routing fixture here chooses leaders to isolate a batch decision. It cannot
replace a test that actually selects a down replica. Our separate
[refusal and response-loss controls](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/core/src/test/org/apache/solr/cloud/ReplicaFailoverSafetyTest.java#L88-L234)
exercise real connections. The [healthy random case](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/core/src/test/org/apache/solr/cloud/ReplicaFailoverSafetyTest.java#L236-L274)
still leaves that particular gap open.

[PR 5519](https://github.com/apache/solr/pull/5519) adjusts a count of background state reads after
three mocked failures on a one-document update. A scheduler can change
the read count. It cannot justify counting two applied increments as one.
Keep the randomized test and the direct counter assertions. The
[cache review](solrj_retry_cache_review_20261219.md) explains when to challenge an assertion and
when to challenge the production code.

## Questions likely to decide the review

**Would a blanket ban on split retries be simpler?**

It would also reject a [first unsent route](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L127-L141)
before any other work starts, or a [parallel batch where every route is
known unsent](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L161-L172). The r6
[core](https://github.com/nick-boss-tech/solr/blob/a1683db3991d3e6579314e2b74a2dd4bcdd3dcc6/records/receipt/solrj-cloud-pr-core-tests-linux-r6-20261219-receipt.json)
and [SolrJ](https://github.com/nick-boss-tech/solr/blob/2de597c757cd71328f595a42005f1e473f200c1d/records/receipt/solrj-cloud-pr-solrj-tests-linux-r6-20261219-receipt.json)
suites passed those controls. The first uses real writes with an injected
failure. The second uses a mock. With several eligible endpoints the
[current check](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L257-L280) declines batch replay because
the last error may omit an earlier attempt. That can cost availability
even if only one endpoint was tried. Evidence about the full attempt
history could justify relaxing this restriction.

**Does this fix the HTTP/2 disconnect that prompted the investigation?**

No. [Saric's experiment](https://github.com/apache/solr/pull/5098#issuecomment-7833242264) found
33 unmarked failures in 200 immediate closes, with the second document
absent in those 33. The same exception class cannot certify the outcome
of every write. The Cloud change addresses a different decision that still
exists even with perfect information about B. Keep the disconnect
reproducer and the request-commit investigation open.

**How much is already covered by PR 4829?**

[Chan Chan's draft](https://github.com/apache/solr/pull/4829) addresses transport classification
and explicitly recognizes partial shard success. Its [503 test](https://github.com/apache/solr/blob/84ebe75e482516bfda9ef4a39fa09340e79086fe/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L188-L227)
injects a route exception and counts calls. Our distinct question is what
happens to an already applied A when B really was unsent. The
[draft's replay predicate](https://github.com/apache/solr/blob/84ebe75e482516bfda9ef4a39fa09340e79086fe/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L709-L720)
checks the exception. Our [route checks](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L433-L455)
also consult completed responses and the set of submitted routes. Run
identical counter cases on a common base before claiming an implementation
gap in that draft. If it already meets the same safety and recovery criteria,
offer the tests and remove redundant production code.

**Why decline a 404 or the very first 503?**

In an earlier [404 case](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L1134), B's repeated rejection
drove A to 6. A generic response cannot tell the client the full history
of both shards. The [new dual-404 case](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L179-L199)
deliberately replaces both responses after writes apply. Its Linux result
is pending. It challenges even the narrower rule that matching 404s
authorize replay.

The availability cost is real. [PR 5315](https://github.com/apache/solr/pull/5315) deliberately
widened shutdown recovery. An [earlier HTTP/1.1 fixture](https://github.com/nick-boss-tech/solr/blob/03673d931876d22def75f211ef96316b0cea52c4/recovery-20261218/shutdown503r5.xml#L4-L21)
observed a split request returning an error with neither counter changed.
The baseline timed out during teardown. Ask maintainers whether they
accept that outcome or want recovery limited to routes proven untouched.

**Why add a cache method to a retry fix?**

The [r8 prototype](solrj_stale_404_decision_20261219.md#the-r8-experiment)
tests whether an observed change can prevent the stale send in the first
place. Its new public method affects shared cache behavior. A missed
notification, a later change or another provider can still defeat that
approach. Keep it only if the comparison demonstrates a benefit and the
[outage behavior](solrj_retry_cache_review_20261219.md#the-fallback-decision) survives review.

## Maintainer choices

| Choice | Benefit | Cost or condition |
| --- | --- | --- |
| Keep current upstream replay | Recovers more transient failures without caller intervention. | Accepts the demonstrated duplicate in the controlled split case. |
| Stop an ambiguous split batch and avoid known old routes | Protects A in the tested failure cases. May preserve some availability before dispatch. | The caller can receive partial failure. The cache proposal has a wider scope and needs Linux evidence. |
| Recover only a provably untouched route | Could finish B without repeating A. | Must reconstruct B safely after rerouting, handle concurrent updates and define later commit and delete-by-query behavior. No implementation has earned this claim. |

A decision to support a new [request policy](https://issues.apache.org/jira/browse/SOLR-18341)
would still need to settle partial completion. Do not promise exactly-once
execution. Seek [SolrCloud review](https://github.com/apache/solr/pull/5098#issuecomment-7777234927)
of the recovery cost and the [remaining race cases](solrj_retry_races_proof_matrix_20261219.md)
before submission.
