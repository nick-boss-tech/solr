# PR 5494 description at the reviewed head

- Source: https://github.com/apache/solr/pull/5494
- API: https://api.github.com/repos/apache/solr/pulls/5494
- Captured: 2026-12-12T23:46:42Z
- Head SHA at capture: d4e3946e9d924ec500ef56016a6bb741e5bc07a6 (the gate's pinned PR head)
- Title: SOLR-18681: SolrJ: read and write schema metadata
- Body SHA-256: 8205f384836e06ec3b982417eeceefc26ba81f6f6c330fb3a5879f438b6d25f7

Captured verbatim because the gate's premise check cites the description's disclosure that the
server drops null-valued metadata entries on write. This is upstream text archived as evidence;
it is not our draft and was not edited.

## Body (verbatim)

````markdown
https://issues.apache.org/jira/browse/SOLR-18681

# Description

Part 4 of SOLR-18674. Parts 1-3 added schema metadata (`meta`) to the server and the Schema API. SolrJ could already send `meta` inside a field's attribute map, but dropped it from every parsed response, and had no request for `set-schema-meta` or for `includeMetadata`.

# Solution

All changes are additions; callers that don't use metadata see the same requests and responses as before.

**Reading**
- `SchemaResponse` keeps `meta` and converts it to plain `LinkedHashMap`/`ArrayList` at every level, so callers never see a `NamedList`. For fields and dynamic fields it is the `meta` entry of the attribute map, with a static `SchemaResponse.getMetadata(Map)` to read it. Field types and the schema get `FieldTypeDefinition.getMetadata()` and `SchemaRepresentation.getMetadata()`.
- `setIncludeMetadata(boolean)` on `SchemaRequest`, `Fields`, `Field`, `DynamicFields`, `DynamicField`, `FieldTypes` and `FieldType`. The server default stays: no metadata unless asked. The parameter is layered over the `SolrParams` given to the constructor, which are not modified.

**Writing**
- `FieldTypeDefinition.setMetadata(Map)`, sent by `AddFieldType`/`ReplaceFieldType`. `null` omits `meta` (a replace keeps the metadata), an empty map removes it.
- `SchemaRequest.SetSchemaMeta`, also usable in a `MultiUpdate`.
- `SchemaResponse.UpdateResponse.getReindexRequired()`: `false` after a metadata-only change, `null` otherwise.
- No new validation API: `SchemaMetadataValidator.validate` is already in SolrJ, and the javadoc points to it.

A field read with `includeMetadata` can be changed and passed back to `ReplaceField`.

**Two things from the issue that are not here**
- *JSON response parsing tests.* `SchemaResponse` does not work with `JsonMapResponseParser` on `main` at all (`ClassCastException: LinkedHashMap cannot be cast to NamedList`, with or without metadata), so there is nothing to test yet. The metadata conversion accepts plain maps, so it is ready if that is fixed. I can file a follow-up.
- *`null` values on write.* SolrJ sends `"ext:x":null`, but the server drops the entry: `SchemaManagerUtils.convertToMapExcluding` goes through `SolrJacksonMapper`, which is configured with `NON_NULL`. A `<null>` entry in the schema file is read correctly (`TestSchemaMetadata`), and SolrJ parses it. That is a server-side matter from Part 3, so the SolrJ javadoc does not promise `null` on write.

Numbers written through these requests travel as JSON and come back as `Integer`, `Long` or `Double`.

AI disclosure: the investigation, the edits and this description were drafted with Claude Code and reviewed by me.

# Tests

- `SchemaRequestBodyTest`: request bodies for `meta` on fields, dynamic fields and field types (including a `meta` attribute replaced by `setMetadata`), `set-schema-meta` alone and in a `MultiUpdate`, and the `includeMetadata` parameter.
- New `SchemaResponseMetadataTest`: every response class over a javabin round trip, with every value type, nested maps and lists, a metadata key named `class`, and elements without metadata.
- `SchemaTest`, against a live server with the javabin and XML parsers: metadata on all four levels read back with and without `includeMetadata`; replace keeps, replaces and removes metadata; `reindexRequired`; a field read and sent back; a rejected key gives a 400 that names it.
- `gradlew check -x test` passes; the SolrJ test module passes (1382 tests), as do `TestBulkSchemaAPI`, `TestManagedSchemaAPI` and `TestEmbeddedSolrServerSchemaAPI` in core.

# Checklist

- [x] I have reviewed the guidelines for [How to Contribute](https://github.com/apache/solr/blob/main/CONTRIBUTING.md) and my code conforms to the standards described there to the best of my ability.
- [x] I have created a Jira issue and added the issue ID to my pull request title.
- [x] I have given Solr maintainers [access](https://help.github.com/en/articles/allowing-changes-to-a-pull-request-branch-created-from-a-fork) to contribute to my PR branch. (optional but recommended, not available for branches on forks living under an organisation)
- [x] I have developed this patch against the `main` branch.
- [x] I have run `./gradlew check`.
- [x] I have added tests for my changes.
- [x] I have added documentation for the [Reference Guide](https://github.com/apache/solr/tree/main/solr/solr-ref-guide)

````
