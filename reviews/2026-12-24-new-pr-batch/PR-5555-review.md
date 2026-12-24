# [PR 5555](https://github.com/apache/solr/pull/5555) · Duplicate combined-query sort values

**No actionable finding in the reviewed change.** The author explicitly describes the query-limit and custom merge-strategy differences; neither is established here as a new defect.

| Item | Snapshot |
| --- | --- |
| State | Open |
| Head | [`56f2d3d57205e681a21c9018a8112eca5a43e415`](https://github.com/apache/solr/commit/56f2d3d57205e681a21c9018a8112eca5a43e415) |
| GitHub base | `5a100263a18ad28d825403f3a898b37b928d1469` |
| Merge base with inspected main | `6ed5127fea4e89e26bfe9739c031607fe0587379` |
| Inspected main | `99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3` |

## Correctness and architecture

Each [sub-query](https://github.com/apache/solr/blob/56f2d3d57205e681a21c9018a8112eca5a43e415/solr/core/src/java/org/apache/solr/handler/component/CombinedQueryComponent.java#L183-L212) calls `super.process` before its `sort_values` are copied to the combined response. On the normal ungrouped path [QueryComponent](https://github.com/apache/solr/blob/56f2d3d57205e681a21c9018a8112eca5a43e415/solr/core/src/java/org/apache/solr/handler/component/QueryComponent.java#L1848-L1889) already computes the values when no merge-field handler owns them. Removing the second call avoids duplicate work and duplicate response keys. The combined result retains its own computation. Grouping is explicitly rejected by the combined handler.

The PR description discloses the different early return when a limit trips and the behavior of custom merge strategies that claim responsibility for merge fields. Source supports both qualifications; I did not reproduce either or establish a supported custom strategy harmed by the change. The latter is a compatibility boundary for extension authors, not by itself proof of a defect.

## Maintenance and verification

The added focused test uses the existing handler and checks each subresponse has exactly one `sort_values`, then checks both mapped outputs. It is a useful regression for the duplication. It does not establish distributed, early-limit, or custom strategy behavior. The author reports further assertion-enabled tests and `check -x test`; these are author reports, not runs by this reviewer. At capture GitHub showed only two successful SonarCloud checks; the remaining CI proof was not visible in that snapshot. No Solr build, tests or formatting ran on Windows. Captured inline discussion had no comments.
