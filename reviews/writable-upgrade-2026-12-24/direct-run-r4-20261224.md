# Writable upgrade round four: direct Linux run stopped on regression failure

The direct development run on 24 December 2026 stopped at the first regression failure. It tested [integration commit ab845ae43d8f031808a49fe5e1956036b2f4c9f8](https://github.com/nick-boss-tech/solr/commit/ab845ae43d8f031808a49fe5e1956036b2f4c9f8), following the [round-four plan](next-build-20261224.md). It is not a formal gate receipt and is not a live TEST observation.

## Preflight

- The fork branch and clean, isolated checkout both matched the full commit. Java 21.0.13, Python 3.13.18, Git 2.51.0 and Node 22.22.3 were available. The scratch filesystem had 239 GiB available and 72 million free inodes when checked.
- The stopped, synthetic 150,000-document control fixture matched its earlier independently recorded backup-manifest SHA-256. The stage helper verified all 21 backup files. The producer and runtime provenance matched the staging helper's pinned defaults.
- The test dry run succeeded. Its task graph did not schedule reference-guide tasks. The first checkout and dry run took 163 seconds; it downloaded the Gradle wrapper and Gradle 9.7.0 distribution and compiled build infrastructure. Dry-run output SHA-256: `bb13206ca72c62f7efaad8fef8c0e27495993775356bc3844d2f2fe02628473e`.

## Overseer regression

With the exclusive host lock held, the planned ten ordinary classes ran at seed `DEC24051`, `solr.cloud.overseer.enabled=true`, one test JVM and at most two Gradle workers. The command was:

```text
./gradlew :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC24051 "-Ptests.jvmargs=-XX:TieredStopAtLevel=1 -XX:+UseParallelGC -XX:ActiveProcessorCount=1 -XX:ReservedCodeCacheSize=120m -Dsolr.cloud.overseer.enabled=true" --tests org.apache.solr.cloud.api.collections.UpgradeCollectionIndexPlanTest --tests org.apache.solr.cloud.api.collections.UpgradeCollectionIndexStateTest --tests org.apache.solr.handler.admin.UpgradeCoreIndexActionTest --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest --tests org.apache.solr.handler.admin.UpgradeRewriteOverlapTest --tests org.apache.solr.handler.admin.api.UpgradeCollectionIndexTest --tests org.apache.solr.handler.admin.api.ClusterCommandsTest --tests org.apache.solr.security.JaxRsPredefinedPermissionTest --tests org.apache.solr.update.UpgradeCounterPathTest --tests org.apache.solr.handler.admin.RewriteBatchWitnessTest
```

Compilation completed. Fresh XML records 64 cases: **63 passed, one failed, zero errors and zero skips**. Counts by class matched the plan: 5, 8, 11, 22, 3, 3, 4, 4, 2 and 2. The command exited 1 after 152 seconds, from 19:35:55 to 19:38:27 UTC. Overseer activity appears in the test log.

`UpgradeCounterPathTest.testDocValuesCounterUpdatesInPlace` failed in `checkIncrement`, line 119, on `assertEquals(2, ... REPFACT ...)`: the update response reported `1`. The test log shows the update request and a `FROMLEADER` operation with an in-place previous-version parameter on the other replica. That is an observed forwarding event, not proof that final replica values agree. The assertion occurs before this test's `assertOperation`, commit and `assertCopies` checks for that increment; those checks were not completed. The cause of the reported replication factor and whether the test's RF expectation or the underlying behavior should change remain unverified. Do not infer data loss or dismiss the failure from forwarding alone.

The full log and all fresh XML are retained in private scratch. Regression log SHA-256: `85f2c474006e390df4f48b86ba5c4d80780d31ca4d0289eb759efda1e5ae748d`; failing class XML SHA-256: `a9c184a24f147d04d132510a166338d5f6ef3c5ff622acfe4d53160ef26bf4`. A reproduction requires the retained seed and exact test environment; investigate the response and replication tracking before deciding whether to repair the test or code.

## Remaining work

The second regression mode, both real-backup Cloud legs, formatting, tidy, root checks and slim packaging were not run after the failure. No new package or TEST deployment was produced. The exclusive lock was available on read-back after the command; a Java process remained, so that check alone does not establish that every Java process on the host had exited. The candidate remains proof pending, and overlap evidence remains open.
