# Specular Solr case work — rung-1 verification and next-step decisions

**Prepared:** 22 December 2026 by vm2
**Source snapshot:** main `498a09aea97aac86c2cc7ac114113b946d249942` (local git objects; working tree has no source checkout)
**Decision ladder:** `/workspace/solr/material/decision-ladder.md`, IN FORCE (approved 2026-10-18T21:15:06ZZ)
**Scope:** read-only code/history/ticket review. No build, test queue, agent run, source edit, upstream post or production action was performed.

## 1. SOLR-18663 — decision: keep as selected pilot target; do not duplicate the open fix

### Rung 1 (code and history)

The unguarded state transition is present on the source snapshot:

- `RecoveryStrategy.doSyncOrReplicateRecovery()` calls `ulog.bufferUpdates()` inside the retry loop at `solr/core/src/java/org/apache/solr/cloud/RecoveryStrategy.java:631`, then has early `break`/`return` exits when `isClosed()` (lines 612-614, 650-652, 657-659, 712-714, 723-725, 730-732) and a leader branch that returns without replay (lines 621-627).
- `UpdateLog.bufferUpdates()` sets `state = State.BUFFERING` at `solr/core/src/java/org/apache/solr/update/UpdateLog.java:2004`. It accepts a repeat call while already `BUFFERING` (line 1990) and drops the previous buffer tlog first (lines 1995-1996).
- `UpdateLog.preCommit()` returns without rolling the transaction log whenever state is not `ACTIVE` and the commit is not a replay (`UpdateLog.java:1053-1059`). This comment block dates to `9fed484fb108e` (2012-01-25).
- `UpdateLog.dropBufferedUpdates()` (`UpdateLog.java:2011-2026`) returns only `BUFFERING` to `ACTIVE` and drops the buffer tlog. A repository-wide search at the snapshot finds no production caller: only `solr/core/src/test/org/apache/solr/search/TestRecovery.java:956,992,1054` call it.
- `DefaultSolrCoreState.cancelRecovery()` only calls `RecoveryStrategy.close()` (`solr/core/src/java/org/apache/solr/update/DefaultSolrCoreState.java:379-386`); `RecoveryStrategy.close()` sets `close = true` and cancels the prep-recovery request (`RecoveryStrategy.java:190-193`) without touching the update-log state.
- A fresh `doRecovery()` starts with `cancelRecovery()` then creates a new strategy (`DefaultSolrCoreState.java:322-342`), and the next loop calls `bufferUpdates()` again, which replaces an old buffer. That covers the in-progress retry explanation: a retry has an owner and clears the prior buffer. A recovery cancelled because the replica is becoming leader is not naturally followed by a new recovery for NRT replicas; `ShardLeaderElectionContext.runLeaderProcess()` cancels recovery at `solr/core/src/java/org/apache/solr/cloud/ShardLeaderElectionContext.java:203-204`, calls `syncStrategy.sync(...)`, and only for TLOG pairs a successful replacement leader with `recoverFromCurrentLog()` (lines 256-268).
- The TLOG path has an explicit `copyOverBufferingUpdates()` (`UpdateLog.java:1484-1501`) that sets `ACTIVE`, and `applyBufferedUpdates()`/`LogReplayer` set `ACTIVE` on the normal NRT completion path (`UpdateLog.java:2049-2060, 2151`). This is the asymmetry visible in the code and consistent with the issue's report.

History does not show the finished-state clearing intent being implemented for cancelled/abandoned recovery: the state enum and `dropBufferedUpdates()` date to the original SolrCloud merge `9fed484fb108e`; `ab316bbc91c2` (SOLR-9922, 2018-06-04) introduced `BUFFERING` re-entry plus buffer-tlog cleanup and `dropBufferTlog()`, and `07a9b5d1b0eb` (SOLR-14474, 2020) added the leader-election cancellation call. Rung 1 therefore establishes the reachable code path and the absence of a production release call; it does not by itself prove runtime reproduction.

### Rung 3 (stated intent)

Ticket SOLR-18663 and open PR 5359 describe exactly this expected behavior: an incomplete recovery attempt that buffered updates must return the update log to `ACTIVE`, so subsequent hard commits roll the tlog. The PR description also states two guards that must not be regressed: do not drop a buffer owned by MIGRATE/split (SOLR-18601), and do not drop during shutdown because `UpdateLog.close()` uses the buffer tlog as the "previous recovery did not complete" marker. The issue and PR are public; this note records them as guided material.

