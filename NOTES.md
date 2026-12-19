# SolrJ tests evidence notes

- Head: 93ae9643f4f062adf2bb50558c0016d252f44f38
- Base: 9bc9b0b167a336a5090169ea623ef63502762c6c
- Command: six SolrJ suites via `./gradlew :solr:solrj:test`, seed AC04756118EE9E42, maxfailures=30, no build cache.
- Result: all 4 legs rc=0; 55 tests passed across 6 suites, 0 failures/errors/skips.
- `outputs/OUTPUT-*.txt` were not produced by this Solr build because ErrorReportingTestListener writes output logs only for failing suites. All suite results are in the archived JUnit XML. These tests emit no custom trace lines; assertions are the observation.
- `CloudSolrClientCacheTest` (14/14 passed) uses Lucene mock `LBSolrClient` doubles (no live Solr server): transient second route returns its `RequestNotSentException` as partial failure after 2 LB calls; all-parallel-unsent can recover (4 LB calls); last endpoint unsent cannot clear earlier endpoint ambiguity (1 LB call); interruption does not replay outstanding routes (2 LB calls); parallel stale-route refresh triggers regardless of which route carries the stale cause (both primary codes observed, 2 LB calls); first-route 503 stops a split update after 1 LB call while a single-route update recovers (3 LB calls total). No live shutdown coverage is claimed.
