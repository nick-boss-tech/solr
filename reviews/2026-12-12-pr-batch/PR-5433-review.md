# Review: PR 5433 JSON command media type

Reviewed 2026-12-12. **No actionable defect established in the inspected loader and routing paths.** [PR](https://github.com/apache/solr/pull/5433) is open, head `cb8876969c643c7f450dd56e5e497c25a4cbcaf0`, base and merge base `5ecca7a5102752720954f623a483014a2377437c`. GitHub reports conflicts with the current base.

## Assessment

[UpdateRequestHandler](https://github.com/apache/solr/blob/cb8876969c643c7f450dd56e5e497c25a4cbcaf0/solr/core/src/java/org/apache/solr/handler/UpdateRequestHandler.java) registers the new media type with the existing JSON loader. [JsonLoader](https://github.com/apache/solr/blob/cb8876969c643c7f450dd56e5e497c25a4cbcaf0/solr/core/src/java/org/apache/solr/handler/loader/JsonLoader.java) recognizes it after media-type normalization, logs an explicitly supplied deprecated parameter, and rejects its combination with document mode. The existing documents path and parameter retain their prior meaning for ordinary JSON. The v2 [UpdateAPI](https://github.com/apache/solr/blob/cb8876969c643c7f450dd56e5e497c25a4cbcaf0/solr/core/src/java/org/apache/solr/handler/admin/api/UpdateAPI.java) still routes its normal JSON requests to document mode; the new commands type is not a way to send commands through that v2 path.

The loader notices the commands type if it occurs either in the actual stream or in `update.contentType`, whereas the handler uses the override first to select a loader. The conflicting combination with document mode is explicitly rejected by this PR; a request deliberately giving contradictory actual and assumed types may therefore get a 400. No realistic existing use of the newly introduced Solr-specific commands type with such an override was established, so this is a compatibility boundary to document or test if maintainers intend override precedence to apply to it, not a proven regression.

The tests cover the new type including charset, both conflict cases and the v1 update handler. The author's focused runs include v2 and NDJSON suites; their raw results were not independently inspected. The earlier inline comment about `@Deprecated(since)` is addressed at this head. The planned Solr 11 behavior and later command-syntax removal are future project decisions described by the PR, not implemented or independently verified here.

## Verification and limits

Captured core jobs, Gradle check and changelog validation reported success. I did not execute tests, compilation or formatting on Windows. Refresh the head and resolve the recorded GitHub merge conflict before acting on this review. No upstream review or comment was posted.
