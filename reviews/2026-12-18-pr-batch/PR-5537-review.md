# [PR 5537](https://github.com/apache/solr/pull/5537) · Admin UI support for schema metadata

**Medium · A stale editor can erase newer metadata**

The guide warns about edits between the save-time GET and replacement. Metadata can be lost much earlier. Open a field in two tabs. B adds `dc:source` and saves. A then changes only the description and saves. A's GET asks for the definition without metadata, and the replacement always sends the full metadata map from A's earlier view. That drops B's new key even if both save operations are strictly sequential.

[schema.js, line 306](https://github.com/apache/solr/blob/1447996f6b327f7ed3411d4580b56bd3a09cae8a/solr/webapp/web/js/angular/controllers/schema.js#L306) · [SOLR-18699](https://issues.apache.org/jira/browse/SOLR-18699) · [Captured diff](evidence/PR-5537/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open draft, 21 changed files |
| Head | `1447996f6b327f7ed3411d4580b56bd3a09cae8a` |
| Base reported by GitHub | `9bc9b0b167a336a5090169ea623ef63502762c6c` |
| Merge base | `5ba0785b606f02e552604c069c76b8de327e175a` |

## Architecture

`editMeta` starts from the cached schema. The request at lines 299–306 refreshes ordinary properties. `set-schema-meta` skips the reread entirely. [Schema API semantics](https://github.com/apache/solr/blob/1447996f6b327f7ed3411d4580b56bd3a09cae8a/solr/solr-ref-guide/modules/indexing-guide/pages/schema-api.adoc#L671-L697) specify whole-map replacement. Last-writer-wins may be acceptable, but the documented interval understates the exposure.

## Maintenance and reuse

The [editor discussion](https://github.com/apache/solr/pull/5537#issuecomment-7856037484) considers a structured form. That would still need to detect stale metadata if it saves whole maps. The v2 read changes overlap PR 5539, with different precedence for Boolean flags.

Keep an original editable map, request current metadata at save and warn on a difference before replacing. That reduces the risk, leaving a final race without a server precondition. If intentional, document the full interval from initial load. The existing UI helper already strips derived keys and distinguishes inherited metadata.

## Verification and description

The Selenium cases cover single-user field, analyzer and schema edits. A two-editor sequence would discriminate this case. Standalone UI behavior and frequency of concurrent use are unknown. [Search CI](https://github.com/apache/solr/actions/runs/50391146872/job/155469163147) lists CollectionReloadTest and TestTaskManagement failures. No link to the editor was established.

[GitHub checks](evidence/PR-5537/checks.txt) at capture showed 1 failed, 11 successful. [Snapshot](evidence/PR-5537/summary.txt) · [Conversation and reviews](evidence/PR-5537/metadata.json) · [Inline discussion](evidence/PR-5537/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.

## Suggested inline comment · Unposted

If one tab adds a metadata key before a second tab clicks Save, the second tab's GET omits metadata and its earlier map replaces the newer one, so could the editor compare current metadata against its original snapshot and warn before overwriting?
