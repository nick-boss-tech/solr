# Draft PR for review

**Title**  SOLR-16398: Add JAX-RS endpoints for v2 core recovery

**Base**  [apache/solr main at `004522363321349776d0082f0573027d718d536b`](https://github.com/apache/solr/tree/004522363321349776d0082f0573027d718d536b)

**Head**  [nick-boss-tech/solr solr-16398-core-recovery-readiness at `049c6f0b6c47c76e5cbd28d316a8e92e9c24d02c`](https://github.com/nick-boss-tech/solr/tree/049c6f0b6c47c76e5cbd28d316a8e92e9c24d02c)

[Premise review and evidence assessment](2026-12-25-core-recovery-r11-premise-review.md) · [Source diff](https://github.com/nick-boss-tech/solr/compare/004522363321349776d0082f0573027d718d536b...049c6f0b6c47c76e5cbd28d316a8e92e9c24d02c)

Only the text below the rule belongs in the PR body. No upstream PR has been opened.

---

🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

**Draft.** Human review and understanding of all changes are unconfirmed. AI substantially contributed to the code, tests and documentation. Seven commits credit Codex. Six earlier commits lack tool attribution.

https://issues.apache.org/jira/browse/SOLR-16398

## Description

**The v2 recovery commands forward to v1 CoreAdmin.** This change adds two JAX-RS endpoints and generated SolrJ requests. V1 delegates to the shared code and keeps its validation and async handling.

## Solution

**Send each POST to the SolrCloud node hosting the named core.**

| Path | SolrJ request | Behavior |
| --- | --- | --- |
| `/api/cores/{coreName}/prep-recovery` | `CoresApi.PrepareCoreRecovery` | Wait for the replica `coreNodeName` in this core's shard to reach `state`. Both body fields are required. |
| `/api/cores/{coreName}/request-recovery` | `CoresApi.RequestCoreRecovery` | Ask the named core to recover. No body. Solr can acknowledge the request and still skip recovery. |

For preparation, Solr gets the replica's node from cluster state. If supplied, `nodeName` must match. `checkLive` waits for a live node (`true`) or a non-live node (`false`). Omit it to skip this check.

With `onlyIfLeader=true`, a follower returns 409 before queuing. Solr checks leadership again at execution and on state callbacks. An active leader checking itself can satisfy a wait for `recovering` and stay active. The separate `onlyIfLeaderActive` flag waits for the receiving core to publish `active`.

Both endpoints reject standalone mode (400) and a missing core (404) before queuing. For `?async=<id>`, poll `GET /api/node/commands/{requestId}` on the same node with the returned `requestid`. Rule-based authorization requires `core-admin-edit` to submit and `core-admin-read` to poll.

## Compatibility

**The old POST commands on `/api/cores/{coreName}` still delegate to v1.** This protects direct callers but leaves two v2 forms with different validation. I favor retiring those commands with migration notes, as in the [buffer migration](https://github.com/apache/solr/pull/5498#issuecomment-7733701130). Do callers need a transition release?

## Tests

<details>
<summary>Linux verification at 049c6f0b6c47c76e5cbd28d316a8e92e9c24d02c</summary>

25 December 2026, JDK 21, seed `16398DEC122026`. **68 focused tests passed, with no failures, errors or skips.**

- `PrepareCoreRecoveryAPITest` (7) and `RequestCoreRecoveryAPITest` (2) exercise both APIs and v1 compatibility.
- `PrepareCoreRecoveryWatcherTest` (5), `CoreRecoveryV2StandaloneTest` (2) and `CoreRecoveryV2PermissionTest` (1) cover validation and permissions.
- `TestPrepRecovery` (2), `V2CoreAPIMappingTest` (3), `CoreAdminOperationTest` (44) and `CoreAdminHandlerActionTest` (2) also passed.

Restoring only [the earlier preparation implementation](https://github.com/nick-boss-tech/solr/blob/862a6038b5d3609fcaa4b682fd617291b5b67326/evidence/control-diff.patch) made the unchanged follower test [receive 400 instead of 409](https://github.com/nick-boss-tech/solr/blob/862a6038b5d3609fcaa4b682fd617291b5b67326/evidence/leg11-rerun/TEST-org.apache.solr.handler.admin.api.PrepareCoreRecoveryAPITest.xml#L4-L11) on retry after a Gradle lock timeout. Both revisions include the new API.

Tidy left a clean tree. OpenAPI generation and compilation with Error Prone enabled used cached outputs. Focused tests ran uncached. Core, API and root checks passed with tests excluded. No full suite, Antora build or site-link checks.

[Receipt](https://github.com/nick-boss-tech/solr/blob/6aa1f002df67d4c3d3c780a80a2397b245531ce5/records/receipt/solr-16398-core-recovery-linux-r11-20261225-receipt.json) · [Evidence](https://github.com/nick-boss-tech/solr/tree/862a6038b5d3609fcaa4b682fd617291b5b67326/evidence)

</details>

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.
      (Not yet? Open the PR as a draft, and check this when you mark it ready.)

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
