# SolrJ retry overhaul: assignment wishlist

> **[Current work and finish criteria](upgrade-solrj/README.md)** · Assignment history and experiments. Use the [SolrJ delivery plan](solrj-retry-index.md#delivery-plan) for J1 through J3.

**24 December follow-up.** The [writable upgrade and V2 wish list](writable-upgrade-2026-12-24/wishlist.md) applies the retry and delivery controls to a two-replica workload. Its [shell checks](writable-upgrade-2026-12-24/shell-acceptance.md) distinguish client retries, core recovery and collection maintenance.

> **22 December delivery update.** The [matched real-server review](solrj-mixed-delivery-receipt-review-20261222.md) records successful responses with iterator documents absent in selected requests on both heads, and XML errors after partial effects. The two seeded runs agree; the intended mixed-input contract and real-world frequency remain open. The separate iterator retry investigation is not covered by this initial-delivery test.

> **21 December writer update.** The [direct-writer gate and contract review](solrj-mixed-update-contract-20261221.md) establish different XML and JavaBin serialization for mixed sources, with intended semantics still unclear. At that point, matched real-server and Cloud delivery fixtures were published with Linux gates pending; their later results are linked above. This is distinct from the iterator-only retry investigation.

> **21 December update.** Start with the [retry index](solrj-retry-index.md). Packages 4–6 below now distinguish the [historical Apache retry](solrj-apache-jetty-replica-cut-20261221.md), [Jetty’s admission checks and observed failures](solrj-jetty-connection-liveness-20261221.md) and [processor effects](solrj-replica-loss-recovery-20261221.md#second-pass-on-server-side-processing). The assigned work and priorities have not changed. The evidence section dated December 18 remains a historical snapshot.

> **20 December update.** Start with the [current tracker](solrj_cloud_issue_tracker_20261220.md),
> the decisions and packages 16–21 below, and the [second premise pass](solrj_cloud_second_pass_availability_retry_history_20261220.md).
> The [prioritized workboard map](solrj_retry_workboard_map_20261220.md) links
> each package to existing or newly posted work and records its dependencies.
> The [19 December audit](solrj_retry_wishlist_audit_20261219.md) is historical:
> its two-test list is not the complete remaining work. This is a wishlist,
> not a claim that all adjacent work must ship in one PR.

**Working document, 18 December 2026.** This wishlist supports assignments for a major SolrJ retry change. It is not a set of jobs or an approved design. The [premise audit](solrj_premise_audit_20261218.md) explains what the investigation establishes and what remains uncertain.

The goal is to let maintainers choose how SolrJ should recover from failures without hiding duplicate writes. There are two connected problems. A shutdown can leave the client unsure whether a request ran. A Cloud batch can partly succeed before another route fails. A solution to one does not automatically solve the other.

## Evidence as of 18 December

The [recovery report](https://github.com/nick-boss-tech/solr/blob/aceb0f34bb4f978c45762c2d6d9611eb084f568e/records/report/solrj-batch-evidence-recovery-linux-r1-20261218.json) and [recovered archive](https://github.com/nick-boss-tech/solr/tree/3e92c9db4a8fcea522ad63f00290f03205c1725f/recovery-20261218) give these results. All ten files in its manifest match their SHA-256 checksums.

| Area | Evidence | Limit |
| --- | --- | --- |
| Duplicate writes | An earlier [two-shard test](https://github.com/nick-boss-tech/solr/blob/7fe1280a5c1194b6e973504256dbc07760bc9356/gate-evidence-20261218/obs-baseline.log#L893-L905) recorded six applied increments on A when B's failure was injected. | B's failure was injected at the load-balancer boundary. Production frequency and the original shutdown path remain unknown. |
| Protocol diagnostics | The [batch log](https://github.com/nick-boss-tech/solr/blob/3e92c9db4a8fcea522ad63f00290f03205c1725f/recovery-20261218/batch.log) shows an invalid abbreviated commit during worktree setup and three leg exits of 1. The recovery report says the protocol logs were never created. | No protocol result is established. Check the runner and exact full head before a new run. |
| Shutdown sampling | Both uncut controls report success. The current and historical sampling legs fail during warm-up after 32 and 131 immediate-close samples. | Neither sampling run completed the planned arms. Do not compare the incomplete counts as rates. |
| Cloud comparison | Both test commands failed compilation on `assertBusy`. | Neither reached its routing assertions. The comparison also used a base without the later 503 change. |
| Body and intervening writes | The batch log records zero exits and the Gradle logs report success. | The recovery report says XML was overwritten. Per-case events and skips are not independently established. |
| Receipts | The six jobs have reports but no canonical receipts in [board snapshot aceb0f34bb4f978c45762c2d6d9611eb084f568e](https://github.com/nick-boss-tech/solr/tree/aceb0f34bb4f978c45762c2d6d9611eb084f568e). The routing baseline is open. | No production fix has passed an exact-head gate. The open baseline contains the same suspect `assertBusy` call. |

The recovery report attributes the missing protocol logs to its runner. The batch log independently shows the invalid abbreviated reference and nonzero exits. The exact chain of runner failures remains to be checked.

## Design decisions to take to maintainers

These choices should guide implementation. They do not require all diagnostics to finish before candidate work starts.

1. **Unknown outcome.** Return an explicit error by default, classify selected operations as replayable, or retain the present default with a conservative option. Compare availability, duplicate effects, concurrent writers and migration.
2. **Partial Cloud batch.** Return a failure when replay would repeat completed work, or retry only a route proven unprocessed. Also consider whole-batch replay under an application policy. State what each choice requires when leaders change.
3. **Public contract.** Decide whether `isRetriable()`, a richer request policy, an exception change or internal delivery metadata is appropriate. Keep body reconstruction separate from permission to repeat effects.
4. **Scope and release.** Decide which changes belong together and which releases can take their behavior changes. Compatibility is a cost to evaluate. It is not a veto.
5. **Stronger guarantee.** Decide whether durable server-side operation IDs deserve a separate design. Do not promise exactly-once execution from a client-side retry rule.

The [maintainer review](solrj_retry_maintainer_review_20261218.md) compares a conservative Cloud boundary with route-only recovery. The [design choices](solrj_retry_design_choices_20261218.md) cover the broader default. Neither is an accepted contract.

### Availability decisions requiring separate evidence

| Decision | Potential benefit | Potential cost | Evidence and next question |
| --- | --- | --- | --- |
| Stop replay of a possibly applied multi-route batch | Avoid repeating an increment or other non-idempotent operation on an already applied route. | A first-route 503 or stale-route 404 can become a caller-visible failure even if a later retry could succeed. | The [r7 comparison](https://github.com/nick-boss-tech/solr/blob/7e941b796b0fea918b42faeebe9921f54714febe/records/receipt/solrj-taskmgmt-404-paired-linux-r7-20261219-receipt.json) recorded five setup 404 failures on r6 versus none on its Apache parent; it is one matched run, not a rate. Compare default multi-replica routing, a genuinely unsent first attempt, a successful alternate and exhausted endpoints, plus both dispatch modes and actual effects. Ask maintainers which availability cost is acceptable. |
| Reject a collection reference known to have been replaced | Avoid knowingly dispatching to old cores, including when a recreated collection reuses a version. | A fresh lookup may fail during a provider outage even if some old routes still work. A signal not marked stale is not proof the topology is current. | [R8](solrj_cloud_r8_receipt_review_20261220.md) tests the r6-based control against r8 after a ZooKeeper watcher sees replacement; it is not an Apache-baseline comparison. Test unseen or coalesced changes, HTTP and ZooKeeper, unchanged/removed/recreated collections, and new versus reused clients. |
| Return a successful update response if the following local refresh fails | Avoid retrying an acknowledged write merely because a metadata lookup failed. | Evicting the cached entry can make a later read require a failing refresh; this must not be hidden by the successful update result. | The [r18 control](https://github.com/nick-boss-tech/solr/blob/589e919da280739e432e56591302d1d56cc97044/r17r18-20261219/r18/leg1-ctrl-read.log) recorded two updates and counter 2 after an injected state hint and failed lookup; the read succeeded. The candidate test did not compile. Require the [r18b paired result](https://github.com/nick-boss-tech/solr/blob/58891e49a21bb917312f8b84dd910c26ef1c140a/records/gate/solrj-cloud-reads-linux-r18b-20261219.json), with caller outcome, sends, direct value, read status and recovery. |
| Keep last-known state when refresh fails | Can preserve availability when nodes can still serve work during a state-provider outage. | A returned snapshot may name removed or replaced cores, produce incomplete or stale reads, or misroute a write; the failed refresh can add latency. | [PR 5484](https://github.com/apache/solr/pull/5484) proposes fallback. [R10](https://github.com/nick-boss-tech/solr/blob/7e941b796b0fea918b42faeebe9921f54714febe/records/receipt/solrj-cloud-cache-fallback-linux-r10-20261219-receipt.json) compares separate diagnostic branches and mock old-core dispatch; do not claim it proves current-head behavior. Compare unchanged versus known-replaced and unknown state, reads versus writes, both providers, actual outages and recovery, with direct data checks and latency. |

An acknowledged write, a known-obsolete reference and a possibly stale
reference are distinct states. Continuing to read from an old snapshot is a
compatibility and correctness choice, not proof that replaying a write is
safe. The default TTL, live-node cache, leader forwarding, caller retries and
concurrent operations also affect observed availability. Do not select a
policy solely from a successful or failed request count.

### Practical order and current ownership

At [board snapshot `58891e49a21bb917312f8b84dd910c26ef1c140a`](https://github.com/nick-boss-tech/solr/tree/58891e49a21bb917312f8b84dd910c26ef1c140a/records),
the r17b, r18b, r19 and r20 jobs had claims but no canonical receipts; a claim
is not a running process or passing result. The [r16 evidence recovery](https://github.com/nick-boss-tech/solr/blob/58891e49a21bb917312f8b84dd910c26ef1c140a/records/assignment/solrj-cloud-r16-evidence-followup-linux-20261220.json)
and [paired retry-path investigation](https://github.com/nick-boss-tech/solr/blob/58891e49a21bb917312f8b84dd910c26ef1c140a/records/assignment/solrj-cloud-retry-paths-investigate-linux-20261220.json)
were open and unclaimed. The original Windows test-development claim was
stalled; the [preserved candidate-side draft](https://github.com/nick-boss-tech/solr/blob/411782465c948b249f0a937b06b4d7491cbfc6ff/solr/core/src/test/org/apache/solr/cloud/CloudOtherRetryPathsTest.java)
is uncompiled, untested and lacks the matching base. Do not create a duplicate
job or treat lease expiry as proof that an executor stopped.

1. Recover r16 evidence and receive/review the existing r17b/r18b/r19/r20
   results at their exact heads; diagnose failures and missing legs.
2. Complete the existing Linux investigation for packages 16–18. Compare
   default multi-replica and outage cases as separately scoped work, after
   checking whether existing gates cover them.
3. Decide which confirmed risks and availability changes are inseparable from
   the selected contribution and which remain explicit follow-ups. Reconcile
   the public coordination on PR 4829 and the overlap with PR 5484 and PR 5543.
4. Review the selected diff; run matched base/candidate/mutation and the
   required repository checks on its final head. Obtain independent and human
   review, update the draft and submit only with the existing authorization.

The steps distinguish candidate readiness from broader product work. They do
not declare that every source-derived risk must become a blocker or that a
diagnostic branch is eligible for promotion.

## Work packages

**Priority 1** items can begin independently. Their order is not a requirement to finish every investigation before writing code. **Priority 2** items depend on the chosen contract or a concrete candidate. **Explore** items are options with their own scope and proof.

### 1. Own the design and integration - Priority 1

- **Deliverable:** A decision record and behavior matrix for endpoint, route and whole-request retries. Include one concrete example for each option and its application-visible result.
- **Acceptance:** Cover unknown outcomes, partial success, consumed bodies, earlier attempts, retries by the application, concurrent writes and 503 shutdown recovery. Recommend a direction while preserving genuine maintainer choices.
- **Inputs:** [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341), [PR 4829](https://github.com/apache/solr/pull/4829), the issue map and premise audit.
- **Boundary:** Credit [the preceding discussion](https://github.com/apache/solr/pull/4829#issuecomment-5920255594), which said the related work would be held until that PR lands. Reconcile that coordination and the current heads before a public contribution. The focused investigation can continue; its existence does not settle the joint design or authorize upstream communication.

### 2. Repair the Cloud regression and recovery controls - Priority 1

- **Deliverable:** A test-only branch on a verified base with the `assertBusy` compilation issue fixed. Add a B-fails-once-then-recovers case and a first-route-unsent control.
- **Acceptance:** Record actual route attempts, persisted values and caller result. Exercise sequential and parallel routing, each primary failure order, stale state and the later commit or delete-by-query path where each adds distinct proof.
- **Comparison:** Base and candidate must use the same test source. When comparing transport behavior, put both implementations on an equivalent base that includes the 503 change, or explicitly account for the difference.
- **Linux:** Post a separate gate for each exact test head. Compile or setup failure is inconclusive.

### 3. Implement a Cloud candidate - Priority 1

- **Deliverable:** A reviewable production branch for either a conservative replay boundary or a route-only alternative. Describe why the selected option fits the observed failure.
- **Acceptance:** A shard-local error must not establish that other routes are untouched. Account for sequential and parallel work, in-flight outcomes, prior lower-layer attempts and failures after routed writes. Preserve causes and needed state refresh. Document partial success.
- **Controls:** Keep safe first-send recovery, successful endpoint failover and ordinary queries working where the selected contract permits. Record any intentional behavior change.
- **Inputs:** The [experimental candidate](https://github.com/nick-boss-tech/solr/blob/f2aa3d0e82dfb569999ecfe010cc371f521f9a83/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L381-L397) is a starting point only. Its planned-route count can suppress recovery before any route was sent.

### 4. Establish the Jetty transport signals - Priority 1

**What we already know.** [The December 18 design](solrj-http2-race-design-2026-12-18.md) identified the GOAWAY boundary and the risk of interpreting a missing callback too strongly. [The December 21 source trace](solrj-jetty-connection-liveness-20261221.md#where-the-race-occurs) follows the multiplexed pool, channel, session, write and listeners. Jetty already rejects some closed connections. A local commit callback requires no server acknowledgement.

- Map each attempt to **no output**, **peer explicitly rejected processing**, **outcome unknown** or **response received**. Keep the actual exception, body state and stream identity alongside the classification. A sent but excluded stream needs a different explanation from `RequestNotSentException`.
- Start with the [real-peer assignment](https://github.com/nick-boss-tech/solr/blob/33fac0912ebc63ed4f4024de26ec54adb1370041/records/assignment/solrj-retry-protocol-real-peer-linux-20261220.json) and reconcile the [earlier work](solrj_retry_workboard_map_20261220.md). Verify excluded and in-range GOAWAY, REFUSED_STREAM, refusal, abrupt close and lost response after application. Record protocol, stream IDs, listener order, exception chain, peer effects and any retry already performed by Jetty. Separate sync and async evidence.
- For the marker, compare first write, first DATA, listener execution and failure handling. Test a streaming body with a verified first effect and a failure before notification if the state machine permits it. An absent callback alone cannot settle the ordering.

### 5. Investigate the shutdown race - Priority 1

**Jetty reservation gate complete.** The [Linux receipt](https://github.com/nick-boss-tech/solr/blob/ac2075903fb9d753c143d8958a82833b0f818a41/records/receipt/solrj-admission-timing-linux-r2-20261221-receipt.json) and [verified results](solrj-jetty-admission-r2-20261221.md) show all 16 unforced immediate reservations with visible input shutdown were rejected. All 65 sampled committed failures had open input before the lock. Only the forced pause yielded acceptance after visible shutdown. Prioritize package 4’s real-peer work. Keep production behavior unchanged.

**Separate SolrJ headers gate complete.** The [receipt](https://github.com/nick-boss-tech/solr/blob/d50351bc04d91f0661e0ea4bc1049cd6a2cbd4ca/records/receipt/solrj-headers-timing-linux-r2-20261221-receipt.json) and [verified headers results](solrj-jetty-headers-r2-20261221.md) show four early warnings, all on requests already marked unsent. All 28 committed failures in the sample arms had open input at headers.

**Round 1 ended with incomplete evidence.** The [Linux receipt](https://github.com/nick-boss-tech/solr/blob/b91d36202ea6f9fae36c4465d0b668b93f76886b/records/receipt/solrj-admission-timing-linux-r1-20261221-receipt.json) records an agent startup failure and one completed baseline. Of 200 immediate closes, 22 reached commit. Their input state before reservation is unknown. [The evidence review](solrj-jetty-admission-r1-20261221.md) proposes measuring the flag at Jetty’s headers callback first, where SolrJ could still intervene. Keep that measurement separate from the [stream reservation protocol](https://github.com/nick-boss-tech/solr/blob/988f4f634688912e2c52d6bcc5f162706f8bc996/dev-tools/jetty-admission/README.md).

**What changed.** [The Apache comparison](solrj-apache-jetty-replica-cut-20261221.md) attributes much of the historical robustness to a whole-request retry after a missing response. The test also selected any-replica mode less often. [Recovered delivery events](solrj-jetty-connection-liveness-20261221.md#what-the-linux-traces-add) show both sides of the race. Across two immediate-close samples, 29 shutdown failures had the unsent marker and zero commit callbacks. Six lacked the marker and recorded commit. The same stack cannot distinguish them. Warm-up failures are already separated in these runs.

| Keep these controls separate | What the next evidence must show |
| --- | --- |
| Original PR 5098 caller, reused client, randomized routing, no opt-in | Record whether the cut follower was selected. Add a forced follower-first companion with an eligible leader. Keep natural misses visible. |
| Saric’s immediate-close probe | The [reservation probe](solrj-jetty-admission-r2-20261221.md) ran before the lock. If further timing evidence is needed, pair headers and the input state at the decision under the lock on the same attempt. Record stream identity, acceptance and commit. |
| [PR 5543](https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/LBJettySolrClientDroppedConnectionTest.java#L78-L125), direct load balancer | Preserve the paused proxy and close at commit. Confirm the fault actually fired, count sends and inspect the returned endpoint. A ping timeout before commit bypasses this case. |
| Held reply after verified application | Read the leader counter before cutting the response, then verify the final counter and alternate attempts. Guard against replay even if the caller sees the same exception. |

**Decision rule.** Reopen a guard proposal if a natural request with open input at headers shows shutdown at the reservation decision, acceptance and commit. Check healthy peers, unrelated multiplexed streams and latency. If useful evidence arrives only after output, stop claiming a passive check can solve that case. A lower observed rate, a fixed sleep or a changed caller cannot establish recovery of the original failure. Coordinate with package 4 before any Linux work.

**Historical comparisons.** If needed, hold the fixture and routing constant across clients. Count first-attempt failures separately from Cloud resubmissions and successful alternate responses. Keep Apache’s idle validation and immediate reuse as separate arms.

### 6. Define request and body replay contracts - Priority 1

**22 December.** Compare [fresh and reused requests](solrj-mixed-update-contract-20261221.md#what-should-clearing-a-request-mean) separately from two active sources. The [route audit](solrj-mixed-delivery-receipt-review-20261222.md#second-pass-on-the-fixture) found a same-shard omission too. Control both placements in future tests. The [real-peer observations](solrj-update-delivery-map-20261222.md#follow-the-evidence-across-failures) distinguish a refused connection, rejected stream and missing response. No broader retry contract has been chosen.

**Processor control.** Use the [server-side counterexample](solrj-replica-loss-recovery-20261221.md#second-pass-on-server-side-processing). Send the same scalar document to a normal handler and one with an atomic increment configured through handler defaults. Verify effective parameters, processor calls, versions and leader values after a lost reply. Include an intervening writer. Keep caller-authorized replay as an independent case. Changing the original add to opt in leaves its default availability question unanswered.

- **Deliverable:** A request and writer matrix, with a prototype API only if it helps compare alternatives.
- **Acceptance:** Cover materialized updates, iterators, streams, wrappers, custom writers and custom processors. Test whether the actual body can be recreated independently of whether repeating its effect is acceptable. Include non-update admin and security requests.
- **Versions:** Treat `_version_=1` as an existence check, not an exact version. Examine exact-version conflicts and suppressed conflicts without claiming batch atomicity.
- **Evidence:** The existing body runs report success, but their per-case output and XML were overwritten. Recover no more than exists and run a new focused gate where the missing cases matter to the proposed API.

### 7. Address retry budgets and concurrent work - Priority 2

- **Deliverable:** A concrete accounting model for endpoint and Cloud attempts, deadlines, interruption and cancellation.
- **Acceptance:** Show how nested retry layers avoid unbounded multiplication. Account for a route still running when a different route fails. Preserve useful errors and avoid logging update bodies or credentials.
- **Dependency:** Coordinate with the chosen Cloud and transport designs. A common deadline is one option, not a required API.

### 8. Verify a production candidate on Linux - Priority 2

- **Deliverable:** A separate gate and receipt for each proposed production head, with reviewable links to fresh evidence.
- **Acceptance:** Run the same meaningful regression against the base, candidate and a focused guard-disabled mutation where applicable. Show the expected assertion on base and mutation, and the intended result on the candidate. Include first-send and failover controls, relevant suites, formatting and build checks. State skips and environment limits.
- **Evidence:** Record the full source head, commands, exits, test results and required artifacts. A setup failure is not proof of the defect. A diagnostic receipt does not verify a different production head.
- **Host:** Linux gate execution follows the existing assignment and host rules. This Windows workstation prepares code and hands off the gate.

### 9. Document behavior and migration - Priority 2

- **Deliverable:** A release note, user guidance and PR description matched to the final implementation.
- **Acceptance:** Explain possible partial success, errors after unknown outcomes, safe and unsafe replay examples, concurrent-writer tradeoffs and migration for callers that retry exceptions. Cite actual verification and list unresolved limits.
- **Coordination:** Update the [working PR draft](solrj_retry_pr_body_20261218.md) after the code and tests exist. Keep the human-review checkbox accurate.

### 10. Explore route-only recovery - Explore

- **Deliverable:** A small design or prototype for retrying only work known not to have been processed.
- **Acceptance:** Show how the request is rebuilt after leader or routing changes, how mixed or in-flight outcomes are represented, and how later commit and delete-by-query phases behave. Compare complexity and recovery against the conservative boundary.
- **Choice:** This may be part of the first PR if the evidence and maintainers favor it. It is not automatically deferred or required.

### 11. Explore durable server-side deduplication - Explore

- **Deliverable:** A separate design for operation identity and replay after a lost response.
- **Acceptance:** Analyze atomic recording with the write, recovery and leader changes, shard routing, identity scope, retention and expiry, reused IDs with different bodies, and update processors or external side effects. State the precise guarantee and failure boundaries.
- **Boundary:** Do not describe this as an existing Solr guarantee or require it to land with the client fix.

### 12. Make Linux evidence collection reliable - Priority 1

- **Deliverable:** Repair or replace the batch runner and document a minimal per-leg evidence procedure.
- **Acceptance:** Use the full source SHA, verify checkout and command arguments, preserve stdout, stderr and fresh test artifacts before the next leg, and record exit status even on setup failure. A deliberately invalid head or command must fail visibly without being reported as a completed protocol test.
- **Recovery:** The recent XML was reportedly overwritten. Do not invent results or keep searching indefinitely. The older transport-event recovery assignment remains separately stalled and its executor's state is unknown.

### 13. Avoid old routes after collection recreation - Priority 1

The [paired Linux run](https://github.com/nick-boss-tech/solr/blob/acf6a10799cfbb735b82eef4e9e0c7c40abb2bf2/records/receipt/solrj-taskmgmt-404-paired-linux-r7-20261219-receipt.json)
failed five of nine setups on the proposed patch. Its parent passed all nine.
The client can still hold old core addresses after a different client deletes
and recreates a collection under the same name.

- Keep one writer open. Move both shards to a different node and wait for
  that writer to observe removal and replacement. In both dispatch modes,
  require two sends to the new leaders, a successful call and one increment
  per leader. Read each counter directly with distributed lookup disabled.
- With deletion alone, require the next request to fail before dispatch.
  Pause a refresh across replacement with the same state version. Check what
  the waiting caller gets and what the next lookup returns. A normal cache
  hit should not fetch the collection again.
- Run unchanged `TestTaskManagement` with the original TLS settings. Keep
  this workload separate from the cases that wait for watcher delivery.
  Review the API cost and cache behavior for providers without that signal.
- If integrating [PR 5484](https://github.com/apache/solr/pull/5484), run
  the [outage and replacement cases](solrj_retry_cache_review_20261219.md#the-fallback-decision).
  Let an entry expire normally, then separately replace its source before
  and during a failed refresh. Check the waiting writer's destination as
  well as the cache. The [r10 gate](https://github.com/nick-boss-tech/solr/blob/3f9b6de220df7ebb821338fd9ce2c9029fc8371b/records/gate/solrj-cloud-cache-fallback-linux-r10-20261219.json)
  covers this interaction separately from r8.

### 14. Test ambiguous outcomes and outstanding writes - Priority 1

- Apply both increments, then replace each response with a generic 404.
  Require an error, two route attempts total and two counters of 1. Keep the
  one-success, one-404 tests in both dispatch modes.
- Swap which shard loses its response and which fails before sending.
  Require each failure to be primary once, both causes to remain visible
  and no replay. Changing callback timing alone did not establish this.
- Interrupt the caller with two routes blocked. Verify its interrupt flag,
  then let both operations finish and check for extra sends. Distinguish
  simulated completion from an observed server write.
- Classify failures in [the existing cache count test](solrj_retry_cache_review_20261219.md#what-actually-changed-in-pr-5519)
  separately. A timing-dependent read count cannot establish how often an
  increment applied. Keep the destination and counter assertions exact.

The [paired Linux assignment](https://github.com/nick-boss-tech/solr/blob/8e8b4b303b18288c33cb7939b4dd7977a3699352/records/gate/solrj-cloud-recreation-paired-linux-r8-20261219.json)
covers the first comparison for packages 13 and 14. Its [design and evidence requirements](solrj_stale_404_decision_20261219.md#the-r8-experiment)
describe the two heads and the expected failures. Check the board before
creating another job.

### 15. Exercise the remaining windows with real requests - Priority 1

- Force a change after route selection and before delivery. Include a missed
  or coalesced deletion notification. Check for stale sends, duplicate
  increments and successful routing of a separate later write. Record the
  client and server observations separately.
- Change the collection again during the second refresh read. Check what
  the waiting caller receives and what the cache returns next. See the
  [read sequence](solrj_retry_wishlist_audit_20261219.md#the-next-two-development-tasks).
- Hold a real response while interrupting the caller. Use a barrier and
  direct leader reads to determine which effects can finish after the error.
  Include an independent write and check for any hidden replay.
- Follow a real ambiguous endpoint attempt through the load balancer. First
  establish whether another endpoint can be tried under that configuration.
  If it can, force the last connection to fail before sending. Record every
  attempt and ensure the last failure cannot clear earlier uncertainty.
  The [load-balancer analysis](solrj_retry_wishlist_audit_20261219.md#when-an-endpoint-test-is-justified)
  explains when to pursue that test.
- Use the same tests on a control and candidate. Change one guard at a time
  for negative controls. A timeout, setup failure or skip leaves that claim
  open. Keep HTTP/2 shutdown and the first-route 503 decision visible under
  packages 4 and 5.

### 16. Single-shard partial batch and 503 - Investigate

- **Question:** One direct route can contain multiple documents. Can the first
  non-idempotent operation apply, a later document receive a retryable 503,
  and the original request then be replayed? The current multi-route guard
  does not answer this. This is a code-derived sequence, not an observed
  end-to-end duplicate.
- **Proof:** On matching Apache and candidate test sources, use two same-shard
  increments, a barrier after the first real application, the real second-add
  failure condition, recovery, and a rejected-before-application control.
  Record caller result, exception chain, attempts and both direct leader
  values; report whether the first effect survived. Run applicable sequential
  and parallel modes. Distinguish an injected 503 from a real server condition.
- **Ownership:** The existing paired retry-path investigation above covers
  this; the saved candidate draft is a starting point, not a passing test.

### 17. General Cloud path and post-application socket failure - Investigate

- **Question:** Cloud can classify a socket error and retry the original
  request even if the synchronous load balancer would not itself fail over
  that update. Does a real error after application reach that predicate, and
  with what server effect? A `ClosedChannelException` alone is not a
  `SocketException`; the PR 5098 observation had `commError=false, retry=0`.
- **Proof:** Confirm an increment at the leader, hold or lose its response,
  record actual error chains at both layers and the caller, then count sends
  and final effects on direct and general Cloud paths. Compare an unsent-before-
  connection control. Test identical fixtures on base and candidate; do not
  infer application solely from a callback or exception name.
- **Ownership:** Covered by the existing paired retry-path investigation;
  coordinate exception classification with PR 4829 rather than duplicate it.

### 18. Iterator and other one-shot request bodies - Investigate

- **Question:** The public iterator update uses the general path and its
  default writer consumes the iterator. A prior serialization-only test saw
  an empty second serialization. It did not establish a successful Cloud
  retry with missing documents, or production frequency.
- **Proof:** Observe the actual first and retry bodies, caller result, attempts
  and direct server documents after a retryable failure following partial or
  complete consumption. Include a materialized-body and immediate-unsent
  control; check a lower-layer retry separately when its prerequisites hold.
  Extend to custom writers or streams only when the caller and writer are
  known. Buffering may defeat streaming or increase memory use.
- **Ownership:** The existing paired retry-path investigation covers the
  public iterator case; package 6 covers the wider request contract.

### 19. Acknowledged writes and read availability - Candidate decision

- **Deliverable:** A matched comparison of the exact candidate and Apache
  base for a successful update followed by a failed state refresh. Separate
  the update's actual effect and response from the next query or real-time
  get; do not call the next read a failure until it is observed.
- **Proof:** For HTTP and ZooKeeper, record the version hint, provider calls,
  update sends, direct counter, intervening read outcome and recovery. Include
  unchanged state, a known replacement, an unknown state, a real outage,
  concurrent refresh and interruption. Compare to PR 5484 on an equivalent
  base where integration is relevant. Preserve original failure and interrupt
  behavior; avoid duplicate writes or unconditional stale-state claims.
- **Dependency:** r18b is already claimed and tests the injected mixed case.
  Inspect its exact-head receipt first; the real-outage matrix and the
  policy for knowingly obsolete state may require a separate Linux assignment.

### 20. Server forwarding and asynchronous clients - Separate follow-up candidate

- **Server:** Trace a node forwarding to a leader, retryable failure and any
  leader change. Demonstrate an actual non-idempotent effect before claiming
  duplication. Capture versions, forward attempts, response aggregation and
  direct leader/replica state. Follower version checks mean retries alone do
  not establish duplicate application; deletes-by-query have distinct rules.
- **Async:** Map the actual public caller, endpoint classification, Jetty
  callbacks, wrapping and body lifetime independently of synchronous Cloud.
  Compare proven-unsent, pre-send refusal, ambiguous loss and query controls.
- **Scope:** Coordinate with the follow-ups identified in PR 4829. These may
  be separate contributions; source inspection alone is not a finding that
  the current candidate created a defect.

### 21. PR scope, overlap and release decision - Candidate decision

The [seven-area survey](solrj-update-survey-20261222.md) and [unsent developer list draft](solrj-update-discussion-draft-20261222.md) introduce the replay question using paired counter outcomes. These areas describe where decisions occur. A shared client contract could justify one proposal, with separate design work for server guarantees only if requested.

**22 December.** Use the [delivery map](solrj-update-delivery-map-20261222.md) and [maintainer decision guide](solrj-update-design-decisions-20261222.md). The last-known-state change has merged. Keep the request-policy hold and assess the remaining response question against the merged fallback. Seek independent decisions on first delivery, replay and post-response handling.

- Compare the partial-route guard, cache/reference change and post-response
  refresh handling as individually reviewable deltas. Keep a cache repair
  with the guard if required to avoid its demonstrated regression, but do not
  assume that every adjacent path must be fixed in the same PR.
- Reconcile the [prior hold and coordination](https://github.com/apache/solr/pull/4829#issuecomment-5920255594)
  with PR 4829, the outage proposal PR 5484 and the disconnect test PR 5543.
  Identify who owns each design and seek maintainer input under the public-
  communication rules; links do not grant posting authorization.
- Before a PR decision, review the exact outbound diff, current discussions,
  full-head Linux evidence, default endpoint controls, mutation, repository
  check, compatibility and read/write behavior. Update documentation and
  disclose unverified limits. Leave the human-review checkbox unchecked until
  Nick confirms review and understanding; the draft-opening hold still applies.

## How to turn a package into an assignment

Pick the package and its owner, then pin the relevant repository, branch, full head and base. Name the intended deliverable and any overlapping live job. For a Linux gate, create the separate assignment and gate records with exact commands, expected outcomes, environment, claim and receipt paths. Publish and read them back before handing off.

Use the [live coordination board](https://github.com/nick-boss-tech/solr/tree/coordination-v3) to check claims and reports at assignment time. Never assume an expired lease means its executor stopped. Do not rerun a broken existing gate with changed source under the same head. This wishlist does not create or claim any jobs.

