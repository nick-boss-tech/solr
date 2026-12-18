# [PR 5528](https://github.com/apache/solr/pull/5528) · {!vectorSimilarity} decay param for Lucene's adaptive graph traversal

**No actionable finding**

The default and explicit `minTraverse` paths still construct Explicit queries. Supplying `decay` switches float and byte queries to Adaptive with `minReturn` first, then `decay`, preserving the prefilter. The range check rejects NaN and a conflicting threshold is rejected.

[VectorSimilarityQParser.java, line 87](https://github.com/apache/solr/blob/43b9b5b3c67dc16a576584016dea684dc8a7991c/solr/core/src/java/org/apache/solr/search/vector/VectorSimilarityQParser.java#L87) · [SOLR-18416](https://issues.apache.org/jira/browse/SOLR-18416) · [Captured diff](evidence/PR-5528/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 4 changed files |
| Head | `43b9b5b3c67dc16a576584016dea684dc8a7991c` |
| Base reported by GitHub | `5ba0785b606f02e552604c069c76b8de327e175a` |
| Merge base | `5ba0785b606f02e552604c069c76b8de327e175a` |

## Architecture

The separation of constructors addresses the parameter-order risk from SOLR-18416. Solr pins Lucene 10.6.1 here. The [Lucene change log](https://lucene.apache.org/core/10_6_0/changes/Changes.html) explains the distinct APIs.

## Maintenance and reuse

The existing parser fixture covers class choice, both encodings, prefiltering, examples of ordering and invalid inputs. That is appropriate for parser dispatch without another vector corpus.

## Verification and description

The guide describes the recall and cost tradeoff. A small deterministic example cannot establish equal recall on arbitrary graphs or validate the timing claims. No benchmark was repeated.

[GitHub checks](evidence/PR-5528/checks.txt) at capture showed 2 successful. [4 workflows](evidence/PR-5528/workflow-runs.json) required maintainer action. The visible successes do not establish a passing build. [Snapshot](evidence/PR-5528/summary.txt) · [Conversation and reviews](evidence/PR-5528/metadata.json) · [Inline discussion](evidence/PR-5528/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.
