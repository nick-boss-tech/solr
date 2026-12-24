# Shard plan verification on Linux

**Failed** at `7503464ced6a8c92d0c876f5aab6889be2c6a60a` on branch `upgrade-shard-plan`. [Source](https://github.com/nick-boss-tech/solr/commit/7503464ced6a8c92d0c876f5aab6889be2c6a60a) · [Commands, UTC intervals and SHA-256 manifest](checksums.json)

Linux, OpenJDK 21.0.13, isolated clean checkout, fresh Gradle home with two workers, one test JVM. The preflight and task graph passed. No reference-guide or Antora task observed. The four-class test command exited 1 on seed 5406DEC1. No source edits or retries. The subsequent formatting and final status legs did not run. Private logs and fresh JUnit XML were retained separately. XML manifest columns are class, tests, skipped, failures, errors and SHA-256.

| Test class | Executed | Failed | Skipped |
| --- | ---: | ---: | ---: |
| UpgradeCollectionIndexPlanTest | 4 | 1 | 0 |
| UpgradeCoreIndexActionTest | 10 | 0 | 0 |
| UpgradeCoreIndexCloudTest | 18 | 0 | 0 |
| UpgradeCollectionIndexTest | 3 | 0 | 0 |

[The expected exception at line 72](https://github.com/nick-boss-tech/solr/blob/7503464ced6a8c92d0c876f5aab6889be2c6a60a/solr/core/src/test/org/apache/solr/cloud/api/collections/UpgradeCollectionIndexPlanTest.java#L59-L75) was absent when the leader switched to the follower. The [topology map](https://github.com/nick-boss-tech/solr/blob/7503464ced6a8c92d0c876f5aab6889be2c6a60a/solr/core/src/java/org/apache/solr/cloud/api/collections/UpgradeCollectionIndexCmd.java#L306-L320) writes both leadership and a replica literally named `leader` at the same key. This synthetic name is not evidence that automatic replica allocation uses it. Preserve the counterexample, separate the keys and repeat at a new head. The assertion stopped the rest of that method. No claim of atomic fencing, genuine old segments, injected end-to-end races or stress coverage.
