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

# Shared workload inputs

`SharedWorkload` provides deterministic benchmark inputs and reference answers for separate facet, date processor and numeric range experiments. It does not run Solr, index documents, choose a facet processor, control segment merges or measure performance. The consumer must build its own index and validate the actual path and answers before timing. The existing `Docs` and JMH machinery can consume adapted rows; the reference computation does not call Solr.

On an authorized Linux development host, compile with the repository's normal benchmark-module build. Run the main class using the compiled benchmark classes (no runtime dependencies are needed by this class):

```sh
./gradlew :solr:benchmark:classes
java -cp solr/benchmark/build/classes/java/main org.apache.solr.bench.SharedWorkload tiny /tmp/p0-tiny 42 FULL_COMMIT_SHA
java -cp solr/benchmark/build/classes/java/main org.apache.solr.bench.SharedWorkload large /tmp/p0-large 42 FULL_COMMIT_SHA
java -cp solr/benchmark/build/classes/java/main org.apache.solr.bench.SharedWorkload custom /tmp/p0-custom 42 FULL_COMMIT_SHA 1000 100 200 50 20 4 fr-FR Europe/Paris
```

The custom arguments are documents, pre-delete distinct keys, number of selected-tenant documents, hot-key skew percentage, number of deleted documents, requested segments, locale and time zone. Counts of selected and deleted documents are exact independently; the number selected *after* deletion is an observed result. At least one document is required, keys and requested segments must not exceed documents, and supported locales are `en-US` and `fr-FR`. The seed drives independent deterministic permutations for tenant selection, deletion, key assignment and timestamp shuffling. The requested segment column is an indexing instruction, not a promise about Lucene's realized segment layout. Preserve segment and delete history and measure actual layout after indexing.

The output contains UTF-8, LF-terminated `records.tsv`, `facet-reference.tsv`, `range-reference.txt` and `manifest.txt`, including the supplied revision, full dimensions, parsing order and checksums. The revision is supplied by the operator and must be checked against the actual source head. Each record has a stable numeric ID, selection flag, single-valued string key, single-valued numeric observation, ordered and shuffled epoch-millisecond values, deletion marker, requested segment and date case. `null` denotes a missing numeric value. Ordered and shuffled columns contain the same nonmissing multiset, but their values need not be attached to the same IDs. Index and query each ordering independently and compare with its own reference.

Facet answers cover live selected rows, sorted by the independently calculated sample standard deviation descending and key ascending for exact ties. Counts, sample variance and deviation use a two-pass calculation, whose floating-point ordering of near ties can differ from Solr's. For a facet sorted on standard deviation, `compareStddevBuckets` matches counts and statistics by key within a supplied tolerance, then checks the returned values are descending with key order on exact returned ties. It rejects missing, duplicate or incorrect buckets and material order errors without assuming the two calculations round ties identically. `compareBuckets` remains a strict positional comparison of both statistics. Range references are inclusive and list exact selected live IDs for a narrow range, an exact boundary, a broad range, an empty range and missing timestamps. Consumers should derive any extra range directly from `rangeReference` and must compare document retrieval, count and facet results separately.

Date examples specify an intended parser order: `uuuu-MM-dd'T'HH:mm:ssXXX`, `MM/dd/uuuu`, `dd/MM/uuuu`, `uuuu-MM-dd`, and `dd MMMM uuuu`, with the manifest's locale and zone. The `offset` case matches the first format, `slash-us` matches the second, and `locale` matches the last. The ambiguous `02/01/2020` means February 1 because the US month-first format wins over day-first. The reference instants derive from known source dates and a pinned zone, not from Solr. The configured processor uses lenient parsing, so `2020-02-30` is a normalization control for March 1, not an invalid input. `pretyped` means the consumer must submit the indicated instant as a date object rather than a string. `UNCHANGED` means the rejected input must be preserved; a study must also check the processor's whole-field and chain behavior for multivalued inputs. An offset ISO value has its own offset and does not use the local zone.

The hand-checkable example in `SharedWorkloadTest` has live selected buckets `a:[1,3]`, `b:[2,4]`, `c:[6]`: their sample variances are 2, 2 and 0; `a` precedes `b` on the tie. Ordered timestamps 10, 20, 30, 40 and shuffled timestamps 40, 10, 20, 30 yield IDs `[1,2]` and `[2,3]` respectively for the inclusive range 20–30. A deliberate incorrect bucket count must be rejected. The tests also compare repeat generation and answers, change the seed while retaining declared counts, check date/zone cases, and verify that changing other dimensions preserves the selected tenant and timestamp permutation for the same seed.

Do not compare timing unless the workload digest, expected answers, field definitions, actual paths and segment layout are captured. Record hardware, JVM, memory, thread counts, cache state, warm-up, repetitions, raw samples, latency distribution, throughput, CPU and allocation data or explain missing measurements. Run profiling separately from matched timing.
