# child-transform-runtime-impact-linux-gate-20261212 — gate evidence

Gate for `nick-boss-tech/solr` branch `child-transform-runtime-impact` (PR 5483), head `c9ac32f6efa98e01a6859901695b8d249ac3872d`, base `966af5603f68452a6eeb7121993f9d8271bfa1a8`.

## Configuration

| item | value |
|---|---|
| host | vm6 — Linux 6.1.189 aarch64 microvm, 4 vCPU, 7 GiB RAM |
| JDK | Temurin 21.0.12.1+1 (LTS), build 21.0.12.1+1-LTS |
| Gradle | 9.7.0 (wrapper distribution) |
| test JVM heap | `-Ptests.heapsize=2g` |
| parallelism | `--max-workers=1 --no-daemon`, legs run sequentially |
| caching | `--rerun --no-build-cache` |
| seed | `-Ptests.seed=DEC12026CAFEBABE` |
| probe class | `org.apache.solr.response.transform.TestChildTransformerImpact` (test-only, untracked in both trees) |
| probe sha256 | `147a1a853ae27a457d53cdc7955674e27c561c4a5a3fcbc44022eb31e327b690` (identical bytes in base and head trees; `setup-03-fixture-check.txt`) |
| production code | frozen at the pinned commits; the only working-tree difference is the untracked probe file |

## Legs actually run

Each leg is the exact command below, run in the named checkout; full text with exit codes in `legs.txt`, Gradle output in `<leg>.log`, JUnit XML in `xml/`.

```
base-memory: rc=0
  (cd "/tmp/gate-ct-20261212/base" && ./gradlew :solr:core:test --rerun --no-build-cache --no-daemon --max-workers=1 -Ptests.heapsize=2g -Ptests.seed=DEC12026CAFEBABE --tests org.apache.solr.response.transform.TestChildTransformerImpact.testMemory)
head-memory: rc=0
  (cd "/tmp/gate-ct-20261212/head" && ./gradlew :solr:core:test --rerun --no-build-cache --no-daemon --max-workers=1 -Ptests.heapsize=2g -Ptests.seed=DEC12026CAFEBABE --tests org.apache.solr.response.transform.TestChildTransformerImpact.testMemory)
base-original-score: rc=0
  (cd "/tmp/gate-ct-20261212/base" && ./gradlew :solr:core:test --rerun --no-build-cache --no-daemon --max-workers=1 -Ptests.heapsize=2g -Ptests.seed=DEC12026CAFEBABE --tests org.apache.solr.response.transform.TestChildTransformerImpact.testOriginalScore)
head-original-score: rc=0
  (cd "/tmp/gate-ct-20261212/head" && ./gradlew :solr:core:test --rerun --no-build-cache --no-daemon --max-workers=1 -Ptests.heapsize=2g -Ptests.seed=DEC12026CAFEBABE --tests org.apache.solr.response.transform.TestChildTransformerImpact.testOriginalScore)
```
All four XML results: `tests="1" skipped="0" failures="0" errors="0"`.

## Fixture and response validation

Single segment (`leaves=1` in the segment map), `maxDoc=20001`, one root id `1000000` with 20,000 direct children. Root segment doc is 20000 and children occupy 0..19999 (nested indexing places children before the root), which is why `first=0` for the measured pages.

Every one of the 20 responses per revision was parsed and checked: document count equals the page size, ids are distinct, the id order is identical to the `fl=id` control response, and no nested response carried child content (`nestedDocsWithChildContent=0`; independently recounted here as 0). Per-file SHA-256 of each control and nested response is in `analysis.json`.

## Memory / runtime results

