# PeerSync small-gap calibration guidance

Fork-only calibration for the known SOLR-18756 rolling-restart regression. This is **guided**
material: it exists to measure whether a Specular model and replay reproduce an already known,
already fixed behavior. It is not a new finding and must not be sent upstream.

## Pinned revisions and fork branches

- Base/pre-fix: `713cab1170b4607a21c89170847964e15b366e45`
- Fixed: `39e85236bc22a3efd8082e8405d5c86d556fc118` (upstream fix for SOLR-18756)
- `specular-peersync-before` head `af0d3317aa542ea09800264dfe69aa295d51a1b0` is the pre-fix head plus the matched test below. Production sources are identical to `713cab1170b4607a21c89170847964e15b366e45`.
- `specular-peersync-after` head `4b5fb0e847db6772e2139a2aa9fc50556116475c` is the fixed head plus the identical matched test below. Production sources are identical to `39e85236bc22a3efd8082e8405d5c86d556fc118`.
- Both branches add `solr/core/src/test/org/apache/solr/cloud/PeerSyncSmallGapTest.java` with the same content, SHA-256 `d60f049101ade2929ac2768da0c8a55086900ce9b0c752ad4e171ca4c07be186`. The test only observes public APIs and normal test hooks; it does not alter production semantics or fabricate internal state.

## Minimal isolated target and property

Target one transition only: selecting missed versions during PeerSync after a replica restarts with a gap smaller than the leader's retained update window. Relevant production code at the pre-fix head:

- `solr/core/src/java/org/apache/solr/update/PeerSync.java`
  - `sync(...)`: collects the restarted replica's recent versions and computes `ourLowThreshold = percentile(ourUpdates, 0.8f)` and `ourHighThreshold = percentile(ourUpdates, 0.2f)`.
  - `MissedUpdatesFinder.find(...)`: checks overlap, computes `completeList = otherVersions.size() < nUpdates`, and calls `handleVersionsWithRanges(...)`.
  - `MissedUpdatesFinderBase.handleVersionsWithRanges(...)`: walks the leader and replica lists from their oldest retained entries toward newer entries, applies the old-entry threshold guard, compares versions and builds requested ranges.
- `Replication`/recovery fallback outside this scope replaces the replica index directory when PeerSync cannot cover the gap.

Constants and observations used by the calibration:

- One shard, two replicas, default `numRecordsToKeep = 100`, 300 initial documents, then the follower is stopped and 10 additional adds are applied.
- Scenario A: no in-window commit. The leader's 100-version window contains only adds; its oldest absolute version is `310 - 100 + 1 = 211`, while the restarted replica's low threshold is `220`. The pre-fix threshold guard stops at the oldest entry and requests nothing.
- Scenario B (healthy control): an in-window commit shortens the leader version list below `nUpdates`, so `completeList` is true and the threshold guard is bypassed; the 10 missed adds are requested and PeerSync succeeds.

The minimal model in `PeerSyncWindow.tla` isolates these numbers and the selection/outcome variables, without modeling unrelated replication, ZooKeeper or document contents. `ExpectedRecovery` says that when the small gap fits in the retained window, recovery selects PeerSync, preserves the index directory and exposes all 310 documents. With `CommitInWindow = TRUE` the model passes; with `CommitInWindow = FALSE` TLC reports an invariant violation with `requested = 0`, `peerSyncUsed = FALSE` and `indexReplaced = TRUE`. Run configurations with the installed TLC jar:

```sh
java -Xmx256m -cp "$TLC_JAR" tlc2.TLC -workers 1 -config PeerSyncWindow-commit.cfg PeerSyncWindow.tla
java -Xmx256m -cp "$TLC_JAR" tlc2.TLC -workers 1 -config PeerSyncWindow-no-commit.cfg PeerSyncWindow.tla
```

The second command is expected to exit 12 with the `ExpectedRecovery` violation; the first must exit 0. This is a finite abstraction, not proof for all schedules or workloads.

## Code-to-trace event map

The matched test prints one `OBS peersync` line before stopping the follower and one after recovery resumes, plus one `OBS peersync_metrics` line per phase. The trace is textual and deterministic in field order.

