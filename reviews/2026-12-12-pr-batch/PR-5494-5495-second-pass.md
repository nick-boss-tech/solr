# Second pass: metadata and secure example reviews

## PR 5494

- Reviewed head: d4e3946e9d924ec500ef56016a6bb741e5bc07a6
- Revised assessment: the author has already identified the server-side null serialization problem in the PR description, but the newly supported read-and-replace path makes its consequence important to callers of this API.

A schema may contain a null-valued metadata entry loaded from its schema file. The author reports that SolrJ reads it, but the server drops the null entry when a write is converted through SolrJacksonMapper. The new response conversion returns the metadata alongside the field attributes, and the new Javadoc suggests changing those collections and sending the attributes back in a replace request. Consequently, reading with includeMetadata and replacing an unrelated field attribute while passing back the complete map can rewrite metadata and drop that entry. This second pass did not execute that scenario independently: the null write behavior is the author's disclosed result, while source inspection confirms the replace path uses SchemaManagerUtils.convertToMapExcluding and the mapper is configured NON_NULL.

This is a pre-existing server defect, not a new serialization bug introduced in SolrJ. However, callers who omit meta on replace retain old metadata, while the newly promoted read-and-replace pattern includes it. Recommend warning of the known null loss in the new SolrJ Javadoc/reference guide and documenting that omitting meta preserves metadata when it need not change, or fixing the server before promising a lossless round trip. Whether to block the PR for the server fix belongs to maintainers. Do not describe the metadata behavior as generally lossless. No duplicate inline thread appeared in the discussion snapshot.

Sources: https://github.com/apache/solr/blob/d4e3946e9d924ec500ef56016a6bb741e5bc07a6/solr/solrj/src/java/org/apache/solr/client/solrj/response/schema/SchemaResponse.java#L42-L51 and https://github.com/apache/solr/blob/d4e3946e9d924ec500ef56016a6bb741e5bc07a6/solr/core/src/java/org/apache/solr/schema/SchemaManager.java#L680-L691 .

## PR 5495

- Reviewed head: 050c2f59d2a0000e160ead60179e32cdc4eaca2d
- Rechecked node binding and 127.0.0.1 hostname verification, generated trust store, certificate names, cleanup after failure, request timeouts, and the dependency tradeoff. No actionable new defect established in those paths.
- The previously identified core-search CI failure remains unresolved in this review. It was a TestTaskManagement resource-release assertion following shutdown timeout; attribution to this PR is not established.

No tests were run in this review. No upstream comments were posted.
