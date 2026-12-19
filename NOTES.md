# Core tests evidence notes

- Head: 93ae9643f4f062adf2bb50558c0016d252f44f38
- Base: 9bc9b0b167a336a5090169ea623ef63502762c6c
- Command: `./gradlew :solr:core:test --tests org.apache.solr.cloud.CloudRoutedUpdateRetryTest --tests org.apache.solr.cloud.ReplicaFailoverSafetyTest -Ptests.seed=AC04756118EE9E42 -Ptests.ssl=false -Ptests.maxfailures=30 --no-build-cache`
- Result: all 4 legs rc=0; 21 tests passed, 0 failures/errors/skips.
- `outputs/OUTPUT-*.txt` were not produced by this Solr build: ErrorReportingTestListener writes output logs only for failing suites. Passing method output and trace lines (ROUTE_OBSERVATION, FAILOVER_*) are present in the JUnit XML `system-out` and extracted under `traces/`.
- `traces/ROUTE_OBSERVATION.txt` contains all test-emitted `ROUTE_*` lines from XML `system-out` (`ROUTE_OBSERVATION`, `ROUTE_THROWABLES`, `ROUTE_STATE_READS`, `ROUTE_FOLLOW_UP`); `traces/FAILOVER.txt` contains all `FAILOVER_*` lines.
- Trace output is suite-scoped in JUnit XML; the 12 `ROUTE_OBSERVATION` lines cover the sequential/parallel failure-mode methods, while commit, deleteByQuery, single-shard unsent and two applied-loss ordering tests assert without emitting that line.
