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

# Date parsing measurement fixture

This benchmark uses P0 `SharedWorkload` at the source parent revision. Its setup starts a **private, disposable, single-node SolrCloud cluster** and checks the actual `p4-date` chain has a date processor and index writer. It validates each P0 case independently against its expected value, checks that an invalid value and a mixed valid/invalid multivalued field are unchanged, and checks that a downstream processor is called. It sends every valid string case through the JSON update handler and confirms the stored instant with real-time get; a separate JavaBin update supplies a pretyped `Date`. Setup failure means no measurement is valid. It checks the JavaBin request writer before claiming a binary control. The P0 revision and its separate verification receipt must be recorded before formal timing.

Four JMH methods have deliberately different scopes:

- `constructionControl`: prepares the same input document without parsing or indexing.
- `processorOnly`: calls the actual `ParseDateFieldUpdateProcessorFactory` processor with a downstream sink, without a JSON loader, network or indexing. Document construction is included; use the control to understand its cost, not to blindly subtract measurements.
- `jsonUpdateChain`: sends valid strings via the stock JSON loader and the configured processor, distributed update and index writer. This includes client serialization, transport, JSON decoding, parsing, indexing and update-log work. It is not a direct measurement of JSON decoding alone.
- `binaryPretyped`: sends a JavaBin `Date` to the same update chain. This uses a different loader and transport representation from JSON and must not be presented as a strictly matched JSON-only comparison.

The JSON method rejects the `invalid` and `pretyped` scenarios: invalid strings cannot be indexed into the date field, and JSON strings are not pretyped Java dates. The processor method covers both. `first` selects the ISO-offset input matched by the first format; `second` selects the US slash-date input; `last` selects the localized month input matched by the fifth format. `late` is the fourth-format ISO date, and `mixed` contains the valid string cases. Cases also include ambiguous month/day order, lenient overflow, invalid input and pretyped input. Parameters `locale=en_US|fr_FR` and `zone=UTC|Europe/Paris` must match the P0 manifest. The same five parser patterns, order, selection and locale/zone are installed in both processor-only and update-chain paths. The fixture uses one benchmark thread because the processor and its parse position are not thread-safe. Its update methods overwrite one of 1,024 IDs; this is not an append-only ingestion benchmark.

Run from `solr/benchmark` on an eligible isolated Linux host. `jmh.sh` builds with Gradle and can remove its private mini-cluster work directory; set `workBaseDir` to a newly created, dedicated absolute directory, never a shared workspace or live Solr directory. Select methods and compatible scenarios explicitly, for example:

```sh
./jmh.sh 'DateParsingBenchmark.processorOnly' -p scenario=first,second,last,ambiguous-first-us,invalid,pretyped,mixed -p locale=en_US -p zone=UTC -p exceptionProfile=false -wi 2 -i 3 -f 2 -w 3s -r 3s -rf json -rff /absolute/private/output/processor.json -jvmArgsAppend '-DworkBaseDir=/absolute/private/work/processor -DdoNotWeakenSecureRandom=true'
./jmh.sh 'DateParsingBenchmark.jsonUpdateChain' -p scenario=first,second,last,mixed -p locale=en_US -p zone=UTC -p exceptionProfile=false -wi 2 -i 3 -f 2 -w 3s -r 3s -rf json -rff /absolute/private/output/json.json -jvmArgsAppend '-DworkBaseDir=/absolute/private/work/json -DdoNotWeakenSecureRandom=true'
```

Repeat matched runs with alternating order and independent forks. Capture JMH raw samples, latency/throughput as applicable, host/JVM versions and peak memory. Run `-prof gc` separately for allocation observations, preserving distinct output files and work directories; do not mix profiled samples into timing results. The two methods measure different boundaries, so the difference cannot by itself attribute all time to JSON. Validate selected processor, request writer, answers and fresh output before considering timings. Vary locale and zone in separate controlled runs. Stop if setup, answer or path checks fail; preserve all errors and do not infer a performance result from a failed or skipped case.

For exception attribution, run a **separate** short `processorOnly` profile with `-f 1 -p exceptionProfile=true -p exceptionFile=/absolute/private/output/first.jfr` and its own work directory and output name. The JFR recording enables `jdk.JavaExceptionThrow` only after setup controls; teardown reports all recorded `DateTimeParseException` events, those whose captured stack contains `ParseDateFieldUpdateProcessorFactory.parsePossibleDate`, and the number of local processor calls and successful JSON updates during recording. Both warm-up and measurement are included. Keep the raw recording and report missing or truncated stacks, event configuration, warm-up/measurement interval and all counts. Other threads can contribute to the all-events number. Local processor calls and completed JSON updates are different denominators; neither is an exact count of all server-side processor invocations. This instrumented run includes overhead and must not be compared as a timing sample.

For CPU sampling, use another separate run with `-f 1 -p cpuProfile=true -p exceptionProfile=false` and a unique `exceptionFile` path. It enables JFR `jdk.ExecutionSample` at a requested 10 ms period after setup and reports both total samples and samples with the processor's parsing method in the captured stack. A sample count is not CPU time or proof of causation. Keep the recording, validate sample availability, describe stack truncation and compare matched runs. Record exceptions, allocations and throughput with repeated controls; if the cost disappears in the real chain or semantics differ, stop rather than proposing an optimization.

## Matched offset comparison

Use `scenario=offset` with `offsetLast=false` and `offsetLast=true`.
The string, timezone, locale and update chain stay fixed. The processor and
server both receive the chosen order. Setup checks the first matching position
and round-trips the control values. Moving the offset formatter last preserves
the precedence of the two ambiguous slash formats. Compare within each
endpoint, repeat in reverse order, and keep profiling separate. Report the
actual first-match positions, exact instants and raw samples before drawing
conclusions. The single-document overwrite workload does not establish batch
ingestion cost.
