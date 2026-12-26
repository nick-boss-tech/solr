# Environment and provenance

- Job: `solr-16398-core-recovery-linux-r15-20261226` (gate phase: core recovery rolling upgrade guidance, async failure regression and PRS consistency probe)
- Source repository/branch: nick-boss-tech/solr branch `solr-16398-core-recovery-readiness`
- Candidate head: `594fa6ccbde02e90101196c4771977cdd81f85d2` (parent `b8d3da277a38164dba5a077719e3293c24dcbd7f`, R12 ancestor `8a56f592a017786de3efc813d5baf1ac809fb345`)
- Base: `004522363321349776d0082f0573027d718d536b`
- Test seed: `16398DEC122026`
- Host id: `vm6`; OS Linux 6.1.189-236.400.amzn2023.aarch64.microvm aarch64; 4 CPUs
- JDK: Eclipse Adoptium OpenJDK 21.0.12.1+1 at `/workspace/jdk/jdk-21.0.12.1+1`
- Gradle: wrapper 9.7.0; `GRADLE_USER_HOME=/workspace/gradle-home`
- Host build lock: `/workspace/tools/.gradle-vm6.lock` taken with `flock -w 14400` around each leg command
- Checkouts (all detached, full history):
  - candidate `/workspace/worktrees/solr-16398-core-recovery-linux-r15-20261226` at `594fa6ccbde02e90101196c4771977cdd81f85d2`
  - R12 control `/workspace/worktrees/solr-16398-core-recovery-linux-r15-20261226-control` at `594fa6ccbde02e90101196c4771977cdd81f85d2` with only `PrepareCoreRecovery.java` and `RequestCoreRecovery.java` restored from `8a56f592a017786de3efc813d5baf1ac809fb345`
  - async mutation `/workspace/worktrees/solr-16398-core-recovery-linux-r15-20261226-async` at `594fa6ccbde02e90101196c4771977cdd81f85d2` with the one-line `GetNodeCommandStatus` FAILED-branch mutation
  - PRS probe `/workspace/worktrees/solr-16398-core-recovery-linux-r15-20261226-prs` at `594fa6ccbde02e90101196c4771977cdd81f85d2` with only the untracked reviewed probe test added
- Execution window: first leg start 2026-12-26T06:42:07Z; last leg end 2026-12-26T08:07:53Z
- Heartbeats: background loop posted a claim heartbeat every 240 seconds during execution (lease 25 minutes)
- Disk at completion: `/` 25 GB free (17% used), 3% inodes used
- Commands were run exactly as listed in the gate record, serially, one leg at a time; GNU sed was used. The first leg-1 attempt failed rc=127 because of a local runner path bug (Gradle never ran); that attempt log is retained under `logs/attempt-setup-leg01-runner-path-error.log` and leg 1 was then run from the unchanged candidate root and passed.
