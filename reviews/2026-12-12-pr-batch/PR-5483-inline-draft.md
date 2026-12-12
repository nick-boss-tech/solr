# Inline review draft: reranked child original score

Status: draft for Nick's review. Not posted. Current PR head when drafted: `c9ac32f6efa98e01a6859901695b8d249ac3872d`. Proposed anchor: [ChildDocTransformer.java line 484](https://github.com/apache/solr/blob/c9ac32f6efa98e01a6859901695b8d249ac3872d/solr/core/src/java/org/apache/solr/response/transform/ChildDocTransformer.java#L484). Recheck head and discussion before posting.

## Proposed comment

🤖 *AI text below* 🤖

On a reranked result, this `DocIterationInfo` loses `originalScore()`. The lambda supplies `score()` but uses the default `null` for `originalScore()`.

In a local test with `fl=id,score,originalScore(),childdocs,[child limit=10 fl=id,originalScore()]`, the parent returned `0.31506687` as its original score on both revisions. The child returned that value on the base and `null` on this PR's head.

Could the original score be carried with the document through prefetch as well?

## Evidence and scope

Matched base `966af5603f68452a6eeb7121993f9d8271bfa1a8` and head `c9ac32f6efa98e01a6859901695b8d249ac3872d`, `rq={!rerank reRankQuery=$rqq reRankDocs=10}`, `rqq=type_s:origroot^5`. The child was present, the top-level `originalScore()` and `score` matched, the child `score` control matched, and the non-reranked original-score control was null at both revisions. [Receipt](https://github.com/nick-boss-tech/solr/blob/3fceb645de508fdc6cd6e244ec5bf8d9eb58aa32/records/receipt/child-transform-runtime-impact-linux-gate-20261212-receipt.json); [evidence archive](https://raw.githubusercontent.com/nick-boss-tech/solr/ede35455b42c8646632a7382e278c651ba031a4d/records/evidence/child-transform-runtime-impact-linux-gate-20261212-evidence.tar.gz), SHA-256 `485924234670772e13732bdaaf2c367f51d00ababca8b3ee19b8945ba9760458`.

The memory observation is not included in this draft: the probe confirmed quadratic array payload and measured a speed/allocation improvement at the largest executed size, but did not reproduce an OOM or establish a practical regression above that size.