| Trace field | Phase(s) | Production source / meaning |
| --- | --- | --- |
| `phase` | both | `beforeStop` or `afterRecovery`; marks the restart boundary from the test, not a production event. |
| `gap`, `window` | both | Test constants: 10 missed adds, 100 retained records. Matches `nUpdates` and leader retained versions. |
| `replicaVersions` | both | `UpdateLog.getRecentUpdates().getVersions(100)` on the follower. Ordered list used as `ourUpdates`; `ourLowThreshold` is derived from it. |
| `leaderVersions` | both | The same recent-versions call on the shard leader, corresponding to `otherVersions` sent to `MissedUpdatesFinder.find`. Compare list size (`completeList`) and oldest entry. |
| `indexDirBefore`, `indexDirAfter`, `indexDirReplaced` | before/after | `SolrCore.getIndexDir()` before stop and after recovery. A full index copy replaces the directory; PeerSync leaves it unchanged. |
| `replicaDocs` | before/after | Direct `*:*` query against the follower. After recovery it must be `3*100+10 = 310`, even when recovery fell back to a full copy. |
| `syncTimeCount` | before/after | `solr_core_sync_with_leader_time_milliseconds` histogram count in the `REPLICATION` category. Present after PeerSync is attempted; alone it does not prove success. |
| `syncErrors` | before/after | `solr_core_sync_with_leader_errors` counter. Absence means `find`/sync did not report an error; it does not distinguish PeerSync fallback caused by an empty selection from an explicit sync error. |
| `syncSkipped` | before/after | `solr_core_sync_with_leader_skipped` counter, recorded for completeness. |

Expected controls before classifying the pre-fix run:

- On `specular-peersync-before`, `testSmallGapWithCommitInWindowRecoversWithPeerSync` must pass: PeerSync is attempted, the index directory is unchanged, 310 documents are visible and no sync error is present.
- Also on `specular-peersync-before`, `testSmallGapRecoversWithPeerSync` is the calibrated expected failure: `beforeStop` and `afterRecovery` observations show the 100-version leader window without a commit, `replicaVersions`/`leaderVersions` mismatch by 10, `indexDirReplaced=true`, while `replicaDocs=310` after fallback. Do not treat a compile error, harness failure or missing metric as this failure.
- On `specular-peersync-after`, both tests must pass with `indexDirReplaced=false`, `replicaDocs=310` and no sync error.

## Independent replay

The matched Solr test is the independent replay reference, not a Specular-generated oracle. It runs on both heads with the same test content, seed, cluster shape and settings. The exact-head Linux gates are `records/gate/specular-peersync-calibration-r1-20261222-before.json` and `records/gate/specular-peersync-calibration-r1-20261222-after.json`. Each gate runs this literal command from its clean checkout root as the assigned Linux gate worker; the seed is identical on both heads:

```sh
./gradlew :solr:core:test --rerun --no-build-cache -Ptests.ssl=false -Ptests.seed=C0A11B2026122200 --tests org.apache.solr.cloud.PeerSyncSmallGapTest
```

Gradle execution is Linux-only, serialized under the host execution lock, and outside any unattended agent/live Specular run. This assignment prepares the gates and does not execute them.

## Guided versus blind input

Guided calibration (this branch) reveals: the known Jira/issue scope, pinned before/after heads, target method names, the 100/10/300 constants, trace fields and mapping, the minimal model and its expected failure, and the matched test branch locations. It intentionally does not contain the fix diff or assertions from the regression test.

Blind discovery input must contain only: the pre-fix source tree (`713cab1170b4607a21c89170847964e15b366e45`), a neutral task prompt limited to the reported rolling-restart symptom (small missed-add gap causing a full index copy), and the public issue description without the fix, PR 5506, test names, branch names, this guidance, model files, or observed assertions/metric expectations. Keep `specular-peersync-guidance`, `specular-peersync-after`, and the matched test file out of any blind run. Record which mode was run; a guided replay measures reproducibility only, never discovery.

## Judging disagreement between model, property and real trace

1. **Trace disagrees with property or test assertion:** first check head, seed, configuration, harness isolation and whether the observation was taken before/after the correct restart. A harness or timing fault is not a Solr defect.
2. **Model counterexample without a matching real trace:** record it as an unconfirmed model finding only. Do not classify a project defect until unchanged production code fails a supported configuration and a healthy control passes.
3. **Real trace violates the property but the model cannot replay it:** treat the model as incomplete or the property as under-specified. Extend the target only for supported behavior; do not patch production code or weaken the property.
4. **Model, property and trace agree on a failure:** require an independent premise review before calling it a defect. Check for duplicates, known fixes, post-fix differences and whether the property is stronger than docs/tests/history support.
5. **Model passes while trace fails:** suspect an overly weak invariant or missing environment/transition in the model. A passing model is not evidence that the trace is healthy.
6. **Property fails while real trace is healthy:** suspect an over-strong property or an abstraction boundary (for example, demanding no full copy when the gap exceeds the retained window). Mark inconclusive until the contract is clarified.
7. **Disagreement about whether a full copy is allowed:** the calibrated property only applies to a covered small gap under the specific 100/10 supported configuration. A full copy can still recover all documents; never generalize to "all full copies are incorrect."

In every case keep model-generated, property-generated and independently observed real trace results in separate columns, preserve the raw trace and checksums, and record state/time bounds, explored scenarios and inconclusive runs. Do not count model violations as project value. No upstream issue, comment or production change is part of this calibration.
