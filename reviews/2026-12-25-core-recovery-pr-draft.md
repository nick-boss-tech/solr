# Draft PR: SOLR-16398: Migrate v2 core recovery APIs to JAX-RS

🤖 *AI-written draft, for Nick's review.*

Candidate: [core recovery readiness branch](https://github.com/nick-boss-tech/solr/tree/b88733913fd2aacc1c17f50dd9f153eb0e7238af). The [Linux gate](https://github.com/nick-boss-tech/solr/blob/585e9030a16abb890bf4198f6e4eb47f2eacba4b/records/gate/solr-16398-core-recovery-linux-r9-20261225.json) is pending.

**Draft:** Human review and understanding of all changes are not yet confirmed.

https://issues.apache.org/jira/browse/SOLR-16398

## Description

The command-style v2 core recovery APIs translate requests to v1 CoreAdmin actions. Add JAX-RS endpoints and generated SolrJ requests for preparing and requesting core recovery.

## Solution

- `POST /api/cores/{coreName}/prep-recovery` waits for a replica to reach the requested state. The path names the receiving core, usually the leader; the body supplies `coreNodeName`, `state`, and optional checks. `checkLive` distinguishes live, non-live and no liveness check.
- `POST /api/cores/{coreName}/request-recovery` requests recovery for that core with no body. An acknowledgement does not establish that recovery started or completed.
- Both take optional `async` in the query. Poll `GET /api/node/commands/{requestId}` on the same node. Submitting requires `core-admin-edit`; polling requires `core-admin-read` under rule-based authorization.
- Both reject standalone mode and missing cores before async submission. Prepare also validates its body; if a supplied `nodeName` does not match the target replica, it reports a bad request when that replica is observed. V1 actions retain their separate compatibility behavior and async handling.

The command-style v2 endpoints remain registered. Should they be removed in this migration, as in the core buffer migration? Keeping them avoids an immediate break for unknown direct callers; removing them retires the older framework path sooner.

## Tests

**Pending on the current candidate.** The prepared Linux gate will cover real generated-client routes, permissions, standalone mode, v1 neighbors, asynchronous status, and a controlled watcher test. On an earlier head, the [r7 receipt](https://github.com/nick-boss-tech/solr/blob/585e9030a16abb890bf4198f6e4eb47f2eacba4b/records/receipt/solr-16398-core-recovery-linux-r7-20261225-receipt.json) records 59 passing tests after tidy modified the checkout; the clean-tree check failed. The remaining legs ran despite the stop condition and the root run executed ref-guide tasks despite the gate's safeguard. Those observations are not proof of this candidate. The watcher test models a single callback and does not establish natural timing or frequency. Recovery task completion does not prove that background recovery started or completed.

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.
      (Not yet? Open the PR as a draft, and check this when you mark it ready.)

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
