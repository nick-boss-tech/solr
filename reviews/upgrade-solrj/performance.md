# Stock Solr performance and correctness

[Roadmap](README.md#performance-and-correctness) · [Luxir and SoLux scouting](luxir-solux.md) · [Miller scouting](miller-after-round-six-20261225.md#what-the-dev-list-was-comparing)

**P1 is paused by owner direction. P2 can proceed independently.** After the [fixture review and repairs](performance/review-repairs-20261226.md), P3–P5 require a successful P0 receipt for the specified revision before claim. See the [dated results and replacement gates](orientation-20261226.md#parallel-performance-and-correctness-work) and check the live board before acting. The [assignment appendix](research-appendix.md) describes the study designs. O1 remains first for independent contribution review.

| Job | Worker | First deliverable |
| --- | --- | --- |
| [P0](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solr-p0-benchmark-foundation-dev-20261226.json) | Java benchmark developer | [Shared inputs, expected answers and sample manifests](research-appendix.md#p0-shared-benchmark-foundation) |
| [P1](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solr-p1-stddev-resize-dev-20261226.json) | Solr facet test developer | [JSON facet standard deviation](#p1-json-facet-standard-deviation) |
| [P2](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solr-p2-payload-decoder-dev-20261226.json) | Solr concurrency test developer | [Payload decoder concurrency](#p2-payload-decoder-concurrency) |
| [P3](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solr-p3-facet-selection-dev-20261226.json) | Java facet benchmark developer | [Adaptive string facets](#p3-adaptive-string-facets) |
| [P4](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solr-p4-date-parsing-dev-20261226.json) | Update processor benchmark developer | [Date parsing cost](#p4-date-parsing-cost) |
| [P5](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solr-p5-range-profile-dev-20261226.json) | Query profiling developer | [Query and range profiling](#p5-query-and-range-profiling) |

## How to run the investigations

1. Check the assignment, related work, latest upstream code and contributor activity before claiming. The shared input is [Apache main at `004522363321349776d0082f0573027d718d536b`](https://github.com/apache/solr/commit/004522363321349776d0082f0573027d718d536b). If main moved, record the new tip and affected paths. Preserve the pinned comparison. If upstream already resolved it, show why and close or narrow the question.
2. Use an isolated test or benchmark branch on `nick-boss-tech/solr` named in the assignment. Keep outside patches as attributed references. Develop an independent check on ordinary Solr. No production changes, new dependency, external post, live cluster or shared TEST. Publish the scoped branch and verify its full head and paths. Put the analysis and evidence links under `reviews/upgrade-solrj/performance/Pn/` on `code-review`, replacing Pn with the study ID.
3. Development workers prepare runnable experiments. Windows does source and documentation work only. Use an authorized isolated Linux development host for exploratory runs. For formal results, hand off a distinct Linux gate linked by `implementation_assignment` once commands, full fork head, base, fixtures and machine needs are known. Include formatting, positive and negative controls, seeds, expected assertions, raw logs and fresh results. Gate workers claim only that gate. Check existing execution and host locks before starting.
4. Report the base, branch, head, precise commands, what actually ran, artifact links, limitations and next decision. A fixture alone is **proof pending**. A setup failure, skipped controls or ambiguous path is inconclusive. A verified negative closes the tested case. An observed defect earns an independent review and a check with existing contributors before any separate fix proposal.

## P1 JSON facet standard deviation

Can a numeric terms facet lose its statistic during growth? On the [hash path](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/core/src/java/org/apache/solr/search/facet/FacetFieldProcessorByHashDV.java#L234-L248), rehashing [moves the collected slots](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/core/src/java/org/apache/solr/search/facet/FacetFieldProcessorByHashDV.java#L476-L516). The [parent](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/core/src/java/org/apache/solr/search/facet/SlotAcc.java#L333-L336) moves `result`. [StddevSlotAcc](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/core/src/java/org/apache/solr/search/facet/SlotAcc.java#L549-L604) moves it again and leaves `sum` behind. [SOLR-14492](https://issues.apache.org/jira/browse/SOLR-14492) addressed a related multivalued case. [SearchScale already has a standalone fix and test](https://github.com/SearchScale/solr/commit/fe3f26d77b65750a5fe2f3859fb91b5ffe092605). Check its status before duplicating work.

- Use numeric DocValues buckets with enough distinct keys to exceed the production starting capacity. Give each bucket multiple nonzero, **single-valued** observations with different spreads. Sort on `stddev` so it collects as the table grows. Demonstrate a resize and the selected [accumulator](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/core/src/java/org/apache/solr/search/facet/StddevAgg.java#L32-L61).
- Check sample standard deviation, counts, bucket IDs and order against a hand-computed reference. Compare a small no-growth case and variance with the same data. Retain the failing seed and stack or first wrong bucket. A bounds error in setup proves nothing.
- Decide whether the supported path fails, passes through verified growth or needs another control. Confirm what SearchScale already covers. Keep P1 separate from choosing a faster algorithm.
- Share the triggering cardinality, encounter order, seed and expected bucket statistics with [P3](research-appendix.md#p1-and-p3-facet-correctness). P1 retains its numeric scope.

## P2 Payload decoder concurrency

Can first requests on one schema interfere? [IndexSchema](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/core/src/java/org/apache/solr/schema/IndexSchema.java#L166-L167) uses a shared map and [computeIfAbsent](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/core/src/java/org/apache/solr/schema/IndexSchema.java#L2299-L2303). Both [payload_score](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/core/src/java/org/apache/solr/search/PayloadScoreQParserPlugin.java#L85-L92) and [payload()](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/core/src/java/org/apache/solr/search/ValueSourceParser.java#L873-L883) reach it. [SearchScale reports concurrent failures](https://github.com/SearchScale/solr/commit/a4fbd9027af7c044e2ad54d5242326692967ffd5).

- Set up real integer and float payload fields with known scores. Start bounded simultaneous first requests against a fresh shared schema. Include same-type and distinct-type access. Confirm schema sharing and avoid prewarming the cache while instrumenting.
- Compare serial cold, concurrent warm and separate-schema controls. Repeat cold trials with fresh schemas, timeouts and cleanup. Check returned scores and exceptions. Keep unsupported encoders on their existing path.
- Report failure counts and trial counts. A forced map collision in a substitute harness is diagnostic only. A clean stress run bounds the observation without proving race freedom.

## P3 Adaptive string facets

[SOLR-12820](https://issues.apache.org/jira/browse/SOLR-12820) describes tenant filters on a high-cardinality field. The [current selector](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/core/src/java/org/apache/solr/search/facet/FacetField.java#L138-L165) still leaves automatic hash selection open. The [array implementation](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/core/src/java/org/apache/solr/search/facet/FacetFieldProcessorByArrayDV.java#L105-L131) already chooses between per-segment and global counting. Measure both decisions separately.

- Start with single-valued string DocValues, positive minimum count and no prefix. Compare default SMART, explicit `dv` and `dvhash` for the same JSON terms request. Confirm actual processors. Check term IDs, counts, tie ordering and a nested statistic against a reference before timing. Use prefix, zero minimum and multivalued fields to verify eligibility boundaries.
- Run the [P1 and P3 checks](research-appendix.md#p1-and-p3-facet-correctness) for string growth and distributed refinement. Report the selected processor per phase. Exclude incorrect comparisons from timing.
- Sweep all live documents down to a selective tenant filter. Vary distinct terms independently of hits, segment count, skew, deletes and reader warmth. Record global cardinality and summed segment ordinals. Include a low-cardinality control. Keep Miller’s classic all-live case separate from JSON results.
- Report repeatable crossover regions or overlap, including allocation and preparation cost. Test a different distribution before recommending a heuristic. Respect explicit methods. SearchScale’s threshold applies to its native setup and cannot determine the Java threshold.

## P4 Date parsing cost

How often does [ordered format parsing](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/core/src/java/org/apache/solr/update/processor/ParseDateFieldUpdateProcessorFactory.java#L173-L202) dominate ingestion? [SearchScale’s loader](https://github.com/SearchScale/solr/commit/31ae830a4e8cef8968769d4a9e3281562668b6c1) suggests repeated parse failures can be expensive.

- Measure the processor alone and then the same input through the stock update chain. Hold indexing, loader, schema and hardware constant. Include pretyped dates and strings matching the first, last or no format. Compare mixed formats and a representative batch.
- Pin locale, timezone, parsing order and processor selection. Include ambiguous same-shape dates with different valid interpretations, offsets, malformed and multivalued inputs. Check exact instants and unchanged rejected values. A format hint that changes which valid parser wins is ineligible.
- Separate exceptions, allocations and processor CPU from end-to-end documents per second. Stop if the cost disappears in the real chain or semantics differ. Any optimization needs an independent design decision.

## P5 Query and range profiling

Which component actually costs time in a filtered numeric range? Begin with a profile on the shared baseline. Select one representative request family and preserve its generator and query parameters.

- Compare ordered timestamps with shuffled values of the same distribution. Vary lead-filter selectivity and range width. Include empty, boundary, missing and broad-match cases. Check exact IDs and bucket boundaries against a simple reference. Separate count-only, facet and document-return work.
- Identify points, DocValues, filters, cache reuse and collector costs with profiler evidence. Separate Solr from Lucene ownership. Test **one** mechanism only if the profile shows a repeatable cost. Examples include skipping empty spans or avoiding unnecessary value reads. Check for equivalent behavior already present in Lucene.
- Deliver one attributed candidate and its counterexample, or close with no candidate and the limiting evidence. No generic query rewrite, native port or dependency change.

## Measurement rules

The current P3–P5 gates require verified [P0](research-appendix.md#p0-shared-benchmark-foundation) success before claim. Record the pinned generator and manifest for formal measurement. Treat comparisons with alternative inputs as exploratory for these gates. P0 owns fixture reproducibility. Each study owns its workload, semantic checks and measurements.

For P3–P5, publish the workload, expected results, fixed seeds, distribution, index and segment sizes, versions, JDK, CPU, memory, thread counts and cache state. Keep client concurrency and JVM settings matched. Verify the path and semantics before timing. Separate fresh readers, warm-up and measured requests. Repeat independent runs in alternating order and retain raw samples, variability, throughput, latency percentiles, allocations, memory and setup costs as applicable. Isolate profiling overhead. If the effect disappears, record the counterexample. A single run, unequal answers or an unexplained fallback cannot support a performance recommendation.
