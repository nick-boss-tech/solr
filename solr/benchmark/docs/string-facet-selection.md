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

# String facet selection controls

This research fixture compares stock `smart`, `dv` and `dvhash` on the same
P0-generated, seed-42 input. It does not change processor selection. A separate
exact-head Linux gate must establish that the P0 parent works before measurement.
No execution result is implied by this document.

The JSON terms facet has a single-valued indexed string with DocValues. Parameters
vary total key cardinality (100/1000), selected documents (500/5000), skew
(0/80 percent), and requested segments (1/4) independently. One hundred selected
or unselected IDs are deleted. Actual live selected cardinality, segment and delete
counts depend on the generated data and physical index; record the input digest and
realized values rather than substituting the requested dimensions.

Before JMH measurement, the setup queries all three methods against the same
data and checks every bucket against P0's independent reference. In the
`count` case order is index ascending; in the `stddev` case the first phase sorts
by sample standard deviation. The statistic comparison matches values by key
within tolerance and checks order using the returned values, so independent
rounding does not impose a false order on near ties. Debug output must show the hash processor for
`dvhash` and array processor for `smart` and `dv`. A separate classic facet must
match independent counts and index order. An unobservable processor, unexpected
answer, setup error or skip blocks the affected measurement. A new-searcher first
request is measured separately from warm JMH iterations; it does not represent a
cold filesystem cache.

`TestStringFacetHashBoundary` exercises 715, 716 and 717 string keys with two
observations each, sorted by standard deviation and with variance controls. It
checks the processor and every bucket against a two-point arithmetic reference.
It directly probes the private production table at capacity 1024 to show that
inserting 716 keys reaches the threshold and the next observation grows it; this
unit probe is not proof of growth in a facet request. Use the separate debugger
diagnostic below to prove that execution path. It also checks prefix, mincount zero,
and multivalued string ineligibility controls.

`TestStringFacetDistributedRefinement` uses two differently skewed 717-key
shards plus an empty shard. With top-one and zero overrequest, its array and hash
controls check the distinct local winners, compare the partial result without
refinement with the complete independently calculated result with refinement,
and with an independent overrequest-one, no-refinement control,
and capture actual `_facet_` shard requests and their debug processor trees using
a test-only search component. The component enables shard debug and is not
installed in the benchmark's stock configset. If the trace or incomplete/complete
contrast is absent, that leg is inconclusive. It additionally checks selection
of the refinement processor directly. Matching one top bucket does not prove
general distributed top-N correctness.

## Isolated Linux execution

Use the published gate for the complete commands, prerequisites, evidence and
stopping rules. A minimal compile/test sequence at the exact gate head is:

```sh
./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.seed=DEC26A01 --tests org.apache.solr.search.facet.TestStringFacetHashBoundary
./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.seed=DEC26A01 --tests org.apache.solr.search.facet.TestStringFacetDistributedRefinement
./gradlew --no-daemon :solr:benchmark:classes :solr:benchmark:spotlessJavaCheck :solr:core:spotlessJavaCheck --console=plain
```

The baseline may fail standard-deviation growth cases. Preserve the first failure
and stack or wrong bucket; run the independent variance and array controls in
separate invocations so an expected failure cannot mask them. A compile, config,
provider or harness failure is inconclusive. No Linux test was run on the authoring
host.

For actual resize evidence on an eligible isolated host with JDK `jdb`, run each
boundary method separately, with one test JVM and a loopback-only debugging port,
for example:

```sh
./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=1 -Ptests.jvms=1 -Ptests.seed=DEC26A01 '-Ptests.jvmargs=-agentlib:jdwp=transport=dt_socket,server=y,suspend=y,address=127.0.0.1:5005' --tests org.apache.solr.search.facet.TestStringFacetHashBoundary.testHashVariance716
```

When the fork reports its listening port, attach `jdb -attach 127.0.0.1:5005`,
set `stop in org.apache.solr.search.facet.FacetFieldProcessorByHashDV.doRehash`,
and `cont`. On a hit record `where` and then `cont` until the test exits. Repeat
for `testHashVariance715` and `testHashVariance717` with fresh logs; 715 is the
no-growth control. Preserve the debugger transcript and test XML. A missing
debugger, missed breakpoint, other test's stack or setup failure is inconclusive;
do not infer observed request growth solely from cardinality. Run this separately
from all timings. Never expose the debugging port outside the isolated host.

Use `./jmh.sh StringFacetSelectionBenchmark.query` from `solr/benchmark` with
the gate's selected parameters, isolated `workBaseDir`, multiple warmups,
iterations and repeat runs. Preserve raw JMH JSON, per-iteration samples and
hardware/JDK details. Run JFR CPU profiling, GC allocation, and sample-latency
legs separately from unprofiled throughput and keep their artifacts. The bounded
gate matrix is a baseline, not a comprehensive crossover determination.

## Relocation and sparse tenant controls

The relocation cases add 1,024 dictionary terms on documents excluded from
the query. Verify that the selected 717 keys have global ordinals 1,024
through 1,740. Compare array standard deviation and hash variance first.
Capture the first divergent bucket or collection stack on the hash standard
deviation case. Repeat the loopback debugger procedure above with
`testHashVarianceRelocation`. In `doRehash` check the old-to-new mapping
for occupied slots before continuing. Close the debugger before any timing.

The additional `top10` trials rank by count descending and break ties by key.
Use 8,000 requested field keys and 50 selected documents, with both one and
four requested segments. Report actual segment ordinals and global ordinals.
The printed per-segment prediction is a heuristic, not a trace of the branch
taken. Keep the existing full-list results separate from top-ten results.
