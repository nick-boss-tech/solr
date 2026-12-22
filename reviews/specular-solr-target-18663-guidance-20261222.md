# Specular guidance brief — SOLR-18663 recovery update-log state

**Target:** SOLR-18663 (research lead, not confirmed defect) · **Source checked:** main `498a09aea97aac86c2cc7ac114113b946d249942` · **Prepared:** 22 December 2026 by vm2
**Use:** one bounded, guided-or-blind pilot run; no builds, live agent run, paid analysis or upstream change is authorized by this brief.

## Boundary: keep blind input blind

- **Blind-safe input:** the target statement, code map, trace-field schema, healthy control and property question in the section below. Do not give the agent PR 5359, its diff, its test, the issue's proposed fix, or any text naming the expected patch.
- **Guided material:** Section “Guided comparison material” at the end is for the operator after the blind output is written. If the run is labeled guided, supply only the additional material explicitly chosen and record what was revealed.
- The issue and its open PR are public; the blind boundary is about what this pilot hands the tool, not a guarantee the tool cannot discover public material. Record any exposure.
- Do not copy fix or regression-test code into blind input. Do not edit Solr source or run Gradle/Solr tests inside an agent session.

## Blind-safe target statement

In SolrCloud, a replica recovery attempt can start buffering updates (`ulog.bufferUpdates()`) and then end without replaying them — for example because the core closes, the recovery thread is interrupted, retries are exhausted, or leadership changes while recovery is in progress. Observe the update-log state after that early exit and across subsequent hard commits. Ask whether the implementation can leave an abandoned buffering state that blocks normal transaction-log rollover, and whether any healthy-path invariant is broken. Treat a model/property violation as a lead only; confirm it against unchanged production code and a minimal real-code scenario before calling it a defect.

### Code map

- `solr/core/src/java/org/apache/solr/cloud/RecoveryStrategy.java`: `doSyncOrReplicateRecovery()` loop (around lines 608-631) calls `ulog.bufferUpdates()`; trace its success and every exit path (closed, interrupted, retry exhaustion, leadership changed/finished).
- `solr/core/src/java/org/apache/solr/update/UpdateLog.java`: `State` enum (`REPLAYING`, `BUFFERING`, `APPLYING_BUFFERED`, `ACTIVE`); `bufferUpdates()` (around line 1982); `dropBufferedUpdates()` (around line 2011); `preCommit(CommitUpdateCommand)` early return when state is not `ACTIVE` (around lines 1047-1059). Identify who sets `ACTIVE` and which callers release a buffer.
- `solr/core/src/java/org/apache/solr/cloud/ShardLeaderElectionContext.java`: `cancelRecovery()`/`cancelElection()`/`rejoinLeaderElection()` (around lines 89-97, 204, 327, 483-494) as leadership-change triggers; consider whether cancellation and recovery exit are atomic.
- Trace any production caller that can abandon a buffer (for example shutdown or retry paths, migrate/split-shard ownership) so a proposed invariant does not overreach.

### Trace event schema to map from code

Record only observable or instrumented fields; do not fabricate internal state. Suggested per-event fields:

- timestamp, node, core, collection, shard, replica type, replica role/leader flag;
- recovery attempt id, entry/exit reason, thread interruption/closed signal, leadership-change/cancel event;
- update-log state before/after each transition (`REPLAYING`/`BUFFERING`/`APPLYING_BUFFERED`/`ACTIVE`);
- buffer ownership/lifecycle events (`bufferUpdates`, replay/apply/drop), buffered-log identifiers or count if observable;
- hard-commit event with flags, commit id and transaction-log id before/after; tlog size/rollover.

Map each code branch to an event or explicitly mark it unobserved. Keep transition labels consistent across healthy and failing traces.

### Healthy case and independent replay

- **Healthy trace:** recovery starts, buffers, replays/applies successfully, returns the update log to `ACTIVE`; subsequent hard commits roll the transaction log and no abandoned buffer remains.
- **Contrast trace:** recovery begins buffering, then exits early via a listed branch; check whether state remains `BUFFERING`, whether commits take the non-active early return, and whether a later recovery/restart is the only release.
- **Property question:** outside an active recovery/replay/apply window, an abandoned recovery must not leave the update log permanently unable to perform normal commit rollover; any retained buffer must be owned by a live retry/recovery that will release it. Also check that a healthy recovery does not drop a buffer still needed by its replay.
- Replay the observed event sequence independently through a small state machine/property (or the chosen TLC model) with nondeterministic early-exit timing; compare model-reported violations with the captured trace and then with the unmodified code path. Record disagreement among model, property, and trace explicitly instead of choosing one silently.

## Guided comparison material — do not include in blind input

After blind artifacts are recorded, the operator may compare them with public [SOLR-18663](https://issues.apache.org/jira/browse/SOLR-18663) and open [PR 5359](https://github.com/apache/solr/pull/5359), which reports a regression test for a promoted leader remaining `BUFFERING` with a frozen tlog id across hard commits. This is existing overlap, not independent confirmation by this pilot. Do not paste the PR diff or test into a blind prompt; if a guided run is intentionally supplied this material, label it guided and list exactly what was revealed.

## Output to record

1. Blind/guided label, exact inputs supplied, and confirmed isolation from fix/test material.
2. Code-to-event map and captured healthy/contrast traces (sanitized; no credentials, private paths or raw profiles).
3. Independent replay/property result, disagreements, and confidence.
4. Minimal real-code reproduction plan or observed result on unchanged code; if not run, say so.
5. Gaps and stop conditions: stop on missing prerequisites, missing login, cost/concurrency concern, source-edit request, or an unbounded run. Use the bounded single-target plan and timeout/cost controls in `reviews/specular-agent-readiness-20261222.md`.
