# Review and proposed PR descriptions: core v2 commands

Board job: `solr-16398-three-pr-bodies-review-20261212`. This is a review and a set of draft descriptions, not authorization to open a PR. The descriptions below apply only to the cited heads and common base `b0bfef80742599c60c92037535873ca545bfa8b3`. The existing board drafts are superseded for review by these proposals; they have not been overwritten.

## Review findings and sequencing

1. The original buffer draft said the typed routes replace the command-style v2 routes. They do not: the old annotated APIs remain registered alongside the new Jersey resources. The other drafts also now state this. [Base registration](https://github.com/apache/solr/blob/b0bfef80742599c60c92037535873ca545bfa8b3/solr/core/src/java/org/apache/solr/handler/admin/CoreAdminHandler.java#L310) · [buffer registration](https://github.com/nick-boss-tech/solr/blob/1c40e22c55ae03d0c040dd973fbcf3885398516a/solr/core/src/java/org/apache/solr/handler/admin/CoreAdminHandler.java#L310).
2. The PULL eligibility guard belongs to the new v2 method. The v1 adapter bypasses it and calls the same `ZkController.rejoinShardLeaderElection` used at base. That controller looks up and dereferences an election context and wraps exceptions as server errors. The new v2 PULL test establishes v2 rejection, not a new v1 400. Broad claims that every v1 wire response is unchanged exceed the direct test evidence. [Head adapter and v2 guard](https://github.com/nick-boss-tech/solr/blob/8f24c707a6de61b54aaf65661aaf2b4936754419/solr/core/src/java/org/apache/solr/handler/admin/api/RejoinLeaderElection.java#L91) · [base controller](https://github.com/apache/solr/blob/b0bfef80742599c60c92037535873ca545bfa8b3/solr/core/src/java/org/apache/solr/cloud/ZkController.java#L2620).
3. Recommend buffer first. Each branch independently adds an overlapping `runCoreTask` helper. Buffer puts the worker result into `addResponse`; the other tested heads flatten it into the outer response, leaving the nested status response null. Their receipt tests completion, not its nested shape. Pairwise `git merge-tree --write-tree` simulations of buffer with recovery and buffer with election each reported conflicts in `CoreAdminHandler`, `CoreAdminOperation` and `CoreAdminAPIBase`. Reconcile the other branches after buffer lands, decide and test the observable shape, and run new exact-head Linux gates. Do not describe the current receipts as proof of the integrated heads. A merge or another authorized reconciliation can be used; a rebase is not inherently required. The [recovery premise pass](https://github.com/nick-boss-tech/solr/blob/7d2e48b7a073f11e9f03264411b83b0296c24ac3/reviews/2026-12-12-core-recovery-premise-pass.md) explains the limits.
4. Consistent proposal across the siblings: use query `async` for bodyless routes, and body `async` where the route already has a required body. Both placements exist in v2. A single placement may aid discoverability but adds a body or changes the existing request shape. Maintainers should decide the convention; symmetry alone is not a demonstrated defect.
5. None of the three diffs changes reference-guide pages, so none adds guide tabs for the new routes. Each draft calls this out. Buffer's root check excludes the reference-guide check and site tasks. Election and recovery have module checks only.
6. Recovery r6's receipt combines tidy and its diff check in one `&&` leg, while the gate lists them separately. Exit 0 supports both checks, but the record does not literally meet the workflow's per-command leg mapping. This is a bookkeeping mismatch, not a failed test. Correct the record under the board's append-only rules before treating the gate as administratively complete.
7. The live fork refs matched all three receipt heads when checked. Apache main was `f199ff122ffc85ea292bd3a334036e25cb7828fa`, later than their common base. Refresh upstream, duplicate-work searches and each diff before any proposed opening. The current template requires an unchecked human-review checkbox unless Nick confirms review and understanding. These drafts explicitly state that confirmation is pending and are proposed as draft PRs.

The humanizer pass removed repeated claims and reduced long sentences. The omitted class-by-class lists remain available in the receipts. No source, test or public PR was changed in this review.

---

# Proposed buffer PR

Title: `SOLR-16398: Migrate v2 core buffer commands to JAX-RS`

🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

Human review and understanding of all changes are not yet confirmed. This PR is a draft.

https://issues.apache.org/jira/browse/SOLR-16398

## What happens today

The buffer and apply commands have command-style v2 endpoints that translate JSON into v1 parameters. They have no typed JAX-RS routes or generated SolrJ request classes at the base. The legacy apply operation suppresses an interrupted replay and returns an empty success ([base implementation](https://github.com/apache/solr/blob/b0bfef80742599c60c92037535873ca545bfa8b3/solr/core/src/java/org/apache/solr/handler/admin/RequestApplyUpdatesOp.java#L60)).

## What this change does

Adds `POST /v2/cores/{coreName}/request-buffer-updates` and `request-apply-updates`, with optional query `async`. The existing command-style routes remain registered. Both typed routes return `core` and `status` for synchronous requests. The v1 adapters retain the legacy missing-core and interruption behavior. The new v2 routes return 404 for a missing core and propagate replay interruption. They reject standalone use before queuing ([buffer route](https://github.com/nick-boss-tech/solr/blob/1c40e22c55ae03d0c040dd973fbcf3885398516a/solr/core/src/java/org/apache/solr/handler/admin/api/RequestBufferUpdates.java)).

For asynchronous tasks, `runCoreTask` puts the worker result in the response slot read by command status. The status response can therefore carry `core` and `status` ([helper](https://github.com/nick-boss-tech/solr/blob/1c40e22c55ae03d0c040dd973fbcf3885398516a/solr/core/src/java/org/apache/solr/handler/admin/api/CoreAdminAPIBase.java#L126)).

## Proof

<details>
<summary>Linux verification at 1c40e22c55ae03d0c040dd973fbcf3885398516a</summary>

At seed `16398DEC122026`, the focused run passed 83 tests with no failures, errors or skips. It covered async buffer and replay results and the RECOVERING to ACTIVE transition. Tidy left no tracked diff. OpenAPI generation, Error Prone compile, module checks and the root check with the reference-guide check excluded passed. The runner used Linux aarch64 and Temurin 21.0.12.1+1. [Receipt and exact commands](https://github.com/nick-boss-tech/solr/blob/66f9ebbfdfc6/records/receipt/solr-16398-core-buffer-linux-r8-20261212-receipt.json) · [evidence archive](https://raw.githubusercontent.com/nick-boss-tech/solr/ad7ed369e11615a19677c9fffa621ed46e56b52e/records/evidence/solr-16398-core-buffer-linux-r8-20261212-evidence.tar.gz).

At earlier branch head `938bbd6f33ec617b64b0b869a04e90bfe7ef3a43`, two async assertions failed because the nested response was null. That is an earlier branch comparison, not a fail-before test on the base. The new typed routes do not exist on base. The earlier gate log retained the failures, but its per-class XML was overwritten ([r7 receipt](https://github.com/nick-boss-tech/solr/blob/66f9ebbfdfc6/records/receipt/solr-16398-core-buffer-linux-r7-20261212-receipt.json)).

</details>

## A choice to check

The status endpoint reads the nested response. The patch stores a named list there in a fresh `SolrQueryResponse`. A typed field on `TaskObject` would need a corresponding status-endpoint change. Keeping the named list matches the existing status shape with a smaller change. Is that the preferred representation?

## Limits

**One seed was run, and v1 async dispatch was not directly asserted.** The root check excluded `:solr:solr-ref-guide:check`. No Antora site task ran. This diff adds no reference-guide tabs for the new routes. No load or performance claim is made.

Changelog: [SOLR-16398-buffer-core.yml](https://github.com/nick-boss-tech/solr/blob/1c40e22c55ae03d0c040dd973fbcf3885398516a/changelog/unreleased/SOLR-16398-buffer-core.yml)

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*

---

# Proposed recovery PR

Title: `SOLR-16398: Migrate v2 core recovery commands to JAX-RS`

🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

Human review and understanding of all changes are not yet confirmed. This PR is a draft.

https://issues.apache.org/jira/browse/SOLR-16398

## What happens today

The prepare-recovery and request-recovery commands use annotated command-style v2 APIs that dispatch to v1 code. They have no typed JAX-RS routes or generated clients at the base ([registration](https://github.com/apache/solr/blob/b0bfef80742599c60c92037535873ca545bfa8b3/solr/core/src/java/org/apache/solr/handler/admin/CoreAdminHandler.java#L310)).

## What this change does

Adds `POST /v2/cores/{coreName}/prep-recovery` with required `coreNodeName` and `state` in a JSON body, and `POST /v2/cores/{coreName}/request-recovery` without a body. Both return `AsyncJerseyResponse`. The old command-style routes remain registered. The v1 handler retains its async dispatch, and its adapters preserve the legacy paths ([prepare implementation](https://github.com/nick-boss-tech/solr/blob/9d88417b94917472b7be62975850fbad41563580/solr/core/src/java/org/apache/solr/handler/admin/api/PrepareCoreRecovery.java)).

The new prepare route requires `nodeName` when `checkLive` is present and rejects a name that does not host the target replica. Omitting `checkLive` disables the liveness filter. `true` waits for a live node and `false` for a non-live node. The new routes return 404 for a missing core and reject standalone use before task submission. Request-recovery task completion records dispatch, not completed recovery.

## Proof

<details>
<summary>Linux verification at 9d88417b94917472b7be62975850fbad41563580</summary>

At seed `16398DEC122026`, 60 tests passed with no failures, errors or skips. They cover the generated clients, request validation, mismatched node, missing core, permissions, task completion and recovery dispatch. Tidy and its diff check, OpenAPI generation, Error Prone compile and module checks passed on Linux aarch64 with Temurin 21.0.12.1+1. A root check was not run. The new routes cannot compile as tests against the base, so this is not a base fail-before proof. [Receipt and commands](https://github.com/nick-boss-tech/solr/blob/66f9ebbfdfc6/records/receipt/solr-16398-core-recovery-linux-r6-20261212-receipt.json) · [evidence archive](https://raw.githubusercontent.com/nick-boss-tech/solr/ff8816b005908b829e86b8106345a832832dcc89/records/evidence/solr-16398-core-recovery-linux-r6-20261212-evidence.tar.gz).

</details>

## A choice to check

Prepare-recovery already needs a body, so it puts `async` there. Request-recovery takes `async` in the query because it has no other body inputs. A shared location could improve consistency, but would add a body to the latter or change the former's generated API. Keeping each route's current placement avoids that cost. Is this the preferred convention?

## Limits

**One seed was run, and task completion does not prove recovery finished.** Standalone rejection before submission is directly tested for request-recovery, and traced in code for prepare-recovery. V1 async dispatch and successful response shape were not directly asserted end to end. The tests do not assert the nested async response shape. The diff adds no reference-guide tabs, and no root check ran. No performance claim is made.

Changelog: [SOLR-16398-recovery-core.yml](https://github.com/nick-boss-tech/solr/blob/9d88417b94917472b7be62975850fbad41563580/changelog/unreleased/SOLR-16398-recovery-core.yml)

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*

---

# Proposed election and sync PR

Title: `SOLR-16398: Migrate v2 core sync and leader election commands to JAX-RS`

🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

Human review and understanding of all changes are not yet confirmed. This PR is a draft.

https://issues.apache.org/jira/browse/SOLR-16398

## What happens today

Shard sync and leader-election rejoin use annotated command-style v2 APIs that dispatch to v1 code. They have no typed JAX-RS routes or generated clients at the base ([registration](https://github.com/apache/solr/blob/b0bfef80742599c60c92037535873ca545bfa8b3/solr/core/src/java/org/apache/solr/handler/admin/CoreAdminHandler.java#L310)).

## What this change does

Adds `POST /v2/cores/{coreName}/request-sync-shard`, with query `async` and no body, and `POST /v2/node/rejoin-leader-election`, with a body containing `collection`, `coreNodeName`, `core` and optional `rejoinAtHead` and `async`. The existing command-style routes remain registered.

The new rejoin route validates the core identity and rejects a PULL replica before changing election entries. Sync returns 404 for a missing core. Both new routes reject standalone use before creating a task. The v1 adapters retain the old controller path for rejoin and the missing-core no-op for sync ([rejoin](https://github.com/nick-boss-tech/solr/blob/8f24c707a6de61b54aaf65661aaf2b4936754419/solr/core/src/java/org/apache/solr/handler/admin/api/RejoinLeaderElection.java) · [sync](https://github.com/nick-boss-tech/solr/blob/8f24c707a6de61b54aaf65661aaf2b4936754419/solr/core/src/java/org/apache/solr/handler/admin/api/RequestSyncShard.java)).

## Proof

<details>
<summary>Linux verification at 8f24c707a6de61b54aaf65661aaf2b4936754419</summary>

At seed `16398DEC122026`, the focused run reported 68 tests, no failures or errors, and one skipped nightly test. It covered sync and async rejoin, identity mismatch, PULL rejection, permissions and a two-replica sync. Tidy left no tracked diff. OpenAPI generation, Error Prone compile and module checks passed on Linux aarch64 with Temurin 21.0.12.1+1. No root check ran. The new routes do not exist on base, so these tests are not a base fail-before proof. [Receipt and commands](https://github.com/nick-boss-tech/solr/blob/66f9ebbfdfc6/records/receipt/solr-16398-core-election-sync-linux-r7-20261212-receipt.json) · [evidence archive](https://raw.githubusercontent.com/nick-boss-tech/solr/8b4168e0281b869a1011bbe6274f0160c70025fa/records/evidence/solr-16398-core-election-sync-linux-r7-20261212-evidence.tar.gz).

</details>

## A choice to check

Rejoin needs a body and puts `async` there. Sync has no other body inputs and takes `async` in the query. A shared location could improve consistency, but would add a body to sync or change the rejoin client. Keeping the current placement avoids that cost. Is this the preferred convention?

## Limits

**One seed was run, and the sync fixture starts with replicas already in sync.** It shows peer-sync activity, not repair of a divergent replica. Async completion means the call returned, not that a replication cycle finished. The PULL 400 is a v2 check, not a claim about the v1 adapter. V1 async dispatch and the nested async result shape were not directly asserted. The skipped `TestRebalanceLeaders.testRebalanceLeaders` is nightly. The diff adds no reference-guide tabs, and no root check ran. No performance claim is made.

Changelog: [SOLR-16398-election-core.yml](https://github.com/nick-boss-tech/solr/blob/8f24c707a6de61b54aaf65661aaf2b4936754419/changelog/unreleased/SOLR-16398-election-core.yml)

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
