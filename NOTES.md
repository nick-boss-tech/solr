# solrj-cloud-r6-other-failures-linux-r13-20261219

Three-head Linux diagnostic for the seven original r6 failure entries outside `TestTaskManagement`.

## Heads and checkouts

- r6: `93ae9643f4f062adf2bb50558c0016d252f44f38` (`solrj-cloud-batch-retry-pr-r6`)
- parent: `9bc9b0b167a336a5090169ea623ef63502762c6c` (detached)
- r8: `032badad9caf8446bcbbe0101ace0372bc626275` (`solrj-cloud-recreation-races-r8`)

All three were fresh isolated checkouts with full non-shallow history and no source edits. Preflight legs 1-6 passed: exact heads and clean status, distinct paths, r6 parent equals the parent head, r8 contains r6, and the four test sources are identical between parent and r8.

## Archived original r6 evidence

The original r6 full `./gradlew check --no-build-cache` run on vm2 (same Linux aarch64 host, JDK 21.0.12.1+1, 4 CPUs, 8 GiB) reported 9199 tests, 15 failures, 0 errors, 569 skipped. Eight core failures were `TestTaskManagement` 404 entries; r13 does not repeat them. The seven remaining entries are preserved under `original/`:

- `TestTlogReplica`: 14 tests, 3 failures, 0 errors, 2 skipped, suite time 179.147s; failures `testRecovery` 51.011s, `testKillLeader` 54.76s, `testOnlyLeaderIndexes` 32.373s. Seed `9C9BD6666393E856`, locale `eo`, timezone `America/Bahia_Banderas`; observed randomized SSL false/clientAuth false.
- `CoreAdminHandlerTest`: 8 tests, 1 failure, 0 errors, 0 skipped, time 12.544s; `testDeleteInstanceDirAfterCreateFailure` 1.665s. Seed `9C9BD6666393E856`, locale `fr-GN`, timezone `Asia/Bahrain`; SSL false/clientAuth false.
- `TestCoordinatorRole`: 9 tests, 1 failure, 0 errors, 0 skipped, time 94.697s; `testNRTRestart` 50.742s. Seed `9C9BD6666393E856`, locale `sat-Olck-IN`, timezone `US/Mountain`; SSL false/clientAuth true.
- `StreamDecoratorTest`: 39 recorded tests, 2 failure entries, 0 errors, 0 skipped, time 303.961s; `testParallelDaemonCommitStream` 245.384s ("Test abandoned because suite timeout was reached") plus `classMethod` 0.0s ("Suite timeout exceeded (>= 300000 msec)"). These two entries are one suite-timeout event. Seed `9C9BD6666393E856`, locale `agq-Latn-CM`, timezone `SystemV/YST9`; SSL false/clientAuth false via `SuppressSSL`.

## r13 runs

All gate commands used explicit per-class seed, locale, timezone, asserts, UTF-8 and `maxfailures=30`, with `--no-build-cache`; Gradle was serialized with the vm2 host lock. No timeout was changed and TLS was not forced; observed randomized SSL conditions are recorded in `observations.txt` for every leg.

- `TestTlogReplica` (legs 7-9): all three heads failed with the same 14 tests / 3 failures / 0 errors / 2 skipped and the same three methods (`testRecovery`, `testKillLeader`, `testOnlyLeaderIndexes`), with the same assertion messages as the original. Suite times 195.671s (r6), 198.974s (parent), 198.872s (r8). SSL false/clientAuth false.
- `CoreAdminHandlerTest` (legs 10-12): all three heads failed with 8 tests / 1 failure / 0 errors / 0 skipped; `testDeleteInstanceDirAfterCreateFailure` at line 448 with the same "data directory was not cleaned up..." assertion. Suite times 25.223s, 24.598s, 24.127s. SSL false/clientAuth false.
- `TestCoordinatorRole` (legs 13-15): all three heads failed with 9 tests / 1 failure / 0 errors / 0 skipped; `testNRTRestart` with the same pull-jetty timeout assertion. Suite times 102.708s, 103.755s, 103.464s. SSL false/clientAuth true.
- `StreamDecoratorTest` (legs 16-18):
  - r6 exited 1 with 15 recorded tests / 2 failures / 0 errors / 0 skipped and the same 300s suite-timeout mechanism, but the abandoned method was `testParallelDaemonUpdateStream` (283.776s) plus `classMethod`, suite time 304.494s. The original run abandoned `testParallelDaemonCommitStream` after 39 recorded tests. Thus the same suite-timeout class exit reproduced, while the particular method reached before the 300s cutoff differed.
  - parent exited 0 with 55 tests / 0 failures / 0 errors / 0 skipped, suite time 82.83s.
  - r8 exited 1 with 55 tests / 1 failure / 0 errors / 0 skipped, suite time 82.916s. `testParallelCommitStream` failed at 0.776s with `non ok status: 404` from `/solr/parallelDestinationCollection_shard1_replica_n1/update?...`, a different failure from the original r6 timeout.
  - SSL false/clientAuth false for all three.

## Procedure notes and limits

- `original/` is a read-only extraction from evidence commit `022726a2fea83dd0823d06add0063fe1769ee404` and r6 report commit `20951ffe15345b72c629501fbad44864f11bc26b`; it was reviewed before the new runs.
- The first gate process was killed by the operator's one-hour background-command timeout after leg 15 had completed and been archived. The claim was renewed and `/workspace/tools/resume-r13-other-failures.sh` ran only the unrun legs 16-19 with the same exact commands and environment. No completed leg was rerun, and no test leg was silently retried. Both `gate-driver.log` and `resume-driver.log` are included.
- Heartbeat pushes for leg7 and leg8 returned rc=1 at 18:20:11Z and 18:30:09Z while the separate five-minute loop heartbeat succeeded at 18:20:17Z and 18:29:54Z; all other leg/resume/complete heartbeat pushes returned rc=0. See `heartbeat.log`.
- Each test leg captured full console stdout/stderr, exit code, timing, fresh XML and OUTPUT files (when the producer wrote one), source-file list, observation lines and git snapshot immediately after the invocation.
- Leg 19 confirmed all three checkouts still clean with no tracked diffs.
- Limits: one class-level run per head per class on a quiet host with serialized Gradle is not the original full-check load, where task concurrency and test population differed. The parent/r8 `StreamDecoratorTest` XML records 55 tests while the original aborted XML recorded 39 and the r6 abort recorded 15; counts after an abort reflect what had been recorded before the timeout. A reproduced assertion or suite timeout across three heads does not by itself prove causality, flakiness, or regression status, and the r8 404 does not establish the cause of the original r6 timeout. This is a diagnostic, not a PR gate or promotion decision. No root build, UI, Antora, Windows build, upstream write, public message, or source edit was performed.