### Decision (rung 4)

Keep SOLR-18663 as the selected Specular target, but do not independently implement or post a competing fix: open PR 5359 already contains the correction and regression tests, and the issue explicitly records the same production symptom. No source change, PR comment or Jira update is made here. The blind guidance brief remains valid; PR 5359's diff/test and the two guard details stay out of blind input and belong only in guided comparison material. A runtime reproduction remains a future pilot/manual step, not a claim made by this note.

## 2. SOLR-18690 — rung 1 shows the regression commit; decision: keep as backup, defer correction to open PR 5474

### Rung 1 (code and history)

- Current `ShardLeaderElectionContext.rejoinLeaderElection()` (`solr/core/src/java/org/apache/solr/cloud/ShardLeaderElectionContext.java:483-494`) calls `cancelElection()` and `leaderElector.joinElection(this, true)`; it does not call `doRecovery()` and does not restart replication.
- Commit `9878ad54b03c` (SOLR-18080, "Initiate Leader election for ShardTerms", 2026-03-24) removed the `doRecovery(cc, core.getCoreDescriptor())` call from `rejoinLeaderElection` and changed the log message from "going back into recovery" to "rejoining the election". The diff is a direct before/after pair: before `9878ad54b03c`, `rejoinLeaderElection` called `doRecovery()`, which restarts recovery/replication; after it, the method only rejoins the election.
- `runLeaderProcess()` stops replication for the leader attempt through `zkController.stopReplicationFromLeader` on the replacement leader path and calls `cancelRecovery()` at line 204; the TLOG replay path is lines 256-268. The new leader only requests recovery when term/PeerSync requires it (reported and consistent with the election code).

This is a clear regression at rung 1: the old behavior restarted recovery from `rejoinLeaderElection`; the SOLR-18080 change removed that call, matching the ticket's pre-10.1/10.1 version boundary.

### Rung 3 (stated intent)

Ticket SOLR-18690 is Blocker and describes stale reads, a growing tlog, and a potential write outage when a latent replica later wins leadership. Open PR 5474 (maintainer-authored) restores replication from the leader in `rejoinLeaderElection` for TLOG replicas before rejoining, leaving NRT unchanged; its test reports the follower stale at 30 seconds without the fix. Both are public and guided-only material.

### Decision (rung 4)

Keep SOLR-18690 as the severity backup. Its root cause is stronger at rung 1 than SOLR-18689, but the fix is already in an open maintainer PR 5474 and the case selection preferred 18663 for lower overlap/tractability. No new branch, correction or upstream message is created here.

## 3. SOLR-18689 — decision: defer; do not promote without a deterministic reproducer

Rung 1 static reading still finds the restore path participating in parallel across slice replicas (`RestoreCmd` existing-collection branch lines 96-106, shard requests 112-157/644; `InstallShardDataCmd` line 98 dispatching `RESTORECORE` to slice replicas). No history search produced a specific regression commit for this race, and no independent test or PR accompanies the report. Rung 1 leaves the two explanations open (intentional restore-state ordering versus a defect), so the ladder would require a rung-2 probe with a controlled completion order before classifying it. No such probe was run here. Keep it as a follow-up candidate only.

## 4. Resulting next steps

1. **Pilot prerequisite (blocked, unchanged):** live Specular agent readiness remains blocked by the missing Codex CLI (`codex` not on PATH; `gh` also absent) and an unverified supported login. The existing readiness runbook's required human setup must be completed before any live pilot.
2. **SOLR-18663:** use the existing guidance brief for the first bounded pilot once prerequisites exist; keep PR 5359 out of blind input; compare output against rung-1 line citations and the healthy control. If a manual proof is authorized later, the minimal probe should cover (a) cancelled recovery and (b) replica promoted to leader mid-recovery, then check `UpdateLog.getState()` and tlog id across hard commits; do not run this now under the read-only/no-build boundary.
3. **SOLR-18690:** hold as backup; no duplicate work while PR 5474 is open. If the pilot target needs to change, this case has a stronger rung-1 regression and should be re-selected with its own blind-safe brief.
4. **SOLR-18689:** keep as future work only after someone supplies a deterministic completion-order reproduction.

**Limits:** This note is a rung-1/rung-3 static verification and decision record. It does not claim a runtime reproduction, does not alter the earlier selection report/guidance, and does not authorize a source edit, build, test run, agent run, upstream post or production change.
