<!--
 Licensed to the Apache Software Foundation (ASF) under one or more
 contributor license agreements.  See the NOTICE file distributed with
 this work for additional information regarding copyright ownership.
 The ASF licenses this file to You under the Apache License, Version 2.0
 (the "License"); you may not use this file except in compliance with
 the License.  You may obtain a copy of the License at

     http://www.apache.org/licenses/LICENSE-2.0

 Unless required by applicable law or agreed to in writing, software
 distributed under the License is distributed on an "AS IS" BASIS,
 WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 See the License for the specific language governing permissions and
 limitations under the License.
-->

# Bounded numeric range profile

`RangeProfileBenchmark` is one stock-Solr workload, not an optimization. It uses P0's seed 42 and 10,000 rows, 500 selected-tenant rows before deletion, 100 deletions and four requested insertion batches. The setup creates two private single-shard collections. Both contain exactly the same stable IDs, selection flags and numeric values; one receives documents in ascending timestamp order and the other in a fixed shuffled insertion order. This design changes physical order without changing the expected document set. It differs from P0's separate `shuffledMillis` column, which assigns the same value distribution to different IDs. P0's `orderedMillis` field is the input for both collections here.

Each index stores the same numeric value in point-only, DocValues-only and point-plus-DocValues fields. Their schema flags and parsed query classes are reported. An `IndexOrDocValuesQuery` can choose different execution branches at runtime; the parsed class alone does not prove which branch executed. Filter, query-result and document caches are disabled in this configset. Before measurement, setup reads live DocValues in Lucene document order, checks the ordered index has no timestamp inversions and the shuffled index has at least one, and prints each realized segment's max, live and deleted document counts. If the requested physical order was not realized, it stops. This check and the JFR profile are local diagnostic observations, not production cluster measurements.

Setup compares both collections and all three field layouts against independently computed P0 IDs and range-bucket counts for narrow, broad, exact-boundary, empty and missing cases. The selected-tenant filter and all-documents control use separate reference populations. Requests cover count-only, returned-ID and JSON range facet work. It verifies parsed query descriptions and logs debug output, but an ambiguous execution path remains an attribution limit. Before timing, it reloads the selected collection's core, confirms a different searcher object, and records one validated first-request latency. This is a fresh **searcher** observation after prior indexing and validation; filesystem caches are not cold. JMH warm-up follows, so timed iterations are warm-reader measurements. Capture both and never describe the fresh request as a repeated cold-disk benchmark.

Run on an authorized isolated Linux host from `solr/benchmark`, using a private, empty `workBaseDir`. The parent P0 head and its successful verification receipt must be recorded before formal timing. `jmh.sh` builds with Gradle and the existing `SolrBenchState` removes its disposable mini-cluster work directory, so never point it at shared or live data. Use one benchmark thread. Select a bounded representative case and keep outputs and work directories unique:

```sh
./jmh.sh 'RangeProfileBenchmark.query' -p order=ordered,shuffled -p access=point -p tenant=selective,all -p width=narrow,broad -p mode=count -p cpuProfile=false -wi 2 -i 3 -f 2 -w 3s -r 3s -rf json -rff /absolute/private/output/range-a.json -jvmArgsAppend '-DworkBaseDir=/absolute/private/work/range-a -DdoNotWeakenSecureRandom=true' -foe true
```

Repeat in the reverse order with new output and work directories; run sample latency and allocation profiling separately from throughput. Include document-return and facet modes plus point-only and DocValues-only controls for the chosen request family. Record P0 digest, source and JVM versions, host, CPU, memory, actual segment and deletion layout, cache state, request parameters, first-searcher observation, warm-up, all raw samples, throughput and latency percentiles. Record RSS and setup cost, and explain missing measurements. A timeout, skipped path, unexpected result or setup failure stops interpretation.

For CPU profiling, run a separate short JMH invocation with `-f 1 -p cpuProfile=true -p cpuFile=/absolute/private/output/range.jfr` and unique work and JSON result paths. The recording starts after setup and enables `jdk.ExecutionSample` at a requested 10 ms period. Teardown reports total samples, samples with Solr frames, samples with Lucene frames and completed requests. The categories may overlap and sampled stacks are not CPU time. Preserve the raw recording, inspect the relevant point, DocValues, filter and collector stacks, and report missing or truncated samples. Do not mix profiler samples into timing results.

Only pursue a second mechanism if a repeatable hotspot remains after these controls, with the relevant Solr or Lucene ownership and a counterexample documented. Otherwise report no candidate or the precise attribution limit. No generic query rewrite or change to production code is part of this fixture.

## Required response sections

Full verification checks exact sorted IDs and all ten range buckets, including
zero-hit cases. Facet requests set `processEmpty:true` so empty domains also
produce the requested zero-count range buckets. Document requests require IDs,
facet requests require buckets, and count-only requests require the exact count.
Setup also issues three real
partial responses for a nonempty range. Each must pass in its own mode and
fail as a full response for the expected missing section. Preserve all three
rejection messages. The query class probe uses the trial width. Confirm actual
server execution with representative stacks before attributing cost.
