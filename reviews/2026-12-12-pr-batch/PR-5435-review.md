# Review: PR 5435 — distributed grouping with a docValues-only unique key

Reviewed head `51d715de123412fb70a31e01b04e58c51741f0d9`, base snapshot `5ecca7a5102752720954f623a483014a2377437c`. [Pull request](https://github.com/apache/solr/pull/5435).

## Finding to verify: wildcard field lists with useDocValuesAsStored=false

The new first phase can now serialize a non-stored unique key from docValues, but the later field-fetch phase still relies on the returned document containing that key. For a supported schema with `id` indexed, `stored=false`, `docValues=true`, and `useDocValuesAsStored=false`, a grouped request with `fl=*` appears to remain broken: `StoredFieldsShardRequestFactory` sees `returnsField(id)` as true for the wildcard and does not explicitly add `id`; the documented wildcard behavior excludes that field; `StoredFieldsShardResponseProcessor` calls `doc.getFieldValue(id).toString()` without a null check. The new tests explicitly use the default true setting, so their `fl=*` case does not cover this configuration.

This is an incomplete fix for a previously failing grouping case, not an introduced regression in a working grouping path. A matched Linux reproduction should confirm the shard response and final failure, including a request with no explicit `fl`. A fix needs the internal key for collation while preserving the user's requested output. The general distributed-search behavior with this setting also needs checking before changing the schema warning.

## Scope and limits

I independently reviewed this contributor head, not the different fork branch for the same issue. Existing stored-key serialization remains unchanged, and the new field/query grouping tests exercise the reported string-key scenario. Point-based unique keys are prohibited by IndexSchema, so I did not treat DatePoint or other point conversion as a supported counterexample. GitHub reported no checks at capture; I did not run tests. The head was verified current. No public review was posted.
