# SolrJ retry overhaul: assignment wishlist

> **19 December update.** The [current audit](solrj_retry_wishlist_audit_20261219.md#what-to-finish-for-this-pr)
> separates the Cloud PR from wider retry research. Start with the r8 and
> r10 results and the [two remaining real-request tests](solrj_retry_wishlist_audit_20261219.md#the-next-two-development-tasks).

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

## Work packages

**Priority 1** items can begin independently. Their order is not a requirement to finish every investigation before writing code. **Priority 2** items depend on the chosen contract or a concrete candidate. **Explore** items are options with their own scope and proof.

### 1. Own the design and integration - Priority 1

- **Deliverable:** A decision record and behavior matrix for endpoint, route and whole-request retries. Include one concrete example for each option and its application-visible result.
- **Acceptance:** Cover unknown outcomes, partial success, consumed bodies, earlier attempts, retries by the application, concurrent writes and 503 shutdown recovery. Recommend a direction while preserving genuine maintainer choices.
- **Inputs:** [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341), [PR 4829](https://github.com/apache/solr/pull/4829), the issue map and premise audit.
- **Boundary.** Credit [the preceding discussion](https://github.com/apache/solr/pull/4829#issuecomment-5920255594) and check for new overlap before submission. Proceed independently on Cloud batch replay. Keep broader transport policy separate.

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

- **Deliverable:** A verified map from Jetty's actual observable failures to what they establish about an individual request and peer.
- **Acceptance:** Exercise HTTP/2 GOAWAY with excluded and in-range streams, REFUSED_STREAM, connection refusal, abrupt close and response loss after application. Record negotiated protocol, callbacks, exception chains and peer observations. Check synchronous and asynchronous paths where supported.
- **Distinction:** `RequestNotSentException` currently means no request bytes were written. A protocol indication that a sent stream was unprocessed may need different representation.
- **Linux:** Reuse the pinned diagnostic head only after confirming it and the runner. The reported protocol run produced no usable result.

### 5. Investigate the shutdown race - Priority 1

- **Deliverable:** A repaired, bounded experiment for the original immediate-close symptom and, if useful, the historical comparison.
- **Acceptance:** Explain warm-up failures after proxy reopen, record them separately, and preserve the actual target outcomes. Use the same fixture source for any current-versus-historical comparison. A real-time-get absence is an observation, not a universal non-delivery guarantee.
- **Decision:** Rerun the full sampling only if its result can change the transport design. Focused applied-response-loss and proven-unprocessed tests may answer the safety question more directly.

### 6. Define request and body replay contracts - Priority 1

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

## How to turn a package into an assignment

Pick the package and its owner, then pin the relevant repository, branch, full head and base. Name the intended deliverable and any overlapping live job. For a Linux gate, create the separate assignment and gate records with exact commands, expected outcomes, environment, claim and receipt paths. Publish and read them back before handing off.

Use the [live coordination board](https://github.com/nick-boss-tech/solr/tree/coordination-v3) to check claims and reports at assignment time. Never assume an expired lease means its executor stopped. Do not rerun a broken existing gate with changed source under the same head. This wishlist does not create or claim any jobs.

