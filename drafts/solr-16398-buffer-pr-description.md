Title: SOLR-16398: Migrate v2 core buffer commands to JAX-RS

🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

https://issues.apache.org/jira/browse/SOLR-16398

## What happens today

**In v2 both commands exist only as untyped command bodies on `POST /v2/cores/{core}`.**

At base `b0bfef80` each one is a command-style handler whose JSON body becomes v1 params for `handleRequestBody`. No typed route, no OpenAPI operation, no SolrJ request class. v1 replay also swallows `InterruptedException` and returns an empty success ([RequestApplyUpdatesOp.java#L60-L63](https://github.com/nick-boss-tech/solr/blob/b0bfef80742599c60c92037535873ca545bfa8b3/solr/core/src/java/org/apache/solr/handler/admin/RequestApplyUpdatesOp.java#L60-L63)).

## What this change does

**Two typed routes replace the untyped command bodies, and the async result now lands where the status endpoint reads it.**

Two typed POST routes, `/cores/{coreName}/request-buffer-updates` and `/cores/{coreName}/request-apply-updates`, each with an optional `async` query parameter and a `CoreUpdateBufferResponse` carrying `core` and `status` ([RequestBufferUpdatesApi.java#L26-L34](https://github.com/nick-boss-tech/solr/blob/1c40e22c55ae03d0c040dd973fbcf3885398516a/solr/api/src/java/org/apache/solr/client/api/endpoint/RequestBufferUpdatesApi.java#L26-L34)). v1 keeps its wire shape through `bufferFromV1` / `applyFromV1`: missing core 400 in v1, 404 in v2; v1 suppresses replay interruption, v2 reinterrupts and rethrows. Standalone cores get 400 "Only valid for SolrCloud" before any task exists; cores without an update log are rejected before buffering. Statuses stay `BUFFERING`, `EMPTY_BUFFER`, `BUFFER_APPLIED`, with apply publishing `Replica.State.ACTIVE`.

`runCoreTask` now squashes the worker result into a fresh `SolrQueryResponse` via `addResponse`, so `GetNodeCommandStatus` (which reads `values[response]`) returns `core` and `status` instead of an empty response ([CoreAdminAPIBase.java#L126-L136](https://github.com/nick-boss-tech/solr/blob/1c40e22c55ae03d0c040dd973fbcf3885398516a/solr/core/src/java/org/apache/solr/handler/admin/api/CoreAdminAPIBase.java#L126-L136)).

## Proof

**All verification steps green, with the repaired async assertions passing at a fixed seed.**

Verification steps green at `1c40e22c`: clean head, `tidy` with empty diff, OpenAPI + Error Prone compile, focused tests, module `check -x test`, root `check -x test -x :solr:solr-ref-guide:check -Prefguide.include=false`. Focused: 83 tests in ten classes, 0 failures, 0 errors, 0 skipped at seed `16398DEC122026`; Linux aarch64, Temurin 21.0.12.1+1, Gradle 9.7.0, 2026-12-12. The async assertions failing at the previous head now pass: non-null response, `BUFFER_APPLIED`, `core`, count 0→1, and `Replica.State.ACTIVE` ([CoreBufferV2IntegrationTest.java#L126-L130](https://github.com/nick-boss-tech/solr/blob/1c40e22c55ae03d0c040dd973fbcf3885398516a/solr/core/src/test/org/apache/solr/handler/admin/api/CoreBufferV2IntegrationTest.java#L126-L130)). The proof is inconclusive by construction for the routes themselves: they are new API surface, so a test of them cannot compile on base, and the only fail-before evidence is those assertions failing on the branch's own earlier head.

## A choice to check

**The async result lives in a new `SolrQueryResponse` with a `SimpleOrderedMap`, not a field on `TaskObject`.** Context: the status endpoint reads exactly `values[response]`, and the HTTP response is serialized before the worker finishes, so sharing it loses the result. Decision ladder: does the status endpoint already read `values[response]`? If yes, the named-list needs no endpoint change; if you would rather have a typed field on `TaskObject`, this PR should carry that change too. Recommendation: keep the named-list, which matches v1 task-response shape and touches one method.

## Limits

**One seed, and v1 async dispatch is not asserted directly.**

- One seed (`16398DEC122026`); no repeated-seed or stress claim.
- v1 async dispatch is exercised through the legacy path, not asserted directly; the root check excludes the reference guide, and no Antora site task ran. No performance claim.

Changelog: [changelog/unreleased/SOLR-16398-buffer-core.yml](https://github.com/nick-boss-tech/solr/blob/1c40e22c55ae03d0c040dd973fbcf3885398516a/changelog/unreleased/SOLR-16398-buffer-core.yml)

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
