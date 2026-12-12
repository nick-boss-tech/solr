# Review: SolrJ schema metadata

- PR: https://github.com/apache/solr/pull/5494
- Reviewed head: d4e3946e9d924ec500ef56016a6bb741e5bc07a6
- PR base at review: b0bfef80742599c60c92037535873ca545bfa8b3
- Disposition: No actionable new defect established in the inspected changes. Verification remains limited as described below.

## Assessment

Reviewed metadata request parameters, field, dynamic-field, field-type and schema response conversion, update request serialization, response header handling, documentation and new test coverage. The header location matches the server SchemaHandler. The recursive conversion handles NamedList, maps and lists. Existing metadata entries remain omitted unless requested.

The author already discloses that JsonMapResponseParser fails for these schema response shapes on the base, and that server-side NON_NULL serialization drops null-valued metadata on writes. The latter is a material limitation when round-tripping existing null-valued metadata, but the PR identifies it as an existing server issue; this review did not establish an independent new defect or an appropriate SolrJ-only fix.

The public API adds a distinct field type metadata property and documents replace semantics. Unit and live-server tests are present according to the PR; the unit sources were inspected. No source changes, compilation or tests were performed in this review. The available PR check rollup showed SonarCloud success only, so the author's reported runs are not independent exact-head verification. No non-bot public discussion was present at the snapshot.
