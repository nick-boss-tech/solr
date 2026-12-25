# Writable upgrades and V2 APIs · project wish list

25 December 2026 · [Shell acceptance checks](shell-acceptance.md) · [Workstream map](README.md) · [Design](buffer-design.md) · [Capacity and failure tests](buffer-experiments.md)

**Current goal.** Submit one writable collection upgrade and inspect the original command from another node after losing the reply. Allow stale searches. Preserve ordinary Solr write semantics and report uncertainty when the evidence runs out. A caller never has to coordinate core buffer, upgrade and apply calls.

**Longer-term goal.** Every acknowledged write should survive loss of either data host. Items 09–11 and 17 cover the separate storage and failure work needed to earn that guarantee. A successful Round 6 cannot establish it.

## Round 6 priorities

Use the [delivery plan](upgrade-coordinator-roadmap.md#round-6-delivery-plan) for dependencies, output branches and test requirements. The numbered wishlist below records broader goals. A slice can provide evidence for part of an item while the item remains open.

| Assignment | Wishlist items | What to finish now | What stays open |
| --- | --- | --- | --- |
| [6A+ · Correctness](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-r6a-plus-20261225.json) | 04, 18 | Verify the merged tests. Check the last hard commit as well as the searcher, version protection and requested chain forwarding. Keep both counter paths covered. | Matched TEST runs and host-loss durability |
| [6B · Reconnect](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-r6b-reconnect-20261225.json) | 02, 04, 07 | Prove one execution under real rewrite traffic. Reconnect by ID from another node, compare retained results and verify each copy and policy. | Restart recovery, safe takeover and the separate wrapper overlap question |
| [6C · Refactor](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-r6c-refactor-20261225.json) | 02, 07, 08 | Separate planning from shard execution. Keep one lifecycle and preserve terminal results, uncertain children and ownership rules. | General async helper migration in 06 and any new progress service |
| [6D · Operator contract](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-r6d-contract-20261225.json) | 02, 07, 08 | Check generated and raw clients, permissions, retention, failure handling and the operator guide. Record remaining compatibility gaps. | Any untested version pairs, public API changes and U7 implementation |

**Stop after 6D.** Give the operator a concrete next step for each observed outcome. If the existing status cannot answer a necessary question, describe the smallest cross-node progress experiment that could. Keep expired, missing or unreadable evidence distinct from zero progress. Never turn uncertainty into permission to repeat a mutation.

### Evidence carried forward

* 01 passed in the [offline rehearsal](workload-rehearsal.md). The [direct integration run](replication-repair-direct-run-20261224.md) covers executor counts, cleanup and both counter paths on its own revision. The [new checkpoint](https://github.com/nick-boss-tech/solr/commit/1541ef603bd674db4f05dedb3732964ba0681b41) still needs Linux proof.
* 04 and 15 have [disposable workload evidence](round-five-and-create-20261224.md). The Java fixture witnessed same-batch overlap. The wrapper captured a stale-version re-add after acknowledgement, while its stricter same-batch condition remains unmet. The [offline checker](round-six/README.md) does not establish real capture or throughput. Shared TEST stays on hold.
* 03 remains with the [existing forwarding assignment][streams]. Keep 05–06, wider SolrJ retry work, stress tooling and automatic recovery outside this sequence. Look up current work on the [live board](https://github.com/nick-boss-tech/solr/tree/coordination-v3/records).

### Original planning snapshot of 24 December

| First handoff | Owner and output | Where to stop |
| --- | --- | --- |
| [Integrate the workload][integration] | Windows TEST tooling developer. Produce a private, repeatable launcher plan with a counter ledger, guarded writer, independent observer and synthetic tests. | Offline only. Reconcile the changed wrapper and prior tasks. No start, restart or live write. |
| [Build the collection V2 trigger][trigger] | Solr API developer. One typed adapter on the experimental line, generated caller, contract tests and an executable Linux gate. | Existing coordinator only. A working endpoint proves no new durability guarantee. |
| [Compare slow and blocked receivers][streams] | SolrJ/streaming developer. Prepare matched forwarding tests on the assigned parent and candidate, with receiver progress visible. | Gate workers can run the resulting commands. Changing the timeout globally is outside this comparison. |

These three development assignments were open at the [board snapshot][board]. Inspect the live v3 record and claim before taking one. The remaining entries below are proposed slices. Their IDs are local to this document. Promote a slice to the board only when its input, owner capability, output and test are clear.

### Builds at the original snapshot

* **Integrated candidate.** [Source and direct Linux evidence](upgrade-rc3-20261224/README.md) cover the packaged snapshot. Use the [disposable Cloud checklist](shell-acceptance.md#disposable-cloud-rehearsal) before considering a larger TEST run.
* **Original shell candidate.** [The Solr 10 fork][fork] has a [collection UPGRADEINDEX command][forkcmd] and the older [buffer][oldbuf] and [apply][oldapply] command forms. The [traffic gate][traffic] passed using two NRT replicas and simulated old metadata. [Slim plus scripting](../writable-upgrade-slim-shell-20261224.md) was packaged separately. The [readiness review][ready] verified the installed candidate and produced synthetic prototypes. The [full distribution gate][full] has its own evidence. None establishes a live upgrade pass.
* **Upstream.** [The buffer migration](https://github.com/apache/solr/pull/5498) merged on 23 December. [The checked main revision][main] has typed core routes. It [rejects the core upgrade in SolrCloud][guard]. [The collection upgrade draft](https://github.com/apache/solr/pull/5406) moved to `265589f10f726f5f5483797c1872108dec097907` at the later PR listing. Neither the merged buffer API nor the draft supplies the complete operator experience. Do not transplant the route names in the [historical draft](../historical-local-snapshots-2026-12-13/misc/solr-16398-buffer-approved-body.md) into a current test.

## P0 · Give operators a trustworthy result

- [x] **01 | Rehearse the entire shell workload offline.** TEST tooling. The [private fixture](workload-rehearsal.md) exercises bounded transport, a separate observer, stale telemetry, response loss, plan pinning and final effects. Its endpoint is a simulator. Live integration is tracked separately in 15.
- [ ] **02 | Submit once and poll from a second client.** API developer. Follow up on the [original adapter][trigger] in 6B and 6D. A typed collection POST and generated SolrJ request must reach the existing collection coordinator with the same validation and permissions as the supported operation. Test missing/duplicate IDs, invalid timeouts, aliases, unauthorized requests, expired status and completion. Verify no duplicate child dispatch, no second coordinator and no destructive polling. Include OpenAPI, generated-client, REST, formatting and documentation checks at the tested head. Track investigation after coordinator loss under 07 and R1.
- [ ] **03 | Make the stall observable.** Streaming developer, [existing assignment][streams]. Join sender and receiver by operation, shard, destination, attempt and stream. Match workload, timing and binaries except for the candidate change. A useful fix permits sustained slow progress yet still bounds a genuinely stalled receiver. If stream correlation is unavailable, leave causality open. Keep fixes to shared transport independent of API migration.
- [ ] **04 | Establish a real-format reference run.** TEST operator after 01 and separately authorized deployment and execution. Use the [shell checks](shell-acceptance.md) first on the fork command. Repeat from an equivalent fresh restore using 02 once its own gate and package are verified. Require observed writes during actual progress, complete query results, no missing effects, per-copy eligibility checks and restored policy ownership. Call it inconclusive if the workload never overlaps or results cannot be reconciled. This run can identify a blocker without waiting for a new journal.

## P1 · Make the V2 work maintainable upstream

These can proceed independently of live access. Keep API changes, recovery semantics and new storage guarantees individually reviewable.

- [ ] **05 | Make buffer results trustworthy.** Core recovery developer on current main. Extend the [merged apply tests][applytest] with a real recovering follower receiving forwarded writes. The existing [fixture inserts a flagged log entry][inject]. Retain that deterministic control. Inject a record error and a final commit error separately. Compare exception, error count, failure flag, ACTIVE publication and actual document effects. [Apply currently checks the failure flag][applyimpl]. If a false success is reproducible, define the recoverable error policy with maintainers before changing shared recovery. Pass when outcomes and documented recovery steps agree with verified effects, including empty buffer and interruption.
- [ ] **06 | Retire duplicate async plumbing safely.** Core API developer on main. Inventory actual callers of [both helpers][helpers]. Prove a synchronous response and a delayed worker result cannot mutate each other. Preserve expensive-task scheduling, exception propagation and the task result shape. Migrate one caller at a time and remove the old helper only after the last caller and compatibility checks. [UpgradeCoreIndex][coreimpl] still references the old helper. [CoreAdminHandler][tracker] owns V1 async submission and [its adapter][v1] does not populate the inner async ID. Test exactly one enqueue. The helper name alone is insufficient evidence of a live double submission.
- [ ] **07 | Let an operator reconnect after failure.** Cover client disconnect in 6B and 6D. Reserve the coordinator-loss experiment for R1 after 02. Record request identity, owner, affected shard, child ID and node, phase, remaining work, last progress, error, validation and cleanup separately. Kill the coordinator in a disposable Linux fixture after child acceptance. A second observer must find the original operation or receive explicit uncertainty. Never infer safe replay from NOT_FOUND. Expose who can read results, retention and status deletion. Keep node polling distinct from collection polling.
- [ ] **08 | Keep one documented API contract.** API and client maintainers alongside 02, 05 and 06. Derive examples from the typed spec and test raw HTTP and generated SolrJ against the same fixture. Include permissions, sync vs async shape, V1 compatibility differences, legacy route removal, timeout scope and a recovery example. Verify supported old clients against a new server and new clients against an older build. Reject unsupported capability before mutation. A route error must not trigger a second write via another API version.

## P2 · Earn the no-loss promise

- [ ] **09 | Measure native TLOG first.** Linux fixture developer after 01's workload contract. Compare NRT/NRT and TLOG/TLOG on the same logical input with and without upgrade. Follow ordinary and upgrade commits through follower fetch, log rotation and promotion. Record acknowledged replication, retained bytes, lag, restart effects and replay time. A TLOG follower may avoid rewriting. The leader still indexes. [Checkpoint hypothesis and controls](design-check.md#a-tlog-checkpoint-to-test).
- [ ] **10 | Protect each acknowledged effect.** Storage and SolrJ developers after agreeing the supported writer set. Start with replacements and ID deletes. Add conditional and atomic changes only with a current accepted-state view. Preserve logical versions when rebuilding. Use stable per-item identity across retries and cutover. Lose either data host, lose a reply after acceptance, retry a split batch and cancel mid-replay. Require zero missing or duplicate accepted effects and no false success. Recover the accepted suffix even on rollback. With two required copies, refuse or wait when only one is available. Continuous intake through that outage requires another durable path. [Protocol and alternatives](buffer-design.md).
- [ ] **11 | Publish the operating limits.** Performance owner after 09, and again after 10. Measure the slowest shard under live intake, oldest pending age, retained bytes per copy, admission latency, replay throughput and final handover gap. Report the last repeatable pass and first violated constraint. Saturation, restart and partition tests belong in isolated fixtures. Use the [offline model and failure matrix](buffer-experiments.md) to choose workloads. Set freshness, latency, refusal and recovery budgets before declaring a performance pass.

**Release boundary.** A green 04 proves the named run. Items 05–08 can improve Solr even if the buffering design changes. A successful API call, `rf=2`, an empty queue or an ACTIVE replica cannot substitute for 10. Until 10 passes, describe the feature as an experimental writable upgrade with ordinary Solr update semantics.

## P3 · Make results reproducible across clients, failures and upgrades

See the [PR sequence](pr-sequence.md) for dependencies and potential overlap. Use current board records to distinguish proposed, active and released work.

- [ ] **12 | Preserve evidence after a controller dies.** Workload developer, S0 and A1. The separate ledger reader works. Next interrupt the controller between intent, send, acceptance and result persistence in a disposable fixture. Require a new reader to report every missing or conflicting outcome and preserve the original files. Never resume writes implicitly.
- [ ] **13 | Prove a frozen marker survives catch-up.** Recovery developer, B1. Stop updating one ID after its first acknowledgement during an observed recovery while continuing traffic on other IDs. Verify that exact value and unchanged fields on both copies after election and replay. A later overwrite must not hide loss.
- [ ] **14 | Locate the safe retry boundary by observation.** SolrJ developer, C1–C4. Count wire deliveries, callback invocations and server effects under one retry budget. Require an equivalent rebuilt request after an unsent failure and no automatic second mutation after a possible send. Exercise version skew and disabled extensions.
- [ ] **15 | Bind the shell workload to the actual runtime.** TEST tooling, S1. Bind a fresh baseline, distinct run IDs, actual wrapper and validator hashes, allowed payload schema, task ownership and both binary heads. Verify a non-mutating handshake and a denied operation against a disposable endpoint. Block mismatches before traffic. Keep private deployment separate.
- [ ] **16 | Isolate the API cost.** Performance owner, S2. Run no upgrade, V1 and V2 on one build from separate matched restores plus a parent V1 reference. Declare offered load, maximum read age, disk reserve, query error and latency budgets first. Compare matched windows and report the first failure, including inconclusive runs.
- [ ] **17 | Define a safe RF2 degraded mode.** Storage maintainers, E1 and E2. Pause either durable destination immediately around acknowledgement. Establish when to reject, wait or accept through an independent journal. Require per-effect verification after process restart and an explicit contract for ambiguous replies and replay ordering.

- [ ] **18 | Identify which update path actually ran.** [B0 direct results](replication-repair-direct-run-20261224.md) cover both cases. Keep them as regressions in 6A+ and verify the new head. Compare an ordinary stored, indexed numeric counter with an eligible numeric DocValues-only field in isolated SolrCloud. Verify the executed path, copy fields, version handling and document preservation. Never label a successful atomic increment as in-place based on the payload alone.

## Keep the list useful

Update one item per handoff with its v3 job, immutable source revision, Linux receipt or separate sanitized shell report, unresolved failure and next owner. A green gate on another revision does not close an item. Retire superseded jobs explicitly. Archive private plans, identifiers and logs in the authorized workspace.

Earlier work remains useful. The [original retry wish list](../solrj_retry_overhaul_assignment_wishlist_20261218.md), [audit](../solrj_retry_wishlist_audit_20261219.md) and [routing map](../solrj_retry_workboard_map_20261220.md) cover transport, replay permission and recovery. Packages 4–7 inform 03, and 11 and 13–15 inform 07 and 10. The [upgrade minimum plan](../index-upgrade-minimum-plan-2026-12-23.md) supplies the real-format and policy checks for 04. The [joint inventory](../writable-upgrade-solrj-retry-scope-map-2026-12-24.md) remains the evidence catalog.

[integration]: https://github.com/nick-boss-tech/solr/blob/082451f7379d2fe945a5e03395fb46c53ea35067/records/assignment/writable-upgrade-workload-integration-20261224.json
[trigger]: https://github.com/nick-boss-tech/solr/blob/082451f7379d2fe945a5e03395fb46c53ea35067/records/assignment/writable-upgrade-v2-command-dev-20261224.json
[streams]: https://github.com/nick-boss-tech/solr/blob/082451f7379d2fe945a5e03395fb46c53ea35067/records/assignment/writable-upgrade-stream-controls-dev-20261224.json
[board]: https://github.com/nick-boss-tech/solr/tree/082451f7379d2fe945a5e03395fb46c53ea35067/records
[fork]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/test/org/apache/solr/handler/admin/UpgradeCoreIndexCloudTest.java#L454-L555
[forkcmd]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/handler/admin/CollectionsHandler.java#L594-L602
[oldbuf]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/handler/admin/api/RequestBufferUpdatesAPI.java#L39-L66
[oldapply]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/handler/admin/api/RequestApplyCoreUpdatesAPI.java#L39-L66
[traffic]: https://github.com/nick-boss-tech/solr/blob/082451f7379d2fe945a5e03395fb46c53ea35067/records/receipt/writable-upgrade-solrj-traffic-linux-r1-20261224-receipt.json
[ready]: ../writable-upgrade-test-readiness-20261224.md
[full]: https://github.com/nick-boss-tech/solr/blob/082451f7379d2fe945a5e03395fb46c53ea35067/records/gate/writable-upgrade-distribution-linux-r1-20261224.json
[main]: https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/api/src/java/org/apache/solr/client/api/endpoint/RequestBufferUpdatesApi.java#L27-L40
[guard]: https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/handler/admin/UpgradeCoreIndexOp.java#L52-L61
[applytest]: https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/test/org/apache/solr/handler/admin/api/RequestApplyCoreUpdatesAPITest.java#L63-L94
[inject]: https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/test/org/apache/solr/handler/admin/api/RequestApplyCoreUpdatesAPITest.java#L163-L174
[applyimpl]: https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/handler/admin/api/RequestApplyCoreUpdates.java#L94-L128
[helpers]: https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/handler/admin/api/CoreAdminAPIBase.java#L69-L151
[coreimpl]: https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/handler/admin/api/UpgradeCoreIndex.java#L111-L129
[tracker]: https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/handler/admin/CoreAdminHandler.java#L204-L231
[v1]: https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/handler/admin/UpgradeCoreIndexOp.java#L60-L82
