# SolrJ retry investigations

22 December 2026 · Reading guide for the fork’s `code-review` branch · [Wishlist](solrj_retry_overhaul_assignment_wishlist_20261218.md) · [Issue tracker](solrj_cloud_issue_tracker_20261220.md) · [Workboard map](solrj_retry_workboard_map_20261220.md)

**[Start with the two-track delivery plan](upgrade-solrj/README.md)** for the current job. This track covers document delivery. Generated requests for upgrade submission and status belong to [6D](writable-upgrade-2026-12-24/upgrade-coordinator-roadmap.md#6d-contract). [Earlier queue and six follow-ups](upgrade-solrj/backlog.md)

## Delivery plan

### J1 Request reuse

**26 December 2026.** [Round two](https://github.com/nick-boss-tech/solr/blob/e4639e85001b41fdc0b093049b7d727d402a3c44/records/receipt/solrj-cleared-request-linux-r2-20261226-receipt.json) stopped before the controls ran. The [test JVM](https://github.com/nick-boss-tech/solr/blob/2d6210674edf9ac6b7202c5ed800a38e276dc950/gate-evidence/solrj-cleared-request-linux-r2-20261226/logs/leg-02-test-clear-controls-DEC25C01.log#L98-L124) could not load the default Lucene104 codec. [Round three](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/solrj-cleared-request-linux-r3-codec-spi-fix-20261226.json) attempted the same controls and seeds on a [separate revision](https://github.com/nick-boss-tech/solr/commit/cd7dd7608925088642bedb7d1c8979a00ee67d41) with one added provider registration. [Round three receipt](https://github.com/nick-boss-tech/solr/blob/22204f8399795ab41a09d37393f105b32a514597/records/receipt/solrj-cleared-request-linux-r3-codec-spi-fix-20261226-receipt.json) records Lucene104 selection, then a Log4j context cast failure in `ErrorLogMuter` before the control method. Both delivery seeds remain unrun. Keep its result separate from the original test-only head. The registration does not change request reuse. Start with the [Linux runtime diagnosis](upgrade-solrj/research-appendix.md#j1-linux-runtime-diagnosis) on the original test-only head. Its control run cannot establish delivery. Follow the [active plan](upgrade-solrj/README.md#work-in-order) for the decision. The [Miller comparison](upgrade-solrj/miller-after-round-six-20261225.md#j1-has-a-direct-precedent) supplies a two-ID control if J2 proceeds. It leaves mixed sources and routing open.

**Test developer, then Linux gate worker.** Start from refreshed Apache main. Record the exact base and compare it with the [clearing logic](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/solrj/src/java/org/apache/solr/client/solrj/request/UpdateRequest.java#L67-L88) and [JavaBin writer](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/solrj/src/java/org/apache/solr/client/solrj/request/JavaBinUpdateRequestCodec.java#L70-L91) at the planning revision. The [paired observations](solrj-mixed-delivery-receipt-review-20261222.md) justify a focused assertion. The contract question is whether a newly supplied iterator after clearing an add behaves like a fresh one.

* Prepare test-only work on `solrj-cleared-request-regression`. Use independent requests, distinct IDs and a counting iterator. Compare fresh iterator with add → clear → set fresh iterator. Exercise JavaBin and XML over direct HTTP, general Cloud and Cloud with routing enabled. Record the actual route, writer, body, iterator consumption, response and leader-visible IDs. A routing option alone cannot prove the direct route ran.
* Require exactly one new document, no discarded ID and no repeated serialization. Protect map-only, iterator-only, empty, delete-only, per-item options, retained map references and the previously installed iterator as separate controls. Do not pre-buffer the iterator or silently settle the two-active-source contract.
* Publish a separate gate with fixed seeds and fresh logs and XML per leg. The predicted negative is the absent new JavaBin document after reuse while the fresh control succeeds. Compile errors, setup failures, unrelated assertions and skips leave it unresolved. If the current base passes, confirm the path and explain the difference. Stop if the case is no longer reachable.

### J2 One delivery decision

**Client developer and independent reviewer.** Use the actual J1 test head and receipt. If the omission is real, distinguish the newly installed iterator from old contents retained across `clear()`. Assess the [compatibility choices](solrj-update-design-decisions-20261222.md). If the behavior is agreed and separable, prepare a single fix with a migration note, identical regression on both sides, focused and surrounding tests, formatting, tidy and root proof. Verify the final head and review the actual public caller. Starting to deliver previously omitted writes is user-visible.

If fixing reuse also changes two active sources, stop at a reproducer, the competing contracts and one maintainer question. If the issue is gone, archive the evidence and close this case. A decision to stop does not count as a shipped fix. XML framing after a partial effect and iterator-plus-delete routing remain independent cases.

### J3 Partial replay

**Retry reviewer.** Complete a short decision record even if J1 closes without a patch. Use the [split-update evidence](solrj-update-survey-20261222.md), [availability tradeoffs](solrj-retry-tradeoff-premise-review-20261220.md) and [observed delivery paths](solrj-update-delivery-map-20261222.md). Compare the default, refusing an ambiguous whole-batch replay and recovering only a proven-unsent route. Record effects on each shard, unfinished siblings, body availability, outage recovery and the caller-visible consequence. If evidence cannot distinguish choices, name the single missing comparison and route it through the [existing queue](upgrade-solrj/backlog.md#board-routing).

End this round with an explicit keep, narrow-change or defer recommendation, its strongest counterexample and the remaining maintainer choice. Keep the transport and request-policy holds. No blanket replay change, new protocol, retry release or public post follows from J1. Final proof and independent review of a broader candidate still require a selected head and current evidence.

Use the [route comparison](upgrade-solrj/reference-checks.md#j3-and-c1) to separate refreshing stale state for the next request from replaying the current write. For iterator timing, the [existing Linux investigation](upgrade-solrj/reference-checks.md#iterator-controls) has the draft. Compare the same failure before and after encoding. J1 stays limited to first delivery. [Luxir’s outcome model](upgrade-solrj/luxir-solux.md#update-delivery) adds a check for visibility after acceptance and a repeated-ID case for the later per-document comparison.

## Evidence guide

**Start with the point at which the failure happened.** A failed HTTP attempt, a partially applied Cloud update and a failed refresh after a successful response give SolrJ different information. The same retry rule is unsafe across all three.

| Question | Read first | Decision or limit |
| --- | --- | --- |
| Can a writer tell which edits survived a version conflict during an upgrade? | [Conditional writes and per-document responses](upgrade-solrj-roadmap-extensions-2026-12-25.md#2-measure-conflicts-that-an-upgrade-creates-for-application-writers) | Proposed comparisons separate a rewrite from a concurrent edit and compare direct with forwarded replies before considering any retry. |
| How should the project discuss scope? | [Seven-area survey](solrj-update-survey-20261222.md) · [Developer list draft](solrj-update-discussion-draft-20261222.md) | Start with the split-counter tradeoff. Consider a common replay contract if needed. The draft is unsent. |
| Which behavior should we keep or change? | [Delivery map](solrj-update-delivery-map-20261222.md) · [Scope and design choices](solrj-update-design-decisions-20261222.md) | Start with operations missing before any retry. Preserve working recovery and evaluate each changed default independently. |
| Could a shutdown check prevent these HTTP/2 failures? | [SolrJ headers](solrj-jetty-headers-r2-20261221.md) · [Jetty reservation](solrj-jetty-admission-r2-20261221.md) · [Real peer results](solrj-update-delivery-map-20261222.md#follow-the-evidence-across-failures) | Neither probe found an unforced committed failure with a warning. The same closed channel occurred before and after application in controlled peer tests. |
| Why did the Apache version pass? | [Apache and Jetty comparison](solrj-apache-jetty-replica-cut-20261221.md) | The legacy Cloud client retried missing replies. The test also allowed any-replica routing less often. |
| Are ordinary adds safe to resend? | [Lost replies and server processors](solrj-replica-loss-recovery-20261221.md#second-pass-on-server-side-processing) | A plain value can trigger an increment. Caller consent leaves the original default failure unresolved. |
| What if an update mixes a document map and an iterator? | [Matched real-server receipt review](solrj-mixed-delivery-receipt-review-20261222.md) · [Contract and history](solrj-mixed-update-contract-20261221.md) | Both tested heads can report success while omitting iterator documents; XML also showed an error after a partial effect. The intended mixed-input contract remains open. |
| What if one shard already applied its part? | [Two-shard example](solrj_retry_maintainer_brief_20261219.md) → [Field guide](solrj_retry_engineering_field_guide_20261219.md) | A safe retry for one route can duplicate another. |
| What if SolrJ already received a reply? | [Refresh failure after acknowledgement](solrj-postack-premise-second-pass-20261221.md) → [Repaired outage comparison](solrj-update-outage-r2-review-20261221.md) | [Last-known-state fallback merged](https://github.com/apache/solr/pull/5484). Recheck the missing-cache and interruption cases on that base. |
| Which results can we rely on? | [Eight-gate evidence review](solrj-eight-gates-evidence-review-20261220.md) → [Delivery events](solrj-jetty-connection-liveness-20261221.md#what-the-linux-traces-add) | Check the exact source head, executed test and recorded effects. A passing observation test can include a failed add. |

### How to use the archive

The [internals map](solrj-retry-internals-map-2026-12-18.md) follows the call path. The [decision playbook](solrj_retry_decision_playbook_20261219.md) compares policy choices. For the Jetty problem read the [December 18 design](solrj-http2-race-design-2026-12-18.md) alongside the [December 21 trace](solrj-jetty-connection-liveness-20261221.md). The earlier note predates the recovered evidence and Saric’s timing correction.

The wishlist records questions and acceptance criteria. The workboard map records routing at a snapshot. Check [coordination-v3](https://github.com/nick-boss-tech/solr/blob/coordination-v3/START-HERE.md) for live assignments and receipts. A draft or earlier green run never establishes approval or verification of a later head.

## Connection failures and transport history

- **Round 2 at stream reservation** · [Results and decision](solrj-jetty-admission-r2-20261221.md) · [Linux receipt](https://github.com/nick-boss-tech/solr/blob/ac2075903fb9d753c143d8958a82833b0f818a41/records/receipt/solrj-admission-timing-linux-r2-20261221-receipt.json). Only the forced pause produced shutdown followed by acceptance and commit. The headers and reservation results cover separate trials.
- **Round 2 at request headers** · [Results and Jetty follow-up](solrj-jetty-headers-r2-20261221.md) · [Linux receipt](https://github.com/nick-boss-tech/solr/blob/d50351bc04d91f0661e0ea4bc1049cd6a2cbd4ca/records/receipt/solrj-headers-timing-linux-r2-20261221-receipt.json) · [Agent-free protocol](https://github.com/nick-boss-tech/solr/blob/2c676378149109da03e734cfba9b46255cc63263/dev-tools/jetty-headers/README.md). All four shutdowns visible at headers already carried the unsent marker.
- **Admission timing experiment** · [Round 1 review and next measurement](solrj-jetty-admission-r1-20261221.md) · [Linux receipt](https://github.com/nick-boss-tech/solr/blob/b91d36202ea6f9fae36c4465d0b668b93f76886b/records/receipt/solrj-admission-timing-linux-r1-20261221-receipt.json) · [Protocol](https://github.com/nick-boss-tech/solr/blob/988f4f634688912e2c52d6bcc5f162706f8bc996/dev-tools/jetty-admission/README.md). The agent failed at startup. Only one uninstrumented baseline ran.
- [First closed-channel investigation](solrj-closed-channel-retry-investigation-2026-12-17.md) · [Initial Linux handoff](solrj-closed-channel-linux-handoff-2026-12-17.md) · [Probe assessment](solrj-retry-probe-assessment-2026-12-17.md)
- [Jetty shutdown design](solrj-http2-race-design-2026-12-18.md) · [Early log assessment](solrj-gate-evidence-assessment-2026-12-18.md) · [Next decision at the time](solrj-next-decision-2026-12-18.md)
- [Legacy Apache retry](solrj-apache-jetty-replica-cut-20261221.md) · [Jetty source and callback trace](solrj-jetty-connection-liveness-20261221.md) · [Replica-loss and update semantics](solrj-replica-loss-recovery-20261221.md)
- Separate issue during test cleanup — [Workload teardown](solrj_workload_teardown_source_review_20261220.md) and [selector stall](solrj_selector_stall_source_review_20261220.md)

## Caller contracts and design options

- [SolrCloud orientation](solrcloud-update-retry-orientation-2026-12-17.md) · [Internals map](solrj-retry-internals-map-2026-12-18.md) · [Engineering field guide](solrj_retry_engineering_field_guide_20261219.md)
- [Existing update contract](solrj_existing_update_contract_20261219.md) · [Partial failure information for callers](solrj_partial_failure_caller_contract_20261219.md) · [Other retry paths](solrj_cloud_other_retry_paths_20261220.md)
- [Request writers and replayability](solrj_retry_writer_contract_inventory_20261220.md) · [Deadlines, attempt counts and interruption](solrj_retry_budget_interruption_audit_20261220.md) · [Race and proof matrix](solrj_retry_races_proof_matrix_20261219.md)
- [Mixed update contract](solrj-mixed-update-contract-20261221.md) · [Matched delivery receipt review](solrj-mixed-delivery-receipt-review-20261222.md) · [Direct writer receipt](https://github.com/nick-boss-tech/solr/blob/a176d834e47f361deebd8bdd8154ab6ff7d54299/records/receipt/solrj-writer-shapes-linux-r1-20261221-receipt.json)
- [Design alternatives](solrj_retry_design_choices_20261218.md) · [Policy proposal](solrj-replay-policy-decision-r2.md) · [Decision playbook](solrj_retry_decision_playbook_20261219.md)
- [Retry just the failed route](solrj_retry_route_only_design_20261220.md) · [Durable duplicate suppression](solrj_retry_durable_dedup_design_20261220.md) · [Historical SOLR-18341 branch review](solr-18341-submit.md)

## Cloud recovery, availability and cache state

- [Candidate history](solrj_cloud_replay_candidate_r2_20261218.md) · [Premise audit](solrj_premise_audit_20261218.md) · [Compatibility comparisons](solrj_cloud_comparisons_20261219.md)
- [Cache review](solrj_retry_cache_review_20261219.md) · [Stale-route 404](solrj_stale_404_decision_20261219.md) · [Streaming after collection recreation](solrj_streaming_stale_route_investigation_20261219.md)
- [Recreation receipt r8](solrj_cloud_r8_receipt_review_20261220.md) · [Failure review r16](solrj_cloud_failure_review_r16_20261219.md) · [Later r16 receipt](solrj_cloud_r16_late_receipt_review_20261220.md) · [Recovery review r17](solrj_cloud_recovery_r17_20261219.md)
- [Read availability r18](solrj_cloud_read_review_r18_20261219.md) · [Read assertions r18b](solrj_r18b_read_assertion_audit_20261220.md) · [Read recovery and follow-ups](solrj_read_gate_followup_20261220.md)
- [Cloud premise check](solrj_cloud_premise_check_20261220.md) · [Second pass on availability and history](solrj_cloud_second_pass_availability_retry_history_20261220.md) · [Integrated behavior assessment](solrj-retry-behavior-assessment-20261220.md) · [Tradeoffs](solrj-retry-tradeoff-premise-review-20261220.md)

## Successful update followed by a failed refresh

- [First result](solrj-postack-r1-review-20261220.md) → [Second result](solrj-postack-r2-review-20261220.md) → [Response cases](solrj-update-response-cases-20261220.md) → [Revised premise](solrj-postack-premise-second-pass-20261221.md)
- [First outage comparison](solrj-update-outage-r1-review-20261220.md) → [Repaired comparison and limitations](solrj-update-outage-r2-review-20261221.md)

## Evidence and coordination history

- [Original issue map](solrj_update_retry_issue_map_20261218.md) · [Issue tracker](solrj_cloud_issue_tracker_20261220.md) · [21 work packages](solrj_retry_overhaul_assignment_wishlist_20261218.md) · [Earlier wishlist audit](solrj_retry_wishlist_audit_20261219.md) · [Workboard map](solrj_retry_workboard_map_20261220.md)
- [Original assignment list](solrj_retry_first_assignments_20261218.md) · [Engineering handoff and four workstreams](solrj-retry-handoff-2026-12-18/README.md) · [Policy progress](solrj-retry-policy-progress-2026-12-18.md) · [Round three](solrj_retry_round3_20261218.md) · [Independent review handoff](solrj_cloud_independent_review_handoff_20261219.md)
- [r6 receipt](solrj_r6_gate_receipt_review_20261219.md) · [Four recovered gates](solrj_four_gate_recovered_evidence_review_20261220.md) · [Eight later gates](solrj-eight-gates-evidence-review-20261220.md) · [Archive provenance](https://github.com/nick-boss-tech/solr/blob/33fac0912ebc63ed4f4024de26ec54adb1370041/records/report/solrj-eight-gate-provenance-recovery-20261220.json)

## Maintainer decisions and historical drafts

- [Maintainer review](solrj_retry_maintainer_review_20261218.md) · [Split-update brief](solrj_retry_maintainer_brief_20261219.md) · [Upstream overlap](solrj_retry_upstream_overlap_evidence_20261220.md) · [Proposed scope](solrj-retry-maintainer-scope-20261220.md)
- Split-update drafts from [December 18](solrj_retry_pr_body_20261218.md) and [December 19](solrj_retry_pr_body_final_candidate_20261219.md)
- Response work — [Jira draft](solrj-postack-jira-draft-20261220.md) and [PR draft](solrj-postack-pr-draft-20261220.md)
- Combined work — [Integrated draft](solrj-retry-integrated-pr-draft-20261220.md) and [version with documentation](solrj-retry-documented-pr-20261220.md)

## Keeping this index current

Add each new SolrJ retry note to the relevant section. When a conclusion changes, update the opening table and link to the evidence that changed it. Keep dates, exact heads and caveats in the source notes. Preserve older results as history. Cross-link new work from the relevant wishlist package, and keep current ownership on the live board.

This index covers the retry investigation’s `reviews/solrj*.md` files and the nested handoff README, with two related reviews under other names. No builds or tests were run for this documentation update.
