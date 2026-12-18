# [PR 5516](https://github.com/apache/solr/pull/5516) · Fall back to default response writer when wt is omitted

**No actionable finding**

Omitted and empty `wt` now select the core's JSON writer before built-in fallback. This aligns `[geo]` and the raw `[json]` identity check with HTTP serialization. An explicit unknown name still reaches BAD_REQUEST through the registry. The low-level string lookup remains available for probing.

[ResponseWritersRegistry.java, line 99](https://github.com/apache/solr/blob/169a179f1c6c6bd387f1dedfc2f0dab58a37f067/solr/core/src/java/org/apache/solr/response/ResponseWritersRegistry.java#L99) · [SOLR-18742](https://issues.apache.org/jira/browse/SOLR-18742) · [Captured diff](evidence/PR-5516/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 7 changed files |
| Head | `169a179f1c6c6bd387f1dedfc2f0dab58a37f067` |
| Base reported by GitHub | `58394005b2cb595be3d4df1e22855ba4ccf7d476` |
| Merge base | `58394005b2cb595be3d4df1e22855ba4ccf7d476` |

## Architecture

`HttpSolrCall` delegates to `SolrQueryRequest.getResponseWriter()`, which already uses this registry. The embedded client now preserves supplied parameters when a parser has no writer name. The same decision applies to search and RealTime Get.

## Maintenance and reuse

Reusing the registry avoids a separate transformer default. The existing geo and raw suites inspect the returned structure and wire text, including the explicit empty value.

## Verification and description

The description covers both clients. No dedicated custom JSON override was exercised here. The core-first lookup supports the identity comparison by inspection.

[GitHub checks](evidence/PR-5516/checks.txt) at capture showed 9 successful. [Snapshot](evidence/PR-5516/summary.txt) · [Conversation and reviews](evidence/PR-5516/metadata.json) · [Inline discussion](evidence/PR-5516/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.
