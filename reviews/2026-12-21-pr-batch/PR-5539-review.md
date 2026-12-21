# [PR 5539](https://github.com/apache/solr/pull/5539) · Declare includeMetadata and showSolrMetadata on the v2 field, dynamic field and field type APIs

**Merged · No follow-up finding**

All six generated schema reads can now request metadata. The earlier question about noncanonical HTTP Boolean spellings remains a compatibility choice with no demonstrated client impact.

[GetSchemaField.java L211–222](https://github.com/apache/solr/blob/460b015ab74ef591f749dd1abe8c2549bb38aaf8/solr/core/src/java/org/apache/solr/handler/admin/api/GetSchemaField.java#L211-L222) · [SOLR-18750](https://issues.apache.org/jira/browse/SOLR-18750) · [Earlier assessment](../2026-12-18-pr-batch/PR-5539-review.md) · [Diff](evidence/PR-5539/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Merged, 5 files |
| Head | [`460b015ab74ef591f749dd1abe8c2549bb38aaf8`](https://github.com/apache/solr/commit/460b015ab74ef591f749dd1abe8c2549bb38aaf8) |
| GitHub base and verified merge base | `9bc9b0b167a336a5090169ea623ef63502762c6c` |
| Upstream main inspected | `b72611dff06fa3de2b1b6b38016ff3fc511626ac` |

## Code assessment

The list and single-item paths for fields, dynamic fields and field types now expose [two optional flags](https://github.com/apache/solr/blob/460b015ab74ef591f749dd1abe8c2549bb38aaf8/solr/api/src/java/org/apache/solr/client/api/endpoint/GetSchemaApi.java#L57-L145). [SchemaHandler](https://github.com/apache/solr/blob/460b015ab74ef591f749dd1abe8c2549bb38aaf8/solr/core/src/java/org/apache/solr/handler/SchemaHandler.java#L227-L268) passes nulls for v1, retaining raw Solr parameters. V2 layers explicit Boolean arguments over the raw request. The [full schema API](https://github.com/apache/solr/blob/460b015ab74ef591f749dd1abe8c2549bb38aaf8/solr/core/src/java/org/apache/solr/handler/admin/api/GetSchema.java#L57-L63) already uses bound Booleans. The merged files on [main](https://github.com/apache/solr/commit/9f8635aa711fb8757bcf11a9311dd5cce3fe8052) match the reviewed head.

[Solr parsing](https://github.com/apache/solr/blob/460b015ab74ef591f749dd1abe8c2549bb38aaf8/solr/solrj/src/java/org/apache/solr/common/util/StrUtils.java#L267-L277) accepts `on` and `yes` and rejects malformed input. With [standard Jersey conversion](https://github.com/eclipse-ee4j/jersey/blob/3.1/core-common/src/main/java/org/glassfish/jersey/internal/inject/ParamConverters.java#L111-L161) and [Java Boolean semantics](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/Boolean.html#valueOf(java.lang.String)), a supplied `includeMetadata=on` could now override the raw value with false. This is a source inference. There was no raw HTTP probe, documented alias requirement or identified caller relying on those forms. Consistency with the full schema endpoint is reasonable.

## Architecture, maintenance and reuse

Shared descriptions and a single precedence helper keep direct Java calls and generated requests aligned for canonical values. The earlier [withdrawal of the proposed comment](../2026-12-18-pr-batch/second-pass-six-findings.md) stands. The [backport question](https://github.com/apache/solr/pull/5539#issuecomment-7916236749) concerns missing prerequisites on branch_10x. This assessment covers main only.

## Verification, CI and description

The [Jetty suite](https://github.com/apache/solr/blob/460b015ab74ef591f749dd1abe8c2549bb38aaf8/solr/core/src/test/org/apache/solr/handler/admin/api/V2SchemaFieldMetadataApiTest.java#L68-L110) exercises generated requests across all six operations. [Direct calls](https://github.com/apache/solr/blob/460b015ab74ef591f749dd1abe8c2549bb38aaf8/solr/core/src/test/org/apache/solr/handler/admin/api/GetSchemaFieldsAPITest.java#L141-L169) distinguish override from fallback. The description's unchanged behavior claim is well supported for canonical and omitted inputs. An HTTP comparison of `on`, malformed input and `true` would resolve the narrower question if compatibility becomes a requirement.

[GitHub checks](evidence/PR-5539/checks.txt) at capture showed 13 passes. [Workflow runs](evidence/PR-5539/workflow-runs.json) · [PR and reviews](evidence/PR-5539/metadata.json) · [Inline discussion](evidence/PR-5539/inline-comments.json) · [Snapshot](evidence/PR-5539/summary.txt)

## Disposition

No new upstream comment recommended.

Source review only. No Solr compilation, formatting or tests ran on Windows. No source changes or upstream actions were made.
