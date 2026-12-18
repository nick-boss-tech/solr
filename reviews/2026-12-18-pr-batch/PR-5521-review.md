# [PR 5521](https://github.com/apache/solr/pull/5521) · Add v2 API for SQL queries

**No new actionable finding**

JSON and statement bodies converge on a parameter copy with explicit body values applied. The code clears consumed content streams, checks cloud mode and blank statements, then delegates to the configured `/sql` handler. The text path reads one byte beyond the configured limit to detect excess. Aliased remote routing slices the original path component.

[SqlAPI.java, line 119](https://github.com/apache/solr/blob/173ad79ca322b30f64d34b1bd25e318aab67f021/solr/core/src/java/org/apache/solr/handler/admin/api/SqlAPI.java#L119) · [SOLR-18767](https://issues.apache.org/jira/browse/SOLR-18767) · [Captured diff](evidence/PR-5521/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 13 changed files |
| Head | `173ad79ca322b30f64d34b1bd25e318aab67f021` |
| Base reported by GitHub | `5ba0785b606f02e552604c069c76b8de327e175a` |
| Merge base | `5ba0785b606f02e552604c069c76b8de327e175a` |

## Architecture

Both operations declare read permission, matching SQLHandler. The resource lives in core so a lazy optional module can be found at request time. The author already discusses moving registration behind an SPI. The shared charset parser also serves existing content streams.

## Maintenance and reuse

The existing SQL fixtures cover the generated JSON client, raw requests, permissions, standalone rejection and the configured size boundary. The hidden raw operation binds named parameters directly. The existing annotation discussion does not establish lost options.

## Verification and description

The response reuses the JSON writer and handler tuple stream. The size check described here applies to raw bodies. I did not establish equivalent JSON limits, behavior of arbitrary replacement handlers, or every remote authorization combination.

[GitHub checks](evidence/PR-5521/checks.txt) at capture showed 1 skipped, 13 successful. [Snapshot](evidence/PR-5521/summary.txt) · [Conversation and reviews](evidence/PR-5521/metadata.json) · [Inline discussion](evidence/PR-5521/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.
