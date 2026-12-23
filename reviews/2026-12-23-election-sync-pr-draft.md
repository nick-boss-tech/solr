# Election and sync PR draft

**For Nick’s review. No upstream PR has been opened.** Keep draft status and the unchecked box until a human confirms review and understanding.

Base: `apache/solr:main` at [`4f775f0ac2328aa4d102bb2377ec2ba697acf573`](https://github.com/apache/solr/commit/4f775f0ac2328aa4d102bb2377ec2ba697acf573)

Head: `nick-boss-tech/solr:solr-16398-core-election-sync-prep` at [`c3d7f73cf867f741e46d288b742722f0db49c8e1`](https://github.com/nick-boss-tech/solr/commit/c3d7f73cf867f741e46d288b742722f0db49c8e1)

Title: `SOLR-16398: Migrate core sync and leader election v2 APIs to JAX-RS`

[Linux r10 plan](https://github.com/nick-boss-tech/solr/blob/f26b316872aaf9712920e755b59453269e12e50c/records/gate/solr-16398-core-election-sync-linux-r10-20261223.json) · [Receipt](https://github.com/nick-boss-tech/solr/blob/f26b316872aaf9712920e755b59453269e12e50c/records/receipt/solr-16398-core-election-sync-linux-r10-20261223-receipt.json) · [Documentation-only changes since r10](https://github.com/nick-boss-tech/solr/compare/3155fe08bf289619170297c3837e663ebd61304a...c3d7f73cf867f741e46d288b742722f0db49c8e1)

---

🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

**Draft.** Human review and understanding of all changes are still unconfirmed.

https://issues.apache.org/jira/browse/SOLR-16398

## Description

Clients currently send `request-sync-shard` to `POST /api/cores/{coreName}` and `rejoin-leader-election` to `POST /api/node`. Both v2 commands forward requests to the v1 CoreAdmin handler. This change replaces the two commands with dedicated JAX-RS endpoints and generated SolrJ requests. Other commands on the shared paths remain available.

## Solution

| Operation | Endpoint | Generated SolrJ request | Where to put the optional `async` ID |
| --- | --- | --- | --- |
| Shard sync | `POST /api/cores/{coreName}/request-sync-shard` | `CoresApi.RequestSyncShard` | Query string. Send no body. |
| Shard election rejoin | `POST /api/node/rejoin-leader-election` | `NodeApi.RejoinLeaderElection` | JSON body alongside `collection`, `coreNodeName` and `core`. |

For rejoin, remove the old command wrapper. **Move any `async` query value into the JSON body.** Without that field, rejoin runs synchronously. Use the replica ID for `coreNodeName` and its local core name for `core`. The optional `rejoinAtHead` flag defaults to `false`. Setting it to `true` requests priority in the election queue without guaranteeing leadership.

Send both requests to the SolrCloud node hosting the target core. Use the returned `requestid` to poll `GET /api/node/commands/{requestId}` on that node. The node loses task IDs on restart. With rule-based authorization, submission requires `core-admin-edit` and polling requires `core-admin-read`.

Both endpoints reject standalone mode with 400 and a missing core with 404 before queuing work. Sync rejects a core without an update log, including a PULL replica, with 400. Rejoin returns 400 for mismatched identifiers or an ineligible replica. These rejections leave no new task to poll.

The v1 actions delegate to the new resource classes and keep their own async submission. As before, v1 treats sync on a missing core and rejoin on a standalone node as successful no-ops. The [Solr 11 upgrade notes](https://github.com/nick-boss-tech/solr/blob/c3d7f73cf867f741e46d288b742722f0db49c8e1/solr/solr-ref-guide/modules/upgrade-notes/pages/major-changes-in-solr-11.adoc#L30-L65) show the migration. The [v2 guide](https://github.com/nick-boss-tech/solr/blob/c3d7f73cf867f741e46d288b742722f0db49c8e1/solr/solr-ref-guide/modules/configuration-guide/pages/v2-api.adoc#L56-L90) explains target selection and polling.

## Tests

[Linux r10](https://github.com/nick-boss-tech/solr/blob/f26b316872aaf9712920e755b59453269e12e50c/records/receipt/solr-16398-core-election-sync-linux-r10-20261223-receipt.json) passed all 14 migration tests, 54 neighboring tests and 14 buffer tests at [`3155fe08bf28`](https://github.com/nick-boss-tech/solr/commit/3155fe08bf289619170297c3837e663ebd61304a). **82 passed, one nightly rebalance test skipped, zero failures or errors.** The [documentation follow-up](https://github.com/nick-boss-tech/solr/commit/c3d7f73cf867f741e46d288b742722f0db49c8e1) updates two guide pages and the changelog.

The sync tests withhold a document from a follower, request sync on the leader and verify local reads before and after repair. Rejoin tests check ZooKeeper election entries and invalid targets. A separate test checks the parameters sent to the controller for `rejoinAtHead` set to true, false or left unset.

<details>
<summary>Linux commands, negative controls and exclusions</summary>

The [gate plan](https://github.com/nick-boss-tech/solr/blob/f26b316872aaf9712920e755b59453269e12e50c/records/gate/solr-16398-core-election-sync-linux-r10-20261223.json) and [evidence archive](https://github.com/nick-boss-tech/solr/tree/604ab8c79955f95d9d9e735a2f68e9ef56e3f5ef/solr-16398-core-election-sync-linux-r10-20261223) cover all 14 steps on 23 December 2026. The Linux host used its Gradle launcher with the requested arguments, JDK 21 and test seed `16398DEC232026`.

- Tidy left the working tree clean. OpenAPI generation and API, SolrJ and core compilation ran with `--no-build-cache --rerun-tasks` and Error Prone enabled. Error Prone excludes generated SolrJ sources.
- [Focused tests](https://github.com/nick-boss-tech/solr/tree/604ab8c79955f95d9d9e735a2f68e9ef56e3f5ef/solr-16398-core-election-sync-linux-r10-20261223/leg5) and [buffer regressions](https://github.com/nick-boss-tech/solr/tree/604ab8c79955f95d9d9e735a2f68e9ef56e3f5ef/solr-16398-core-election-sync-linux-r10-20261223/leg6) ran separately. The nightly group was disabled, so `TestRebalanceLeaders.testRebalanceLeaders` did not run.
- [Restoring the previous sync validation](https://github.com/nick-boss-tech/solr/tree/604ab8c79955f95d9d9e735a2f68e9ef56e3f5ef/solr-16398-core-election-sync-linux-r10-20261223/leg9) reproduced a synchronous 500 on PULL and an async acknowledgement instead of an immediate 400. The control did not establish the final async task state.
- [Removing only the sync call](https://github.com/nick-boss-tech/solr/tree/604ab8c79955f95d9d9e735a2f68e9ef56e3f5ef/solr-16398-core-election-sync-linux-r10-20261223/leg11) caused both repair tests to time out waiting for the missing document. These two controls each produced two expected failures, counted separately from the passing suites.
- Core and API checks passed with tests excluded. The [root check](https://github.com/nick-boss-tech/solr/tree/604ab8c79955f95d9d9e735a2f68e9ef56e3f5ef/solr-16398-core-election-sync-linux-r10-20261223/leg13) first stopped on a checksum mismatch for a truncated UI archive. A fresh download matched the expected checksum. The rerun passed with `check -x test -Prefguide.include=false`, which excludes tests, reference-guide generation and its attached checks.

</details>

## Choice

**Retiring the old commands.** Collection sync and leader rebalance still use v1 internally. Given the [experimental v2 contract](https://github.com/nick-boss-tech/solr/blob/c3d7f73cf867f741e46d288b742722f0db49c8e1/solr/solr-ref-guide/modules/configuration-guide/pages/v2-api.adoc#L20-L25) and the [buffer migration](https://github.com/apache/solr/pull/5498#issuecomment-7733701130), I favor removing both old v2 commands now. A temporary adapter could preserve the syntax with the new checks. Keeping the original handlers would also preserve legacy behavior, including success for a missing sync core. Do any direct callers need a transition period for either command?

**Async placement.** Sync has no body. Rejoin already needs one. I favor the query string for bodyless sync and the JSON body for rejoin. Would maintainers prefer a query parameter for both, or temporary support for the old rejoin query parameter during migration?

**Sync target.** [Collection sync](https://github.com/nick-boss-tech/solr/blob/c3d7f73cf867f741e46d288b742722f0db49c8e1/solr/core/src/java/org/apache/solr/handler/admin/api/SyncShard.java#L73-L92) selects the shard leader. The core endpoint checks for an update log without requiring leadership. I favor documenting the leader workflow and preserving the existing flexibility. Should the core endpoint explicitly reject requests to followers?

The public SolrJ payload classes `RequestSyncShardPayload` and `RejoinLeaderElectionPayload` remain available. Removing them would also affect Java callers that reference those types. I would handle any deprecation separately.

## Limits

External use of the old commands is unknown. The repair tests target the leader. A completed sync task alone does not guarantee that every replica has recovered. The suite did not exercise a rejoin request with `async` only in the query string. Overseer election commands are unchanged.

[Changelog](https://github.com/nick-boss-tech/solr/blob/c3d7f73cf867f741e46d288b742722f0db49c8e1/changelog/unreleased/SOLR-16398-election-core.yml)

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.
      (Not yet? Open the PR as a draft, and check this when you mark it ready.)

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
