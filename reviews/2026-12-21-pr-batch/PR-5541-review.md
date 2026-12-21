# [PR 5541](https://github.com/apache/solr/pull/5541) · Generate a Kotlin Multiplatform client from the full OpenAPI spec

**[Second pass](second-pass-four-findings.md#kotlin-schema-coverage) · Schema comment withdrawn. Coordinate the date change with 5544.**

The five UI operations have credible transport and mapping coverage. The PR also changes server JSON for every v2 Date handled by this mapper. That portion overlaps PR 5544 and the two upgrade notes conflict.

[kotlin-client.gradle L125](https://github.com/apache/solr/blob/d321d35723c49a225f87f43d801455fbba1fb882/solr/api/kotlin-client.gradle#L125) · [SOLR-18773](https://issues.apache.org/jira/browse/SOLR-18773) · [Diff](evidence/PR-5541/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 32 files |
| Head | [`d321d35723c49a225f87f43d801455fbba1fb882`](https://github.com/apache/solr/commit/d321d35723c49a225f87f43d801455fbba1fb882) |
| GitHub base and verified merge base | `9f8635aa711fb8757bcf11a9311dd5cce3fe8052` |
| Upstream main inspected | `b72611dff06fa3de2b1b6b38016ff3fc511626ac` |

## Code assessment

The [generator](https://github.com/apache/solr/blob/d321d35723c49a225f87f43d801455fbba1fb882/solr/api/kotlin-client.gradle#L27-L62) adapts a separate copy of the OpenAPI input. It distinguishes binary uploads, raw downloads, dynamic JSON, and hierarchical paths. The [request template](https://github.com/apache/solr/blob/d321d35723c49a225f87f43d801455fbba1fb882/solr/api/src/kotlin-client/templates/libraries/multiplatform/infrastructure/ApiClient.kt.mustache#L58-L86) keeps the caller's Ktor client, appends an encoded path, supplies body type information and leaves error status available. [Connection discovery](https://github.com/apache/solr/blob/d321d35723c49a225f87f43d801455fbba1fb882/ui/shared/src/commonMain/kotlin/org/apache/solr/ui/components/start/data/HttpStartRepository.kt#L52-L74) uses the supplied origin and preserves challenge headers. [Basic and bearer verification](https://github.com/apache/solr/blob/d321d35723c49a225f87f43d801455fbba1fb882/ui/shared/src/commonMain/kotlin/org/apache/solr/ui/components/auth/data/SolrAccessTokenVerification.kt#L30-L50) consume status without requiring a decoded system response. [Configsets](https://github.com/apache/solr/blob/d321d35723c49a225f87f43d801455fbba1fb882/ui/shared/src/commonMain/kotlin/org/apache/solr/ui/components/configsets/data/HttpConfigsetsRepository.kt#L29-L61) use JSON for clone and bytes for upload. [Environment](https://github.com/apache/solr/blob/d321d35723c49a225f87f43d801455fbba1fb882/ui/shared/src/commonMain/kotlin/org/apache/solr/ui/components/environment/data/HttpEnvironmentRepository.kt#L38-L61) maps node information and properties. Raw JVM memory counters now use Long, matching the server.

The [date serializer](https://github.com/apache/solr/blob/d321d35723c49a225f87f43d801455fbba1fb882/solr/core/src/java/org/apache/solr/jersey/SolrJacksonMapper.java#L113-L130) fixes the numeric JMX time versus the string expected by the UI. It changes other v2 clients too. The previous UI also declared JMX time as a string, so numeric responses from older nodes are an interoperability limit without an established new regression. PR 5544 contains identical mapper and mapper-test files, plus a longer [upgrade note](PR-5544-review.md). A Git merge simulation of the two heads conflicts only in `major-changes-in-solr-10.adoc`. Each can individually merge into the inspected main. Prefer landing the server contract through 5544 after its polling fix, then updating 5541 to keep one copy of the serializer, the date changelog entry and the complete migration note. If 5541 lands first, call out the server wire change in its description and release notes.

## Architecture, maintenance and reuse

Standalone UI builds attach the generated directory to the included build task. The [root source build](https://github.com/apache/solr/blob/d321d35723c49a225f87f43d801455fbba1fb882/gradle/solr/solr-ui.gradle#L136-L168) supplies it before the nested UI build, avoiding a recursive include. The normal prebuilt UI path is separate. [Contract tests](https://github.com/apache/solr/blob/d321d35723c49a225f87f43d801455fbba1fb882/ui/client/src/commonTest/kotlin/org/apache/solr/client/ClientContractTest.kt#L41-L134) check request formats, binary content and errors. The [repository suite](https://github.com/apache/solr/blob/d321d35723c49a225f87f43d801455fbba1fb882/ui/shared/src/commonTest/kotlin/org/apache/solr/ui/components/HttpRepositoriesTest.kt#L49-L90) uses existing mock helpers for UI mapping and default values. The two layers have distinct purposes. Existing threads already cover origin choice, generation and fixture duplication.

## Verification, CI and description

**Evidence limit · The schema check stops at the prepared specification.** [The coverage task](https://github.com/apache/solr/blob/d321d35723c49a225f87f43d801455fbba1fb882/solr/api/kotlin-client.gradle#L110-L127) looks for [HTTP method/path comments](https://github.com/apache/solr/blob/d321d35723c49a225f87f43d801455fbba1fb882/solr/api/src/kotlin-client/templates/libraries/multiplatform/api.mustache#L56-L61) in generated APIs, then compares schema keys between the input and prepared JSON. Missing output for an otherwise unreferenced schema would leave those sets equal. Compilation helps with referenced types. Intentional [JsonObject mappings](https://github.com/apache/solr/blob/d321d35723c49a225f87f43d801455fbba1fb882/solr/api/kotlin-client.gradle#L87-L97) mean that requiring a file per schema would also be wrong. The claim of full schema verification goes further than this task. I found no specific missing model.

The client and UI tests include typed and dynamic bodies, hierarchical paths, a 401 challenge and ZIP bytes. These are selected mock contracts. They cannot establish all operations against a running server. I did not regenerate sources, compile the targets or test mixed server versions.

[GitHub checks](evidence/PR-5541/checks.txt) at capture showed 12 passes. [Workflow runs](evidence/PR-5541/workflow-runs.json) · [PR and reviews](evidence/PR-5541/metadata.json) · [Inline discussion](evidence/PR-5541/inline-comments.json) · [Snapshot](evidence/PR-5541/summary.txt)

GitHub shows this PR as open for review with the human-review box unchecked. This source review does not supply that confirmation.

## Disposition

**Withdrawn first-pass draft at [kotlin-client.gradle L125](https://github.com/apache/solr/blob/d321d35723c49a225f87f43d801455fbba1fb882/solr/api/kotlin-client.gradle#L125) · Unposted**

> Could the description scope this check to the prepared spec, or could the task also verify generated types and intentional mappings, since the schema key sets still match if generation omits a model?

Source review only. No Solr compilation, formatting or tests ran on Windows. No source changes or upstream actions were made.
