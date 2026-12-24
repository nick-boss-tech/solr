# [PR 5512](https://github.com/apache/solr/pull/5512) · Query-limit overhead

**No actionable finding in the reviewed paths.** The benchmark is reported for a 9.x branch and does not independently measure this exact main-branch head.

| Item | Snapshot |
| --- | --- |
| State | Open draft |
| Head | [`39c4b97293ef378a1fce7a4678e4724b4d65aed1`](https://github.com/apache/solr/commit/39c4b97293ef378a1fce7a4678e4724b4d65aed1) |
| Base and merge base | `6ed5127fea4e89e26bfe9739c031607fe0587379` |
| Inspected main | `99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3` |

## Correctness and architecture

[`SolrRequestInfo.setRequestInfo`](https://github.com/apache/solr/blob/39c4b97293ef378a1fce7a4678e4724b4d65aed1/solr/core/src/java/org/apache/solr/request/SolrRequestInfo.java#L81-L100) initializes or inherits the limits before publishing the request info on the thread stack; the hot lookup becomes a field access. HTTP and embedded server entry points install request info. The nested-request test retains the parent-limit identity check. Replacing the list with an array preserves iteration order and exits as soon as a limit trips; the unboxed CPU timer retains zero for an unsupported timer.

The shift from request-context storage to request-info storage also changes the contract for callers which obtain limits before pushing request info: they now see `NONE`. That is documented in the new getter, and I did not identify a supported production caller that depends on the prior behavior. This pass did not prove all custom embedding and executor-propagation cases. The new timer method reuses the existing time source rather than adding a second timing system.

## Verification

The author reports a JMH comparison on 9.x and named focused core suites including nightly CPU-limit tests. These are author reports; no benchmark, Solr build, tests or formatting ran on Windows. At capture GitHub showed nine successful checks and one skipped approval check. Existing reviews and discussion should be considered alongside this source review. No upstream action was taken.
