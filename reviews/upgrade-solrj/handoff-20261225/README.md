# Paused handoff for writable UPGRADEINDEX and SolrJ

25 December 2026 · [Delivery plan](../README.md) · [Board snapshot](https://github.com/nick-boss-tech/solr/tree/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records) · [Review baseline](https://github.com/nick-boss-tech/solr/tree/d7ebdaf4bcf32ac35a35953504dbdf5a64ab937e/reviews/upgrade-solrj)

**Nick paused the workstream.** Preserve the two implementation tracks. This packet records the next decisions. It opens no jobs, authorizes no tests and changes no board records. Wait for Nick to resume the relevant work. Public replies, mailing-list messages, Jira changes and SIP submissions each need separate authorization.

The immediate engineering question is whether the client can tell which writes took effect. An operator who loses a command reply can sometimes inspect the original command by ID. That tells the operator nothing about a separate document add whose reply also disappeared.

## Start with the decision you own

| Task | Who picks it up | Output and stopping point |
| --- | --- | --- |
| [Reply to David Smiley](communications.md#reply-on-the-merged-recovery-test) | Nick and a test reviewer | Choose where to restore random replica selection after the cut. Check for a newer answer before sending anything. |
| [Open the dev list discussion](communications.md#developer-list-draft) | Nick and a SolrJ reviewer | Check for an existing thread. Ask how to handle a partially applied update and which recovery callers rely on. Record replies and dissent before selecting a default. |
| [Investigate earlier failures](failure-investigation.md) | Evidence reviewer, then a qualified Linux executor for any missing comparison | Separate first delivery, lost replies, duplicate effects and test failures. Return the first missing fact that changes each conclusion. Use the existing jobs where possible. |
| [Resume the upgrade](#upgrade-restart) | Current implementation owner and Linux gate owner | Reconcile 6B first. Refactor in 6C only after full acceptance. End at a demonstrated operator contract in 6D. |
| [Resume SolrJ](#solrj-restart) | Test developer, client reviewer and Linux gate owner | Test first delivery in J1, decide one change or closure in J2, and make a separate J3 replay decision. |
| [Assess the three SIP options](#three-possible-design-discussions) | Design reviewer with maintainers | Record the smallest necessary contract, alternatives, objections and evidence. Close options whose premise fails. |

The first two drafts can be reviewed independently. Neither requires waiting for a framework. A current-main claim in either draft requires current-main evidence.

## Upgrade restart

The last accepted starting point is the [6A safety report](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/report/writable-upgrade-r6a-safety-resumed-20261225.json) at `a090058c8f6e682e59923a0265acf518fef1d8ef`. The [6B continuation](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/assignment/writable-upgrade-r6b-reconnect-continue-20261225.json) names its initial checkout. The verified fork branch `writable-upgrade-r6b-reconnect` and [full gate](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/gate/writable-upgrade-r6b-reconnect-full-linux-r2-20261225.json) point to the later [test head](https://github.com/nick-boss-tech/solr/commit/ba76ea17645f1dbcf1dc14e8ba44454cca889233) at `ba76ea17645f1dbcf1dc14e8ba44454cca889233`.

1. **Recover the execution history.** The continuation and full gate both showed stalled leases. The [last full-gate heartbeat](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/heartbeat/writable-upgrade-r6b-reconnect-full-linux-r2-20261225.json) names formatting but describes a focused run. No full receipt was present. Identify which commands actually ran, preserve their logs and reconcile the executor and host lock before any replacement. An expired lease cannot answer that question.
2. **Resolve the conflicting focused result.** The [receipt](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/receipt/writable-upgrade-r6b-reconnect-focus-linux-r4-20261225-receipt.json) and [reduced evidence](https://github.com/nick-boss-tech/solr/blob/08bac4026d391b89996e35eb0be18a37c801b749/r6b-focus-r4/reduced-evidence.md) show two passing Overseer tests. The [release](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/release/writable-upgrade-r6b-reconnect-focus-linux-r4-20261225.json) says the gate stopped on a failure. Ask the executor to reconcile the record with fresh XML and logs for that job. Keep both references. Even a confirmed focused pass leaves the full gate open.
3. **Decide 6B.** Compare every full-gate leg, log, skip, exclusion and mode marker against the same live branch head. Require both execution modes, the real historical fixture, all ten regressions in both modes, formatting, tidy, root check and a clean tree. Check the [write and cleanup assertions](failure-investigation.md#upgrade-command-and-concurrent-writes). Require a matching receipt and implementation report. For a failed leg retain the first cause. A changed head needs its own gate.
4. **Only then [6C](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/assignment/writable-upgrade-r6c-refactor-r2-20261225.json) and [6D](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/assignment/writable-upgrade-r6d-contract-r2-20261225.json).** Extract planning and shard execution without changing order, response or ownership. Repeat the proof. Then compare V2 raw HTTP and generated SolrJ clients, check V1 compatibility and cover denied, missing, unknown and deferred states. Publish operator actions, decide whether bounded progress information would change them and stop at [the agreed finish criteria](../../writable-upgrade-2026-12-24/upgrade-coordinator-roadmap.md#6d-contract). Recovery after coordinator loss requires separate evidence.

## SolrJ restart

1. **[J1](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/assignment/solrj-cleared-request-regression-20261225.json)** was open without a claim at the snapshot. Refresh [Apache main](https://github.com/apache/solr/commit/004522363321349776d0082f0573027d718d536b), record any changes since `004522363321349776d0082f0573027d718d536b` and check for successors. Prepare only the fresh versus cleared request regression on `solrj-cleared-request-regression`. See [the first-delivery controls](failure-investigation.md#first-delivery-before-any-retry).
2. **[J2](../../solrj-retry-index.md#j2-one-delivery-decision)** consumes the precise J1 assertion and controls. If the case is reachable and fails, settle intended behavior before fixing. Test the same assertion before and after. Document any newly delivered writes. If it passes on the exercised path, close the hypothesis. If fixing it decides the semantics of two active input sources, return the narrow question to maintainers.
3. **[J3](../../solrj-retry-index.md#j3-partial-replay)** still needs a decision even if J1 closes. Compare keeping the default, stopping on possible partial application and retrying a proven untouched route. Record the strongest counterexample, recovery cost and caller outcome. A useful result may be a decision to defer with a single missing comparison. Preserve the [existing implementation hold](https://github.com/apache/solr/pull/4829#issuecomment-5920255594). Check the current disposition of that PR before revisiting overlapping work.

## Three possible design discussions

| Brief | Trigger | Smallest useful outcome |
| --- | --- | --- |
| [SolrJ delivery and retry semantics](sip-solrj.md) | Community feedback on the split update | Agreement on replay and caller-visible uncertainty. A narrow fix can stay in Jira. |
| [Recoverable collection commands](sip-commands.md) | Two operations demonstrate the same unresolved gap | Read-only inspection first. Shared execution and takeover need additional proof. |
| [Durable duplicate suppression](sip-deduplication.md) | A real workload requires safe repetition after an unknown result | A bounded operation identity and failure model, or a documented reason to stop. |

These are unnumbered working drafts. No maintainer endorsement or SIP adoption is assumed. The [Solr SIP guide](https://cwiki.apache.org/confluence/spaces/SOLR/pages/135862979/Solr+Improvement+Proposals) describes the process for major changes.

## Keep the scope visible

- Before proposing an upgrade patch, compare [the existing collection upgrade draft](https://github.com/apache/solr/pull/5406) and [the related community work](../../community-chat-pr-index-and-followups-20261225.md#adjacent-upgrade-work). Check [field provenance work](https://github.com/apache/solr/pull/5552) before designing another inventory. A schema rule cannot establish that original values survive a rewrite.
- The [22-ticket inventory](../../solrj-retry-and-reconnect-20261225.md#22-related-jira-issues) recorded nine open, two resolved and eleven closed at the time of the survey. It includes historical fixes. The [20 coordinator items](../../writable-upgrade-2026-12-24/upgrade-coordinator-roadmap.md#fork-build-order) are seven upgrade, seven observation and six conditional recovery units. The [candidate contribution sequence](../../writable-upgrade-2026-12-24/pr-sequence.md) overlaps them. Do not count these as 42 defects or 20 committed branches.
- Use [the existing job map](../backlog.md#board-routing) for older Cloud, peer, forwarding, availability and stream work. [Miller's controls](../reference-checks.md) refine those experiments. Keep both ConfigSet migration variants on hold pending a separate Linux reproduction. Preserve intentional buffer reset during legitimate recovery as the B1 control before proposing B2 or B3.
- After 6D, prioritize field preservation if required. After J3, check per-document results if a caller needs to identify skipped edits. Combine them only for a conditional-writer workload after the direct versus forwarded control. [Search, vectors, reload and other triggers](../backlog.md#six-research-entries) stay conditional. Shared TEST and production remain out of scope.

## Restart checklist

Refresh the [v3 instructions](https://github.com/nick-boss-tech/solr/blob/coordination-v3/START-HERE.md), verify the board tool, then read `census` and `show` for each relevant job and successor. The snapshot census also flagged two unrelated Specular claims without assignments. Check individual records even when the census exits nonzero. Verify actual execution before takeover and respect terminal releases. Keep one implementation per track, counting its repairs and verification. Linux executes Solr tests under the assigned gate. No Windows Gradle.

At the next handoff record the decision, exact input and output revisions, evidence links, counterexample or remaining unknown, next responsible role and stop condition. Update the [plan](../README.md) when the pause or an accepted step actually changes. Preserve this dated snapshot.
