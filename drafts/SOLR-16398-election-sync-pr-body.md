# SOLR-16398: Migrate v2 core sync and leader election commands to JAX-RS

```text
SOLR-16398: Migrate v2 core sync and leader election commands to JAX-RS
```

Body:

```text
🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

https://issues.apache.org/jira/browse/SOLR-16398

## What this change does

**Adds native v2 sync-shard and rejoin-leader-election endpoints and makes the existing v1 commands delegate to them, without changing v1 wire behavior.**

The change converts `requestSyncShard` and `rejoinLeaderElection` into annotated JAX-RS resources and registers them with the other v2 admin APIs:

- `POST /v2/cores/{coreName}/request-sync-shard` (`RequestSyncShard`) takes `coreName` from the path and `async` as a query parameter, with no request body, and returns `AsyncJerseyResponse`.
- `POST /v2/node/rejoin-leader-election` (`RejoinLeaderElection`) takes a JSON `RejoinLeaderElectionRequestBody` with required `collection`, `coreNodeName`, and `core`, plus optional `rejoinAtHead` and `async`, and returns `AsyncJerseyResponse`.

Both routes use `CoreAdminAPIBase.runCoreTask`: with no task id the work runs inline, and with an `async` id it is submitted to the core admin async tracker with a squashed `SolrQueryResponse`. The v1 `REQUESTSYNCSHARD` and `REJOINLEADERELECTION` commands are unchanged at the wire level: `CoreAdminOperation` now constructs the same API classes, and `RequestSyncShard.requestSyncShardFromV1` passes `allowMissing=true` so the legacy missing-core no-op result is preserved.

Validation and behavior on the new routes:

- `collection`, `coreNodeName`, and `core` are required, and a missing body or field is a 400.
- `rejoin-leader-election` looks up the core descriptor and returns 404 when it is missing; a `collection` or `coreNodeName` that does not match the target core is a 400 and the shard election znode is left untouched.
- A replica whose type is not leader-eligible, such as a PULL replica, is rejected with 400 "Replica type ... does not participate in elections" before `rejoinShardLeaderElection` is called, so the election entries are not changed. The same rejection reaches an async caller as a failed task with that message.
- `request-sync-shard` returns 404 for a missing core, where v1 keeps its no-op response.
- Both routes reject a standalone (non-SolrCloud) container with 400 "Only valid for SolrCloud" before any task is created.
- Both routes require `CORE_EDIT_PERM`: a reader gets 403, and an editor passes authorization and reaches resource validation.
- Synchronous rejoin replaces the shard's election znode; the async form is acknowledged with the caller's request id and the task reaches `completed`.

## Proof

**Linux verification at head `8f24c707a6de61b54aaf65661aaf2b4936754419` (base `b0bfef80742599c60c92037535873ca545bfa8b3`) passes all six verification commands.**

The verification used a fresh detached checkout of the branch at the pinned head on a 4-core aarch64 Linux host with Temurin 21.0.12.1+1:

- Pinned ref and clean tree confirmed before the run.
- `./gradlew tidy` leaves every tracked file unchanged (`git diff --exit-code HEAD --` returns 0).
- `./gradlew :solr:solrj:openApiGenerate :solr:api:compileJava :solr:core:compileJava -Pvalidation.errorprone=true` succeeds, and the generated spec and SolrJ classes contain both routes: async is in the rejoin body and a query parameter on the core route.
- Focused tests at seed `16398DEC122026` run 68 tests, 0 failures, 0 errors, 1 skipped: `CoreElectionSyncV2IntegrationTest` (7), `CoreElectionV2StandaloneTest` (1), `CoreElectionSyncV2PermissionTest` (1), `V2NodeAPIMappingTest` (2), `TestRebalanceLeaders` (6, 1 skipped), `V2CoreAPIMappingTest` (5), `CoreAdminOperationTest` (44), `CoreAdminHandlerActionTest` (2).
- `./gradlew :solr:core:check :solr:api:check -x test` succeeds.

The tests cover the required rejoin body and fields, the mismatched-identity 400 with the election znode unchanged, synchronous and asynchronous rejoin replacing that znode, a two-replica shard sync whose peer logs show `PeerSync` and "We are already in sync", async completion, missing-core 404 on the v2 routes against the v1 no-op, standalone rejection with no task created, PULL replica rejection with the election entries intact, reader 403 and editor behavior, and the existing v1 and v2 rebalance paths.

## Decisions to check

**These are convention and shape choices, not known defects.**

- **Async placement.** `rejoin-leader-election` carries `async` in its body because it already needs a body; `request-sync-shard` takes it as a query parameter because it has no other body inputs. Async-in-body and async-in-query both exist elsewhere in the v2 APIs. If maintainers prefer one placement for sibling routes, this is the place to say so.
- **v2 404 against a v1 no-op.** A missing core is a 404 on the new sync-shard route, while the v1 command keeps its historical no-op response. The legacy flag is deliberate; the alternative is to change v1 behavior, which this change avoids.
- **Where eligibility is enforced.** The PULL replica check compares the replica type before any election work, so both the sync 400 and the async failed task share one message. The core descriptor is looked up first, so a missing core is still a 404.
- **Shared async result shape.** The completed-task record uses the same squashed response for both operations and has no operation-specific result fields. If the async helper later returns an empty object instead of a null nested response, that changes the observable task result here too, and should come with a test.
- **Sync completion meaning.** A completed async sync-shard task means the request was dispatched and the peer sync call returned, not that a divergent replica was repaired. The test shard starts in sync.
- **Scope of checks.** Only the two module-scoped `check` tasks were run; a repository-root `check -x test` was not part of this verification.

## Limits

- The focused suite ran at one seed. These tests use ZooKeeper and peer timing; this is a snapshot, not a flakiness guarantee.
- `TestRebalanceLeaders.testRebalanceLeaders` is `@Nightly` and was skipped by the verification command; it is reported as a skip, not a pass. The v1 rebalance proof comes from `testRebalanceLeadersClearsAsyncIds`.
- Completion asserted by the tests means the async task completed or the synchronous call returned, not that a full replication cycle finished.
- The two-replica sync test starts with both replicas in sync and does not claim repair of a divergent replica.
- v1 async dispatch is owned by the existing handler and is not directly asserted for these two commands.
- No load or performance claim is made.

Changelog: [`changelog/unreleased/SOLR-16398-election-core.yml`](https://github.com/nick-boss-tech/solr/blob/8f24c707a6de61b54aaf65661aaf2b4936754419/changelog/unreleased/SOLR-16398-election-core.yml)

### AI assistance

AI agents assisted with implementation, review, and drafting. Nick Shanin directed the work and takes responsibility for this contribution.
```

Two notes before it goes out: the human-review checkbox is left out entirely rather than pre-checked, and the body assumes a draft PR until you confirm the target repo and base (`solr-16398-core-election-sync-prep` at `8f24c707`, base `b0bfef80`). Opening it still needs your go-ahead.
