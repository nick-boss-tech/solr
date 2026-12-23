🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

**Draft.** Human review and understanding of all changes are still unconfirmed. AI substantially contributed to the code, tests and documentation, including earlier commits without tool attribution; Codex contributed to the latest two commits.

https://issues.apache.org/jira/browse/SOLR-16398

## Description

The v2 `request-sync-shard` and `rejoin-leader-election` commands forward requests to the v1 CoreAdmin handler. This change replaces them with JAX-RS endpoints and generated SolrJ requests. Other commands on the shared paths remain available.

## Solution

| Operation | Endpoint | SolrJ request | Optional `async` ID |
| --- | --- | --- | --- |
| Sync | `POST /api/cores/{coreName}/request-sync-shard` | `CoresApi.RequestSyncShard` | Query string; no body |
| Rejoin | `POST /api/node/rejoin-leader-election` | `NodeApi.RejoinLeaderElection` | JSON body with `collection`, `coreNodeName` and `core` |

For rejoin, remove the old command wrapper and move any `async` query value into the body. Without it, rejoin runs synchronously. Use the replica ID for `coreNodeName` and its local core name for `core`. `rejoinAtHead` defaults to `false`; `true` requests queue priority without guaranteeing leadership.

Send requests to the node hosting the target core. Poll a returned `requestid` at `GET /api/node/commands/{requestId}` on that node; task IDs do not survive a restart. Rule-based authorization requires `core-admin-edit` to submit and `core-admin-read` to poll.

Both endpoints return 400 in standalone mode and 404 for a missing core before queuing work. Sync returns 400 for a core without an update log, including a PULL replica. Rejoin returns 400 for mismatched identifiers or an ineligible replica. V1 keeps its async submission and its existing no-op behavior for sync on a missing core and rejoin on a standalone node. The [upgrade notes](https://github.com/nick-boss-tech/solr/blob/c3d7f73cf867f741e46d288b742722f0db49c8e1/solr/solr-ref-guide/modules/upgrade-notes/pages/major-changes-in-solr-11.adoc#L30-L65) and [v2 guide](https://github.com/nick-boss-tech/solr/blob/c3d7f73cf867f741e46d288b742722f0db49c8e1/solr/solr-ref-guide/modules/configuration-guide/pages/v2-api.adoc#L56-L90) describe the migration and polling.

The existing PeerSync and leader-election algorithms are unchanged. The synchronous and asynchronous sync tests each repair a missing follower update. Recovery cancellation, transaction-log lifecycle and replication restart behavior are outside this change's scope.

## Tests

<details>
<summary>Linux verification at 3155fe08bf289619170297c3837e663ebd61304a</summary>

On 23 December 2026, JDK 21 and seed `16398DEC232026` produced **82 passes, one nightly skip, and no failures or errors**: 14 migration tests, 54 neighboring tests and 14 buffer tests. The disabled nightly group excluded `TestRebalanceLeaders.testRebalanceLeaders`. The [test results and full record](https://github.com/nick-boss-tech/solr/blob/f26b316872aaf9712920e755b59453269e12e50c/records/receipt/solr-16398-core-election-sync-linux-r10-20261223-receipt.json) and [logs](https://github.com/nick-boss-tech/solr/tree/604ab8c79955f95d9d9e735a2f68e9ef56e3f5ef/solr-16398-core-election-sync-linux-r10-20261223) are available.

- The sync tests withhold an update, request sync on the leader and check the follower before and after repair. Rejoin tests inspect ZooKeeper election entries and invalid targets. A separate test checks the controller parameters for `rejoinAtHead` set to true, false or unset; it does not prove election order.
- [Restoring the earlier sync validation](https://github.com/nick-boss-tech/solr/tree/604ab8c79955f95d9d9e735a2f68e9ef56e3f5ef/solr-16398-core-election-sync-linux-r10-20261223/leg9) made the PULL tests fail: synchronous sync returned 500 instead of 400, and async sync acknowledged the request instead of immediately returning 400. The final async task state was not established.
- [Removing the sync call](https://github.com/nick-boss-tech/solr/tree/604ab8c79955f95d9d9e735a2f68e9ef56e3f5ef/solr-16398-core-election-sync-linux-r10-20261223/leg11) made both repair tests time out waiting for the missing document. These expected failures are separate from the passing totals.
- Tidy left the tree clean. OpenAPI generation and API, SolrJ and core compilation passed with Error Prone enabled; generated SolrJ sources are excluded from Error Prone. Core and API checks passed with tests excluded. The root `check -x test -Prefguide.include=false` passed; it excludes tests, reference-guide generation and its attached checks.

The tested commit used upstream base `4f775f0ac2328aa4d102bb2377ec2ba697acf573`. The later [documentation commit](https://github.com/nick-boss-tech/solr/commit/c3d7f73cf867f741e46d288b742722f0db49c8e1) changes two guide pages and the changelog. Upstream `main` has also advanced; the combined tree was not covered by this run.

</details>

## Choice

**Retiring the old commands.** Collection sync and leader rebalance still use v1 internally. Given the [experimental v2 contract](https://github.com/nick-boss-tech/solr/blob/c3d7f73cf867f741e46d288b742722f0db49c8e1/solr/solr-ref-guide/modules/configuration-guide/pages/v2-api.adoc#L20-L25) and the [buffer migration](https://github.com/apache/solr/pull/5498#issuecomment-7733701130), I favor removal now. A temporary adapter could retain the syntax with the new checks; the original handlers would also retain legacy behavior, including success for a missing sync core. Do direct callers need a transition period?

**Async placement.** Sync has no body; rejoin requires one. I favor the query string for sync and the body for rejoin. Would maintainers prefer a query parameter for both, or temporary support for the old rejoin query parameter?

**Sync target.** I favor limiting the new v2 core sync endpoint to shard leaders and leaving v1 unchanged. [Collection sync](https://github.com/nick-boss-tech/solr/blob/c3d7f73cf867f741e46d288b742722f0db49c8e1/solr/core/src/java/org/apache/solr/handler/admin/api/SyncShard.java#L73-L92) already selects the leader. The current patch also accepts direct sync requests to followers with an update log.

A caller might target a lagging follower to get the result of that replica's own sync attempt. But [`SyncStrategy`](https://github.com/nick-boss-tech/solr/blob/c3d7f73cf867f741e46d288b742722f0db49c8e1/solr/core/src/java/org/apache/solr/cloud/SyncStrategy.java#L121-L183) works in both directions. The selected core first syncs with its peers. If that succeeds, it [asks eligible peers to sync from it](https://github.com/nick-boss-tech/solr/blob/c3d7f73cf867f741e46d288b742722f0db49c8e1/solr/core/src/java/org/apache/solr/cloud/SyncStrategy.java#L249-L294). When the selected core is a follower, those peers can include the current leader.

I would check leadership before accepting a v2 request and check again when an asynchronous task starts. Should the v2 core endpoint reject follower requests, or does an existing caller need to initiate both phases from a follower?

The public SolrJ payload classes `RequestSyncShardPayload` and `RejoinLeaderElectionPayload` remain available. Their removal would affect Java callers; I would handle deprecation separately.

## Limits

External use of the old commands is unknown. The repair tests send sync requests to the leader; a completed task does not guarantee every replica has recovered. The suite did not test a rejoin request with `async` only in the query string. Overseer election commands are unchanged.

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.
      (Not yet? Open the PR as a draft, and check this when you mark it ready.)

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
