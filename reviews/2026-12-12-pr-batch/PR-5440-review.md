# Review: PR 5440 enum grouping

Reviewed 2026-12-12. **No actionable defect found in the inspected enum grouping paths.** [PR](https://github.com/apache/solr/pull/5440) is open, head `87b7c987ff3d64e59bfa45770769a1f2b21a7607`; base `c03c52fe714f779ef35e1112fb6a723fe03b6d67`; merge base `5ecca7a5102752720954f623a483014a2377437c`.

## Assessment

For non-string `group.field`, [Grouping](https://github.com/apache/solr/blob/87b7c987ff3d64e59bfa45770769a1f2b21a7607/solr/core/src/java/org/apache/solr/search/Grouping.java) now remembers the schema field and converts its resulting group value to the field's native representation; `group.func` does not set that field. [EnumFieldType](https://github.com/apache/solr/blob/87b7c987ff3d64e59bfa45770769a1f2b21a7607/solr/core/src/java/org/apache/solr/schema/EnumFieldType.java) maps numeric ordinals to `EnumFieldValue` names. Missing values remain null.

The distributed [GroupConverter](https://github.com/apache/solr/blob/87b7c987ff3d64e59bfa45770769a1f2b21a7607/solr/core/src/java/org/apache/solr/search/grouping/distributed/command/GroupConverter.java) converts back from `EnumFieldValue` to its ordinal, and uses the name for readable-to-indexed conversion. This is significant for numeric-looking names: directly treating the ordinal as text can select an enum label with a different ordinal. The new distributed example exercises that case. I also checked built-in numeric, Boolean and date `toNativeType` implementations against the expected mutable values; I did not establish a change in their normal grouping values. Custom FieldType implementations are an extension point and were not exhaustively assessed.

The test adds both single-node and distributed scenarios, including a missing value and numeric-looking labels. The [enum guide](https://github.com/apache/solr/blob/87b7c987ff3d64e59bfa45770769a1f2b21a7607/solr/solr-ref-guide/modules/indexing-guide/pages/enum-fields.adoc) requires reindexing if existing values are removed or reordered; behavior with an index inconsistent with its enum mapping was not tested here. This is a review of the contributor PR's exact head, not a review of another branch for the same issue.

## Verification and limits

No checks were reported at capture. The author lists focused test and build results, which I did not independently inspect or reproduce. No tests, compilation or formatting ran on Windows. No upstream review or comment was posted.
