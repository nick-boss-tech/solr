# SolrJ retry investigations

21 December 2026 · Reading guide for the fork’s `code-review` branch · [Wishlist](solrj_retry_overhaul_assignment_wishlist_20261218.md) · [Issue tracker](solrj_cloud_issue_tracker_20261220.md) · [Workboard map](solrj_retry_workboard_map_20261220.md)

**Start with the point at which the failure happened.** A failed HTTP attempt, a partially applied Cloud update and a failed refresh after a successful response give SolrJ different information. The same retry rule is unsafe across all three.

| Question | Read first | Decision or limit |
| --- | --- | --- |
| Can SolrJ intercept a send on a dying HTTP/2 connection? | [Round 1 results and where a check could work](solrj-jetty-admission-r1-20261221.md) · [Connection timing](solrj-jetty-connection-liveness-20261221.md) | Input shutdown at request headers could be actionable. Visibility at reservation alone would leave the earlier callback in doubt. Neither predicts a close triggered at commit. |
| Why did the Apache version pass? | [Apache and Jetty comparison](solrj-apache-jetty-replica-cut-20261221.md) | The legacy Cloud client retried missing replies. The test also allowed any-replica routing less often. |
| Are ordinary adds safe to resend? | [Lost replies and server processors](solrj-replica-loss-recovery-20261221.md#second-pass-on-server-side-processing) | A plain value can trigger an increment. Caller consent leaves the original default failure unresolved. |
| What if one shard already applied its part? | [Two-shard example](solrj_retry_maintainer_brief_20261219.md) → [Field guide](solrj_retry_engineering_field_guide_20261219.md) | A safe retry for one route can duplicate another. |
| What if the update already returned success? | [Refresh failure after acknowledgement](solrj-postack-premise-second-pass-20261221.md) → [Repaired outage comparison](solrj-update-outage-r2-review-20261221.md) | Preserving the response addresses a later failure. It cannot recover a lost reply. |
| Which results can we rely on? | [Eight-gate evidence review](solrj-eight-gates-evidence-review-20261220.md) → [Delivery events](solrj-jetty-connection-liveness-20261221.md#what-the-linux-traces-add) | Check the exact source head, executed test and recorded effects. A passing observation test can include a failed add. |

### How to use the archive

The [internals map](solrj-retry-internals-map-2026-12-18.md) follows the call path. The [decision playbook](solrj_retry_decision_playbook_20261219.md) compares policy choices. For the Jetty problem read the [December 18 design](solrj-http2-race-design-2026-12-18.md) alongside the [December 21 trace](solrj-jetty-connection-liveness-20261221.md). The earlier note predates the recovered evidence and Saric’s timing correction.

The wishlist records questions and acceptance criteria. The workboard map records routing at a snapshot. Check [coordination-v3](https://github.com/nick-boss-tech/solr/blob/coordination-v3/START-HERE.md) for live assignments and receipts. A draft or earlier green run never establishes approval or verification of a later head.

## Connection failures and transport history

- **Round 2 at request headers** · [Linux assignment](https://github.com/nick-boss-tech/solr/blob/1c2dc230fdcd798a942c68eadde29c3d8e5fb7cc/records/assignment/solrj-headers-timing-linux-r2-20261221.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/1c2dc230fdcd798a942c68eadde29c3d8e5fb7cc/records/gate/solrj-headers-timing-linux-r2-20261221.json) · [Agent-free protocol](https://github.com/nick-boss-tech/solr/blob/2c676378149109da03e734cfba9b46255cc63263/dev-tools/jetty-headers/README.md). The diagnostic measures the warmed endpoint at the headers callback. A later transition at stream reservation remains a separate question.
- **Admission timing experiment** · [Round 1 review and next measurement](solrj-jetty-admission-r1-20261221.md) · [Linux receipt](https://github.com/nick-boss-tech/solr/blob/b91d36202ea6f9fae36c4465d0b668b93f76886b/records/receipt/solrj-admission-timing-linux-r1-20261221-receipt.json) · [Protocol](https://github.com/nick-boss-tech/solr/blob/988f4f634688912e2c52d6bcc5f162706f8bc996/dev-tools/jetty-admission/README.md). The agent failed at startup. Only one uninstrumented baseline ran.
- [First closed-channel investigation](solrj-closed-channel-retry-investigation-2026-12-17.md) · [Initial Linux handoff](solrj-closed-channel-linux-handoff-2026-12-17.md) · [Probe assessment](solrj-retry-probe-assessment-2026-12-17.md)
- [Jetty shutdown design](solrj-http2-race-design-2026-12-18.md) · [Early log assessment](solrj-gate-evidence-assessment-2026-12-18.md) · [Next decision at the time](solrj-next-decision-2026-12-18.md)
- [Legacy Apache retry](solrj-apache-jetty-replica-cut-20261221.md) · [Jetty source and callback trace](solrj-jetty-connection-liveness-20261221.md) · [Replica-loss and update semantics](solrj-replica-loss-recovery-20261221.md)
- Separate issue during test cleanup — [Workload teardown](solrj_workload_teardown_source_review_20261220.md) and [selector stall](solrj_selector_stall_source_review_20261220.md)

## Caller contracts and design options

- [SolrCloud orientation](solrcloud-update-retry-orientation-2026-12-17.md) · [Internals map](solrj-retry-internals-map-2026-12-18.md) · [Engineering field guide](solrj_retry_engineering_field_guide_20261219.md)
- [Existing update contract](solrj_existing_update_contract_20261219.md) · [Partial failure information for callers](solrj_partial_failure_caller_contract_20261219.md) · [Other retry paths](solrj_cloud_other_retry_paths_20261220.md)
- [Request writers and replayability](solrj_retry_writer_contract_inventory_20261220.md) · [Deadlines, attempt counts and interruption](solrj_retry_budget_interruption_audit_20261220.md) · [Race and proof matrix](solrj_retry_races_proof_matrix_20261219.md)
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
