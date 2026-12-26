# Writable UPGRADEINDEX acceptance and contribution roadmap

25 December 2026 · [Coordination assessment](async-command-coordination-scope.md) · [API inventory](v2-coordination-inventory.csv) · [Workload wishlist](wishlist.md) · [Related PRs](pr-sequence.md)

**Build a complete writable upgrade on the fork. Offer one independently useful change at a time upstream.** An operator should be able to submit one upgrade, disconnect, return with the same ID and tell which replicas finished, which steps remain uncertain and whether cleanup succeeded. Keep the coordinator useful even if Solr never adopts a general framework.

**26 December 2026.** [Round 6 closed at 6D](../upgrade-solrj/6d-full-r2-20261225.md). Follow the [active plan](../upgrade-solrj/README.md#active-delivery) for U6 field preservation and the independent O1 gate. [O1 comes first for upstream review](../upgrade-solrj/README.md#upstream-contribution-sequence). U6 uses its own four-document backup and `SOLR_PRESERVATION_BACKUP`. Only verified duplicate loss in both U6 modes with controls intact would trigger [U6b search impact](../upgrade-solrj/research-appendix.md#u6b-search-impact). Keep the U6 gate unchanged. The 150,000-document fixture and instructions below belong to Round 6. The [Luxir and SoLux comparisons](../upgrade-solrj/luxir-solux.md#field-preservation) supply optional type and stale-identity controls for later work. The [P track](../upgrade-solrj/performance.md) has separate evidence and owners.

## Round 6 delivery plan

**Related research.** [Field preservation and conditional writers](../upgrade-solrj-roadmap-extensions-2026-12-25.md)
proposes additional U6 comparisons and a U4 reload control. These experiments
leave the Round 6 sequence and its acceptance criteria unchanged.

**[Wishlist priorities](wishlist.md#round-6-priorities) · [Assignments](#development-assignments) · [Verification](#verification-and-handoff)**

Finish one experimental writable collection upgrade with ordinary Solr update semantics. A caller saves a fresh ID, submits one collection POST and can disconnect. A second authorized client uses the original ID to learn what finished, what is uncertain and which policies still need attention. Stop after 6D to decide whether live progress would change an operator's next action.

**API path.** The V2 adapter and V1 compatibility path feed the same collection command. SolrCloud runs it under the existing collection lock. The coordinator sends core requests and collects child results. Clients read the parent through the existing cluster status API. No client has to sequence core actions.

### Starting point

The [shared delivery plan](../upgrade-solrj/README.md) owns the next assignment and handoff. This page defines the upgrade acceptance tests. The [earlier integration](replication-repair-direct-run-20261224.md) and [Round 5 comparison](round-five-and-create-20261224.md) are historical. The narrower wrapper same-batch criterion remains separate.

The [safety report](https://github.com/nick-boss-tech/solr/blob/9675f820e1d2a30602a8bf25af171b5f5a5748c9/records/report/writable-upgrade-r6a-safety-resumed-20261225.json) records the repaired 6A base `a090058c8f6e682e59923a0265acf518fef1d8ef`. The [first reconnect job](https://github.com/nick-boss-tech/solr/blob/9675f820e1d2a30602a8bf25af171b5f5a5748c9/records/report/writable-upgrade-r6b-reconnect-20261225.json) and [resumption](https://github.com/nick-boss-tech/solr/blob/9675f820e1d2a30602a8bf25af171b5f5a5748c9/records/report/writable-upgrade-r6b-reconnect-resumed-20261225.json) paused. Use the continuation in the shared plan. Never branch from the paused report or the original demonstration checkpoint.

### Development assignments

[Current jobs and dependencies](../upgrade-solrj/README.md#work-in-order) · [Evidence and exceptions](../upgrade-solrj/backlog.md#board-routing)

| Step | Required input | Output branch and exit |
| --- | --- | --- |
| 6A+ with safety repair | Original integration and historical controls | Keep the repaired safety base in 6B ancestry. Retain the regression checks below. |
| 6B | Reconciled safety base and test-only reconnect changes | `writable-upgrade-r6b-reconnect` with full two-mode proof and final implementation report |
| 6C | Accepted 6B commit | `writable-upgrade-r6c-refactor` with equivalent results and fresh full proof |
| 6D | Accepted 6C commit | `writable-upgrade-r6d-contract` with the tested operator guide and U7 decision |

The [offline witness checker](round-six/README.md) is synthetic. The [U7 draft](https://github.com/nick-boss-tech/solr/commit/fa638e4250390f30d2d9f3c276eb65e60e926a79) is separate and untested. Keep both outside the production change.

### 6A+ correctness

**Core and SolrCloud developer.** Establish the baseline for the two test changes in both runners. The checkpoint can only answer the 6A regression question. It cannot pass the unfinished 6B demonstration.

1. Reconcile the Solr 10 fork with the [newer upstream core changes](https://github.com/apache/solr/blob/fb359bdaf521d9ab09bab56e8f4a3159e8b69ff8/solr/core/src/java/org/apache/solr/handler/admin/api/UpgradeCoreIndex.java#L188-L209). Check the current draft for further movement. Keep the writable coordinator, ownership checks and bounded rewrites. The [draft collection command](https://github.com/apache/solr/blob/fb359bdaf521d9ab09bab56e8f4a3159e8b69ff8/solr/core/src/java/org/apache/solr/cloud/api/collections/UpgradeCollectionIndexCmd.java#L112-L137) still switches the collection to read-only.
2. Reproduce the [soft-commit follower case](https://github.com/apache/solr/blob/fb359bdaf521d9ab09bab56e8f4a3159e8b69ff8/solr/core/src/test/org/apache/solr/handler/admin/UpgradeCoreIndexCloudTest.java#L340-L361). The [fork check](https://github.com/nick-boss-tech/solr/blob/1541ef603bd674db4f05dedb3732964ba0681b41/solr/core/src/java/org/apache/solr/handler/admin/api/UpgradeCoreIndex.java#L517-L533) examines the searcher. Persist old metadata, let the visible reader advance and inspect the last hard commit independently. Neither `checkOnly` nor the early no-work return should certify an old durable index. A check must not commit. Verify the real upgrade clears both views.
3. Verify that a rewrite requiring version checks stops before an unsafe re-add when the update log or a document version is missing. Exercise a requested custom update chain on the core path through forwarding to both copies. Preserve the collection request schema. Record which differences reproduce on this branch, then fix only demonstrated gaps with focused before/after evidence.

**Exit** when both execution modes pass on the resulting head, with the historical fixture enabled and the focused regression results recorded. Split out an unresolved correctness problem before proceeding.

### 6B reconnect

**SolrCloud test developer.** Keep this slice test-only. In `RealCloudRewriteOverlapTest`, reuse `UpgradeStatusReader` and `UpgradeReplyProbe`. Compose the rewrite hooks and restore failure in one test factory. Preserve the existing no-upgrade, paused and unpaused controls.

Run the following cases on equivalent fresh Solr 9 restores with independent writes and follower searches through reconnect. Compare two retained generated-client reads with raw JSON and inspect actual policies and segment versions on both NRT copies.

| Case | Required evidence |
| --- | --- |
| Reply delivered | One POST and one command start. Verify child IDs and dispatch counts, all-copy validation and restoration of owned policies. |
| Reply lost after acceptance | A fresh client on the other node reads the same ID. Match the control's execution and dispatch counts. Verify this run's RF=2 acknowledgements against both copies, including exact versions and the delete. Require genuine unpaused rewrite overlap. |
| Reply lost and one owned restore fails | Parent failed, shard validated, cleanup failed. The affected policy is `UNKNOWN` and the peer is `RESTORED`. Check the real wrappers and original policy identities. |
| Child activity uncertain | Retain the last confirmed child state, keep cleanup `DEFERRED` where ownership is unresolved and avoid unsafe restoration. Exercise this separately from cleanup failure. |

Missing history leaves an unknown outcome. No replay, fallback or implicit status deletion. Treat absent overlap as inconclusive. Capture what a second operator still cannot see while the job runs. A lost client reply exercises reconnect only. Coordinator loss belongs to R1.

### 6C refactor

**Collections developer.** Use the passing 6B scenarios to protect a behavior-preserving refactor. Keep the existing collection lock, both runners, V1 compatibility and the typed V2 adapter. Preserve request and result fields, ordering, exception causes and child scheduling.

* Keep `UpgradeCollectionIndexCmd` responsible for preflight, shard sequencing and publishing the terminal result. Extract a pure `UpgradePlan` for eligible replicas, topology and writer order. Recheck topology before mutation.
* Move the per-shard work into `UpgradeShardExecutor`. Protect writers, upgrade the leader then NRT followers, wait for every copy including replicating TLOG and PULL followers, then restore only policies this invocation owns on stable targets. Keep actual rewrites in `UpgradeCoreIndex`.
* Keep one lifecycle in `UpgradeShardState`. The [terminal mapper](https://github.com/nick-boss-tech/solr/blob/1541ef603bd674db4f05dedb3732964ba0681b41/solr/core/src/java/org/apache/solr/cloud/api/collections/UpgradeShardState.java#L133-L155) infers failed cleanup when the command exits in `CLEANUP`. A running observation in that phase must allow restoration to be in progress. Test that distinction, failed restoration after validation, deferred cleanup and partial results. Avoid a second phase enum or public progress API.

**Exit** when plan and state tests, replica ordering, ownership, failure paths, retained responses and the complete 6B scenarios still pass. Keep any newly discovered behavior change separately reviewable.

### 6D contract

**V2 API, SolrJ and documentation developer.** Exercise the generated client and raw HTTP on the same fixture. Update the operator example to save the ID before submission and use a fresh authorized client after a lost reply.

* Verify one `POST /api/collections/{collectionName}/upgrade-index`, with a concrete collection and required nonblank `async`. Check aliases, invalid timeouts, duplicate tracked IDs, submit versus read permission and V1 compatibility. The convergence timeout applies per shard after writers finish. A client deadline ends only that wait.
* Verify repeated `GET /api/cluster/commands/{requestId}` for success, partial failure and cleanup failure. Distinguish missing, denied, explicitly deleted and genuinely expired or evicted history. Prove the applicable retention mechanism or record any untested case. Keep node-local child checks on the accepting node. Allow explicit deletion in its own control. Never delete while polling, resubmit automatically or fall back to another API.
* Record tested client/server combinations and remaining version-skew gaps. Check the generated schema and reference guide. Give operators next steps for validated, failed, deferred and uncertain outcomes. Do not infer safe takeover.

**6D interpretation.** [Compare the existing admission example](../upgrade-solrj/reference-checks.md#collection-commands) when explaining absent history. A missing ID alone cannot distinguish an executor rejection from a completed command whose history was deleted. Keep the saturation test separate. Recheck the mode probe if a future integration constructs a runner for ConfigSets in both modes.

**Decision after 6D.** Use the 6B evidence to identify the minimum missing operator information. If needed, propose a bounded U7 experiment for phase, confirmed movement and pending replicas across both runners. Address generation, authorization, retention, polling cost and a deliberately stalled replica. Unchanged phase alone cannot prove a stall. Leave U7 implementation, shared execution, replay and host-loss durability outside Round 6.

### Verification and handoff

Before claiming a dependent job, match its predecessor's report, published branch and successful Linux receipt to the same full commit. Record that commit in the claim and branch from it. A release alone does not establish readiness. If an input moves, reconcile it before starting.

Use a clean isolated worktree and publish only scoped commits to the assigned fork branch. Request Linux proof under a separate gate ID for each candidate. Include fresh XML, the focused tests, [regression and fixture commands](next-build-20261224.md) adapted to the actual head, Overseer and distributed modes, formatting, tidy and root checks. Require the trusted stopped Solr 9 fixture, set `SOLR_REAL_CLOUD_BACKUP` and check for unexpected skips. Include OpenAPI, generated SolrJ and guide checks for 6D. A repair needs fresh proof. Report the output SHA, gate and receipt status, limitations and next input.

No Windows Gradle, live TEST start or restart, deployment or upstream publication. Keep private workload evidence separate. The [forwarding comparison](https://github.com/nick-boss-tech/solr/blob/aaf0f2695d32fd84223030e90ede5de8d441cf86/records/assignment/writable-upgrade-stream-controls-dev-20261224.json) has its own assignment.

## Progress after the Cloud rehearsal

**[Round 5 and independent CREATE follow-up](round-five-and-create-20261224.md)** · Fresh distributed and Overseer controls and V2 arms reconciled acknowledged writes and cleanup, but neither initial V2 arm witnessed movement around the marker request. Later diagnostics recorded returned rewrite attempts during and after an acknowledged old-target write; none met the original same-batch criterion. Independent target-version probes in both command modes captured the old version on a target re-add ordered after the successful marker response; the acknowledged new value and version remained on both replicas. The separate same-batch requirement remains an acceptance decision for the wrapper workload. Bounded telemetry exposed observer lock contention and short selector windows; a fixed yield and a bounded reservation did not reliably prevent contention. A previous unmatched write remains unknown. O1 passed 28 tests without skips, tidy and the root check with Antora excluded on its repaired head; this is direct development evidence, not a formal gate. Shared TEST remains on hold.

**[Rewrite witness, in-place fixture and resource diagnosis](witness-inplace-resource-20261224.md)** · Fresh exact-candidate real-backup tests passed in both command modes, with four and six unpaused old-target/rewrite-movement witnesses and verified in-place transaction-log operations on both NRT copies. A separate loopback wrapper exercise required in-place execution and checked both replicas in a control and a 50,000-document V2 run; the old marker conflicted without replay and terminal child cleanup was retained. The 150,000-document resource-stop reproduction captured heap readings above the existing 85% limit; the original missing sample remains unknown. The Java witness and standalone wrapper experiment are separate evidence; the later wrapper target-version observations and their remaining same-batch limit are described above.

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
| U6 · Real segments | Fresh real-backup Cloud tests on the repaired candidate recorded four and six qualifying unpaused old-target/rewrite-movement writes in the two command modes. Separate instrumented wrapper traces in both modes capture a post-response target re-add carrying the old version, with acknowledged effects retained. | The wrapper's stricter same-batch condition remains unmet; assess the two criteria separately and quantify sustained traffic and host-loss behavior separately. A returned attempt can be a version-conflict drop. |
| O1 · Independent CREATE | [Repaired head](https://github.com/nick-boss-tech/solr/commit/9c7bc2eb21c343b7752827ab2707afe3f3c915f7) passed direct focused tests in both modes, regression, tidy and a root check with Antora excluded. | Formal exact-head gate and independent upstream-readiness review remain; the fixture is HTTP/1 without TLS or failover proof. |
| U3–U5 · Coordination | The exact-head state and Cloud suites passed in both configured modes, covering child state, ownership controls, partial results and cleanup-only failure; retained success results were compared through generated SolrJ and JSON. | A full disconnect/reconnect demonstration, external observability and ownership across coordinator restart remain open. Do not infer safe takeover. |
| U7 · Progress | [Observation model](https://github.com/nick-boss-tech/solr/commit/fa638e4250390f30d2d9f3c276eb65e60e926a79) drafted. Its seven tests remain unrun. Reassess after 6D. The U6 fixture records bounded movement on one leader in one JVM. | What progress information would an external observer need when a replica stalls? Missing or stale telemetry must remain unknown. |
| B0 · Counter paths | The two-NRT tests verified transaction-log execution paths in both modes; a separate disposable DocValues-only schema and wrapper required in-place execution and checked both replicas in control and V2 trials. | The current shared TEST control is ineligible for in-place updates. Any live in-place trial needs its own reviewed configuration and restore. |
| S1 · Workload transport | The fixture-only wrapper and observer passed bounded real two-replica controls and V2 runs; independent traces establish post-response target-attempt ordering and capture its old version in both command modes. Earlier fake-process checks cover selected failure paths. | Resolve the separate same-batch acceptance question; independently review authenticated transport, live collectors, release binding and adverse-response behavior before any shared TEST proposal. |

O1 remains the first proposed upstream contribution once independently validated. The U3–U5 tests are now direct Linux evidence on the fork; the integrated disconnect/reconnect demonstration and O2 remain open. No general framework or new retry endpoint is assumed.

[Upgrade implementation](#u-demonstrate-a-writable-upgrade) · [Client observation](#o-reuse-safe-observation-across-commands) · [Failure experiments](#r-find-the-limit-of-the-upgrade-specific-design) · [Upstream release order](#upstream-release-order) · [SIP criteria](#when-to-propose-a-general-sip)

## Original adapter baseline

The [fork adapter](https://github.com/nick-boss-tech/solr/commit/bd6448d4e9cd52d768c05270db124ed8cc92e5af) on `writable-upgrade-v2-command` submits to the existing collection coordinator. [Linux results](../writable-upgrade-v2-linux-gate-20261224.md) and the [receipt](https://github.com/nick-boss-tech/solr/blob/d4cf15d4c305d78ef04ba673052340690181a629/records/receipt/writable-upgrade-v2-linux-r1-20261224-receipt.json) cover OpenAPI, generated SolrJ, formatting, one focused traffic test and 38 combined test executions with no failures or skips. [Packaging](../writable-upgrade-v2-slim-shell-20261224.md) passed separately. The traffic fixture used simulated old metadata and two NRT replicas. The [later integration](progress-20261224.md) adds lost-reply checks and a standalone conversion. Failover, sustained load and stronger write durability remain open.

[Upstream collection upgrade](https://github.com/apache/solr/pull/5406) remained a draft at [fb359bdaf521](https://github.com/apache/solr/commit/fb359bdaf521d9ab09bab56e8f4a3159e8b69ff8) on the 25 December check. The [author prioritized replica correctness](https://github.com/apache/solr/pull/5406#issuecomment-7781108550) and [another contributor offered to help with V2](https://github.com/apache/solr/pull/5406#issuecomment-7786553172). Recheck the current head and ownership before offering a patch. Keep upstream work separate from the fork demonstration.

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
| U7 | If warranted, expose bounded progress for the running upgrade in the fork. Start with phase, last progress and pending replica count. | U3 and the 6D decision | Show movement and a deliberately stalled replica. Stale or unavailable data stays distinct from zero. Keep IDs out of metric labels. Review visibility and polling cost before proposing public fields. |

**[First demo in 6B](#6b-reconnect).** Lose the POST reply while writes and searches continue. Reconnect from another node, observe the original task and show successful validation and policy restoration. Repeat with one failed cleanup and show the different operator outcome. Use the U6 witness. Reassess U7 after 6D before claiming externally visible progress. Keep the [matched workload](shell-acceptance.md) separate from synthetic Linux evidence. Compare no upgrade, V1 and V2 on the same build with equivalent restores. Report staleness, latency, observed overlap, per-copy effects and remaining uncertainty.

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
