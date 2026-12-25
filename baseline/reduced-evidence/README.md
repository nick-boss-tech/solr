# Checkpoint baseline gate evidence

Source head `1541ef603bd674db4f05dedb3732964ba0681b41`. Linux, JDK 21.0.13; normal test security manager.
The XML files are reduced extracts of fresh reports. Properties, hostnames, stacks and stdout/stderr are omitted.
Full original logs, XML, fixture manifests and exact private paths remain in operator-owned scratch.

## Leg 1

2026-12-25T03:47:37Z to 2026-12-25T03:47:37Z; exit `0`.

```sh
python3 -B dev-tools/real-upgrade/stage-cloud-backup.py "$FIXTURE" --manifest-sha256 "$MANIFEST_SHA256" --producer-check-head "$PRODUCER_CHECK_HEAD" --producer-check-archive "$PRODUCER_CHECK_ARCHIVE"
```

## Leg 2

2026-12-25T03:47:47Z to 2026-12-25T03:49:32Z; exit `0`.

```sh
./gradlew :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25061 -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=true --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest --tests org.apache.solr.handler.admin.RewriteBatchWitnessTest
```

| Suite | Tests | Failures | Errors | Skips |
| --- | ---: | ---: | ---: | ---: |
| org.apache.solr.handler.admin.RewriteBatchWitnessTest | 2 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest | 22 | 0 | 0 | 0 |

Observed Overseer creation `True`; distributed runner operations `none observed`.

## Leg 3

2026-12-25T03:50:03Z to 2026-12-25T03:51:09Z; exit `0`.

```sh
./gradlew :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25062 -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=false --tests org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest --tests org.apache.solr.handler.admin.RewriteBatchWitnessTest
```

| Suite | Tests | Failures | Errors | Skips |
| --- | ---: | ---: | ---: | ---: |
| org.apache.solr.handler.admin.RewriteBatchWitnessTest | 2 | 0 | 0 | 0 |
| org.apache.solr.handler.admin.UpgradeCoreIndexCloudTest | 22 | 0 | 0 | 0 |

Observed Overseer creation `False`; distributed runner operations `CREATE, CREATEALIAS, DELETE, MODIFYCOLLECTION, UPGRADEINDEX`.

## Leg 4

2026-12-25T03:52:09Z to 2026-12-25T03:53:18Z; exit `0`.

```sh
./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25063 -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=true --tests org.apache.solr.handler.admin.RealCloudRewriteOverlapTest
```

| Suite | Tests | Failures | Errors | Skips |
| --- | ---: | ---: | ---: | ---: |
| org.apache.solr.handler.admin.RealCloudRewriteOverlapTest | 1 | 0 | 0 | 0 |

Observed Overseer creation `True`; distributed runner operations `none observed`.

Recorded test observations:
- `U6 arm=CONTROL searches=10 firstEnd=1 progress=24`
- `U6 arm=CONTROL writes=24 oldTargets=0 moving=0 joint=0`
- `U6 arm=PAUSED searches=516 firstEnd=1 progress=2344`
- `U6 arm=PAUSED writes=24 oldTargets=24 moving=12 joint=12`
- `U6 arm=UNPAUSED searches=432 firstEnd=4 progress=2344`
- `U6 arm=UNPAUSED writes=24 oldTargets=24 moving=7 joint=7`

## Leg 5

2026-12-25T03:53:38Z to 2026-12-25T03:54:45Z; exit `0`.

```sh
./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25064 -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=false --tests org.apache.solr.handler.admin.RealCloudRewriteOverlapTest
```

| Suite | Tests | Failures | Errors | Skips |
| --- | ---: | ---: | ---: | ---: |
| org.apache.solr.handler.admin.RealCloudRewriteOverlapTest | 1 | 0 | 0 | 0 |

Observed Overseer creation `False`; distributed runner operations `DELETE, INSTALLSHARDDATA, RESTORE, UPGRADEINDEX`.

Recorded test observations:
- `U6 arm=CONTROL searches=10 firstEnd=1 progress=24`
- `U6 arm=CONTROL writes=24 oldTargets=0 moving=0 joint=0`
- `U6 arm=PAUSED searches=517 firstEnd=1 progress=2344`
- `U6 arm=PAUSED writes=24 oldTargets=24 moving=15 joint=15`
- `U6 arm=UNPAUSED searches=482 firstEnd=3 progress=2344`
- `U6 arm=UNPAUSED writes=24 oldTargets=24 moving=6 joint=6`

## Leg 6

2026-12-25T03:55:05Z to 2026-12-25T03:55:41Z; exit `0`.

```sh
./gradlew :solr:core:spotlessJavaCheck --console=plain
```

## Leg 7

2026-12-25T03:55:51Z to 2026-12-25T03:56:27Z; exit `0`.

```sh
./gradlew tidy --console=plain
```

## Leg 8

2026-12-25T03:57:24Z to 2026-12-25T04:00:01Z; exit `0`.

```sh
./gradlew check -x test --console=plain
```
