# Candidate full-gate evidence

Source head `b16d587fca6a30f36031816f0c72c21a574ba2d0`. Linux, JDK 21.0.13; normal test security manager.
The test XML files are reduced extracts of fresh reports. Properties, hostnames, stacks and stdout/stderr are omitted.
Full original logs, XML, fixture manifests and exact private paths remain in operator-owned scratch.

## Leg 1

2026-12-25T03:15:07Z to 2026-12-25T03:17:13Z; exit `0`.

```sh
./gradlew :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25081 -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=true --tests org.apache.solr.cloud.api.collections.UpgradeCollectionIndexPlanTest --tests org.apache.solr.cloud.api.collections.UpgradeCollectionIndexStateTest --tests org.apache.solr.handler.admin.UpgradeCoreIndexActionTest --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest --tests org.apache.solr.handler.admin.UpgradeRewriteOverlapTest --tests org.apache.solr.handler.admin.api.UpgradeCollectionIndexTest --tests org.apache.solr.handler.admin.api.ClusterCommandsTest --tests org.apache.solr.security.JaxRsPredefinedPermissionTest --tests org.apache.solr.update.UpgradeCounterPathTest --tests org.apache.solr.handler.admin.RewriteBatchWitnessTest
```

| Suite | Tests | Failures | Errors | Skips |
| --- | ---: | ---: | ---: | ---: |
| org.apache.solr.cloud.api.collections.UpgradeCollectionIndexPlanTest | 5 | 0 | 0 | 0 |
| org.apache.solr.cloud.api.collections.UpgradeCollectionIndexStateTest | 8 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.RewriteBatchWitnessTest | 2 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.UpgradeCoreIndexActionTest | 13 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest | 25 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.UpgradeRewriteOverlapTest | 3 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.api.ClusterCommandsTest | 4 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.api.UpgradeCollectionIndexTest | 3 | 0 | 0 | 0 |
| org.apache.solr.security.JaxRsPredefinedPermissionTest | 4 | 0 | 0 | 0 |
| org.apache.solr.update.UpgradeCounterPathTest | 2 | 0 | 0 | 0 |

Observed collection creation: Overseer thread `True`, distributed runner `False`.

## Leg 2

2026-12-25T03:17:47Z to 2026-12-25T03:19:14Z; exit `0`.

```sh
./gradlew :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25082 -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=false --tests org.apache.solr.cloud.api.collections.UpgradeCollectionIndexPlanTest --tests org.apache.solr.cloud.api.collections.UpgradeCollectionIndexStateTest --tests org.apache.solr.handler.admin.UpgradeCoreIndexActionTest --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest --tests org.apache.solr.handler.admin.UpgradeRewriteOverlapTest --tests org.apache.solr.handler.admin.api.UpgradeCollectionIndexTest --tests org.apache.solr.handler.admin.api.ClusterCommandsTest --tests org.apache.solr.security.JaxRsPredefinedPermissionTest --tests org.apache.solr.update.UpgradeCounterPathTest --tests org.apache.solr.handler.admin.RewriteBatchWitnessTest
```

| Suite | Tests | Failures | Errors | Skips |
| --- | ---: | ---: | ---: | ---: |
| org.apache.solr.cloud.api.collections.UpgradeCollectionIndexPlanTest | 5 | 0 | 0 | 0 |
| org.apache.solr.cloud.api.collections.UpgradeCollectionIndexStateTest | 8 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.RewriteBatchWitnessTest | 2 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.UpgradeCoreIndexActionTest | 13 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest | 25 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.UpgradeRewriteOverlapTest | 3 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.api.ClusterCommandsTest | 4 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.api.UpgradeCollectionIndexTest | 3 | 0 | 0 | 0 |
| org.apache.solr.security.JaxRsPredefinedPermissionTest | 4 | 0 | 0 | 0 |
| org.apache.solr.update.UpgradeCounterPathTest | 2 | 0 | 0 | 0 |

