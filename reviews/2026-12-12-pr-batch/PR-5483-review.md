# PR 5483 review (follow-up)

SOLR-12937: [ChildDocTransformer sort and start](https://github.com/apache/solr/pull/5483)

| Reviewed revision | Value |
| --- | --- |
| Author | `squallsama` |
| State | OPEN; GitHub reports MERGEABLE / CLEAN |
| Head | [`c9ac32f6efa98e01a6859901695b8d249ac3872d`](https://github.com/apache/solr/commit/c9ac32f6efa98e01a6859901695b8d249ac3872d) |
| PR base | `main` at `59b8570c3c312de0ce55dc622813aacd4f0559de` |
| Merge base | `966af5603f68452a6eeb7121993f9d8271bfa1a8` |
| Scope | 6 files, 987 additions, 155 deletions |

This is a follow-up to the review at `933bd6cdb27406a9d7258444b666d8f942b16773`. The PR's only earlier finding was the empty-page failure described below. The maintainer approval visible on the PR is also from that earlier head, before the current push.

The author also addressed David Smiley's later request to prefer HPPC native maps: the current head replaces the boxed maps with HPPC maps, and the author recorded the change in the [inline thread](https://github.com/apache/solr/pull/5483#discussion_r4883855208).

## Code assessment

- **Correctness.** The current code follows SOLR-12937's paging contract: `sort` and `start` select matched descendants as one list, and the returned hierarchy retains ancestors without counting them toward `limit`. Sort by score and negative `start` are rejected. A deeper review found the issues below.
- **Architecture.** This extends the existing `[child]` transformer parameters and uses Solr's sort parser and Lucene's field collector. It adds no new shared hook or abstraction. The JIRA's earlier question about the semantics for nested documents is answered by the documented global descendant page and per-list ordering.
- **Maintenance and reuse.** Coverage extends the existing transformer test classes. The random-tree model is test-local and exercises nested lists, a single-child field, multiple levels, result documents at different depths, cached and uncached filters, and sort/start combinations; I did not find a reusable random hierarchy model in the response-transform test package. The empty-index regression is covered directly.
- **Verification.** The captured GitHub checks at this head pass. A separate Linux gate ran an identical test-only probe at the head and merge base; see the runtime results below. The author's own benchmark figures were not independently reproduced.

## Previous finding

**Closed: P2, empty-index `[child]` requests.** The current `setContext` skips page preprocessing when the result page is empty ([guard at line 449](https://github.com/apache/solr/blob/c9ac32f6efa98e01a6859901695b8d249ac3872d/solr/core/src/java/org/apache/solr/response/transform/ChildDocTransformer.java#L449)), avoiding a zero-length `SparseFixedBitSet`. `TestChildDocTransformer.testEmptyIndex` covers the empty request ([test at line 69](https://github.com/apache/solr/blob/c9ac32f6efa98e01a6859901695b8d249ac3872d/solr/core/src/test/org/apache/solr/response/transform/TestChildDocTransformer.java#L69)).

The PR's checks are tied to `c9ac32f6efa98e01a6859901695b8d249ac3872d`. PR base metadata still reports `59b8570c`; a separate fetch of `upstream/main` returned `b0bfef80742599c60c92037535873ca545bfa8b3`, and the changed Java, test, and guide paths were unchanged between those snapshots.

## Findings and disposition

Nick approved the comment draft. The reproduced score change was posted as a [line 484 review comment](https://github.com/apache/solr/pull/5483#discussion_r4900237992), in a [`COMMENTED` review](https://github.com/apache/solr/pull/5483#pullrequestreview-6314963210) on 2026-12-12 at 19:40:26 UTC. GitHub read-back confirmed the reviewed head and comment attachment. The later premise reassessment below qualifies the significance and recommendation.

**Reassessment:** On the reviewed head, the score observation was a reproduced compatibility change with uncertain semantics and impact, and the quadratic-memory risk remains a scale question. The earlier P2 classification of the score result was too strong: the old child value was the parent's score, and this review found no documented promise or actual consumer that requires it. The author subsequently changed the PR as recorded below. The Linux receipt is [here](https://github.com/nick-boss-tech/solr/blob/3fceb645de508fdc6cd6e244ec5bf8d9eb58aa32/records/receipt/child-transform-runtime-impact-linux-gate-20261212-receipt.json); the [raw evidence archive](https://raw.githubusercontent.com/nick-boss-tech/solr/ede35455b42c8646632a7382e278c651ba031a4d/records/evidence/child-transform-runtime-impact-linux-gate-20261212-evidence.tar.gz) has SHA-256 `485924234670772e13732bdaaf2c367f51d00ababca8b3ee19b8945ba9760458`, verified on download. That receipt covers the prior head, not the later author change.

1. **Memory risk — overlapping path arrays.** [`readPageBlocks` creates a separate `int[]` prefix for each result document](https://github.com/apache/solr/blob/c9ac32f6efa98e01a6859901695b8d249ac3872d/solr/core/src/java/org/apache/solr/response/transform/ChildDocTransformer.java#L549-L558). The gate's 8,000 sibling results imply 128,016,000 bytes of integer payload from their actual segment IDs; the full 20,000 siblings imply 800,040,000 bytes, an unexecuted extrapolation. At 8,000 results the head's median used heap immediately after the query was 400.3 MB versus 102.8 MB at base. This is not a precise measurement of retained arrays. For the same workload the head was 9.0 times faster (1,493 versus 13,445 ms median) and allocated 18.6 times less on the measured query thread (161.7 versus 2,999.8 MB). Thus the array growth is real, but this run did not establish an overall performance regression or observe OOM. Treat the heap cost as a scale-dependent risk to discuss, rather than the previously asserted demonstrated P2 regression. Results are one host, one seed, three samples per case, and include response serialization; 12,000 and 20,000 result pages were not run.

2. **Compatibility/design question — Original score in the prefetched document context.** [`findPageChildren` passes `() -> score` to `findChildren`](https://github.com/apache/solr/blob/c9ac32f6efa98e01a6859901695b8d249ac3872d/solr/core/src/java/org/apache/solr/response/transform/ChildDocTransformer.java#L480-L484), whose default `originalScore()` is null. The Linux matched-pair probe confirms that, on a reranked root with a present child and an explicitly requested child `originalScore()` field, base returned `0.31506687` in the child while head returned null; the top-level original score, reranked score and child `score` control matched. Both non-reranked controls returned null. The base value was copied from the parent, not a separately computed child score. The [rerank guide](https://github.com/apache/solr/blob/c9ac32f6efa98e01a6859901695b8d249ac3872d/solr/solr-ref-guide/modules/query-guide/pages/query-re-ranking.adoc#L109-L116) describes the score of the reranked document, and the child transformer docs do not establish a promise that children carry the parent's original score. The child field list defaults to the top-level `fl`, suggesting a less explicit trigger, but the gate did not run that request. No actual consumer reliance was found. Preserving the prior value may avoid breaking clients, but can perpetuate a misleading child field; the appropriate compatibility behavior is a maintainer decision. The posted comment asks to preserve the value but does not explain that uncertainty. Do not silently edit or resolve it; seek direction for any public clarification.

On 2026-12-12 the author [replied](https://github.com/apache/solr/pull/5483#discussion_r4900435341) and pushed head [`046cd78b7834368146613419b27857042ac2b423`](https://github.com/apache/solr/commit/046cd78b7834368146613419b27857042ac2b423). Source inspection shows it captures `iterator.originalScore()` alongside the score and passes both into the prefetched context. The author added two tests and reports that they failed before the change; this review did not independently run them or assess the whole new head. At inspection, Sonar checks passed and three workflows awaited maintainer approval. The older receipt does not verify the new head.

After Nick's direction, the following [clarification was posted in the existing thread](https://github.com/apache/solr/pull/5483#discussion_r4900451106) on 2026-12-12 at 20:24:33 UTC and read back:

> 🤖 *AI text below* 🤖
>
> Thanks for looking into this and adding the tests. A clarification: my earlier review comment was AI-generated, and the usage scenario may be contrived. The old value was the parent’s original score, not a score calculated for the child. I haven’t established that clients depend on that value or that it is the intended contract. I should have made that uncertainty clear before suggesting a change.

The author [responded](https://github.com/apache/solr/pull/5483#discussion_r4900516729) that, in the discussed case, both `score` and `originalScore()` on descendants come from the root's `DocIterationInfo`. The prefetch is intended to preserve main's output, so the author prefers the fix and would consider any change to the score semantics separately. This is the author's scope decision, not evidence of an established permanent score contract or of actual client reliance. The PR also adds `sort` and `start`; its prefetch component is the behavior-preserving optimization. The existing gate remains scoped to `c9ac32f6efa98e01a6859901695b8d249ac3872d` and base `966af5603f68452a6eeb7121993f9d8271bfa1a8`, not the newer head.

Evidence: [summary](evidence/PR-5483/summary.txt) · [diff](evidence/PR-5483/diff.patch) · [inline discussion](evidence/PR-5483/inline-comments.json) · [workflow runs](evidence/PR-5483/workflow-runs.json) · [checks](evidence/PR-5483/checks.txt)

