# After-fix writable upgrade probes

Source: `d387f67fc83d4ef47721f979b7cecb75fd8cd86c` (before-fix test parent `32d68be0953c5743ea6d87e4099cf1c66a10b27a`).
Linux JDK 21.0.13; security manager enabled; synthetic segment metadata; loopback test clusters.
Each leg below is a separate run; the Gradle exits are recorded as observed.
The XML files are reduced extracts of the fresh JUnit reports, retaining test cases and failure messages.
Properties, host names, stack traces and stdout/stderr are omitted. Full original XML and logs are retained privately.
The first run logged collection creation on an Overseer thread; the second logged CREATE execution by the distributed collection-command runner. The real-backup and broad regression checks remain separate.

## Leg 1

2026-12-25T02:54:20Z to 2026-12-25T02:55:26Z; exit `0`; tests `3`, failures `0`, errors `0`, skipped `0`.

```sh
./gradlew :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25071 -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=true --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest.testCheckOnlyIncludesOldDurableSegmentsWithoutCommitting --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest.testUpgradeDoesNotReturnEarlyForOldDurableSegments --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest.testRequestedUpdateChainRunsOnBothCopies
```

- `testCheckOnlyIncludesOldDurableSegmentsWithoutCommitting`: passed
- `testRequestedUpdateChainRunsOnBothCopies`: passed
- `testUpgradeDoesNotReturnEarlyForOldDurableSegments`: passed

## Leg 2

2026-12-25T02:56:07Z to 2026-12-25T02:56:38Z; exit `0`; tests `3`, failures `0`, errors `0`, skipped `0`.

```sh
./gradlew :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25072 -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=false --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest.testCheckOnlyIncludesOldDurableSegmentsWithoutCommitting --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest.testUpgradeDoesNotReturnEarlyForOldDurableSegments --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest.testRequestedUpdateChainRunsOnBothCopies
```

- `testCheckOnlyIncludesOldDurableSegmentsWithoutCommitting`: passed
- `testUpgradeDoesNotReturnEarlyForOldDurableSegments`: passed
- `testRequestedUpdateChainRunsOnBothCopies`: passed

## Leg 3

2026-12-25T02:57:15Z to 2026-12-25T02:57:47Z; exit `0`; tests `2`, failures `0`, errors `0`, skipped `0`.

```sh
./gradlew :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25073 --tests org.apache.solr.handler.admin.UpgradeCoreIndexActionTest.testCoreWithoutUpdateLogRejectsRewrite --tests org.apache.solr.handler.admin.UpgradeCoreIndexActionTest.testDocumentWithoutVersionCannotBeReadded
```

- `testCoreWithoutUpdateLogRejectsRewrite`: passed
- `testDocumentWithoutVersionCannotBeReadded`: passed
