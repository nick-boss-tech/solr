# [PR 5539](https://github.com/apache/solr/pull/5539) · Declare includeMetadata and showSolrMetadata on the v2 field, dynamic field and field type APIs

**Compatibility decision · Raw v2 Boolean values change**

For `GET /api/collections/books/schema/fields/id?includeMetadata=on`, the prior path passed raw params to `IndexSchema`. `SolrParams.getBool` and `StrUtils.parseBool` accept `on` and `yes` and reject junk. A bound Boolean is now layered ahead of the raw value. With standard Jersey binding, `on` becomes false and metadata disappears. A malformed value can also become false instead of a 400. The same precedence affects `showSolrMetadata`.

[GetSchemaField.java, line 222](https://github.com/apache/solr/blob/460b015ab74ef591f749dd1abe8c2549bb38aaf8/solr/core/src/java/org/apache/solr/handler/admin/api/GetSchemaField.java#L222) · [SOLR-18750](https://issues.apache.org/jira/browse/SOLR-18750) · [Captured diff](evidence/PR-5539/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open draft, 5 changed files |
| Head | `460b015ab74ef591f749dd1abe8c2549bb38aaf8` |
| Base reported by GitHub | `9bc9b0b167a336a5090169ea623ef63502762c6c` |
| Merge base | `9bc9b0b167a336a5090169ea623ef63502762c6c` |

## Architecture

This is a source inference from [Jersey conversion](https://github.com/eclipse-ee4j/jersey/blob/3.1/core-common/src/main/java/org/glassfish/jersey/internal/inject/ParamConverters.java#L111-L161) and [Java Boolean conversion](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/Boolean.html#valueOf(java.lang.String)). V1 passes null arguments and keeps Solr parsing. The existing full-schema endpoint favors bound arguments, so consistency is a reasonable alternative. The guide uses true and false, the feature is unreleased and no dependent caller was found.

## Maintenance and reuse

The six generated operations benefit from explicit flags. [PR 5537](https://github.com/apache/solr/blob/1447996f6b327f7ed3411d4580b56bd3a09cae8a/solr/core/src/java/org/apache/solr/handler/admin/api/GetSchemaField.java#L207-L236) already takes the opposite approach, keeping supplied raw parameters. Decide whether these six endpoints should preserve the existing HTTP behavior or adopt strict Boolean spelling. The latter warrants correcting the no-behavior-change claim.

## Verification and description

The Jetty tests use generated Boolean values. The direct-call mock explicitly checks override precedence. Neither checks raw HTTP `on` and malformed input. A raw request alongside the existing true and omitted controls would settle the binding behavior. No HTTP reproduction was performed.

[GitHub checks](evidence/PR-5539/checks.txt) at capture showed 12 successful. [Snapshot](evidence/PR-5539/summary.txt) · [Conversation and reviews](evidence/PR-5539/metadata.json) · [Inline discussion](evidence/PR-5539/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.

## Suggested inline comment · Unposted

Should these six reads keep Solr's existing `includeMetadata=on` behavior, given that the bound Boolean can override the raw value with `false` here while PR 5537 explicitly preserves it?
