# Draft PR: SOLR-16398: Migrate v2 core recovery APIs to JAX-RS

For Nick's review only. Compare [apache/solr main](https://github.com/apache/solr/tree/004522363321349776d0082f0573027d718d536b) with [the fork candidate](https://github.com/nick-boss-tech/solr/tree/b88733913fd2aacc1c17f50dd9f153eb0e7238af) on `solr-16398-core-recovery-readiness`. See the [second review](2026-12-25-core-recovery-r9-premise-review.md) before opening a PR.

---

🤖 *AI-written on behalf of Nick Shanin.*

**Draft.** Codex substantially contributed to the code, tests and documentation. Human review and understanding of all changes are unconfirmed.

https://issues.apache.org/jira/browse/SOLR-16398

## Description

The command-style v2 core recovery APIs translate requests to v1 CoreAdmin actions. Add JAX-RS endpoints and generated SolrJ requests for preparing and requesting core recovery.

## Solution

- `POST /api/cores/{coreName}/prep-recovery` (`CoresApi.PrepareCoreRecovery`) checks a replica in the receiving core's shard. The path names the receiving core, usually the leader. The body supplies `coreNodeName` and `state`. Preparation normally waits for that state. An active leader checking itself with `onlyIfLeader=true` may satisfy a request for `recovering` while remaining active.
- `checkLive=true` waits for a live node and `false` waits for a non-live node. Omit it to skip that check. Supplying either value requires `nodeName`. Any supplied node must match the observed replica. A mismatch produces a synchronous 400 or a failed task if already accepted.
- `POST /api/cores/{coreName}/request-recovery` (`CoresApi.RequestCoreRecovery`) requests recovery for that core with no body. Acknowledgement does not establish that recovery started or completed.
- Send both requests to the node hosting the receiving core. Both take optional `async` in the query. Poll the returned `requestid` at `GET /api/node/commands/{requestId}` on that node. IDs do not survive a restart. Rule-based authorization requires `core-admin-edit` to submit and `core-admin-read` to poll.
- Both reject standalone mode (400) and missing cores (404) before registering a task. V1 retains its separate validation and async handling.

## Open questions

With `onlyIfLeader=true`, a follower currently returns 400 on the synchronous cached-state path. Async submission can succeed before the worker detects the conflict. I propose checking that condition before queuing and again during execution, returning 409 for a known follower and leaving v1 unchanged. The replica state and liveness conditions would remain waits.

The command-style v2 endpoints remain registered. I favor retiring them with migration notes, as in the core buffer migration. Do direct callers need a transition period?

## Tests

**Verification failed on this candidate.** The new v1 preparation test saw a failed async task. That stopped the method before it exercised the successful request-recovery calls.

<details>
<summary>Linux verification at b88733913fd2aacc1c17f50dd9f153eb0e7238af</summary>

On JDK 21 with seed `16398DEC122026`, 60 of 61 focused tests passed. One failed, with no errors or skips. See the [receipt](https://github.com/nick-boss-tech/solr/blob/418385504b81c751028e60905a3d92b3e0a7b20b/records/receipt/solr-16398-core-recovery-linux-r9-20261225-receipt.json), [JUnit failure](https://github.com/nick-boss-tech/solr/blob/1567eec23fc39d92da31dbd75f9c27a1c0f78b72/evidence/leg5/TEST-org.apache.solr.handler.admin.api.CoreRecoveryV2IntegrationTest.xml#L4-L15) and [evidence](https://github.com/nick-boss-tech/solr/tree/1567eec23fc39d92da31dbd75f9c27a1c0f78b72/evidence).

- The generated v2 preparation call completed. The following v1 `PREPRECOVERY` request omitted `nodeName` and its task reported `failed`. The test did not capture the worker exception. The next check should supply the replica's actual node as the internal caller does and report the task error on failure.
- The controlled watcher test passed. Restoring the earlier preparation implementation with the same test produced [500 instead of the expected 400](https://github.com/nick-boss-tech/solr/blob/1567eec23fc39d92da31dbd75f9c27a1c0f78b72/evidence/leg9-rerun/TEST-org.apache.solr.handler.admin.api.PrepareCoreRecoveryAPITest.xml#L4-L6) on a separate run after a Gradle lock timeout. This models a single callback.
- Tidy left the checkout clean. OpenAPI generation and compilation with Error Prone enabled passed. The core, API and root checks exited 0 with tests excluded. The root run included reference-guide subproject tasks despite `-Prefguide.include=false`. No claim of a full passing run is made.

</details>

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.
      (Not yet? Open the PR as a draft, and check this when you mark it ready.)

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
