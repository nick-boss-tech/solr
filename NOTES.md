# Core tests evidence notes

- Head: 93ae9643f4f062adf2bb50558c0016d252f44f38
- Base: 9bc9b0b167a336a5090169ea623ef63502762c6c
- Command: `./gradlew :solr:core:test --tests org.apache.solr.cloud.CloudRoutedUpdateRetryTest --tests org.apache.solr.cloud.ReplicaFailoverSafetyTest -Ptests.seed=AC04756118EE9E42 -Ptests.ssl=false -Ptests.maxfailures=30 --no-build-cache`
- Result: all 4 legs rc=0; 21 tests passed, 0 failures/errors/skips.
- `outputs/OUTPUT-*.txt` were not produced by this Solr build: ErrorReportingTestListener writes output logs only for failing suites. Passing method output and trace lines (ROUTE_OBSERVATION, FAILOVER_*) are present in the JUnit XML `system-out` and extracted under `traces/`.
