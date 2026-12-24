# [PR 5552](https://github.com/apache/solr/pull/5552) · Schema metadata defaults

**No actionable finding in the paths checked.** This is a broad change; the assessment is scoped to derived copy/enum metadata, schemaless metadata and its size fallback, and the changed sample field. I did not independently verify every sample description or all pattern combinations.

| Item | Snapshot |
| --- | --- |
| State | Open |
| Head | [`503b8bb3b7e7897e96daaf5f48b6ea7e72a2ec4e`](https://github.com/apache/solr/commit/503b8bb3b7e7897e96daaf5f48b6ea7e72a2ec4e) |
| GitHub base | `67a72b181f985f6b4afda3c93dc82d0d207e3c10` |
| Merge base with inspected main | `1dfbce4f81e18d689eb1039e6b97e987861609fd` |
| Inspected main | `99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3` |

## Correctness and architecture

Derived copy sources are calculated from existing schema rules and filtered against possible source fields; enum values use the existing enum mapping and bound long lists to 20 entries. The API returns these only when both metadata flags are enabled. On input, changeable derived entries are accepted by value type and discarded, so a read-modify-write can survive changed copy rules; the guide describes that policy. Static and wildcard rules and 20/21-value enums have focused tests. I did not exhaustively validate interactions among overlapping dynamic rules or alternate schema writers.

The schemaless processor parses its optional metadata once, reuses schema validation, and [retries field creation without metadata](https://github.com/apache/solr/blob/503b8bb3b7e7897e96daaf5f48b6ea7e72a2ec4e/solr/core/src/java/org/apache/solr/update/processor/AddSchemaFieldsUpdateProcessorFactory.java#L516-L526) if its addition exceeds the total metadata limit. `addFields(..., false)` builds an unpersisted schema first, so the fallback can run before persistence. The tests cover multiple and child fields, missing and invalid metadata, and the total-size fallback. The sample's new explicit `manu_id_s` retains the prior matching `*_s` type and indexed/stored settings; existing collections are not automatically rewritten.

This reuses existing schema and update-processor mechanisms. The PR description explains copy metadata and schemaless changes but does not mention the newly added enum metadata, although the changelog and guide do. That is a reviewer-orientation gap, not a demonstrated code defect. I did not verify generated clients or run a live schema round trip.

## Verification

The author reports the added tests. Captured GitHub checks show 11 passes including core, SolrJ and browser tests. No Solr build, tests or formatting ran on Windows. Captured discussion had no inline comments or reviews; no upstream action was taken.
