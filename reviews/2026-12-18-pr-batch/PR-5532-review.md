# [PR 5532](https://github.com/apache/solr/pull/5532) · [child] sorts children by score

**No actionable finding**

For an explicit score sort the factory translates the default score-descending parse result to relevance, requires a child filter and builds a scoring weight. In `rankMatches`, live documents, paths and filter membership are checked before advancing the scorer with a leaf-relative ID. Collection retains the existing paging and hierarchy logic.

[ChildDocTransformer.java, line 690](https://github.com/apache/solr/blob/ecc1094b9d5e0abb1ec7ff32eb2f02badce7e6f0/solr/core/src/java/org/apache/solr/response/transform/ChildDocTransformer.java#L690) · [SOLR-12937](https://issues.apache.org/jira/browse/SOLR-12937) · [Captured diff](evidence/PR-5532/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 6 changed files |
| Head | `ecc1094b9d5e0abb1ec7ff32eb2f02badce7e6f0` |
| Base reported by GitHub | `c379370a6b4e7ba2424201c6f7cee4ef0bf5d3b8` |
| Merge base | `39e85236bc22a3efd8082e8405d5c86d556fc118` |

## Architecture

Cached sets and uncached non-scoring weights still select matches. A separate COMPLETE weight computes the child filter score for ranking. The product and variant example needs this order. It makes no promise about exposing scores as returned fields or preserving a parent score.

## Maintenance and reuse

The existing anonymous and nested suites cover boosts, cache settings, ascending and descending order, a compound sort, offsets and a missing filter. No extra schema is required.

## Verification and description

I did not validate the benchmark or the cost of constructing scorers per parent for expensive filters. Source inspection supports the documented ordering for the tested filter shapes.

[GitHub checks](evidence/PR-5532/checks.txt) at capture showed 2 successful. [4 workflows](evidence/PR-5532/workflow-runs.json) required maintainer action. The visible successes do not establish a passing build. [Snapshot](evidence/PR-5532/summary.txt) · [Conversation and reviews](evidence/PR-5532/metadata.json) · [Inline discussion](evidence/PR-5532/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.
