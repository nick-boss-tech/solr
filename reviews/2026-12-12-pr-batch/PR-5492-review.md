# Solr PR 5492 review

**Needs work.** The new `docIDRunEnd()` can repeatedly scan the same long run during dense conjunction scoring. The bulk copy and empty-filter rewrite look sound by source inspection.

## Reviewed revision and public state

| Item | Snapshot |
| --- | --- |
| PR | [DocSet faster BitDocSet iteration for filtered KNN](https://github.com/apache/solr/pull/5492), David Smiley |
| Review date | December 12, 2026 (Eastern) |
| Reviewed head | `0609aec69ddb75b8cfea2263b6645296a23a7651`, `bitdocset-bulk-iter` |
| GitHub base | `83cce6688542a23d2a29a2d5bce0e5208108df32` on `apache/solr:main` |
| Merge base | `58e6083eaae1d39e7c0f1e20e6b2daf8a4e83745` |
| Scope | 8 files, 272 additions, 13 deletions, 1 commit |
| State | Open, mergeable, 1 approval, 6 inline comments |

## Finding

**Medium · Repeated scans in dense conjunctions.** The per-leaf iterator scans from the current doc to the end of the run every time `docIDRunEnd()` is called. Lucene 10.4's `DenseConjunctionBulkScorer` asks every clause for its run end each window. A second, dense clause with gaps, or a live-doc mask, can keep this scorer on its windowed path and limit progress to 4,096 docs per call. The BitDocSet clause can then rescan most of the same run each time. For an uninterrupted run spanning N windows, the work to discover that run end grows quadratically with N. The parent implementation's default run end took constant time per call. This is a source-confirmed change in work, with no measured latency result. [BitDocSet.java L332–L353](https://github.com/apache/solr/blob/0609aec69ddb75b8cfea2263b6645296a23a7651/solr/core/src/java/org/apache/solr/search/BitDocSet.java#L332-L353), [Lucene's scoring loop](https://github.com/apache/lucene/blob/releases/lucene/10.4.0/lucene/core/src/java/org/apache/lucene/search/DenseConjunctionBulkScorer.java#L142-L196).

Grouped facet queries are one in-tree consumer. `SimpleFacets` intersects a facet query with the base DocSet and runs an all-groups collector. With a large leaf, a long contiguous base result, and a dense facet query with gaps, Lucene can choose the dense conjunction scorer. A per-iterator cached run end would let later calls within the same run return in constant time. The new randomized fixture uses leaves under 300 docs, and the filtered-KNN benchmark exercises filter materialization, so neither measures this repeated-window cost. [Grouped facet query](https://github.com/apache/solr/blob/0609aec69ddb75b8cfea2263b6645296a23a7651/solr/core/src/java/org/apache/solr/request/SimpleFacets.java#L328-L339), [Lucene scorer selection](https://github.com/apache/lucene/blob/releases/lucene/10.4.0/lucene/core/src/java/org/apache/lucene/search/BooleanScorerSupplier.java#L374-L384), [TestDocSet.java L650–L705](https://github.com/apache/solr/blob/0609aec69ddb75b8cfea2263b6645296a23a7651/solr/core/src/test/org/apache/solr/search/TestDocSet.java#L650-L705).

### Draft inline comment

Anchor at `BitDocSet.java:345`, on the word scan. The six existing inline comments cover other parts of the change.

> 🤖 *AI text below* 🤖
>
> Lucene's `DenseConjunctionBulkScorer` calls this once per scoring window. If another dense clause has gaps or the leaf has a live-doc mask, the scorer can advance only 4,096 docs at a time, so a long BitDocSet run gets scanned almost in full again on the next call. Could the iterator remember the last run end and reuse it while the current doc is still inside that run? [Lucene’s scoring loop](https://github.com/apache/lucene/blob/releases/lucene/10.4.0/lucene/core/src/java/org/apache/lucene/search/DenseConjunctionBulkScorer.java#L158-L196)

## Code and design assessment

- **Correctness.** The bulk copy translates the Lucene leaf doc ID to the backing bitset position, caps the copy at the segment, source and destination bounds, and ORs into the existing destination. The subsequent advance preserves the exclusive `upTo` contract. Lucene's KNN rewrite returns immediately for an empty pre-filter. A nonempty DocSet keeps its existing query. [BitDocSet iterator](https://github.com/apache/solr/blob/0609aec69ddb75b8cfea2263b6645296a23a7651/solr/core/src/java/org/apache/solr/search/BitDocSet.java#L278-L329), [Lucene iterator contract](https://lucene.apache.org/core/10_4_0/core/org/apache/lucene/search/DocIdSetIterator.html#intoBitSet(int,org.apache.lucene.util.FixedBitSet,int)), [Lucene KNN rewrite](https://github.com/apache/lucene/blob/releases/lucene/10.4.0/lucene/core/src/java/org/apache/lucene/search/AbstractKnnVectorQuery.java#L72-L91).
- **Architectural fit.** Putting the copy in the per-leaf iterator lets KNN and Lucene's other filter consumers use the same implementation. Both the KNN and vector-similarity parsers share Solr's pre-filter construction. The separate change to seal the DocSet hierarchy prevents existing subclasses of either public concrete class from compiling or loading. The in-tree subclass search found only `MutableBitDocSet`. External plugin use remains unverified, and the maintainer discussion already covers the choice to prohibit extension. [Pre-filter construction](https://github.com/apache/solr/blob/0609aec69ddb75b8cfea2263b6645296a23a7651/solr/core/src/java/org/apache/solr/search/vector/AbstractVectorQParserBase.java#L140-L178), [Existing subclass discussion](https://github.com/apache/solr/pull/5492#discussion_r4896148936).
- **Maintenance and reuse.** The implementation uses Lucene's `FixedBitSet.orRange`. The tests reuse `TestDocSet`'s dummy readers and exercise segment clipping, iterator position and empty-set rewrite. The JMH case reuses the cloud-minimal config and Solr benchmark harness. Its schema additions supply a four-dimensional vector field for this workload. The correctness test uses zeroed destinations and nonnegative offsets, so it does not directly pin the documented preservation and negative-offset behaviors. [Lucene word-range implementation](https://github.com/apache/lucene/blob/releases/lucene/10.4.0/lucene/core/src/java/org/apache/lucene/util/FixedBitSet.java#L378-L435), [Benchmark](https://github.com/apache/solr/blob/0609aec69ddb75b8cfea2263b6645296a23a7651/solr/benchmark/src/java/org/apache/solr/bench/search/KnnFilteredSearch.java).

## Verification and description

GitHub reports Gradle Precommit, all four Solr Core Tests shards, Misc Tests, changelog validation and Sonar checks passed. The labeler and LLM-triage workflows reported startup failures. They are separate from the build and test runs. The description's throughput numbers are author-reported for a 500,000-document, four-dimensional KNN workload. They do not measure the dense conjunction case above. The live coordination board had no matching assignment or receipt. No builds, tests or benchmarks were run for this review. [Core Tests run](https://github.com/apache/solr/actions/runs/48881396052), [Gradle Precommit](https://github.com/apache/solr/actions/runs/48881395826), [Captured evidence](evidence/PR-5492/summary.txt).

## Disposition

Address the repeated scan before merging the run-end optimization. The inline comment above is a draft for Nick's review. No upstream comment was submitted.