Observed collection creation: Overseer thread `False`, distributed runner `True`.

## Leg 3

2026-12-25T03:31:55Z to 2026-12-25T03:31:55Z; exit `0`.

```sh
python3 -B dev-tools/real-upgrade/stage-cloud-backup.py "$FIXTURE" --manifest-sha256 "$MANIFEST_SHA256" --producer-check-head "$PRODUCER_CHECK_HEAD" --producer-check-archive "$PRODUCER_CHECK_ARCHIVE"
```

## Leg 4

2026-12-25T03:32:13Z to 2026-12-25T03:33:21Z; exit `0`.

```sh
./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25083 -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=true --tests org.apache.solr.handler.admin.RealCloudRewriteOverlapTest
```

| Suite | Tests | Failures | Errors | Skips |
| --- | ---: | ---: | ---: | ---: |
| org.apache.solr.handler.admin.RealCloudRewriteOverlapTest | 1 | 0 | 0 | 0 |

Observed collection creation: Overseer thread `True`, distributed runner `False`.

Recorded test observations:
- `U6 arm=CONTROL searches=10 firstEnd=1 progress=24`
- `U6 arm=CONTROL writes=24 oldTargets=0 moving=0 joint=0`
- `U6 arm=PAUSED searches=519 firstEnd=1 progress=2344`
- `U6 arm=PAUSED writes=24 oldTargets=24 moving=11 joint=11`
- `U6 arm=UNPAUSED searches=485 firstEnd=3 progress=2344`
- `U6 arm=UNPAUSED writes=24 oldTargets=24 moving=6 joint=6`

## Leg 5

2026-12-25T03:33:48Z to 2026-12-25T03:34:53Z; exit `0`.

```sh
./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25084 -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=false --tests org.apache.solr.handler.admin.RealCloudRewriteOverlapTest
```

| Suite | Tests | Failures | Errors | Skips |
| --- | ---: | ---: | ---: | ---: |
| org.apache.solr.handler.admin.RealCloudRewriteOverlapTest | 1 | 0 | 0 | 0 |

Observed collection creation: Overseer thread `False`, distributed runner `False`.

The real-backup test restores collections rather than creating them through a CREATE command. Its log records the distributed command runner executing RESTORE, INSTALLSHARDDATA, UPGRADEINDEX and DELETE, with no Overseer thread observed.

Recorded test observations:
- `U6 arm=CONTROL searches=10 firstEnd=1 progress=24`
- `U6 arm=CONTROL writes=24 oldTargets=0 moving=0 joint=0`
- `U6 arm=PAUSED searches=471 firstEnd=1 progress=2344`
- `U6 arm=PAUSED writes=24 oldTargets=24 moving=10 joint=10`
- `U6 arm=UNPAUSED searches=433 firstEnd=4 progress=2344`
- `U6 arm=UNPAUSED writes=24 oldTargets=24 moving=4 joint=4`

## Leg 6

2026-12-25T03:35:28Z to 2026-12-25T03:36:06Z; exit `0`.

```sh
./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25085 --tests org.apache.solr.handler.admin.RealOldIndexUpgradeTest
```

| Suite | Tests | Failures | Errors | Skips |
| --- | ---: | ---: | ---: | ---: |
| org.apache.solr.handler.admin.RealOldIndexUpgradeTest | 1 | 0 | 0 | 0 |

## Leg 7

2026-12-25T03:36:30Z to 2026-12-25T03:37:17Z; exit `0`.

```sh
./gradlew :solr:core:spotlessJavaCheck --console=plain
```

## Leg 8

2026-12-25T03:37:41Z to 2026-12-25T03:38:19Z; exit `0`.

```sh
./gradlew tidy --console=plain
```

## Leg 9

2026-12-25T03:40:06Z to 2026-12-25T03:42:52Z; exit `0`.

```sh
./gradlew check -x test --console=plain
```
