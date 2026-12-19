# SolrJ retry wishlist audit

**Working assessment · 19 December 2026 · AI-assisted**

This checks the [wishlist](solrj_retry_overhaul_assignment_wishlist_20261218.md). Packages 1 through
12 cover the original plan. Packages 13 through 15 follow the failed gate.
The wishlist describes a possible retry overhaul. The current
[PR candidate](https://github.com/nick-boss-tech/solr/commit/93ae9643f4f062adf2bb50558c0016d252f44f38)
is a narrower Cloud batch-replay change. A package can be useful without being
a prerequisite for that change.

**Hold the r6 branch.** The focused tests passed, but the full check
failed. In a paired run, five of nine setups failed on r6 and none failed
on its parent. The [gate review](solrj_r6_gate_receipt_review_20261219.md)
explains what this comparison establishes.

## What to finish for this PR

| Order | Work | When to move on |
| --- | --- | --- |
| 1. Read [r8](https://github.com/nick-boss-tech/solr/blob/8e8b4b303b18288c33cb7939b4dd7977a3699352/records/gate/solrj-cloud-recreation-paired-linux-r8-20261219.json) | Check packages 13 and 14 on the control and revision. The control already has the r6 replay guard. | Require the expected stale dispatch on the control, fresh destinations on the revision, and one increment per new leader in both modes. Check all nine TLS cases. If only the watcher-controlled tests pass, investigate delivery timing. A green TLS control leaves that comparison inconclusive. |
| 2. Run [r10](https://github.com/nick-boss-tech/solr/blob/3f9b6de220df7ebb821338fd9ce2c9029fc8371b/records/gate/solrj-cloud-cache-fallback-linux-r10-20261219.json) after r8 | Test the interaction with the proposed outage fallback. Both branches combine the fallback with r8. | Compare all 26 cache cases, including the six new ones. A known replacement must stop dispatch during an outage. Usable cached state must still work. Require a fresh write to both new cores after recovery. Keep this result separate unless the fallback enters our target branch. |
| 3. Finish package 15 | Write the two real-request tests below. The existing gates do not exercise these timings. | Distinguish old destinations from duplicate writes. Capture the caller result, attempts, and direct leader values before the error and after in-flight work finishes. |
| 4. Choose the submission commit | Review the cache API and the first-route 503 cost. Keep the Cloud change separate from transport policy. | Choose a revision that fixes the stale-route regression and retains the partial-write guard. Review its actual diff. Neither diagnostic branch is ready to promote. |
| 5. Verify and prepare the PR | Finish packages 2, 3, 8 and 9 on that commit. | Compare the same tests against the base and a focused guard removal. Require fresh Linux evidence, failure triage, updated guidance and human review before claiming readiness. |

At the [board snapshot](https://github.com/nick-boss-tech/solr/tree/5af05e15909dbf23ade6c23afa3f5ab1e532a8aa/records),
vm2 had claimed r8. The r10 gate and r6 mutation were open. Neither r8
nor r10 had a receipt. Check the live board before scheduling work.

**Keep the wider work separate.** Package 1 has enough design material
for this scope. Packages 4 through 7 still need evidence or design for a
transport or request-policy change. Keep the interruption case from 7
in this PR. Reopen 10 for route-only recovery or 11 for durable operation
IDs if that becomes the goal. The [runner repair](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solrj-evidence-runner-linux-r2-20261218.json)
in 12 is independent while direct commands produce complete receipts.

The [field guide](solrj_retry_engineering_field_guide_20261219.md) maps the
behavior. The [decision playbook](solrj_retry_decision_playbook_20261219.md)
covers other possible directions.

## Status of each wishlist package

| # | Package | What we have | What remains |
| --- | --- | --- | --- |
| 1 | Design and integration | Field guide, request and writer matrix, [policy record](solrj-replay-policy-decision-r2.md), and a PR draft compare replay, stopping, and route-only recovery. The draft credits PR 4829. | Maintainers have not accepted the 503 tradeoff or a wider request policy. We have not compared the complete PR 4829 implementation with this candidate using the same tests on the same base. |
| 2 | Cloud regression and recovery controls | The assertBusy fixture was repaired. Baseline traces show A=2, B=1 and caller success. Final-head core XML has 16 routed tests and five replica tests passing. | Both mixed-route traces recorded ClosedChannelException as the primary cause. A mock cache test separately asserts both primary error codes for a stale-state case. A provider read alone does not prove the next write used a changed leader. |
| 3 | Cloud candidate | The fork branch contains the conservative guard, Javadoc, cache refresh handling and recovery controls. It exposes the first-route 503 cost. | Human review and final-head gates remain. The branch does not have a deterministic permanent regression in which normal randomized routing selects a failed replica. |
| 4 | Jetty transport signals | The repaired [protocol run](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/protocol3.log) reports nine tests successful on a separate diagnostic head. The [policy record](solrj-replay-policy-decision-r2.md) distinguishes zero bytes written from an unprocessed stream. | The archived summary lacks per-case events, XML and a canonical receipt. The synthetic peer does not establish end-to-end SolrJ failover. Sync, async and actual Jetty signal coverage remain incomplete. This PR adds no transport retry. |
| 5 | Shutdown race | A bounded fixture was prepared. An earlier six-test smoke command reported success. Separate actual Jetty 503 tests passed on a diagnostic candidate. | The immediate-close rate and onRequestCommit ordering question remain unresolved. The real-503 baseline recorded events but timed out in teardown. These are not final-head proof or universal HTTP/2 results. |
| 6 | Request and body contracts | The [policy record](solrj-replay-policy-decision-r2.md) covers materialized requests, iterators, streams, custom writers, version conditions and concurrent writers. Earlier body and intervening-write runs reported success. | Their per-case XML was not published in the recovered archive. No new public policy or body-reconstruction guarantee is in the candidate. Renew those tests if we propose such an API. |
| 7 | Budgets and concurrent work | The candidate stops whole-batch replay when a parallel wait is interrupted. A mock control checks the interrupt and outstanding routes. Existing Cloud and LB limits were inspected. | A shared deadline, retry multiplication model, and cancellation of outstanding writes are not designed or proven. They are separate from this focused patch unless its design changes. |
| 8 | Linux candidate verification | Core passed 21 tests, SolrJ passed 55, and the non-test repository check passed. The [paired receipt](https://github.com/nick-boss-tech/solr/blob/acf6a10799cfbb735b82eef4e9e0c7c40abb2bf2/records/receipt/solrj-taskmgmt-404-paired-linux-r7-20261219-receipt.json) records five candidate failures and a passing parent. | The complete check failed with 15 reported failures. A stale-route 404 regression needs resolution; the other failures remain unclassified. The [mutation](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solrj-cloud-pr-mutation-linux-r6-20261219.json) is pending. |
| 9 | Behavior and migration | The [PR draft](solrj_retry_pr_body_final_candidate_20261219.md) and Javadoc explain partial completion, caller retry risk and 503 behavior. | Match claims to the chosen commit and keep the human checkbox empty until confirmed. A release note is advisable for a change callers can see. Solr [makes it optional](https://github.com/apache/solr/blob/9bc9b0b167a336a5090169ea623ef63502762c6c/dev-docs/changelog.adoc#L124-L130) and [allows a follow-up](https://github.com/apache/solr/blob/9bc9b0b167a336a5090169ea623ef63502762c6c/dev-docs/changelog.adoc#L16-L26). |
| 10 | Route-only recovery | The [playbook](solrj_retry_decision_playbook_20261219.md) compares retrying only B with stopping the batch. | No route-only implementation has been built or proven. Develop it if maintainers select that availability objective. |
| 11 | Durable deduplication | The playbook lists identity, retention, replication and failure cases for a separate design. | No server-side prototype or exactly-once guarantee exists. This is a research option, not a prerequisite for the scoped Cloud patch. |
| 12 | Linux evidence collection | Current gates request full heads, clean checkouts, separate logs, XML, manifest and canonical receipts. UI staging includes fresh checksum verification. | The standalone runner-repair assignment remains open. Previous reports often lacked canonical receipts or per-case artifacts. One root run used extra Antora exclusions and failed the UI checksum. Direct commands are a workaround, not proof that the old runner is repaired. |
| 13 | Collection recreation | The [r8 prototype](https://github.com/nick-boss-tech/solr/commit/032badad9caf8446bcbbe0101ace0372bc626275) expires cached routes when a lazy ZooKeeper reference changes. The [r10 comparison](https://github.com/nick-boss-tech/solr/blob/3f9b6de220df7ebb821338fd9ce2c9029fc8371b/records/gate/solrj-cloud-cache-fallback-linux-r10-20261219.json) adds failed refresh, removal, interruption, renewal and recovery controls. | Check both receipts separately. Review public API cost, watch transitions, and cache hits for clients with no replacement signal. A mock dispatch trace does not establish that a server applied the update. |
| 14 | Ambiguous failures and interruption | New tests inject a 404 after each real write, swap the two primary causes in a mock, and let blocked calls finish after interruption. | Obtain the paired receipt. The last two tests observe simulated outcomes. Real interruption effects remain open. |
| 15 | Changes after route selection | The [race matrix](solrj_retry_races_proof_matrix_20261219.md) identifies existing controls. The standard update path limits which failures can lead to another endpoint. | Exercise changes during the second read and after selection, a missed notification, and late effects after interruption. Require evidence of a reachable path before adding an ambiguous-then-unsent endpoint test. |

## Newly recovered routing evidence

The [recovered XML](https://github.com/nick-boss-tech/solr/blob/29bf1b2e86034c208a9a468d450bc60a937d932a/recovery-r5/TEST-org.apache.solr.cloud.RecoveryRoutingObservationTest.xml)
and [inventory](https://github.com/nick-boss-tech/solr/blob/29bf1b2e86034c208a9a468d450bc60a937d932a/recovery-r5/INVENTORY.md)
contain eight cases at earlier head
5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3. The XML reports eight tests,
zero failures and zero skips. Its SHA-256 matches the published manifest.

In two cases, the fixture deliberately preferred a follower and cut its
proxy. One used a fresh Cloud client and one a warmed Cloud client. The
recorded first attempt failed with connection refused. Each then attempted
the leader, returned success, and read the document directly from the leader.
These were real Cloud and load-balancer attempts in a single-shard fixture.

This is stronger than the earlier console summary. The cases use forced
preference, one run each, and an ordinary add. They do not prove random
selection, reuse of the same TCP connection, HTTP/2 behavior, a multi-shard
partial failure, or behavior at the final head. The fixture does not require
every cut case to recover, so do not describe it as a permanent guarantee.

## How the earlier comparison relates to the final code

A source comparison shows that:

- The base CloudSolrClient.java file is identical between the earlier
  reproduction base 58394005 and final base 9bc9b0b.
- The earlier candidate 5ee9db8 and final candidate 93ae964 differ in that
  production file only in explanatory Javadoc.
- The routed regression file differs from the earlier baseline in three
  Locale.ROOT diagnostic calls and formatting. Assertions and fault logic are
  unchanged.
- Other files changed between upstream bases. The final branch also changes
  the replica fixture's executor setup. Source similarity does not turn an
  old run into an exact-head pass.

The earlier [focused mutation](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/mutation.log#L549-L560)
reproduced A=2, B=1 and caller success when the sequential completed-shard
check was removed. One of three selected cases failed. To remove the
remaining exact-parent gap, the new
[test-only mutant](https://github.com/nick-boss-tech/solr/commit/b7546906cf36235fcd8944d69f97c93914a3b6a2)
starts at 93ae964 and removes only that check. Its
[Linux assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solrj-cloud-pr-mutation-linux-r6-20261219.json)
runs after the final candidate core gate succeeds. Never merge or promote the
mutant.

## The next two development tasks

1. **Move a route after selection.** Keep a writer open and pause after it
   chooses endpoints. Move the leaders or recreate the collection while
   delivery is blocked. Run once with notification and once with a delayed
   or coalesced change. Record which endpoints get the original batch and
   which get an independent later write. Count each effect on the relevant
   leaders. Require no repeat of an applied increment. Record a stale first
   send separately from a failure to recover on the next request.
2. **Interrupt a real split update.** Hold a response after confirming an
   increment on one leader. Keep the other route in flight. Interrupt the
   caller and check its error and interrupt flag. Release the barriers,
   wait for both routes to finish and read each leader directly again.
   A late first application is possible. A second application of the same
   increment or a hidden second batch fails the test. Send a separate write
   to prove the client remains usable.

Use bounded barriers and separate request IDs. Keep the same tests on the
control and revision. Record sends and effects independently. A timeout,
skip or setup failure leaves the claim open.

For r8, also pause the [second provider read](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1290-L1314)
and replace its source again. The code checks the first source, then reads
once more. It can return the second result to the waiting caller without
checking that source again. Check both the value returned immediately and
the next cached lookup. If the client already knows the second source is
obsolete, prefer a bounded failure to publishing it. This is a source-level
risk pending a controlled test.

## When an endpoint test is justified

Both [parallel and sequential dispatch](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L398-L460)
use the synchronous load balancer for each route. A routed add creates
an [update request](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/java/org/apache/solr/client/solrj/request/UpdateRequest.java#L250-L269).
The [load balancer](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L571-L594)
marks updates as restricted. Its [exception handling](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L643-L698)
allows another endpoint for selected connection failures or a wrapped
`RequestNotSentException`. An ordinary lost reply without either signal
stops the route. The [real lost-response control](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/core/src/test/org/apache/solr/cloud/ReplicaFailoverSafetyTest.java#L166-L226)
checks one attempt and one increment with an alternate available.

Keep the defensive multiple-endpoint test. Before building a fixture that
loses an applied response and then gets a refusal from another endpoint,
identify the exception chain or configuration that actually advances
to that endpoint. If [Jetty marks a delivered request unsent](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L502-L559),
investigate the transport classification under packages 4 and 5. A mock
that forces the second attempt cannot establish that classification.

## Final verification

- The r8 control tests cache invalidation. It cannot reproduce the original
  unguarded batch replay. Compare the selected code with its upstream base
  using matching test sources and any required test scaffolding.
- The [queued r6 mutation](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/solrj-cloud-pr-mutation-linux-r6-20261219.json)
  can answer a historical question only. Prioritize the same one-line
  removal on the selected commit. Require A=2, B=1 and caller success on
  the mutant, plus passing parallel and first-unsent controls. The guarded
  sequential case must return an error with A=1 and B=0.
- Run the affected client, provider, routing and replica suites, formatting
  and repository checks on that commit. Keep the verified UI artifact.
  Report exclusions, skips and first failures. The r6 check recorded eight
  setup failures and seven other failures across four classes. Compare
  recurring signatures with the matching base before assigning cause.
- Keep whole-batch replay blocked after a generic 404 or 503. Explain the
  first-route availability cost and ask maintainers whether they accept it.
  Review the new public cache method and its effect on reads as well as
  writes. Refresh the PR draft and credit PR 4829. Recheck overlap before
  submission.

Suggested release note for the conservative behavior, if retained

> SolrJ can now return an error instead of retrying a split update when a
> shard may already have applied it. A failure on the first route can also
> stop the batch. Check which changes took effect before resubmitting.
> Repeating an increment can apply it twice.
