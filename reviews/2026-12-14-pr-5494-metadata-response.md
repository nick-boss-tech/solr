# Schema metadata null round-trip: response follow-up

Reviewed 2026-12-14: [PR 5494](https://github.com/apache/solr/pull/5494), current head `412607cb53c1e8f7542b448260f43ae5ea2dbb65`, base `b0bfef80742599c60c92037535873ca545bfa8b3`. The earlier probe ran at head `d4e3946e9d924ec500ef56016a6bb741e5bc07a6`; it is not an exact-head test of the later change.

## Disposition

The [review comment](https://github.com/apache/solr/pull/5494#discussion_r4915547601) asked for Javadoc to explain that a null-valued metadata entry is dropped when included in a replacement, and that omitting `meta` preserves it when modifying other attributes. The author [replied](https://github.com/apache/solr/pull/5494#discussion_r4916231933) that the guidance and tests were added. In commit `412607cb53c1e8f7542b448260f43ae5ea2dbb65`:

- [`SchemaResponse.getMetadata` Javadoc](https://github.com/apache/solr/blob/412607cb53c1e8f7542b448260f43ae5ea2dbb65/solr/solrj/src/java/org/apache/solr/client/solrj/response/schema/SchemaResponse.java#L55-L57) states the limitation and the field-attribute omission workaround.
- [`FieldTypeDefinition.setMetadata` Javadoc](https://github.com/apache/solr/blob/412607cb53c1e8f7542b448260f43ae5ea2dbb65/solr/solrj/src/java/org/apache/solr/client/solrj/request/schema/FieldTypeDefinition.java#L97-L106) and the [reference guide](https://github.com/apache/solr/blob/412607cb53c1e8f7542b448260f43ae5ea2dbb65/solr/solr-ref-guide/modules/indexing-guide/pages/schema-api.adoc#L762-L765) describe the limitation and the field-type attribute caveat.
- [`SchemaTest.testNullMetadataValueIsKeptOnlyByAReplaceWithoutMetadata`](https://github.com/apache/solr/blob/412607cb53c1e8f7542b448260f43ae5ea2dbb65/solr/solrj/src/test/org/apache/solr/client/solrj/request/SchemaTest.java#L1174-L1226) sets up a null entry, checks field and field-type read-back, and compares omission with sending the null-bearing map.

The stated review request is addressed in source. The author already described the change and test in the thread, so another reply would duplicate that information. The server behavior remains as documented; this review did not ask the author to fix that pre-existing behavior. GitHub denied `ResolveReviewThread` to `nick-boss-tech` with FORBIDDEN; the [thread](https://github.com/apache/solr/pull/5494#discussion_r4915547601) remains open. Other reviewers' threads were not changed.

The CI check at this head showed SolrJ, core, Gradle and changelog jobs pending; Sonar checks had passed. No current-head tests were independently run in this follow-up, and the earlier Linux receipt does not prove the new test passes. This disposition applies only to the null-metadata review comment, not the entire PR or its separate changes-requested review.

## Separate completed action

The user-approved grouping comment was published as a [COMMENTED review](https://github.com/apache/solr/pull/5435#pullrequestreview-6334851216), with its [inline comment](https://github.com/apache/solr/pull/5435#discussion_r4916390455) at `IndexSchema.java` line 617 on head `51d715de123412fb70a31e01b04e58c51741f0d9`. The stored text, line, commit and review state were read back. No PR approval or merge occurred.
