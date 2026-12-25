# Draft PR for review

**Title**  SOLR-16398: Replace v2 core recovery commands with JAX-RS endpoints

**Base**  [apache/solr main at `004522363321349776d0082f0573027d718d536b`](https://github.com/apache/solr/tree/004522363321349776d0082f0573027d718d536b)

**Head**  [nick-boss-tech/solr solr-16398-core-recovery-readiness at `8a56f592a017786de3efc813d5baf1ac809fb345`](https://github.com/nick-boss-tech/solr/tree/8a56f592a017786de3efc813d5baf1ac809fb345)

[Pending verification and handoff](2026-12-25-core-recovery-r12-handoff.md) · [Source diff](https://github.com/nick-boss-tech/solr/compare/004522363321349776d0082f0573027d718d536b...8a56f592a017786de3efc813d5baf1ac809fb345)

Only the text below the rule belongs in the PR body. No upstream PR has been opened.

---

🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

**Draft.** Human review and understanding of all changes are unconfirmed. AI substantially contributed to the code, tests and documentation. Eight commits credit Codex. Six earlier commits lack tool attribution.

https://issues.apache.org/jira/browse/SOLR-16398

## Description

**The two command-style v2 recovery requests on `POST /api/cores/{coreName}` are removed.** They forwarded to v1 CoreAdmin. Dedicated JAX-RS endpoints now expose both operations through OpenAPI and generated SolrJ requests. The v1 `PREPRECOVERY` and `REQUESTRECOVERY` actions keep their existing validation and async handling.

## Solution

**Send each POST to the SolrCloud node hosting the named core.**

| Removed command and SolrJ payload | Replacement path and SolrJ request |
| --- | --- |
| `prep-recovery`, `PrepareCoreRecoveryPayload` | `/api/cores/{coreName}/prep-recovery`, `CoresApi.PrepareCoreRecovery` |
| `request-recovery`, `RequestCoreRecoveryPayload` | `/api/cores/{coreName}/request-recovery`, `CoresApi.RequestCoreRecovery` |

**Prepare recovery.** Send the contents of the old command object directly as the body. Solr waits for replica `coreNodeName` in the receiving core's shard to reach `state`. Both fields are required. Solr derives the node from the replica. A supplied `nodeName` must match. Omit `checkLive` to skip the liveness check, or set it to `true` for live and `false` for non-live.

With `onlyIfLeader=true`, a follower returns 409 before queuing. Solr checks leadership again at execution and on state callbacks. An active leader checking itself can satisfy a wait for `recovering` and stay active. The separate `onlyIfLeaderActive` option waits for the receiving core to publish `active`.

If the state reader closes and releases the wait without a match, synchronous v2 preparation fails with HTTP 503 and an async task reports `failed`.

**Request recovery.** Send no body. Solr can acknowledge the request and still skip recovery. Check the replica's state to track progress.

Both endpoints reject standalone mode (400) and a missing core (404) before queuing. For `?async=<id>`, poll `GET /api/node/commands/{requestId}` on the same node with the returned `requestid`. Rule-based authorization requires `core-admin-edit` to submit and `core-admin-read` to poll.

## Tests

<details>
<summary>Linux verification pending for 8a56f592a017786de3efc813d5baf1ac809fb345</summary>

The [requested checks](https://github.com/nick-boss-tech/solr/blob/39fdf24116bfa4d7667052de8168cee216592de6/records/gate/solr-16398-core-recovery-linux-r12-20261225.json) cover nine focused classes, formatting, OpenAPI generation, compilation and module and root checks. The new cases exercise both removed commands over HTTP and simulate a reader returning without a match for synchronous and async preparation.

The control restores the previous preparation implementation alone. The unchanged shutdown test should fail because that implementation returns normally. Results for this commit are pending.

</details>

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.
      (Not yet? Open the PR as a draft, and check this when you mark it ready.)

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
