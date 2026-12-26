# Generated API contract inspection

Generated in leg 4 with `./gradlew :solr:solrj:openApiGenerate :solr:api:compileJava :solr:core:compileJava -Pvalidation.errorprone=true --no-build-cache`, exit 0. Generated artifacts are preserved under `generated/` (`solr-openapi-11.0.0-SNAPSHOT.json`, SHA-256 abe3ef368a6204d412a83cccf967557ecac75ae5c0eec7d491c9bf7d73e99d30; `CoresApi.java`, SHA-256 c83d5000580f6b49125e108b9d9c5dc734de6d915281c26d1eb1ea76cec8d71b). The spotless-cleaned copy has the same SHA-256 as `CoresApi.java`.

## OpenAPI paths

Both core POST paths exist and share the same parameter shape:

- `POST /cores/{coreName}/prep-recovery` (`operationId: prepareCoreRecovery`): `coreName` is a required path parameter (`required: true`); `async` is an optional query parameter (`in: query`, not required) with schema `type: string`, `minLength: 1`, description "A nonempty ID for the async task." Request body is `required: true` with schema `PrepareCoreRecoveryRequestBody`. Response is `AsyncJerseyResponse`.
- `POST /cores/{coreName}/request-recovery` (`operationId: requestCoreRecovery`): `coreName` is a required path parameter; `async` is an optional query parameter with `minLength: 1` and the same description. No request body is declared. Response is `AsyncJerseyResponse`.

## PrepareCoreRecoveryRequestBody

`required: ["coreNodeName", "state"]`. Properties: `nodeName` (optional string, "If supplied, must match the replica's node in cluster state."), `coreNodeName` (string, "Core node name of the replica whose state is checked."), `state` (string enum: active, down, recovering, recovery_failed), `checkLive` (optional boolean), `onlyIfLeader` (optional boolean), `onlyIfLeaderActive` (optional boolean, "If true, wait for the receiving core to be active both locally and in shard state. This does not require it to be the leader.").

## SolrJ CoresApi

- `CoresApi.PrepareCoreRecovery extends SolrRequest<AsyncJerseyResponse>`: POST `/cores/{coreName}/prep-recovery`, request type ADMIN, API version V2, body `PrepareCoreRecoveryRequestBody` sent through `JacksonContentWriter`. Setters: `setAsync(String)`, `setNodeName`, `setCoreNodeName`, `setState`, `setCheckLive`, `setOnlyIfLeader`, `setOnlyIfLeaderActive`. `getQueryParams()` registers `async`, and `getParams()` adds `async` only when it is non-null. Response parser: `JacksonDataBindResponseParser<AsyncJerseyResponse>`.
- `CoresApi.RequestCoreRecovery extends SolrRequest<AsyncJerseyResponse>`: POST `/cores/{coreName}/request-recovery`, request type ADMIN, API version V2, no request body. Setter `setAsync(String)`. `getQueryParams()` registers `async`; `getParams()` adds it only when non-null. Response parser: `JacksonDataBindResponseParser<AsyncJerseyResponse>`.

## Rolling upgrade note

The diff of the upgrade-notes page (leg 1 log) adds four sentences under Solr 10.2: during a rolling upgrade use the v2 request format supported by the node hosting the core; if one format is needed across all nodes, the v1 actions remain usable until every target node supports the new paths; for v1 `PREPRECOVERY`, supply the replica's actual `nodeName` along with `coreNodeName` and `state`; and in v1 `onlyIfLeaderActive` checks only the receiving core's local state. The candidate change touches only the two test files and this upgrade-notes page; production code is unchanged from the parent.
