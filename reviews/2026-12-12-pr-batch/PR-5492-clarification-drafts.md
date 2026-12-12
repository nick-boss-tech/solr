# Draft clarifications for the dense filter review

Prepared December 12, 2026. The PR remains open at `0609aec69ddb75b8cfea2263b6645296a23a7651`; neither original thread had a reply when checked. These are draft replies to the existing published threads, not posted comments. See the [premise reassessment](PR-5492-premise-check.md).

## Reply to the [run-end thread](https://github.com/apache/solr/pull/5492#discussion_r4899631270)

🤖 *AI text below* 🤖

On a second look, the long run in that benchmark is a deliberately constructed case, and I don't know how often a comparable layout occurs in a real request. I also haven't measured whether caching the run end improves overall performance enough to justify the extra iterator state. The PR was faster than the parent in all the full-scorer cases I measured, so please treat caching as an open optimization question rather than a requested fix.

## Reply to the [empty-set rewrite thread](https://github.com/apache/solr/pull/5492#discussion_r4899636363)

🤖 *AI text below* 🤖

On a second look, I missed a tradeoff in my suggestion: `size()` caches the cardinality, which the iterator uses for its cost estimate. Avoiding that count could change query planning, and I haven't measured whether it improves the end-to-end request. Please treat `scanIsEmpty()` as an open question rather than a recommended replacement.
