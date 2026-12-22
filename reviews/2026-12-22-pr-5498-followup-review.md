# Review of PR 5498: core update buffering

Reviewed source head: `fe0189aeded5e6f8c58f73206f67ff2f7190dd7a`; live base: `f199ff122ffc85ea292bd3a334036e25cb7828fa`. PR state at review: open and not a draft.

## Disposition

No new actionable production defect established by this static pass. The PR is currently marked ready despite its description saying it is a draft and its human-review checkbox being unchecked. The upstream PR template requests draft status until a human has reviewed and understands all changes. Nick must decide and perform the human review; the status must then reflect that decision.

## Code and premise

The prior buffer/apply concern was standalone replay before failure and missing update-log handling. The current v2 methods validate SolrCloud mode and the core's update log before work or enqueueing. Their v1 adapters also reject standalone; the change is deliberate, documented in the PR and changelog, and prevents the previously inconsistent buffering/replay behavior. This does not establish that every standalone use was harmless, so the compatibility choice remains visible.

The new response is placed in the nested response slot consumed by command status for async v2 calls. The earlier failure and repair are recorded in r7 and r8. Async buffer/apply tests assert the result on the present head. The migrated v1 operations invoke the implementation directly, while CoreAdminHandler performs v1 async dispatch before invocation. The real MIGRATE caller uses the v1 core-admin action; no production caller of the old command-style v2 endpoint appeared in the base source search. Removing those internal endpoints is still an actual wire compatibility break for any outside caller, whose usage is unknown. It was explicitly discussed in the PR and is not by itself established as a new defect.

Both typed routes declare core-edit permission; tests exercise permission handling, generated clients, replay, publication, output formats, missing cores and missing update logs. This pass did not establish a v1 async end-to-end result at the current head. The duplicated async helper is a maintenance tradeoff already discussed by the contributor and Nick; no independent new finding established. Changes to request close behavior were compared against the deleted v1 implementations.

The earlier review's standalone/update-log concern is addressed in the inspected code. Its distinct proof concern about an observable ACTIVE publication is covered by a current test that sets the descriptor to RECOVERING and checks ACTIVE following replay, subject to execution evidence. Other prior findings concerned different PR branches and are outside this review.

## Verification and limits

The board's [r8 receipt](https://github.com/nick-boss-tech/solr/blob/bbbd73ec2dae3fdb19fa7c7631d984cebdcbe7e0/records/receipt/solr-16398-core-buffer-linux-r8-20261212-receipt.json) reports 83 passing focused tests and checks at `1c40e22c55ae03d0c040dd973fbcf3885398516a`, not the reviewed head. The PR body reports 16 focused tests at `fe0189a`; no pinned receipt for that particular run was identified during this review. Its link to r7 is explicitly an earlier failed comparison, not current proof. The [upstream core test workflow](https://github.com/apache/solr/actions/runs/49495371576) reports success and records the current head SHA; all displayed PR checks succeeded. The root check in the r8 receipt excluded the ref-guide check, and the PR says no Antora run. No tests or builds were run on the Windows review host.

This was a static re-review of the changed buffer/apply logic, async dispatch, migration caller, tests, permissions, prior review, selected checks and receipt. It is not exhaustive proof of all integrations or an independent audit of the reported focused-run archive. No public review or status change was made.
