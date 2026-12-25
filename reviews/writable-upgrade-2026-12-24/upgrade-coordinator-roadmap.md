# UPGRADEINDEX coordinator wishlist and PR roadmap

24 December 2026 · [Coordination assessment](async-command-coordination-scope.md) · [API inventory](v2-coordination-inventory.csv) · [Workload wishlist](wishlist.md) · [Related PRs](pr-sequence.md)

**Build a complete writable upgrade on the fork. Offer one independently useful change at a time upstream.** An operator should be able to submit one upgrade, disconnect, return with the same ID and tell which replicas finished, which steps remain uncertain and whether cleanup succeeded. Keep the coordinator useful even if Solr never adopts a general framework.

## Progress after the Cloud rehearsal

**[Round 5 and independent CREATE follow-up](round-five-and-create-20261224.md)** · Fresh distributed and Overseer controls and V2 arms reconciled acknowledged writes and cleanup, but neither initial V2 arm witnessed movement around the marker request. Later distributed diagnostics recorded returned rewrite attempts during and after an acknowledged old-target write; none met the original same-batch criterion. Telemetry identified observer lock contention. A fixed yield did not reliably prevent it; an explicitly bounded reservation produced low measured lock waiting in a fresh control and V2 run, but the V2 selector expired during finalization and no movement was recorded during the request. Instrument the selector before changing its policy. A previous unmatched write remains unknown. O1 passed 28 tests without skips, tidy and the root check with Antora excluded on its repaired head; this is direct development evidence, not a formal gate. Shared TEST remains on hold.

**[Rewrite witness, in-place fixture and resource diagnosis](witness-inplace-resource-20261224.md)** · Fresh exact-candidate real-backup tests passed in both command modes, with four and six unpaused old-target/rewrite-movement witnesses and verified in-place transaction-log operations on both NRT copies. A separate loopback wrapper exercise required in-place execution and checked both replicas in a control and a 50,000-document V2 run; the old marker conflicted without replay and terminal child cleanup was retained. The 150,000-document resource-stop reproduction captured heap readings above the existing 85% limit; the original missing sample remains unknown. The Java witness and standalone wrapper experiment are separate evidence, and the wrapper has no independent old-target/rewrite witness.

**[Fixture wrapper and observer probe](fixture-wrapper-observer-20261224.md)** · An isolated two-node control on the repaired candidate passed three RF=2 operations, per-replica value and version checks, durable intent reconciliation and before/after policy-description checks. Earlier attempts stopped safely on stale monitoring and an ambiguous acknowledgement; an independent V2 rehearsal observed two RF=2 writes while running and a real optimistic marker conflict, but retained no terminal result. A later 150,000-document V2 run stopped on a resource guard before a terminal result; the exact breached limit was not retained. A separate 50,000-document V2 run reached the same retained terminal result on two reads, with both child replicas validated and policy restored; two RF=2 writes were acknowledged and one stale-version marker conflicted without replay. Both copies passed the checked postflight values, versions and old-segment checks. This is bounded functional and cleanup evidence, not an independent rewrite-overlap witness or a matched performance comparison. The real authenticated wrapper and live TEST prerequisites remain open. The tighter conflict verification passed isolated Linux synthetic checks and was exercised in the smaller V2 fixture.

