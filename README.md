# Before-fix writable upgrade probes

Source: `32d68be0953c5743ea6d87e4099cf1c66a10b27a` (test-only parent `1541ef603bd674db4f05dedb3732964ba0681b41`).
Linux JDK 21.0.13; security manager enabled; synthetic segment metadata; loopback test clusters.
Each leg below is a separate run; the Gradle exits are recorded as observed.
The XML files are reduced extracts of the fresh JUnit reports, retaining test cases and failure messages.
Properties, host names, stack traces and stdout/stderr are omitted. Full original XML and logs are retained privately.
The first Cloud run logged collection creation on an Overseer thread; the second logged local CREATE execution by the distributed collection-command runner. The standalone log recorded a completed rewrite pass of three old-segment documents in the no-update-log test. The custom-chain assertion stops at the first copy without the marker, so the extract does not independently identify the other copy's marker result.

## Leg 1

2026-12-25T02:39:22Z to 2026-12-25T02:40:29Z; exit `1`; tests `3`, failures `3`, errors `0`, skipped `0`.

```sh
./gradlew :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25071 -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=true --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest.testCheckOnlyIncludesOldDurableSegmentsWithoutCommitting --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest.testUpgradeDoesNotReturnEarlyForOldDurableSegments --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest.testRequestedUpdateChainRunsOnBothCopies
```

- `testCheckOnlyIncludesOldDurableSegmentsWithoutCommitting`: failure: org.junit.ComparisonFailure: expected:<[]UPGRADE_NEEDED> but was:<[NO_]UPGRADE_NEEDED>
- `testRequestedUpdateChainRunsOnBothCopies`: failure: java.lang.AssertionError: custom_chain_shard1_replica_n1 expected:<10> but was:<0>
- `testUpgradeDoesNotReturnEarlyForOldDurableSegments`: failure: org.junit.ComparisonFailure: expected:<[UPGRADE_SUCCESSFUL]> but was:<[NO_UPGRADE_NEEDED]>

## Leg 2

2026-12-25T02:41:34Z to 2026-12-25T02:42:05Z; exit `1`; tests `3`, failures `3`, errors `0`, skipped `0`.

```sh
./gradlew :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25072 -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=false --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest.testCheckOnlyIncludesOldDurableSegmentsWithoutCommitting --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest.testUpgradeDoesNotReturnEarlyForOldDurableSegments --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest.testRequestedUpdateChainRunsOnBothCopies
```

- `testCheckOnlyIncludesOldDurableSegmentsWithoutCommitting`: failure: org.junit.ComparisonFailure: expected:<[]UPGRADE_NEEDED> but was:<[NO_]UPGRADE_NEEDED>
- `testUpgradeDoesNotReturnEarlyForOldDurableSegments`: failure: org.junit.ComparisonFailure: expected:<[UPGRADE_SUCCESSFUL]> but was:<[NO_UPGRADE_NEEDED]>
- `testRequestedUpdateChainRunsOnBothCopies`: failure: java.lang.AssertionError: custom_chain_shard1_replica_n1 expected:<10> but was:<0>

## Leg 3

2026-12-25T02:42:39Z to 2026-12-25T02:43:07Z; exit `1`; tests `2`, failures `1`, errors `0`, skipped `0`.

```sh
./gradlew :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25073 --tests org.apache.solr.handler.admin.UpgradeCoreIndexActionTest.testCoreWithoutUpdateLogRejectsRewrite --tests org.apache.solr.handler.admin.UpgradeCoreIndexActionTest.testDocumentWithoutVersionCannotBeReadded
```

- `testCoreWithoutUpdateLogRejectsRewrite`: failure: junit.framework.AssertionFailedError: Expected exception SolrException but no exception was thrown
- `testDocumentWithoutVersionCannotBeReadded`: passed
