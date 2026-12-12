# Draft clarifications for the dense filter review

Prepared December 12, 2026. The PR was open at `0609aec69ddb75b8cfea2263b6645296a23a7651` when checked. Nick approved posting both replies. GitHub recorded the [run-end reply](https://github.com/apache/solr/pull/5492#discussion_r4900514281) at 20:39:30 UTC and the [empty-set reply](https://github.com/apache/solr/pull/5492#discussion_r4900514931) at 20:39:40 UTC on December 12, 2026. Readback confirmed each body and its parent thread; both name the reviewed head. See the [premise reassessment](PR-5492-premise-check.md).

## Reply to the [run-end thread](https://github.com/apache/solr/pull/5492#discussion_r4899631270)

🤖 *AI text below* 🤖

On a second look, the long run in that benchmark is a deliberately constructed case, and I don't know how often a comparable layout occurs in a real request. I also haven't measured whether caching the run end improves overall performance enough to justify the extra iterator state. The PR was faster than the parent in all the full-scorer cases I measured, so please treat caching as an open optimization question rather than a requested fix.

## Reply to the [empty-set rewrite thread](https://github.com/apache/solr/pull/5492#discussion_r4899636363)

🤖 *AI text below* 🤖

On a second look, I missed a tradeoff in my suggestion: `size()` caches the cardinality, which the iterator uses for its cost estimate. Avoiding that count could change query planning, and I haven't measured whether it improves the end-to-end request. Please treat `scanIsEmpty()` as an open question rather than a recommended replacement.
