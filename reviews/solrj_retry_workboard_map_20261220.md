# Retry wishlist: prioritized workboard map

**Status at 02:13 UTC:** At [board snapshot `2e855fac8e9ade6fb6619b3c57abf0716372ab3c`](https://github.com/nick-boss-tech/solr/tree/2e855fac8e9ade6fb6619b3c57abf0716372ab3c/records), the Windows source and design slices have reports and releases: [retry budgets and interruption](solrj_retry_budget_interruption_audit_20261220.md), [writer and body contracts](solrj_retry_writer_contract_inventory_20261220.md), [upstream overlap and four-gate evidence](solrj_retry_upstream_overlap_evidence_20261220.md), [route-only recovery design](solrj_retry_route_only_design_20261220.md), [durable deduplication design](solrj_retry_durable_dedup_design_20261220.md), and [late r16 receipt review](solrj_cloud_r16_late_receipt_review_20261220.md). They are analyses, not production fixes or new passing tests. The candidate fork ref remains `54714b9e3914bf52c880d418086fab3059fa14e3`.

The P0 four-gate evidence recovery and P1 Linux investigations are open, not claimed. The older r16 recovery assignment is still listed open but its original receipt and archive now exist; check the receipt review before doing any work there. Post-gate candidate triage remains deferred until its evidence prerequisites or an independently verified actionable failure; final review and proof preparation remain deferred until a final source head is selected. These are dependencies, not evidence that the jobs ran. New exact-head gates should follow actual test/implementation heads, not placeholder commands.

**r16 update, 02:10 UTC:** The formerly missing canonical r16 receipt and original evidence are now published. The [independent receipt review](solrj_cloud_r16_late_receipt_review_20261220.md) verifies the archive and streaming XML; read it before using the older evidence-recovery assignment. A [distinct P1 Linux investigation](https://github.com/nick-boss-tech/solr/blob/de8675e3d4532f2cff0dd975a8d01719d94bf788/records/assignment/solrj-streaming-404-linux-20261220.json) checks the remaining old-head versus newer-head streaming uncertainty after r17b evidence recovery.

**Evidence update, 02:00 UTC:** Four gate reports have arrived, but their canonical receipts and required per-test evidence are missing. See the [overlap and evidence review](solrj_retry_upstream_overlap_evidence_20261220.md) and the new [P0 Linux evidence-recovery assignment](https://github.com/nick-boss-tech/solr/blob/9c89022c9d17e242f795fb1c0eebeeb7c9fe6cab/records/assignment/solrj-four-gate-evidence-recovery-linux-20261220.json). The [P1 mixed-iterator investigation](https://github.com/nick-boss-tech/solr/blob/1bdc8ae1aa8ae677c2cdfc2759bc6bff0d891c88/records/assignment/solrj-retry-mixed-iterator-linux-20261220.json) covers a distinct pre-retry writer and routing question, coordinated with the existing iterator-retry job. Recheck current board state before acting.

**20 December 2026.** This map reconciles the [21-package wishlist](solrj_retry_overhaul_assignment_wishlist_20261218.md) with [coordination-v3 snapshot `a0ac526651cb112bb6d4f33a6f7d86baab830d58`](https://github.com/nick-boss-tech/solr/tree/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records). It is a routing snapshot, not a live status page. Always run `board.py census` and `board.py show` before claiming. Check executors and host locks; a lease, release or report is not proof that a process stopped. No job below grants permission to post upstream or open a PR.

**Priority:** P0 means reconcile existing exact-head evidence before changing the candidate. P1 means candidate-scope work or a prerequisite decision. P2 means adjacent investigations and alternatives that may become separate contributions. P3 is a longer-term design exploration. Priority does not turn an unproven risk into a blocker, or override a job's recorded dependency. The new final review and proof-preparation jobs are explicitly deferred until a final head exists; the board's `open` state does not mean their prerequisites are met.

## Existing work: use before creating more

- **P0, Linux:** [r17b recovery](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-cloud-recovery-linux-r17b-20261219.json), [r18b reads](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-cloud-reads-linux-r18b-20261219.json), [r19 performance](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-cloud-performance-linux-r19-20261219.json), and [r20 disconnect](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-cloud-disconnect-linux-r20-20261219.json) were claimed without receipts at the snapshot. The recorded order is r17b, r18b, r19, r20 on the same host. Claims are not evidence of execution or success.
- **P0, Linux:** [r16 evidence recovery](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-cloud-r16-evidence-followup-linux-20261220.json) was open. Its original gate had a stalled claim, a completion heartbeat, and no canonical receipt or report. Recover evidence before cleanup or rerun.
- **P1, Linux:** The [three-path investigation](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-cloud-retry-paths-investigate-linux-20261220.json) was open and covers the single-shard batch, post-application socket and iterator probes. The preserved test draft is uncompiled, candidate-only and not a result.
- **P1, Linux:** The existing [evidence-runner repair](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-evidence-runner-linux-r2-20261218.json) covers the evidence tooling package. The earlier transport-event recovery remains stalled; do not start an overlapping recovery without reconciling its executor.

## New assignments

All 13 assignment records below were read back at the snapshot and had no claim there. The listed source head `54714b9e3914bf52c880d418086fab3059fa14e3` is a planning/investigation anchor, not a selected final head or a completed gate. Linux investigations must first inspect the cited existing work, then post their own exact-head gates once test heads and commands exist. Windows work does not run Gradle or the retired queue.

| Priority | Host | Assignment | Scope and dependency |
| --- | --- | --- | --- |
| P1 | Windows | [Retry budgets and interruption](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-retry-budget-interruption-audit-20261220.json) | Trace nested retry limits, deadlines, parallel work and cancellation; distinguish logical calls from actual sends. |
| P1 | Windows | [Request and writer contract inventory](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-retry-writer-contract-inventory-20261220.json) | Map public callers, writers, one-shot inputs and replay scope; the existing Linux job owns the iterator proof. |
| P1 | Windows | [Upstream overlap and scope](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-retry-upstream-overlap-scope-audit-20261220.json) | Compare the actual candidate with PRs 4829, 5484 and 5543; reconcile the prior public hold and availability choices. |
| P1 | Linux | [Default multi-replica comparison](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-retry-default-replica-linux-20261220.json) | Check r17b and prior failover evidence first; fill only missing real two-shard alternate/exhaustion cells. |
| P1 | Linux | [Real outage and read availability](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-retry-outage-availability-linux-20261220.json) | Check r18b and r10 first; compare HTTP/ZooKeeper outage, topology state, update effects, reads and recovery. |
| P2 | Linux | [Leader forwarding effects](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-retry-forwarding-effects-linux-20261220.json) | Determine reachability and actual effects/versions; the earlier forwarding map was partial. |
| P2 | Linux | [Async classification](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-retry-async-classification-linux-20261220.json) | Trace the real public caller and independently test callbacks, failure shape, body lifetime and server effects. |
| P2 | Linux | [Real-peer protocol signals](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-retry-protocol-real-peer-linux-20261220.json) | Reconcile r20, synthetic r3 and stalled transport workers first; investigate only unproved real-peer cells. |
| P2 | Windows | [Route-only recovery design](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-retry-route-only-design-20261220.json) | Extend existing design with exact route states, concurrency and body reconstruction; no production prototype assumed. |
| P3 | Windows | [Durable deduplication design](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-retry-durable-dedup-design-20261220.json) | Separate architecture exploration with recovery and side-effect limits; no exactly-once claim. |
| P1 | Windows | [Post-gate candidate triage](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-retry-postgate-candidate-triage-20261220.json) | **Deferred:** inspect r17b/r18b receipts first; implement only an evidence-supported, separable repair. |
| P1 | Independent reviewer | [Final independent review](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-retry-final-independent-review-20261220.json) | **Deferred:** review the selected final head and evidence; r15 targets older r14. AI review is not Nick's human review. |
| P1 | Windows preparation, Linux proof | [Final proof and migration preparation](https://github.com/nick-boss-tech/solr/blob/a0ac526651cb112bb6d4f33a6f7d86baab830d58/records/assignment/solrj-retry-final-proof-preparation-20261220.json) | **Deferred:** after head selection, prepare actual base/candidate/mutation and repository gates plus caller guidance and draft. |

## Coverage of all wishlist packages

| Wishlist package | Existing or new owner |
| --- | --- |
| 1 design and integration | P1 upstream-overlap audit; existing policy and premise assessments; final independent review. |
| 2 Cloud regression controls | Existing r17b and three-path investigation; P1 default multi-replica comparison. |
| 3 Cloud candidate | Existing candidate and claimed gates; P1 post-gate triage and final review. |
| 4 transport signals | Existing r20 and synthetic protocol work; P2 real-peer and async investigations. |
| 5 shutdown race | Existing r20; P2 real-peer investigation only for uncovered cells. |
| 6 request/body contracts | P1 writer inventory and existing three-path investigation; P2 async investigation. |
| 7 retry budgets and concurrent work | P1 budget/interruption audit; existing r17b interruption tests. |
| 8 final verification | Existing exact-head gates and r16 recovery; deferred P1 proof preparation after final head selection. |
| 9 migration and PR description | Deferred P1 proof and migration preparation, with existing human-review and public-creation holds. |
| 10 route-only recovery | P2 route-only design. |
| 11 durable deduplication | P3 separate design exploration. |
| 12 evidence tooling | Existing open evidence-runner repair and stalled transport-event recovery. |
| 13 recreation and stale routes | Existing r17b/r18b and r16 recovery; P1 real-outage comparison after those results. |
| 14 ambiguous outcomes and outstanding writes | Existing r17b/r20; P1 default multi-replica comparison. |
| 15 route changes after selection | Existing r17b route-window and interruption cases; triage missing cells after the receipt. |
| 16 single-shard 503, 17 Cloud socket, 18 iterator | Existing three-path Linux investigation; no duplicate assignment. |
| 19 acknowledged write and reads | Existing r18b; P1 real-outage comparison for cells not covered. |
| 20 forwarding and async | Separate P2 forwarding and async investigations. |
| 21 PR scope and release decision | P1 overlap audit, post-gate triage, deferred final review and proof preparation. |

These records route work; they are not claims, test executions, receipts, a maintainer decision, or permission to submit upstream. Historical reports apply only to their recorded source and completed legs. A new or repaired source head requires its own gate.
