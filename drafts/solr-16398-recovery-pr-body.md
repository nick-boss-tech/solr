Title: SOLR-16398: Migrate v2 core recovery commands to JAX-RS

🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

https://issues.apache.org/jira/browse/SOLR-16398

## What this change does

**Adds the two missing native v2 recovery endpoints and makes the existing v1 core-recovery commands delegate to them, without changing v1 behavior.**

The change converts `preprecovery` and `requestrecovery` into annotated JAX-RS resources and registers them with the other v2 core-admin APIs:

- `POST /v2/cores/{coreName}/prep-recovery` (`PrepareCoreRecovery`) takes a JSON `PrepareCoreRecoveryRequestBody` with required `coreNodeName` and `state`, plus `nodeName`, `checkLive`, `onlyIfLeader`, `onlyIfLeaderActive`, and `async`.
- `POST /v2/cores/{coreName}/request-recovery` (`RequestCoreRecovery`) takes `async` as a query parameter and no body.

Both return `AsyncJerseyResponse`. The v1 `PREPRECOVERY` and `REQUESTRECOVERY` commands are unchanged at the wire level: `PrepRecoveryOp` and `CoreAdminOperation.REQUESTRECOVERY_OP` now call the same resource code with a legacy flag, and the v1 handler keeps ownership of v1 async dispatch. The recovery logic itself moved out of `PrepRecoveryOp` into `PrepareCoreRecovery`.

Validation and behavior on the new routes:

- `coreNodeName`, `state`, and the request body itself are required; `state` is checked against `Replica.State` before any wait begins.
- `nodeName` is required whenever `checkLive` is supplied, and the target replica's own node is checked. A supplied node that does not host the replica is rejected with HTTP 400; when `checkLive` is absent, `nodeName` may be omitted.
- A missing core returns 404 on the v2 routes. The v1 commands keep their existing 400.
- Both routes reject a standalone (non-SolrCloud) container with HTTP 400 before any task is queued.
- `async` is acknowledged with the caller's request id, and `GET /v2/node/commands/{id}` reaches `completed`. For `request-recovery` the command status records dispatch; recovery itself continues on its own executor.

## Proof

**Linux verification at head `9d88417b94917472b7be62975850fbad41563580` passes all six verification commands, and the focused suite runs 60 tests with no skips.**

The verification used a fresh clone of the branch at the pinned head on a 4-core aarch64 Linux host with Temurin 21.0.12.1+1:

- Pinned ref and clean tree confirmed before and after every step.
- `./gradlew tidy` leaves every tracked file unchanged (`git diff --exit-code HEAD --` returns 0).
- `./gradlew :solr:solrj:openApiGenerate :solr:api:compileJava :solr:core:compileJava -Pvalidation.errorprone=true` succeeds.
- Focused tests at seed `16398DEC122026` run 60 tests, 0 skipped, 0 failures, 0 errors: `CoreRecoveryV2IntegrationTest` (5), `CoreRecoveryV2StandaloneTest` (1), `CoreRecoveryV2PermissionTest` (1), `TestPrepRecovery` (2), `V2CoreAPIMappingTest` (5), `CoreAdminOperationTest` (44), `CoreAdminHandlerActionTest` (2).
- `./gradlew :solr:core:check :solr:api:check -x test` succeeds, including spotless, forbidden APIs, ecj lint, log-call validation, OpenAPI spec validation, and jar checksum/license checks.

The tests cover the missing-core 404 on both routes against the v1 400, the required body and state validation, the different-live-node 400 with the legacy v1 request still accepted, an omitted `nodeName` when `checkLive` is absent, synchronous `request-recovery` starting the worker, async acknowledgement and task completion on both routes, standalone rejection with no command created, and reader/editor permission behavior.

## A choice to check

**These are convention and shape choices, not known defects.**

- **Async placement.** `prep-recovery` carries `async` in its body because it already needs a body; `request-recovery` takes it as a query parameter because it has no other body inputs. Async-in-body and async-in-query both exist elsewhere in the v2 APIs. If maintainers prefer one placement for sibling routes, this is the place to say so.
- **Conditional `nodeName`.** The new route requires a supplied `nodeName` to match the replica's node and rejects a mismatch. The node could instead be derived from the replica, and the dependency could be expressed in OpenAPI rather than only in the field description; the current form is deliberately stricter about inconsistent input.
- **`checkLive` values.** Omitted means no liveness filter, `true` waits for a live node, and `false` waits for a non-live node. That matches the existing v1 behavior; the new field description should make all three readings explicit.
- **Shared async result shape.** The completed-task record for these operations has no operation-specific result fields. If the async helper is later changed to return an empty object instead of a null nested response, that changes the observable task result for recovery too, and should come with a test.
- **Scope of checks.** Only the two module-scoped `check` tasks were run; a repository-root `check -x test` was not part of this verification.

## Limits

- The focused suite ran at one seed. Recovery tests involve ZooKeeper timing; this is a snapshot, not a flakiness guarantee.
- Completion asserted by the tests means the command task completed or the recovery worker started, not that recovery finished.
- Standalone `prep-recovery` is rejected by code order before task submission, but only standalone `request-recovery` is directly asserted.
- v1 async dispatch is owned by the existing handler and is not directly asserted for these two commands.
- The legacy success response is expected to gain no fields, because the squashed response's `requestId` and `error` are null and the writer omits nulls; this was traced in code, not asserted end to end.
- No load or performance claim is made.

Changelog: [`changelog/unreleased/SOLR-16398-recovery-core.yml`](https://github.com/nick-boss-tech/solr/blob/9d88417b94917472b7be62975850fbad41563580/changelog/unreleased/SOLR-16398-recovery-core.yml)

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