**[Repaired integration: direct Linux results](replication-repair-direct-run-20261224.md)** · The [fork head `965936546552807daf7c77c35965705aa3586b3e`](https://github.com/nick-boss-tech/solr/commit/965936546552807daf7c77c35965705aa3586b3e) passed 130 planned test executions in both command modes, plus three focused replication-factor checks; none were skipped. Formatting, tidy, root checks and slim plus scripting packaging passed. The original run found that synchronous in-place forwarding did not account for replica responses; the fork repair and its tests cover that reporting path. The first packaging attempt hit a missing native library and the scoped retry passed. This is a direct development run, not a formal Linux gate or live TEST proof.

**[Wrapper verification and next test plan](wrapper-test-readiness-next-plan-20261224.md)** · The original S1R2 packet remained fake-transport only; a later fixture-only wrapper now exercises real loopback Solr. The separately reviewed authenticated wrapper, live release and independent authenticated observers remain open. Shared TEST is not ready: its replicas were running an older build, the previous failed parent and missing child statuses do not establish quiescence, and a fresh permitted restore, rollback, capacity and package transfer need verification. The checked counter and `_version_` fields do not meet the in-place predicate. Keep the no-start/no-restart direction in force.

The [round-four build plan](next-build-20261224.md) describes the commands and expectations for the tested integration. The earlier results below remain tied to their own head.

[24 December progress report](progress-20261224.md) · [Verified source](https://github.com/nick-boss-tech/solr/commit/3ba93ef8d8700945b28ce0ac49e2ff53ec394cc7) · [Linux results and package](upgrade-rc3-20261224/README.md)

**The previous candidate passed 59 positive test executions.** The [disposable Cloud rehearsal](disposable-cloud-rehearsal-20261224.md) subsequently completed both the control and V2 runs. The [post-rehearsal handoff](handoff-after-cloud-rehearsal.md) separates U6 overlap evidence from U3 coordinator development. The large TEST trial remains pending.

| Slice | Evidence on the fork | Remaining question |
| --- | --- | --- |
| U1 · Lost reply | On the repaired integration, both command modes passed the scoped reply-loss and retained-result tests, including executor and child-call counts and generated-client/JSON result comparison. Earlier duplicate-POST negative proof belongs to the [parent run](upgrade-rc3-20261224/README.md). | How should a genuinely ambiguous child be reconciled after a coordinator restart? The tests do not establish replay safety. |
| U2 · Shard plan | The integrated candidate includes the [topology repair](upgrade-planfix-20261224/README.md). All five plan tests passed. | How should an in-flight command report a leader change? |
| U6 · Real segments | Fresh real-backup Cloud tests on the repaired candidate recorded four and six qualifying unpaused old-target/rewrite-movement writes in the two command modes. Both copies were checked after control, paused and unpaused arms. | Obtain an independent witness under the separately prepared wrapper workload; quantify sustained traffic and host-loss behavior separately. A returned attempt can be a version-conflict drop. |
| O1 · Independent CREATE | [Repaired head](https://github.com/nick-boss-tech/solr/commit/9c7bc2eb21c343b7752827ab2707afe3f3c915f7) passed direct focused tests in both modes, regression, tidy and a root check with Antora excluded. | Formal exact-head gate and independent upstream-readiness review remain; the fixture is HTTP/1 without TLS or failover proof. |
| U3–U5 · Coordination | The exact-head state and Cloud suites passed in both configured modes, covering child state, ownership controls, partial results and cleanup-only failure; retained success results were compared through generated SolrJ and JSON. | A full disconnect/reconnect demonstration, external observability and ownership across coordinator restart remain open. Do not infer safe takeover. |
| U7 · Progress | Proposed. The U6 fixture records bounded movement on one leader in one JVM. | What progress information would an external observer need when a replica stalls? Missing or stale telemetry must remain unknown. |
| B0 · Counter paths | The two-NRT tests verified transaction-log execution paths in both modes; a separate disposable DocValues-only schema and wrapper required in-place execution and checked both replicas in control and V2 trials. | The current shared TEST control is ineligible for in-place updates. Any live in-place trial needs its own reviewed configuration and restore. |
| S1 · Workload transport | The fixture-only wrapper and observer passed a bounded real two-replica control; a smaller V2 run reached retained terminal results after an acknowledged counter and a verified, unreplayed marker conflict. Earlier fake-process checks cover selected failure paths. | Obtain an independent rewrite-overlap witness for the wrapper workload; independently review authenticated transport, live collectors, release binding and adverse-response behavior before any shared TEST proposal. |

O1 remains the first proposed upstream contribution once independently validated. The U3–U5 tests are now direct Linux evidence on the fork; the integrated disconnect/reconnect demonstration and O2 remain open. No general framework or new retry endpoint is assumed.

[Upgrade implementation](#u-demonstrate-a-writable-upgrade) · [Client observation](#o-reuse-safe-observation-across-commands) · [Failure experiments](#r-find-the-limit-of-the-upgrade-specific-design) · [Upstream release order](#upstream-release-order) · [SIP criteria](#when-to-propose-a-general-sip)

## Original adapter baseline

The [fork adapter](https://github.com/nick-boss-tech/solr/commit/bd6448d4e9cd52d768c05270db124ed8cc92e5af) on `writable-upgrade-v2-command` submits to the existing collection coordinator. [Linux results](../writable-upgrade-v2-linux-gate-20261224.md) and the [receipt](https://github.com/nick-boss-tech/solr/blob/d4cf15d4c305d78ef04ba673052340690181a629/records/receipt/writable-upgrade-v2-linux-r1-20261224-receipt.json) cover OpenAPI, generated SolrJ, formatting, one focused traffic test and 38 combined test executions with no failures or skips. [Packaging](../writable-upgrade-v2-slim-shell-20261224.md) passed separately. The traffic fixture used simulated old metadata and two NRT replicas. The [later integration](progress-20261224.md) adds lost-reply checks and a standalone conversion. Failover, sustained load and stronger write durability remain open.

[Upstream collection upgrade](https://github.com/apache/solr/pull/5406) was a draft at [265589f10f72](https://github.com/apache/solr/commit/265589f10f726f5f5483797c1872108dec097907). The [author prioritized replica correctness](https://github.com/apache/solr/pull/5406#issuecomment-7781108550). Coordinate the V2 contribution with that work and compare against the current head before offering a patch. The experimental branch and upstream are different lines.

## What the coordinator should own

1. **Submit once.** Save cluster, concrete collection, intended options and fresh ID before `POST /api/collections/{collectionName}/upgrade-index`. Acknowledgement only confirms submission. V1 and V2 share one executor.
2. **Run one shard at a time.** Check topology and eligibility. Record original policy state, protect writers, upgrade the leader and NRT followers, then check every replica, including TLOG and PULL followers that converge through replication. Keep writes on the ordinary leader path.
3. **Finish deliberately.** Establish that no old eligible segments remain and that temporary policies were restored. Preserve the first failure and report cleanup separately. If a child might still be writing, prevent conflicting cleanup and report exactly what the operator must inspect.
4. **Observe independently.** A second authorized client reads `GET /api/cluster/commands/{requestId}`. A timeout ends the wait. Missing or untrusted history leaves the outcome unknown. The server owns child dispatch and reconciliation. An operator should never have to sequence core buffer, upgrade and apply calls.

Keep the existing SolrCloud execution and locking paths. Start with an upgrade-specific planner, executor and observable result. Make the planner testable without a cluster. Keep network calls and policy changes in the executor. Let SolrJ observe outcomes without deciding which shard to run next. Introduce a shared abstraction only where a second command can use it unchanged.

## Fork build order

Each row is one proposed review unit with its own tests. IDs belong to this roadmap. References such as A1 and C3 point to the [existing PR sequence](pr-sequence.md). The [progress table](#progress-after-the-cloud-rehearsal) records which parts have evidence. Check the [live board](https://github.com/nick-boss-tech/solr/tree/coordination-v3/records) for assignments and ownership.

### U. Demonstrate a writable upgrade

| ID | Small change | Depends on | Evidence to finish |
| --- | --- | --- | --- |
| U1 | [Drop the upgrade reply after acceptance](https://github.com/nick-boss-tech/solr/blob/d4cf15d4c305d78ef04ba673052340690181a629/records/assignment/writable-upgrade-v2-reply-loss-dev-20261224.json). Test only, reuse A1's failure pattern. | Tested fork adapter | A fresh client on another node finds the original command. Compare POSTs, executor starts, child dispatches and write effects with a control. No second POST, V1 fallback or implicit deletion. |
| U2 | Extract the shard plan from [UpgradeCollectionIndexCmd](https://github.com/nick-boss-tech/solr/blob/bd6448d4e9cd52d768c05270db124ed8cc92e5af/solr/core/src/java/org/apache/solr/cloud/api/collections/UpgradeCollectionIndexCmd.java#L68-L158). Preserve execution order. | Existing coordinator | Table tests cover leader, NRT, TLOG and PULL roles. Reject unhealthy inputs before changes. Recheck topology before each mutation. |
| U3 | Track the current shard, phase, child ID and node inside one run. Preserve the original exception. | U2 | Pause before dispatch, after acceptance and during convergence. A test observer can distinguish pending, active, validated and unknown children. No restart claim. |
| U4 | Record which merge policies the operation changed. Guard restoration with ownership and child completion checks. | U3 | Inject a lost enable reply, a still-running child, a pre-existing policy and a failed restore. Prove an ordinary run restores only its own changes. Report ambiguous ownership and stop. Cross-process takeover stays in R4. |
| U5 | Return per-shard validation and cleanup results through the existing command result path. Keep new fields experimental. | U3, U4 | Exercise success, partial failure and cleanup-only failure. Verify raw HTTP and generated SolrJ preserve the result and existing response fields. Do not report clean completion while restoration is unresolved. |
| U6 | Extend the real old-format fixture to a writable collection. | Standalone fixture independent. U5 for full result checks. | Verify segment versions, preserved fields, deletes, unchanged records and concurrent changes on each copy. Reject unsupported input explicitly. Record when a write overlaps actual upgrade work. |
| U7 | Expose bounded progress for the running upgrade in the fork. Start with phase, last progress and pending replica count. | U3 | Show movement and a deliberately stalled replica. Stale or unavailable data stays distinct from zero. Keep IDs out of metric labels. Review visibility and polling cost before proposing public fields. |

**First demo.** Lose the POST reply while writes and searches continue. Reconnect from another node, observe the original task and show successful validation and policy restoration. Repeat with one failed cleanup and show the different operator outcome. Build on the real-segment U6 witness and develop U7 before claiming externally visible progress. Keep the [matched workload](shell-acceptance.md) separate from synthetic Linux evidence. Compare no upgrade, V1 and V2 on the same build with equivalent restores. Report staleness, latency, observed overlap, per-copy effects and remaining uncertainty.

### O. Reuse safe observation across commands

| ID | Small change | Depends on | Evidence to finish |
| --- | --- | --- | --- |
| O1 | Extend the existing async CREATE test with a lost reply, following the [worked example](https://github.com/nick-boss-tech/solr/blob/2b98bf74922823d3352653adbe36712bf9b76755/dev-docs/proposals/async-command-status.adoc). Include a short caller example. | Main, independent of U1 | Both Overseer and distributed execution. One submission and one executor start. Two reads retain the result. Explicit deletion yields unknown while the collection still exists. |
| O2 | Share a bounded cluster-status observer in tests. Leave the existing deleting `RequestStatus.waitFor` behavior alone. | O1, exercise on U1 | A fresh client can observe success, failure, timeout, forbidden lookup and absent status without resending or deleting. Preserve the original ID and available result. |
| O3 | Characterize node-local task lookup with an explicitly targeted client. | Main, independent | Compare the accepting node, another node, restart and terminal polling expiry. A random Cloud entry node cannot establish owner history. Unknown owner stops lookup. |
| O4 | Test the difference between declaring an ID and registering a task. Start with core install. | Main, independent | Trace `InstallCoreDataRequestBody.asyncId` through the inline restore. Establish intended behavior with maintainers before a separate documentation or implementation fix. Keep split range calculation as a synchronous control. |
| O5 | Compare one generated and one generic mutation through Cloud and both load balancers. Reuse C1. | Main, independent | Count wire attempts and effects for proven-unsent, accepted with no reply and consumed-body cases. Fix one demonstrated mismatch separately under C2. No global retry relaxation. |
| O6 | Offer an opt-in SolrJ observer if O1 and U1 demonstrate repeated client code. Start with cluster IDs only. | O2, O5, API discussion | Rebuild from saved context. Preserve deadlines, authorization and original errors. Verify old-server behavior. Node support needs O3 and a reliable owner. Keep the example if a public helper adds little. |
| O7 | Pilot lookup metadata on one command and one read in JAX-RS/OpenAPI. | O4, O6 findings, maintainer agreement | Generate and test the ID source and lookup scope. Unknown or mixed versions never authorize a second mutation. Add runtime discovery only for a measured gap that the static description cannot cover. |

The [inventory](async-command-coordination-scope.md) identifies 29 typed cluster submissions, 13 node submissions and one inline operation with an ID field on the checked main revision. These are candidates for tests. A shared lookup convention cannot grant replay permission. Keep command IDs separate from individual document update identities.

### R. Find the limit of the upgrade-specific design

| ID | Fork experiment | Depends on | Evidence or stop condition |
| --- | --- | --- | --- |
| R1 | Kill the coordinator after one child accepts work. Use a disposable cluster and an independent witness. | U3–U5 | Record which child and policy facts survive in each execution mode. Distinguish observed completion, still running and genuinely unknown. No automatic takeover. |
| R2 | Prototype an upgrade-only record of intent and child identity in an isolated fixture. | R1 shows missing evidence | Correlate caller, immutable target, normalized options, child ID and node across a crash before or after dispatch. Reject conflicting IDs. Test record deletion, expiry and revoked access. No production ZooKeeper format change. |
| R3 | Build a read-only reconciliation report from that record and observed replica state. | R2 | Identify actions proven complete, actions needing inspection and stale owners. Compare with operator recovery using existing status alone. Stop here if the extra information is sufficient. |
| R4 | In a failure model, allow one replacement owner to perform one verified cleanup step. | R3 shows need for takeover | A delayed original worker cannot publish or clean up after ownership changes. A partition, missing child or ambiguous generation blocks action. Any unsafe interleaving rules out automatic resume. |
| R5 | Apply the same observation and failure tests to REINDEXCOLLECTION. Keep its executor independent. | O2, R1 | Compare daemon status, copy checkpoint, source writability, target and alias cleanup. Identify the exact code or contract both commands can share. Drop proposed abstractions that require command switches. |
| R6 | Compare an upgrade-only implementation with the smallest shared component in a disposable prototype. | R3, R5 | Report duplicated rules removed, command-specific decisions retained, extra state, ZooKeeper operations, polling latency and compatibility costs. Keep the local solution if sharing adds more complexity than it removes. |

**Separate storage decision.** Use [B0–B3 and E1–E2](pr-sequence.md) to test ordinary indexing, native TLOG and recovery under host loss. Keep stronger write guarantees, replicated intake and per-item deduplication in their own proposal. A clean upgrade run cannot prove survival of every acknowledged write.

## Upstream release order

Build and integrate ahead on the fork. Keep each change independently revertible and retain a tested integration head for demonstrations. For each upstream candidate, start from current main or its smallest accepted prerequisite. Carry over only the relevant behavior, tests and documentation. Re-run Linux proof on the extracted head and on any later integration head. Record both revisions, the source diff, receipt, limitations and reviewer decision.

| Wave | Offer when ready | Hold back |
| --- | --- | --- |
| 1 · Existing behavior | O1 first. Then O3 or O4 if it answers a specific maintainer question. Share findings if a patch adds no value. | New endpoints, retry defaults, dependency on the upgrade fork. |
| 2 · Local improvements | One reproduced O5 correction or one isolated core helper migration from A2. Ask about the [V2 convention](v2-command-discovery-jira-draft.md) before standardizing it. | A broad transport rewrite or a bulk metadata migration. |
| 3 · Working upgrade | Coordinate A3 with the upstream author once the executor shape is agreed. Offer the adapter, then individual U2–U7 improvements that remain necessary. Include U1 evidence. | A second implementation of upstream work, new storage formats or a dependency on a future framework. |
| 4 · Reuse | Offer O6 or O7 only after two examples and public API agreement. Present R1–R6 as design evidence. | Production takeover or durable cross-command state before design agreement. |

Pace submissions by feedback. Let reviewers accept or decline each change on its own merits. Reconcile overlap after each upstream merge. Keep the longer-term intent visible and invite early feedback on any contract that would constrain later work. The [parallel work list](pr-sequence.md#existing-work-to-inspect-before-cutting-a-branch) is a starting point for checking ownership.

## When to propose a general SIP

Ask dev@ early about public contracts. Bring a [Solr Improvement Proposal](https://cwiki.apache.org/confluence/pages/viewpage.action?pageId=135862979) for durable shared execution when the fork demonstrates a real need and a second operation benefits. Use this checklist for the design discussion.

- [ ] Show one successful upgrade, one ambiguous child and one cleanup failure. Include a trace a second operator can understand without reading logs.
- [ ] Demonstrate the same missing guarantee on REINDEXCOLLECTION or another independent command. Show exactly what remains operation-specific.
- [ ] Compare existing status plus documentation, a typed observer, durable inspection, operator-assisted repair and automatic takeover. State why the smallest adequate option wins.
- [ ] Describe ownership fencing, stale workers, authorization, retention, deletion, storage bounds, rolling upgrades, downgrade and both execution modes. Supply fault tests and measured cost.
- [ ] Identify implementers, maintainers willing to discuss the boundary, an opt-in adopter and a reversible first change. Separate the proposed guarantees from experimental results.

**Decision rule.** If the common problem is looking up a command, propose the observation convention and keep execution local. If two commands need durable inspection, propose only that capability first. Add takeover to the SIP only when R4 establishes safe ownership transfer for the named steps. A useful upgrade coordinator remains a successful outcome if the community declines the framework.

## Tracking each item

Keep this page as a planning index. Record progress against the existing board job where one exists. For each completed slice link its fork head, Linux receipt or direct-run evidence, remaining limits and upstream disposition. Use separate states for implemented, verified on the fork, offered upstream and merged. Never infer approval, a live deployment or a claim from this list.
