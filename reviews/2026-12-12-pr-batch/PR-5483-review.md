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
- **Verification.** I reviewed source at the exact head and did not run tests or Gradle on Windows. The captured GitHub checks at this head pass: Gradle precommit, changelog validation, the Solr Core cloud/handler/other/search test jobs, and Sonar. The benchmark figures remain author-reported and were not reproduced in this review.

## Previous finding

**Closed: P2, empty-index `[child]` requests.** The current `setContext` skips page preprocessing when the result page is empty ([guard at line 449](https://github.com/apache/solr/blob/c9ac32f6efa98e01a6859901695b8d249ac3872d/solr/core/src/java/org/apache/solr/response/transform/ChildDocTransformer.java#L449)), avoiding a zero-length `SparseFixedBitSet`. `TestChildDocTransformer.testEmptyIndex` covers the empty request ([test at line 69](https://github.com/apache/solr/blob/c9ac32f6efa98e01a6859901695b8d249ac3872d/solr/core/src/test/org/apache/solr/response/transform/TestChildDocTransformer.java#L69)).

The PR's checks are tied to `c9ac32f6efa98e01a6859901695b8d249ac3872d`. PR base metadata still reports `59b8570c`; a separate fetch of `upstream/main` returned `b0bfef80742599c60c92037535873ca545bfa8b3`, and the changed Java, test, and guide paths were unchanged between those snapshots.

## Findings and disposition

**Open: two findings on the current head**, superseding the previous close verdict. Both are source-derived; neither was reproduced by executing Solr on this Windows host.

1. **P2 — Avoid retaining a separate full prefix for each overlapping result.** In a nested schema, [`readPageBlocks` allocates and retains an `int[]` for every result document](https://github.com/apache/solr/blob/c9ac32f6efa98e01a6859901695b8d249ac3872d/solr/core/src/java/org/apache/solr/response/transform/ChildDocTransformer.java#L549-L558). For a page containing many sibling documents from the same root, each has the same first block document, so the arrays contain prefixes of length 1, 2, ..., N. With 20,000 sibling results, that is approximately 200 million integers, or 800 MB before array overhead, even when those siblings have no children. The prefetch also rereads these overlapping prefixes. A larger page or concurrent queries can exhaust the heap. The previous code did not retain all such prefixes; share or bound the cached path data across overlapping blocks.

2. **P2 — Preserve the original score in the prefetched document context.** [`findPageChildren` passes `() -> score` to `findChildren`](https://github.com/apache/solr/blob/c9ac32f6efa98e01a6859901695b8d249ac3872d/solr/core/src/java/org/apache/solr/response/transform/ChildDocTransformer.java#L480-L484), whose default `originalScore()` is null. If a reranked query requests `fl=id,originalScore(),[child fl='id,originalScore()']`, the child transformer previously passed the result iterator's `DocIterationInfo` to the child's `OriginalScoreAugmenter`; for reranked hits that iterator exposes the parent's original score. The prefetch now passes null instead, so the child field changes to null even when the top-level value is present. Capture `iterator.originalScore()` along with each score and preserve it when rebuilding the context, or avoid prefetch for this case. This describes existing propagation of the parent result's original score, not a separately computed child score.

Evidence: [summary](evidence/PR-5483/summary.txt) · [diff](evidence/PR-5483/diff.patch) · [inline discussion](evidence/PR-5483/inline-comments.json) · [workflow runs](evidence/PR-5483/workflow-runs.json) · [checks](evidence/PR-5483/checks.txt)

