# Independent review handoff: SolrJ Cloud update retries

**Purpose:** Give a skeptical reviewer enough context to decide whether this
change is correct, necessary, reviewable and ready to propose to maintainers.
This is a review assignment, not an instruction to approve a design or submit
a PR.

The documents indexed below are working notes from different points in the
investigation. Several say that r8 or r10 is pending, or call r6 the final
candidate. Those statements were accurate when written and are not current
status. Check the live board and the evidence commits below. Do not treat this
handoff, a prior review, or an AI-generated draft as proof.

**Later evidence:** r14 encountered two test compilation errors, and the
[`r16` candidate](https://github.com/nick-boss-tech/solr/commit/63fad0ff02e7ba855fefc5c3d420f10aac2ebb64)
repairs those test constructors only. The r13 streaming run also found an old
core route after collection recreation; see the
[streaming investigation](solrj_streaming_stale_route_investigation_20261219.md)
and [r16 gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/solrj-cloud-integrated-streaming-linux-r16-20261219.json).
The original r15 review assignment still pins r14; the review should identify
the exact head it examines and account for this newer evidence separately.
The [r17 integration review and Linux handoff](solrj_cloud_recovery_r17_20261219.md)
tracks the later fixes for post-response retries, refresh rejection,
caller assertions and HTTP collection recreation.
The [r18 wishlist and read review](solrj_cloud_read_review_r18_20261219.md)
checks query availability after a successful write and links the paired
Linux diagnostic. The diagnostic branches add no production changes.
The [caller contract investigation](solrj_partial_failure_caller_contract_20261219.md)
also traces which results reach callers and an in-repository outer retry path.
The [existing update contract](solrj_existing_update_contract_20261219.md)
connects the candidate to the baseline's SolrCloud consistency documentation.
The [r16 development review](solrj_cloud_failure_review_r16_20261219.md)
traces a possible resend after a successful response and a shutdown race
that can hide the original error. It covers caller recovery, HTTP cache
limits, test gaps and suggested PR scope. The independent reviewer should
check both sequences against r14 and distinguish them from executed evidence.

## Review target and status

Review the full diagnostic candidate
[`cf93ad971cf7b4f646f852bf19c3d1905afdb6ca`](https://github.com/nick-boss-tech/solr/commit/cf93ad971cf7b4f646f852bf19c3d1905afdb6ca)
on `solrj-cloud-integrated-check-r14` against
[base `9bc9b0b167a336a5090169ea623ef63502762c6c`](https://github.com/apache/solr/commit/9bc9b0b167a336a5090169ea623ef63502762c6c).
The [full comparison](https://github.com/nick-boss-tech/solr/compare/9bc9b0b167a336a5090169ea623ef63502762c6c...cf93ad971cf7b4f646f852bf19c3d1905afdb6ca)
has six changed files, about 2,628 additions and 40 deletions, mostly tests.
Review the actual diff and surrounding code rather than relying on this count.

This is an **integrated diagnostic head**, not an approved final PR branch.
It includes the Cloud replay guard, the r8 observed-replacement cache change,
the provisional repeated-refresh change, and three new sets of tests. The
matched [integrated control](https://github.com/nick-boss-tech/solr/commit/c6a859c61620c031fc5329dc686138023ff5f27a)
has the same tests and differs only in `CloudSolrClient.java`.
The [paired comparison](https://github.com/nick-boss-tech/solr/compare/c6a859c61620c031fc5329dc686138023ff5f27a...cf93ad971cf7b4f646f852bf19c3d1905afdb6ca)
tests the repeated-refresh change; it does not measure the whole replay guard
against the unmodified base.

For history, the earlier r6 head is
[`93ae9643f4f062adf2bb50558c0016d252f44f38`](https://github.com/nick-boss-tech/solr/commit/93ae9643f4f062adf2bb50558c0016d252f44f38)
and the r8 prototype is
[`032badad9caf8446bcbbe0101ace0372bc626275`](https://github.com/nick-boss-tech/solr/commit/032badad9caf8446bcbbe0101ace0372bc626275).
The r10 [fallback diagnostic](https://github.com/nick-boss-tech/solr/commit/61eb2f5c1317df8699095338432bba20f8d2ed62)
combines a version of another author's outage-fallback work with r8. It is
interaction evidence and is **not** part of the r14 review target.

At the [board snapshot](https://github.com/nick-boss-tech/solr/tree/47c7dcede6b4e274d5ac5e1ffdee6fe27934dc1a/records),
the [integrated r14 gate](https://github.com/nick-boss-tech/solr/blob/47c7dcede6b4e274d5ac5e1ffdee6fe27934dc1a/records/gate/solrj-cloud-integrated-linux-r14-20261219.json)
was claimed, with no receipt; the independent
[r13 diagnosis](https://github.com/nick-boss-tech/solr/blob/47c7dcede6b4e274d5ac5e1ffdee6fe27934dc1a/records/gate/solrj-cloud-r6-other-failures-linux-r13-20261219.json)
was in progress. Check `board.py show` for both before reporting. The three
individual r12 gates were superseded without execution, not passed. Treat any
new receipt as evidence for its exact head and completed legs only.

## Evidence to inspect

- Controlled two-shard baselines recorded an applied increment repeated on
  one shard after a failure was injected for another. The
  [sequential trace](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L3086-L3097)
  and [parallel trace](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L1001-L1012)
  use real shard effects and a controlled LB-boundary failure. They do not
  establish production frequency or that a particular shutdown caused it.
- The r6 complete repository check
  [failed](https://github.com/nick-boss-tech/solr/blob/022726a2fea83dd0823d06add0063fe1769ee404/test-results-summary.txt).
  The forced-TLS [r7 comparison](https://github.com/nick-boss-tech/solr/blob/acf6a10799cfbb735b82eef4e9e0c7c40abb2bf2/records/receipt/solrj-taskmgmt-404-paired-linux-r7-20261219-receipt.json)
  found five setup failures on r6 and none on its exact parent in one
  single-class run. Do not attribute all 15 full-check failures to the patch.
- The [r8 report](https://github.com/nick-boss-tech/solr/blob/e0aea9737a00/records/report/solrj-cloud-recreation-paired-linux-r8-20261219.json)
  compares identical tests around the r8 change. The control already has the
  r6 guard; the candidate passed the selected recreation, failover, provider
  and TLS cases. Its watcher tests cover observed events, not all races.
- The [r10 report](https://github.com/nick-boss-tech/solr/blob/20951ffe1534/records/report/solrj-cloud-cache-fallback-linux-r10-20261219.json)
  reports a stale-fallback interaction on a synthetic combination and a
  passing diagnostic revision. Its replacement endpoint observations are
  mocked. Review the actual related upstream change separately.
- No new exact-head full repository pass or final replay-guard mutation is
  implied by these focused diagnostics. Check the r13 and r14 receipts and
  remaining open jobs before recommending readiness.

## Questions for the reviewer

1. Reconstruct the supported request paths, defaults, and real entry points.
   For sequential and parallel split updates, prove when a whole request can
   replay, what constitutes evidence that every route was unsent, and what a
   caller sees after partial success, an ambiguous response, interruption,
   a single-route failure, or failure of a later commit/delete-by-query.
   Review exception types, cause chains, stale-state refresh and in-flight
   workers. Consider multiple endpoints and one-shot request bodies.
2. Challenge the availability tradeoff. In particular, can a first-route
   503 now fail an otherwise recoverable split write? Does the change preserve
   safe single-route failover? Are the assumptions about request delivery and
   the history of all attempts actually supported?
3. Review the cache changes as shared infrastructure for reads and writes.
   Trace lazy and eager references, identity and same-version recreation,
   removal, cache hits, concurrent refresh and expiration, conditional
   removal, the bounded second replacement, interruption, closure and custom
   providers. Identify possible races after the last check and extra provider
   or synchronization cost. Evaluate the public `CollectionRef` addition
   and behavior for providers without the stale signal. Distinguish a known
   obsolete source from an unobserved or coalesced event.
4. Inspect the new tests as code. Check that their synchronization reaches the
   intended window, that controls can fail for the right reason, that counters
   are read directly before a later request can repair or hide state, and that
   cleanup, timing, logging and resource use are sound. Separate mocked or
   injected behavior from real network/server observations. The interruption
   seam holds a received reply at the LB boundary and holds the other worker
   before its HTTP send. The delayed-signal route case masks a cache signal
   after the real watcher sees deletion. Neither establishes the wider network
   or watcher behavior.
5. Independently evaluate the proposal and alternatives: a conservative
   Cloud guard, a narrower known-partial-success guard, retrying only a
   demonstrably unprocessed route, an explicit caller/request policy,
   transport classification, and server-side deduplication. For each
   practical option state correctness, availability, compatibility, API,
   complexity and evidence costs. Do not assume preserving behavior is
   inherently preferable. Recommend a scope and whether the cache change
   belongs in the same PR or a prerequisite.
6. Check what maintainers actually asked for. Refresh the live heads and
   discussion for [PR 5098](https://github.com/apache/solr/pull/5098),
   [PR 5519](https://github.com/apache/solr/pull/5519),
   [PR 4829](https://github.com/apache/solr/pull/4829),
   [PR 5484](https://github.com/apache/solr/pull/5484),
   [PR 4176](https://github.com/apache/solr/pull/4176) and
   [PR 4805](https://github.com/apache/solr/pull/4805). Distinguish an
   author's report, a maintainer's preference and an accepted contract.
   [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341) is the
   working ticket; verify identity rather than relying on a digit-transposition
   theory.
7. Assess the PR narrative, release-note judgment, scope, backward
   compatibility, test cost, final-head evidence and human-review checkbox.
   Identify what can be reviewed now and what must wait for Linux results.
   Do not assert exactly-once delivery or completion of a failed full check.

## Expected review and publication

Produce a Markdown review in a new fork branch
`review-solrj-cloud-integrated-r14-20261219`, for example
`reviews/solrj_cloud_integrated_independent_review_20261219.md`. Claim the
board job first. Pin the reviewed head and base and check the live board and
upstream discussion again at completion.

Lead with a verdict such as **blocker**, **design decision**, **ready for
further review**, or **inconclusive pending evidence**. For each material
finding give a precise source or test anchor, trigger and observable result,
base versus candidate behavior, evidence, realistic scope, impact, strongest
counterargument, uncertainty, and a proportionate recommendation or
maintainer choice. Separate proven problems from plausible hypotheses and
style suggestions. Include a coverage matrix for each behavior and receipt,
the PR split and alternatives recommendation, draft wording corrections, and
the smallest next actions. Explicitly state what was not tested.

This is an independent, read-only code and evidence review. Do not change
production code, the reviewed tests, source branches, upstream PRs or public
comments. Do not run tests as part of this review; identify a minimal separate
Linux gate if new evidence is needed. Do not take over, modify or duplicate an
active Linux gate. Publish and verify the Markdown report and post a board
report with exact links. No approval or upstream submission is implied.

## Project document index

The documents below are all from the SolrJ retry investigation at
[`c27645ef47022d6c94fb3043e65c34915f71c8a8`](https://github.com/nick-boss-tech/solr/tree/c27645ef47022d6c94fb3043e65c34915f71c8a8/reviews).
Use the newest evidence above and the live board to update their status.

### Current orientation, choices and proof

- [Issue map](solrj_update_retry_issue_map_20261218.md)
- [Retry internals map](solrj-retry-internals-map-2026-12-18.md)
- [Engineering field guide](solrj_retry_engineering_field_guide_20261219.md)
- [Maintainer brief](solrj_retry_maintainer_brief_20261219.md)
- [Decision and pivot playbook](solrj_retry_decision_playbook_20261219.md)
- [Race and proof matrix](solrj_retry_races_proof_matrix_20261219.md)
- [Wishlist](solrj_retry_overhaul_assignment_wishlist_20261218.md)
- [Wishlist audit](solrj_retry_wishlist_audit_20261219.md)
- [Stale-route 404 decision](solrj_stale_404_decision_20261219.md)
- [Related cache work and PRs 5098/5519/4176/5484](solrj_retry_cache_review_20261219.md)
- [r6 gate receipt review](solrj_r6_gate_receipt_review_20261219.md)
- [Streaming stale-route investigation](solrj_streaming_stale_route_investigation_20261219.md)
- [Partial-failure caller contract](solrj_partial_failure_caller_contract_20261219.md)
- [Existing SolrCloud update contract](solrj_existing_update_contract_20261219.md)
- [r16 failure contract and scope review](solrj_cloud_failure_review_r16_20261219.md)
- [r17 integration review and Linux handoff](solrj_cloud_recovery_r17_20261219.md)
- [r18 wishlist and read review](solrj_cloud_read_review_r18_20261219.md)
- [r6 PR body draft](solrj_retry_pr_body_final_candidate_20261219.md)

### Earlier research and drafts

- [Cloud retry orientation](solrcloud-update-retry-orientation-2026-12-17.md)
- [Closed-channel investigation](solrj-closed-channel-retry-investigation-2026-12-17.md)
- [Closed-channel Linux handoff](solrj-closed-channel-linux-handoff-2026-12-17.md)
- [Retry probe assessment](solrj-retry-probe-assessment-2026-12-17.md)
- [Gate evidence assessment](solrj-gate-evidence-assessment-2026-12-18.md)
- [HTTP/2 race design](solrj-http2-race-design-2026-12-18.md)
- [Next decision](solrj-next-decision-2026-12-18.md)
- [Replay-policy decision](solrj-replay-policy-decision-r2.md)
- [Retry-policy progress](solrj-retry-policy-progress-2026-12-18.md)
- [Premise audit](solrj_premise_audit_20261218.md)
- [Design choices](solrj_retry_design_choices_20261218.md)
- [Earlier maintainer review](solrj_retry_maintainer_review_20261218.md)
- [Earlier PR draft](solrj_retry_pr_body_20261218.md)
- [First assignments](solrj_retry_first_assignments_20261218.md)
- [Round-three review and assignments](solrj_retry_round3_20261218.md)
- [Earlier Cloud replay candidate](solrj_cloud_replay_candidate_r2_20261218.md)
- [Historical SOLR-18341 branch review](solr-18341-submit.md)

### Original engineering handoff

- [Handoff and execution plan](solrj-retry-handoff-2026-12-18/README.md)
- [Protocol assignment](solrj-retry-handoff-2026-12-18/protocol.json)
- [Shutdown-race assignment](solrj-retry-handoff-2026-12-18/disconnect.json)
- [Cloud-routing assignment](solrj-retry-handoff-2026-12-18/routes.json)
- [Policy and integration assignment](solrj-retry-handoff-2026-12-18/policy.json)
