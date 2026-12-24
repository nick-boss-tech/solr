# V2 writable collection upgrade: Linux gate

2026-12-24 UTC. Gate `writable-upgrade-v2-linux-r1-20261224`; source `nick-boss-tech/solr:writable-upgrade-v2-command` at `bd6448d4e9cd52d768c05270db124ed8cc92e5af`, parent `035261ea7cfd76e863695aa5131bfe60d5eeba78`. The live fork ref matched before and after. An isolated checkout remained clean at the same full head; Git commands used `--no-pager` per the shell lane rules. OpenJDK 21.0.13, Linux, fresh task-owned Gradle cache, two maximum Gradle workers, one test JVM. No source edits.

## Gate results

| Leg | Result | UTC interval | Elapsed |
| --- | --- | --- | --- |
| Fresh checkout, exact head, clean status, Java | Pass | 05:44:28–05:44:34 | 6 s |
| OpenAPI validation, generated SolrJ, compile | Pass | 05:44:54–05:46:52 | 118 s |
| Generated request spec assertion | Pass | 05:47:25 | <1 s at shell resolution |
| Focused V2 traffic, seed `DEC24021` | Pass: 1 test, 0 skipped | 05:47:42–05:48:58 | 76 s |
| Combined tests, seed `DEC24022` | Pass: 38 tests, 0 skipped | 05:49:41–05:51:09 | 88 s |
| API and core Java formatting checks | Pass | 05:52:13–05:52:45 | 32 s |
| Final head, clean status and diff | Pass | 05:53:06 | <1 s at shell resolution |

The measured checkout plus Gradle legs total 320 seconds. Checkout-to-final-check elapsed was 8 minutes 38 seconds including orchestration gaps; it excludes time waiting for the shared shell lane before checkout. Times are a single run, not a throughput benchmark.

The exact Gradle commands, each exit 0, were:

```text
./gradlew :solr:api:validateOpenApiSpec :solr:solrj:openApiGenerate :solr:solrj:compileJava --console=plain
./gradlew :solr:core:test --rerun-tasks --no-build-cache --console=plain -Ptests.jvms=1 -Ptests.seed=DEC24021 --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest.testWritableV2UpgradeWithSolrJTraffic
./gradlew :solr:core:test --rerun-tasks --no-build-cache --console=plain -Ptests.jvms=1 -Ptests.seed=DEC24022 --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest --tests org.apache.solr.handler.admin.UpgradeCoreIndexActionTest --tests org.apache.solr.handler.admin.api.UpgradeCollectionIndexTest --tests org.apache.solr.handler.admin.api.ClusterCommandsTest --tests org.apache.solr.security.JaxRsPredefinedPermissionTest
./gradlew :solr:api:spotlessJavaCheck :solr:core:spotlessJavaCheck --console=plain
```

The gate's generated OpenAPI JSON assertion passed: POST `/collections/{collectionName}/upgrade-index` has operation `upgradeCollectionIndex`, a required request body and required `async` field. The generated GET `/cluster/commands/{requestId}` operation is `getClusterCommandStatus`. The documented submit and status paths match these paths with the `/api` base. The focused V2 traffic method executed in both seeds. The second seed also executed the V1 traffic control, rejected request and failure cases, command-status and permission classes. The V2 traffic case includes duplicate-ID rejection, status polling and completed state assertions.

The second-seed XML reports 18 `UpgradeCoreIndexCloudTest`, 10 `UpgradeCoreIndexActionTest`, 4 `ClusterCommandsTest`, 3 `UpgradeCollectionIndexTest` and 3 `JaxRsPredefinedPermissionTest`: all have zero failures, errors and skips. The focused test was also separately run under the first seed, for 39 executed test cases across the two legs.

## Evidence digests

Full logs and independently preserved JUnit XML are in an owner-only private archive; the archive SHA-256 is `a203fb36d573aa654d524acc8b6c2b2a5592b56cca259d34cd87f1d46eae6d26` (205,458 bytes). The private archive listing and source log/XML checksums were verified. Internal details stay private; the local operator handoff names the archive.

| Evidence | SHA-256 |
| --- | --- |
| OpenAPI/compile log | `8fbec7d6c39c01fe7ba977118e0da32f173a792eb527380e6ac55023093d87d0` |
| Spec assertion log | `9258fe39fcde878f5065a28a9967ae875a0010b370ba3d006472ee2d5a781008` |
| Focused traffic log | `d644c7bfa3e32c64e6cbb7d716c67bf102be404f57ef6c2678e1c4f002ec43bc` |
| Focused traffic XML | `b94b53cfbba62ce164dc95d4c9f3003d85e69972ae86a53b24ca510aec5d7484` |
| Combined suites log | `ec21eebfa163f8c2a9f0a4d564f111d06a7e5588ed99d0f36de2cc581caa667b` |
| Combined cloud XML | `eedac1602c10a6c92b19cced9c7c430c62afa3cf93305b2c8467cb984aca3199` |
| Combined core action XML | `ec4429ee9b7481fd0cbabc324188d476dd44f5262acce5d0a72358cb956866ae` |
| Combined cluster commands XML | `3635324573a67e5a61dc9fc162bd95946b99cfd3a4f2a934ff7b1853cb761e59` |
| Combined V2 endpoint XML | `88fe7cce1f90613906d095f2c2486fcd5b39603b0dff1264accf982d1fb1ad48` |
| Combined permissions XML | `89c71540fa06684cfd66fc698ab7f322b6188bf6879e06cd718d04e565205873` |
| Formatting log | `36d1a85bd7027102ffcd997a249dae4d41ab6554cca0eafcd6eaffac79e63c9c` |

## Limits

These are isolated synthetic MiniSolrCloudCluster tests with simulated old segment metadata and two NRT replicas. They do not prove behavior against genuinely old indexes, existing TEST data or production, sustained throughput, node failover, lost-response recovery, replay durability or release readiness. The separate slim packaging gate covers packaging; it is not a substitute for these test results. No existing Solr instance was started, restarted or modified.