Reported layers are kept separate: **theoretical path-array payload** (computed from actual segment ids and the head's `readPageBlocks` `first` formula, not measured), **cumulative allocation** (`ThreadMXBean.getThreadAllocatedBytes` for the test thread across the measured nested query), **live heap after** query and **sampled heap peak** (2 ms sampler thread), and **process RSS** (external `/proc` sampler, whole JVM). No layer is derived from another.

| page size | theoretical payload B (head semantics) | base ms median [range] | head ms median [range] | base alloc MB | head alloc MB | base heap after MB | head heap after MB | base heap peak MB | head heap peak MB |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 500 | 501,000 | 186.5 [184.3–225.0] | 11.8 [11.7–12.0] | 15.8 | 3.0 | 139.8 | 79.0 | 155.7 | 79.0 |
| 1000 | 2,002,000 | 527.4 [525.7–536.8] | 32.0 [31.9–32.0] | 54.4 | 6.8 | 111.3 | 121.9 | 177.3 | 121.9 |
| 2000 | 8,004,000 | 1605.3 [1596.8–1621.8] | 101.4 [101.2–101.4] | 200.3 | 17.3 | 186.2 | 106.9 | 390.7 | 106.9 |
| 4000 | 32,008,000 | 4694.4 [4683.2–4697.1] | 377.9 [377.4–404.9] | 767.1 | 50.0 | 134.3 | 143.4 | 364.3 | 194.8 |
| 8000 | 128,016,000 | 13444.8 [13416.0–13482.2] | 1493.3 [1491.5–1506.0] | 2999.8 | 161.7 | 102.8 | 400.3 | 105.2 | 564.6 |

- Full 20,000-document block: **200,010,000 ints = 800,040,000 bytes** by the same formula (theoretical, not measured; the 8000-page leg is the largest executed).
- Process RSS peak over the leg: base **651,332 kB**, head **771,548 kB**. RSS is whole-process and includes indexing, JVM overhead and collector behaviour, so it is **not** attributed to the arrays.
- `pagePathOrds` present at runtime: base `False`, head `True`; the theoretical column is therefore counterfactual for base and real for head.
- GC at 8000 (last measured run): base `count=407,timeMs=654`, head `count=14,timeMs=317`.
- JFR allocation recording at 8000 (TLAB events ≥8192 B plus outside-TLAB): base `254798` bytes, head `128431` bytes (`alloc-base-8000.jfr`, `alloc-head-8000.jfr`).

## Score / `originalScore()` results

| observation | base | head |
|---|---|---|
| reranked top-level `originalScore()` | `0.31506687` | `0.31506687` |
| reranked top-level `score` | `3.4657357` | `3.4657357` |
| non-reranked top-level `originalScore()` | `None` | `None` |
| non-reranked top-level `score` | `0.31506687` | `0.31506687` |
| reranked child `originalScore()` present | `True` | `True` |
| reranked child `originalScore()` value | `0.31506687` | `None` |
| non-reranked child present | `True` | `True` |
| non-reranked child `originalScore()` present | `True` | `True` |
| child `score` control (child fl includes score) | `3.4657357` | `3.4657357` |

Query for the reranked leg: `rq={!rerank reRankQuery=$rqq reRankDocs=10}`, `rqq=type_s:origroot^5`, `fl=id,score,originalScore(),childdocs,[child limit=10 fl=id,originalScore()]`; non-reranked control uses the same `fl` without `rq`; child score control uses `[child limit=10 fl=id,score]`.

## Hypothesis verdicts

### H1 — overlapping block path arrays retain O(N²) ints

**Payload confirmed by construction; practical retained-memory regression not reproduced at the tested scale; extrapolation above 8000 pages is unmeasured.**

`readPageBlocks` does build one `int[]` per page document spanning `first..segDoc`; with all 20,000 children under one root, `first=0` for every leaf, so the full block's arrays total 200,010,000 ints (800,040,000 bytes). At the largest executed page (8000 docs) the exact computed payload is 128,016,000 bytes, and head's live heap after the query (400.3 MB) is consistent with that retention, versus base's 102.8 MB with no `pagePathOrds`. However, base is 9.0× slower at 8000 pages and allocates 18.5× as much, so the head's quadratic *retention* is bought with a large *throughput/allocation* win. The 20,000-document extrapolation (800,040,000 bytes) fits a 2 g heap but was not run: no measurement above 8000 pages.

### H2 — child `originalScore()` lost on reranked hits

**Confirmed.** Base propagates the parent's original score to the child (`0.31506687`); head returns `null` for the same child on the same reranked query, while the top-level `originalScore()` (`0.31506687`) and both parent/child `score` values (`3.4657357`) are unchanged. Non-reranked top and child `originalScore()` are `null` in both revisions, which is the documented default, so the regression is specific to reranked hits.

## Incomplete or confounded measurements

- Page sizes above 8000 (12,000 / 20,000) were not executed; the full-block figure is arithmetic from actual ids, not a run.
- RSS is process-wide and is not decomposed per structure; treat it as context only.
- Heap peak is sampled at 2 ms and may miss sub-2 ms peaks.
- JFR was enabled only for the 8000-page measurement and only records allocations ≥8192 B in new TLABs plus outside-TLAB allocations.
- The base revision does not contain `pagePathOrds`, so the theoretical payload column for base is a counterfactual computed with head semantics on the same segment geometry.

## Failed attempts retained

`compile-head*.log` (7 failed compile iterations), `diag-base.log` (fixture/`fl` diagnostics), plus the earlier base score assertion failure replaced after it was established that `originalScore()` is null without rerank. These are kept to show the probe was debugged under the runbook's probe authority rather than adjusted to fit a result.

## Inventory

`setup-01..04`, `legs.txt`, `compile-head*.log`, `diag-base.log`, `<leg>.log`, `xml/<leg>.xml`, `probe/{base,head}/` (testMemory JSON, per-size raw control/nested responses, originalScore raw + summary, JFR), `rss-*.csv`, `analysis/analysis.json`, `production-diff.stat`, `production-diff-transformer.patch`, probe source and runner scripts.

