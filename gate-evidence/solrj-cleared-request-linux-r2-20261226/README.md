# Apache Solr J1 gate — Linux round 2

**Disposition: inconclusive.** Formatting passed, but the controls test leg stopped on a test-JVM initialization failure. The conditional runner did not run either delivery seed and did not retry or claim a fix.

## Source and environment

The assigned source was `nick-boss-tech/solr`, branch `solrj-cleared-request-regression`, exact head `1c4092429d24508ab0048121505c45a3999ccc6a`, parent `004522363321349776d0082f0573027d718d536b`. Preflight and post-run checks confirm the source ref remained at that head and the detached source checkout remained clean. The gate ran on host `0609f7968656` with JDK 21.0.12.1 and Gradle 9.7.0. Gradle cache and wrapper directories were symlinked to the verified shared cache under both host locks; per-job temporary files were isolated. Docker was not used.

## Executed legs

1. `./gradlew :solr:core:spotlessJavaCheck --console=plain` — exit 0.
2. `./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25C01 --tests org.apache.solr.cloud.ClearedUpdateRequestTest.testClearControls` — exit 1. The test JVM failed in class initialization: `Codec` could not load the `Lucene104` SPI class; the observed classpath listed only `NoStoredFieldsLucene104`. The Gradle test event reporter then also emitted an internal structure/ClassCastException. The captured XML records two `classMethod` failures and zero skips; `testClearControls` did not complete, so the four required `PRIOR` rows were not produced.

## Unrun legs and scope

The `DEC25C01` iterator-delivery leg and the `DEC25C02` iterator-delivery leg were unrun after the controls failure, per the gate stop rule. There are no `DELIVERY` observations and no diagnostic conclusion about the reported regression. No source files or public PR metadata were changed. Antora site-build and dependent link-check tasks were excluded; root `check` and `tidy` are outside this J1 gate.

## Cleanup and evidence

The runner stopped its job-local Gradle daemon and released both host locks. A later verification found no active Gradle process or lock-file owner, the source checkout clean at the exact head, and 20.7% free inodes (above the 15% stop floor). The immediate runner postflight captured one daemon during shutdown; the later cleanup verification records the settled state.

`run-state.json` is the machine-readable leg record. `logs/` contains the exact console output, summary and daemon cleanup log; `xml/` preserves the fresh controls-test result; `meta/` contains preflight, postflight and settled cleanup verification; `heartbeats/` contains the lease records; `rows/` states why no control or delivery rows exist. `SHA256SUMS` and `evidence.tar.gz.sha256` verify the retained files and archive.
