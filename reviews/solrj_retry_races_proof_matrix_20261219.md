# SolrJ retry candidate: race and proof matrix

**Assessment · 19 December 2026 · AI-assisted**

The current [candidate](https://github.com/nick-boss-tech/solr/commit/93ae9643f4f062adf2bb50558c0016d252f44f38) has not addressed or proven every relevant race. Its duplicate-write regression is real under a controlled fault. Its existing tests also show useful safe-recovery behavior. A paired test exposed a stale-route availability regression. The complete repository check failed. The candidate needs revision or an explicit maintainer decision before submission.

The [field guide](solrj_retry_engineering_field_guide_20261219.md) explains the code. The [404 decision note](solrj_stale_404_decision_20261219.md) compares the current regression with the earlier duplicate-write result.

## New coverage awaiting Linux evidence

The [r8 experiment](solrj_stale_404_decision_20261219.md#the-r8-experiment)
is separate from the r6 candidate assessed below. The
[paired gate](https://github.com/nick-boss-tech/solr/blob/8e8b4b303b18288c33cb7939b4dd7977a3699352/records/gate/solrj-cloud-recreation-paired-linux-r8-20261219.json)
keeps the tests identical and changes only how Cloud uses the new cache
signal. No r8 result is claimed here.

| Added coverage | Limit |
| --- | --- |
| Two cluster cases keep the writer open, move both shards and check the destination and the direct leader counters in sequential and parallel mode. | They wait for the writer to see the replacement. The original TLS workload provides a separate check without that wait. |
| A simulated removal must stop dispatch. A second test pauses a read while the provider replaces a collection with one at the same version. | The controlled refresh covers one replacement. A second replacement or a missed event can still leave old state. |
| Two real increments are each followed by an injected 404. | This checks the risk of treating matching statuses as proof of no work. It does not exercise a real intermediary. |
| A mock swaps the shard assigned each failure and asserts both primary causes. The interruption test now releases both outstanding operations after the caller fails. | These tests do not establish network completion order, server effects or cancellation. |

The [wishlist](solrj_retry_overhaul_assignment_wishlist_20261218.md#15-exercise-the-remaining-windows-with-real-requests---priority-1)
tracks the remaining cases.

## What is established

- A real increment to A followed by an injected failure on B made the [baseline](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L3086-L3097) return success with A=2 and B=1. The fixture is controlled and does not measure production frequency.
- The exact-head [core receipt](https://github.com/nick-boss-tech/solr/blob/a1683db3991d3e6579314e2b74a2dd4bcdd3dcc6/records/receipt/solrj-cloud-pr-core-tests-linux-r6-20261219-receipt.json) reports 21 passing cases, with no skips. The [route traces](https://github.com/nick-boss-tech/solr/blob/0c7c09a1bb47068cccf2c15be05be1b2d40a3532/traces/ROUTE_OBSERVATION.txt) show sequential and parallel transient failures return an error with A=1 and B=0.
- On an earlier head, removing the sequential guard made the [targeted test](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/mutation.log#L549-L560) fail with A=2. It killed that one mutation, not every possible defect. The [exact-parent mutation](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solrj-cloud-pr-mutation-linux-r6-20261219.json) remains unrun.
- In the [paired stale-route test](https://github.com/nick-boss-tech/solr/blob/acf6a10799cfbb735b82eef4e9e0c7c40abb2bf2/records/receipt/solrj-taskmgmt-404-paired-linux-r7-20261219-receipt.json), the candidate failed five of nine cases and its exact parent passed nine of nine. The single-class run forced TLS. It is strong evidence of an availability regression in that workload, not a full-build reproduction.
- The exact-head [SolrJ suites](https://github.com/nick-boss-tech/solr/blob/2de597c757cd71328f595a42005f1e473f200c1d/records/receipt/solrj-cloud-pr-solrj-tests-linux-r6-20261219-receipt.json) passed 55 cases. The non-test check passed. The [complete check](https://github.com/nick-boss-tech/solr/blob/2de597c757cd71328f595a42005f1e473f200c1d/records/receipt/solrj-cloud-pr-complete-check-linux-r6-20261219-receipt.json) failed with 15 reported failures and 569 skipped tests. Those failures are not all attributed to the patch.

## Coverage and remaining gaps

| Race or boundary | Existing evidence | What it does not establish |
| --- | --- | --- |
| A succeeds before B fails | Sequential and parallel core tests exercise real writes with an injected B failure. Final-head traces record A=1, B=0 and an error. | They do not show how often the precise failure occurs in production or exercise every endpoint and transport combination. |
| Collection is deleted and recreated | The paired class test exposes repeated stale-route 404 errors on the candidate and successful retries on the parent. | No revised design has recovered this case while retaining the partial-write guard. Generic HTTP 404 is not proof that every route or prior endpoint did no work. |
| Parallel failures and collection order | Core tests arrange two different completion orders. A cache test checks both primary error codes for stale-state refresh. | Both mixed lost-response/unsent traces in the final run recorded ClosedChannelException as the primary cause. Those two core tests did not demonstrate both primary-cause orders. |
| Interruption while routes are active | A mocked cache test starts two routes, interrupts the caller, checks the interrupt flag and verifies no whole-batch replay. | It does not prove outstanding server work is cancelled, completes before the caller returns, or cannot have side effects after the error. |
| Earlier endpoints and final unsent error | A mock test verifies a final unsent error cannot clear ambiguity when a route lists multiple endpoints. | It does not exercise a real earlier ambiguous network attempt followed by a later unsent one. |
| Known-unsent refusal | A real load-balancer test tries a refused endpoint and an eligible alternate; a one-attempt control checks the failure path. | It is a single-route control. It does not prove safe recovery for a partially completed multi-shard batch. |
| Applied write, lost response | A real proxy control waits for a leader counter to reach 1 before cutting the held response. The load balancer does not send to the alternate in that run. | It does not establish the behavior of every transport, timing, Cloud retry path or external caller retry. |
| Random replica and a down endpoint | The final branch has a healthy any-replica selection case. Earlier recovered XML shows two forced-preference single-shard failovers. | The final branch does not deterministically test an ordinary unpreferred selection that hits a down replica. Forced preference is not random coverage. |
| Graceful 503 | A separate earlier HTTP/1.1 fixture observed single-route recovery and a split update failing before either counter changed. | Endpoint order was forced, and the baseline timed out in teardown. It is not final-head proof or a general HTTP/2 result. |
| Jetty commit and HTTP/2 shutdown | A separate nine-test protocol fixture reported success; Saric reported unmarked closed-channel failures with the document absent in his sample. | Per-case protocol artifacts and a controlled proof of onRequestCommit ordering are incomplete. A closed-channel error alone does not prove non-processing. The candidate does not fix this transport race. |
| Request body and repeatable effects | Earlier request/writer studies cover iterators, streams, custom writers, concurrent writes and version conditions. | The current patch does not introduce or validate a general replay policy or body-reconstruction guarantee. Earlier summaries lack some per-case artifacts. |
| Later operations and stale refresh | Core tests inject failures in commit and delete-by-query phases; stale-state mock tests observe cache refresh. | A provider read is not proof that a later independent write reached the new leader. Full end-to-end leader-change and collection-incarnation behavior remain open. |

## What a revised design must earn

1. Keep the paired recreated-collection scenario visible. Show the candidate's caller result and both shard outcomes against its exact parent. If the selected contract intentionally returns an error, state that compatibility choice and give it a dedicated regression; do not hide it by weakening an unrelated test.
2. Keep the partial-success counter case. For both sequential and parallel dispatch, a B-side 404 or ambiguous failure must not make an already applied A run again unless an explicit reviewed application contract permits it.
3. Prove any safe-retry signal at the correct scope. Distinguish a real pre-handler rejection from a generic 404, account for all endpoints and outstanding routes, and prove the body can be reproduced. Keep older-server and unknown-response behavior conservative.
4. Pair successful known-unsent recovery with an applied-write/lost-response control. Measure direct server state, attempt counts, caller outcome and original causes before any manual retry.
5. Force both relevant exception-primary orders, exercise prior ambiguous endpoints and interruption, and test a real state or leader change followed by an independent write.
6. Run base, revised candidate and focused mutation with the same applicable test source. Archive commands, exact heads, seed, XML, traces, skips and receipts. Re-run affected SolrJ suites and repository checks on the revised head. Investigate the 15 reported full-check failures instead of assuming they are all unrelated.
7. Explain and review the 404 and 503 availability costs, application reconciliation, compatibility, and the relationship to PR 4829. Finish the human review and decide whether to include the [recommended release note](solrj_retry_wishlist_audit_20261219.md#final-verification).

These checks earn a claim for the scenarios they exercise. They cannot prove that all races or all possible update effects are covered. A broader transport policy or an exactly-once guarantee requires a separate contract and evidence.
