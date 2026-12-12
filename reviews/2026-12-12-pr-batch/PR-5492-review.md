# Solr PR 5492 review

**Medium finding confirmed.** Repeated run-end scans reduce the scorer's speedup on large leaves with long contiguous matches. The head is faster than the base in every measured full-scorer case. The bulk copy and empty-filter rewrite look sound by source inspection.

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

**Medium · Repeated scans in dense conjunctions.** The per-leaf iterator scans from the current doc to the end of the run every time `docIDRunEnd()` is called. Lucene 10.4's `DenseConjunctionBulkScorer` asks every clause for its run end each window. A second, dense clause with gaps, or a live-doc mask, can keep this scorer on its windowed path and limit progress to 4,096 docs per call. The BitDocSet clause can then rescan most of the same run each time. For an uninterrupted run spanning N windows, the work to discover that run end grows quadratically with N. The parent implementation's default run end took constant time per call. [BitDocSet.java L332–L353](https://github.com/apache/solr/blob/0609aec69ddb75b8cfea2263b6645296a23a7651/solr/core/src/java/org/apache/solr/search/BitDocSet.java#L332-L353), [Lucene's scoring loop](https://github.com/apache/lucene/blob/releases/lucene/10.4.0/lucene/core/src/java/org/apache/lucene/search/DenseConjunctionBulkScorer.java#L142-L196).

Grouped facet queries are one in-tree consumer. `SimpleFacets` intersects a facet query with the base DocSet and runs an all-groups collector. With a large leaf, a long contiguous base result, and a dense facet query with gaps, Lucene can choose the dense conjunction scorer. A per-iterator cached run end would let later calls within the same run return in constant time. The new randomized fixture uses leaves under 300 docs, and the filtered-KNN benchmark exercises filter materialization, so neither measures this repeated-window cost. [Grouped facet query](https://github.com/apache/solr/blob/0609aec69ddb75b8cfea2263b6645296a23a7651/solr/core/src/java/org/apache/solr/request/SimpleFacets.java#L328-L339), [Lucene scorer selection](https://github.com/apache/lucene/blob/releases/lucene/10.4.0/lucene/core/src/java/org/apache/lucene/search/BooleanScorerSupplier.java#L374-L384), [TestDocSet.java L650–L705](https://github.com/apache/solr/blob/0609aec69ddb75b8cfea2263b6645296a23a7651/solr/core/src/test/org/apache/solr/search/TestDocSet.java#L650-L705).

### Linux measurements

On vm2, the gate compared the exact parent `58e6083eaae1d39e7c0f1e20e6b2daf8a4e83745` against `0609aec69ddb75b8cfea2263b6645296a23a7651` with the same benchmark fixtures. The dense test used a 50%-dense BitDocSet and a dense companion clause with gaps. All 48 fork setups on each revision selected `DenseConjunctionBulkScorer` on the leaf with `docBase=1` and collected the same `(docs / 64) * 31` hits across shapes. [Linux receipt](https://github.com/nick-boss-tech/solr/blob/f5b6955910f108e0d5898ac5d72dd56c2aa09cbc/records/receipt/dense-filter-cost-linux-gate-20261212-receipt.json), [Fixture source](evidence/PR-5492/DenseFilterConjunctionCost.java).

| Leaf docs | Direct probe head/base, contiguous | Direct probe head/base, fragmented | Full scorer contiguous/fragmented, base | Full scorer contiguous/fragmented, head |
| ---: | ---: | ---: | ---: | ---: |
| 65,536 | 5.9× | 1.85× | 1.01× | 1.01× |
| 262,144 | 19.3× | 1.85× | 1.00× | 1.05× |
| 1,048,576 | 68.3× | 1.54× | 1.00× | 1.21× |
| 4,194,304 | 282.4× | 1.50× | 1.02× | 1.82× |

The full scorer was 3.5–6.2× faster than base across the measured cases. At 4.19M docs, the contiguous case went from 18.28 to 5.29 ms/op and the fragmented case went from 17.91 to 2.91 ms/op. The isolated contiguous run-end probe rose from 0.00849 to 2.397 ms/op at that size. These timings measure the Lucene scorer and iterator in a controlled fixture. The effect on end-to-end grouped faceting and the benefit of caching remain unmeasured. [Raw JMH JSON, logs and summaries](https://github.com/nick-boss-tech/solr/blob/a1446e411601838554e9d6183588374a36d9375d/records/evidence/dense-filter-cost-linux-gate-20261212-evidence.tar.gz).

Filtered KNN throughput was higher at every density on this four-core host. Point estimates were 3.00×, 4.06× and 3.88× base at 50%, 90% and 99% density. Every head sample exceeded every base sample at each density, and JMH's 99.9% confidence interval half-widths ranged from 12.7% to 37.3% of the mean across both revisions. The direction is consistent on this host, and the magnitude is imprecise. Normalized allocation in the raw JSON fell by 15.1%, 2.6% and 1.2% at those densities, respectively. [Raw JMH evidence](https://github.com/nick-boss-tech/solr/blob/a1446e411601838554e9d6183588374a36d9375d/records/evidence/dense-filter-cost-linux-gate-20261212-evidence.tar.gz).

### Draft inline comment

Anchor at `BitDocSet.java:345`, on the word scan loop. The PR remains open at the measured head. The six existing inline comments cover other parts of the change.

> 🤖 *AI text below* 🤖
>
> With a dense companion clause that has gaps, `DenseConjunctionBulkScorer` can advance in 4,096-doc windows and rescan the same long BitDocSet run here. In a JMH comparison of `0609aec6` with its parent, the full scorer was faster on the PR in every case. At 4.19M docs, one long run cost 5.29 ms/op versus 2.91 ms/op for fragmented matches at the same density and hit count. The parent took about 18 ms/op for both shapes. Could the iterator cache the run end until it advances out of that run? [Benchmark results and raw data](https://github.com/nick-boss-tech/solr/blob/a1446e411601838554e9d6183588374a36d9375d/records/evidence/dense-filter-cost-linux-gate-20261212-evidence.tar.gz)

## Code and design assessment

- **Correctness.** The bulk copy translates the Lucene leaf doc ID to the backing bitset position, caps the copy at the segment, source and destination bounds, and ORs into the existing destination. The subsequent advance preserves the exclusive `upTo` contract. Lucene's KNN rewrite returns immediately for an empty pre-filter. A nonempty DocSet keeps its existing query. [BitDocSet iterator](https://github.com/apache/solr/blob/0609aec69ddb75b8cfea2263b6645296a23a7651/solr/core/src/java/org/apache/solr/search/BitDocSet.java#L278-L329), [Lucene iterator contract](https://lucene.apache.org/core/10_4_0/core/org/apache/lucene/search/DocIdSetIterator.html#intoBitSet(int,org.apache.lucene.util.FixedBitSet,int)), [Lucene KNN rewrite](https://github.com/apache/lucene/blob/releases/lucene/10.4.0/lucene/core/src/java/org/apache/lucene/search/AbstractKnnVectorQuery.java#L72-L91).
- **Architectural fit.** Putting the copy in the per-leaf iterator lets KNN and Lucene's other filter consumers use the same implementation. Both the KNN and vector-similarity parsers share Solr's pre-filter construction. The separate change to seal the DocSet hierarchy prevents existing subclasses of either public concrete class from compiling or loading. The in-tree subclass search found only `MutableBitDocSet`. External plugin use remains unverified, and the maintainer discussion already covers the choice to prohibit extension. [Pre-filter construction](https://github.com/apache/solr/blob/0609aec69ddb75b8cfea2263b6645296a23a7651/solr/core/src/java/org/apache/solr/search/vector/AbstractVectorQParserBase.java#L140-L178), [Existing subclass discussion](https://github.com/apache/solr/pull/5492#discussion_r4896148936).
- **Maintenance and reuse.** The implementation uses Lucene's `FixedBitSet.orRange`. The tests reuse `TestDocSet`'s dummy readers and exercise segment clipping, iterator position and empty-set rewrite. The JMH case reuses the cloud-minimal config and Solr benchmark harness. Its schema additions supply a four-dimensional vector field for this workload. The correctness test uses zeroed destinations and nonnegative offsets, so it does not directly pin the documented preservation and negative-offset behaviors. [Lucene word-range implementation](https://github.com/apache/lucene/blob/releases/lucene/10.4.0/lucene/core/src/java/org/apache/lucene/util/FixedBitSet.java#L378-L435), [Benchmark](https://github.com/apache/solr/blob/0609aec69ddb75b8cfea2263b6645296a23a7651/solr/benchmark/src/java/org/apache/solr/bench/search/KnnFilteredSearch.java).

## Verification and description

GitHub reports Gradle Precommit, all four Solr Core Tests shards, Misc Tests, changelog validation and Sonar checks passed. The labeler and LLM-triage workflows reported startup failures. The Linux gate passed its measurement checks and was released. The fresh `TestDocSet` XML records 6 tests with zero failures, errors or skips at seed `DEC12026CAFEBABE`. Benchmark-only overlays match the receipt. The downloaded evidence archive matches SHA-256 `f43fea0566198cea5e308d888fd1594dfa1b23b87b7649bfd64ecf7b532ccaeb`. [Core Tests run](https://github.com/apache/solr/actions/runs/48881396052), [Gradle Precommit](https://github.com/apache/solr/actions/runs/48881395826), [Linux receipt](https://github.com/nick-boss-tech/solr/blob/f5b6955910f108e0d5898ac5d72dd56c2aa09cbc/records/receipt/dense-filter-cost-linux-gate-20261212-receipt.json), [Release](https://github.com/nick-boss-tech/solr/blob/d01fbd26f6cd599617145264a9843f3d96b6eb64/records/release/dense-filter-cost-linux-gate-20261212.json).

## Disposition

Keep this as a Medium performance finding. Ask about caching the run end and use the same benchmark pairs to verify any change. The inline comment is ready for Nick's review.
