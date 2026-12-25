# Reconnect gate: first candidate failure

Source head `f9195c721f20f1b8d3d7c7f5fa419e98566e7e97`; Linux, JDK 21, normal security manager.
Fresh test XML is reduced to names, counts and failure type/message; original logs and reports are restricted.

## Leg 1

2026-12-25T04:15:04Z to 2026-12-25T04:15:04Z; exit `0`.

```sh
python3 -B dev-tools/real-upgrade/stage-cloud-backup.py "$FIXTURE" --manifest-sha256 "$MANIFEST_SHA256" --producer-check-head "$PRODUCER_CHECK_HEAD" --producer-check-archive "$PRODUCER_CHECK_ARCHIVE"
```

## Leg 2

2026-12-25T04:15:18Z to 2026-12-25T04:18:26Z; exit `1`.

```sh
./gradlew --no-daemon :solr:core:test --rerun --no-build-cache --console=plain --max-workers=2 -Ptests.jvms=1 -Ptests.ssl=false -Ptests.seed=DEC25091 -Ptests.jvmargs=-Dsolr.cloud.overseer.enabled=true --tests org.apache.solr.handler.admin.RealCloudRewriteOverlapTest
```

Tests: 2; failures: 1; errors: 0; skips: 0.

- `testDeferredCleanupWhileChildIsRunning`: failed: child did not reach its first batch.
- `testRealCloudOverlap`: passed.

The child interception filter called the servlet parameter API for a form-encoded CoreAdmin request before the Solr parser read its input stream. The request failed at parsing, before the intended child operation started. The failed case therefore does not test deferred cleanup.

Legs 3 through 8 were not run after the failure. This candidate is not gate-green.
