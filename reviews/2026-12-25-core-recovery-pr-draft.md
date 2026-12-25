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

**Pending on the current candidate.** The prepared Linux gate will cover real generated-client routes, permissions, standalone mode, v1 neighbors, asynchronous status, and a controlled watcher test. An earlier run recorded 59 passing tests after formatting changed the checkout; it does not verify this candidate. The watcher test models a single callback and does not establish natural timing or frequency. Recovery task completion does not prove that background recovery started or completed.

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.
      (Not yet? Open the PR as a draft, and check this when you mark it ready.)

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
