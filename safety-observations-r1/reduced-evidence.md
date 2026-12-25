# Writable upgrade: strengthened before-repair observations

The diagnostic run tested `fc7d8227cf7bdc09c052b3f01a8aa255a313bc9e`, a test-only change on `d952844b0afde844ccfa216efc5d8fa1306577fd`. It executed the five methods in the [gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/writable-upgrade-r6a-safety-observations-linux-r1-20261225.json) with JDK 21.0.13, seed `DEC25101`, one test JVM, two workers, normal security manager, a clean isolated checkout, and the host lock. The run started at 05:18:26 UTC and ended at 05:19:42 UTC on 2026-12-25. The command exited 1; fresh XML recorded five tests, five failures, zero errors, and zero skips. The tracked checkout was clean before and after.

| Probe | Observation and limit |
| --- | --- |
| Version 0 | Immediately after the replacement and before the upgrade resumed, the query returned two documents: the raw original at version 0 and the new replacement at a positive version. The final upgrade behavior was not tested. |
| Version 1 | The same pre-upgrade query returned the raw original at version 1 and the new positive-version replacement. The final upgrade behavior was not tested. |
| Version -1 | Immediately after deletion and before the upgrade resumed, the raw original remained visible at version -1. The final upgrade behavior was not tested. |
| NoOp chain | The pre-upgrade replacement checks passed. After the upgrade, one document was visible with title `original`, demonstrating replacement loss in this synthetic case. |
| Exact-version control | The post-upgrade response showed one document with title `replacement` and a positive version. The test nevertheless failed because the new XPath expected a scalar `title`, while the schema returns it as an array. This is a test assertion failure; the control did not pass. |

Source inspection provides a likely explanation for the special-version setup failures: the raw Lucene fixture populates `id`, `title`, and `_version_`, but not `_root_`. For schemas usable for child documents, `DirectUpdateHandler2.getIdTerm` uses `_root_` for normal replacement and deletion. This explanation must be checked with a corrected fixture and fresh gate; the synthetic outcomes do not establish production prevalence.

Raw log, JUnit XML, and runner remain in restricted execution-host scratch. Their SHA-256 hashes are `63ff611e0404531a598b39072129aea4bdece845072af2e1524a134318b5894a`, `56f3bc718c4d5618e2119c2fdc585974990b4c6d9a8510f6e3c94463372d0ee2`, and `60649b7f68abc0dd65a672696dc7ccac4641bf1b9bf7f43e59854dbf90a4a812`, respectively. No shared TEST, production, deployment, or upstream operation was performed. This is not an acceptance gate.
