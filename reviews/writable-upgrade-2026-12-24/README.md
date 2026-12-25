# One writable collection upgrade under load

**Round 6 · 25 December 2026** · [Delivery plan](upgrade-coordinator-roadmap.md#round-6-delivery-plan) · [Wishlist priorities](wishlist.md#round-6-priorities) · [Verification and handoff](upgrade-coordinator-roadmap.md#verification-and-handoff)

| Order | Assignment | Evidence needed before advancing |
| --- | --- | --- |
| 1 | [6A+ · Reconcile correctness](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-r6a-plus-20261225.json) | Both command modes, real backup, last hard commit and safe version checks |
| 2 | [6B · Demonstrate reconnect](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-r6b-reconnect-20261225.json) | Lost reply during writes and searches, same ID, validation and cleanup outcomes |
| 3 | [6C · Refactor the coordinator](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-r6c-refactor-20261225.json) | One lifecycle and unchanged behavior under the 6B cases |
| 4 | [6D · Verify the operator contract](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-r6d-contract-20261225.json) | HTTP and generated SolrJ agree, with a recovery example and a recorded U7 decision |

Start at [`1541ef603bd6`](https://github.com/nick-boss-tech/solr/commit/1541ef603bd674db4f05dedb3732964ba0681b41), the [paused test-only integration](https://github.com/nick-boss-tech/solr/blob/aaf0f2695d32fd84223030e90ede5de8d441cf86/records/report/writable-upgrade-r6b-demo-20261225.json). Its Java changes await Linux proof. Each subsequent job uses the verified output of the preceding one. Check the [live board](https://github.com/nick-boss-tech/solr/tree/coordination-v3/records) for claims and receipts. An open assignment alone does not satisfy a dependency.

[The direct Linux run](replication-repair-direct-run-20261224.md) covered [`965936546552`](https://github.com/nick-boss-tech/solr/commit/965936546552807daf7c77c35965705aa3586b3e). The [Round 5 report](round-five-and-create-20261224.md) separates target-version evidence from the unmet wrapper same-batch criterion. The [offline witness contract](round-six/README.md) contains synthetic checks only. U7 implementation and shared TEST remain on hold.

## Earlier work and evidence

The previous Round 6 jobs have been released. See the reports for the [status reader](https://github.com/nick-boss-tech/solr/blob/aaf0f2695d32fd84223030e90ede5de8d441cf86/records/report/writable-upgrade-r6a-status-20261225.json), [search traffic](https://github.com/nick-boss-tech/solr/blob/aaf0f2695d32fd84223030e90ede5de8d441cf86/records/report/writable-upgrade-r6a-traffic-20261225.json), [offline checker](https://github.com/nick-boss-tech/solr/blob/aaf0f2695d32fd84223030e90ede5de8d441cf86/records/report/writable-upgrade-r6a-witness-20261225.json) and [checker corrections](https://github.com/nick-boss-tech/solr/blob/aaf0f2695d32fd84223030e90ede5de8d441cf86/records/report/writable-upgrade-r6a-witness-guards-20261225.json).

**Historical [next Linux build and test](next-build-20261224.md)** · The earlier three-branch integration was [`ab845ae43d8f`](https://github.com/nick-boss-tech/solr/commit/ab845ae43d8f031808a49fe5e1956036b2f4c9f8); it is not the current candidate.

**[Handoff after the Cloud rehearsal](handoff-after-cloud-rehearsal.md)** · [Coordinator roadmap](upgrade-coordinator-roadmap.md) · [API inventory](v2-coordination-inventory.csv)

**Both disposable runs completed.** On [candidate `3ba93ef8d870`](upgrade-rc3-20261224/README.md), the [two-node rehearsal](disposable-cloud-rehearsal-20261224.md) showed convergence on both replicas after V2. Whether an acknowledged write overlapped a rewrite batch remains unknown. The large TEST trial and promotion remain pending.

**Workload and planning** · [Stress rehearsal and limits](workload-rehearsal.md) · [PR sequence and dependencies](pr-sequence.md) · [Original V2 packaging evidence](../writable-upgrade-v2-slim-shell-20261224.md)

**Original V2 adapter** · [Build handoff and exact Linux gates](v2-handoff.md) · [SolrJ retry design and migration tracker](v2-command-contract.md) · [V2 source inventory](v2-source-index.md)

**Start with the [project wish list](wishlist.md) and [shell acceptance checks](shell-acceptance.md).** The [readiness review](../writable-upgrade-test-readiness-20261224.md) ended with a partial handoff. The [workload integration assignment](https://github.com/nick-boss-tech/solr/blob/082451f7379d2fe945a5e03395fb46c53ea35067/records/assignment/writable-upgrade-workload-integration-20261224.json) follows it and is outside the original six-job status view. Use `research\scratch\run-v3-board.ps1 show writable-upgrade-workload-integration-20261224` for its current record.

24 December 2026 · [Scope and evidence map](../writable-upgrade-solrj-retry-scope-map-2026-12-24.md) · [SolrJ evidence index](../solrj-retry-index.md) · [Workspace roles](../workspace-guidance-2026-12-24/README.md)

The target is one collection request with a trackable outcome while writers and readers continue working. The operator should be able to distinguish an accepted job, measurable progress, successful convergence and a stopped or uncertain job without manually running per-core commands. A missing status after submission leaves the outcome unknown. Check the original task and replica state before any new submission.

The [two-replica design review](design-check.md) covers read steering, write acknowledgements, hot documents and recovery after a lost reply. The [Linux traffic gate passed](https://github.com/nick-boss-tech/solr/blob/0721fb473e9cebc6892776db8d42e2c72252627f/records/receipt/writable-upgrade-solrj-traffic-linux-r1-20261224-receipt.json) on both seeds. Its per-replica checks run after the final commit. The serving replica for each foreground lookup remains unknown.

The [buffering and replay design](buffer-design.md) assumes stale searches are acceptable during maintenance and acknowledged writes must survive loss of either data host. The [measurement plan and offline models](buffer-experiments.md) cover TLOG reuse, crash boundaries and how to find the first rate that violates the write, disk or freshness budget. The numerical limits are illustrative.

## Original assignments and responsibilities

[Board snapshot](https://github.com/nick-boss-tech/solr/tree/013871a15fe60010d16e5c5cc8c546afb0612463) at dispatch. Both gates and all three follow-ups were open with no claims at this snapshot. Workers claim their own job. A posted gate does not show whether a watcher is running.

The [phone agent claim](https://github.com/nick-boss-tech/solr/blob/faa43fb72056738d2c2f68523820579a71306087/records/claim/writable-upgrade-solrj-traffic-linux-r1-20261224.json) and [heartbeat](https://github.com/nick-boss-tech/solr/blob/faa43fb72056738d2c2f68523820579a71306087/records/heartbeat/writable-upgrade-solrj-traffic-linux-r1-20261224.json) subsequently recorded the start of the focused traffic test. The distribution gate was still open then. Use the status view below for later results.

| Work | Lane and dependencies | Output |
| --- | --- | --- |
| [SolrJ traffic](https://github.com/nick-boss-tech/solr/blob/013871a15fe60010d16e5c5cc8c546afb0612463/records/assignment/writable-upgrade-solrj-traffic-linux-r1-20261224.json) · [gate](https://github.com/nick-boss-tech/solr/blob/013871a15fe60010d16e5c5cc8c546afb0612463/records/gate/writable-upgrade-solrj-traffic-linux-r1-20261224.json) | Linux pool or phone gate worker, JDK 21, isolated checkout | Two seeds, fresh XML per run, two suites on the second seed and core formatting. Investigate the first failing assertion or setup error before any rerun. |
| [Distribution](https://github.com/nick-boss-tech/solr/blob/013871a15fe60010d16e5c5cc8c546afb0612463/records/assignment/writable-upgrade-distribution-linux-r1-20261224.json) · [gate](https://github.com/nick-boss-tech/solr/blob/013871a15fe60010d16e5c5cc8c546afb0612463/records/gate/writable-upgrade-distribution-linux-r1-20261224.json) | Linux gate worker with disk space and UI build tools. Independent of the traffic job. | Full package, archive verification, checksum, version and approved retrieval route. The [previous package](../2026-12-14-index-upgrade-windows-package.md) illustrates why successful packaging alone can leave TEST blocked. |
| [TEST preparation](https://github.com/nick-boss-tech/solr/blob/013871a15fe60010d16e5c5cc8c546afb0612463/records/assignment/writable-upgrade-test-readiness-20261224.json) | Windows operator with authorized SecureCRT lanes. Read-only discovery and private workload preparation can start immediately. | Fresh baseline and lane checks, bounded stress plan and private execution handoff. Live execution depends on the matching package, traffic result, isolation and the operation runbook. |
| [Slow and blocked receivers](https://github.com/nick-boss-tech/solr/blob/013871a15fe60010d16e5c5cc8c546afb0612463/records/assignment/writable-upgrade-stream-controls-dev-20261224.json) | Windows development on two isolated branches. Compare the policy parent and bounded-batch candidate. | Matched real forwarding fixtures with independent timeout evidence, then executable Linux gates. This replaces the [withdrawn investigation](https://github.com/nick-boss-tech/solr/blob/013871a15fe60010d16e5c5cc8c546afb0612463/records/release/index-upgrade-batch-stream-control-linux-20261223.json). |
| [V2 call](https://github.com/nick-boss-tech/solr/blob/013871a15fe60010d16e5c5cc8c546afb0612463/records/assignment/writable-upgrade-v2-command-dev-20261224.json) | Windows development on an isolated fork branch. Recheck the [upstream draft](https://github.com/apache/solr/pull/5406) and existing API routes. | One trigger using the existing coordinator, status handling, validation, permissions, tests and an example. Gate the new head separately. |

The [development assignment](https://github.com/nick-boss-tech/solr/blob/013871a15fe60010d16e5c5cc8c546afb0612463/records/assignment/writable-upgrade-solrj-workload-dev-20261224.json) produced [the workload](https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/test/org/apache/solr/handler/admin/UpgradeCoreIndexCloudTest.java#L454). Its only source change is a test. It exercises the experimental Solr 10 fork's existing asynchronous Collections API and its own SolrJ version. It includes neither a new V2 route nor the separate integrated retry patch. The [older online transition gate](https://github.com/nick-boss-tech/solr/blob/013871a15fe60010d16e5c5cc8c546afb0612463/records/gate/review-online-index-upgrade-linux-r1.json) uses a different source and release binaries. The [external forwarding investigation](https://github.com/nick-boss-tech/solr/blob/013871a15fe60010d16e5c5cc8c546afb0612463/records/assignment/solrj-retry-forwarding-effects-linux-20261220.json) remains separate.

The test marks segment metadata old on two NRT replicas and uses the default batch size. A foreground SolrJ client sends a counter add, delete, replacement, 24 increments and 24 lookups while the job is in progress. The first and fourth batch boundaries coordinate the clients so the job cannot simply finish before the traffic. The assertions cover task completion, multiple batches, both original merge policies, segment eligibility, every expected ID and numeric field, and matching replica versions. This is a bounded overlap test. Scheduling can vary within that window. A final counter cannot distinguish offsetting missed and duplicate effects. Real historical formats, uninterrupted throughput, disconnects, recovery, server restarts and blocked-stream detection remain separate questions.

## TEST workload and completion criteria

1. **Establish the baseline.** Use only a disposable TEST restore with genuine older segments. Verify the lane, runtime root, host, path, authenticated wrapper, build checksum on each node, topology, tasks, original policies and a usable rollback point. The [previous run](../index-upgrade-recovery-overlap-result-2026-12-16.md) ended partially upgraded even though both replicas returned ACTIVE. Never reuse that state as a clean baseline. Keep host details, plans, logs, dumps and data private.
2. **Measure ordinary load.** Revalidate the [five-writer fixture](../index-upgrade-recovery-overlap-workload-r2-2026-12-16.md) and its transport before reuse. Record an equal-load window without upgrade, then comparable during and after windows. The historical ceiling was five workers at most once per second each, 4,800 attempts or 18 minutes, whichever came first. Include any extra writer inside the approved budget. Keep the independent query observer running. Record successful, failed and timed-out calls, latency percentiles, longest gap between successful probes and samples per window. Agree the acceptable latency change with the team before calling a performance result acceptable.
3. **Submit once.** Keep a private operation ledger with intent, ID, expected version or effect, timestamps, response, achieved replication factor when present, conflict, timeout and unknown outcome. A client that retries needs per-attempt observations. Use a marked update and an increment with a known initial value. Keep the original recovery marker frozen after overlap. Distinguish direct HTTP workload results from runs with the specific SolrJ client. Verify reads and acknowledged writes bracketed by valid task observations. Report no observed recovery separately from observed recovery with successful writes.
4. **Stop safely.** Stop new writes on an unknown outcome, stale observer, topology surprise, fatal error, resource guard or deadline. Preserve the first cause and independently inspect the task. Stopping load does not cancel the upgrade. Do not infer failure from an expired task ID or repeat a non-idempotent write to find out what happened.
5. **Reconcile each replica.** Report collection and core results, direct values, versions, deleted IDs, discrepancies, old segments, policy ownership and restoration. Report availability, correctness and upgrade completion separately. A completed task with wrong markers fails correctness. A healthy query with an old segment left fails convergence. A run with no verified workload overlap is inconclusive. Keep the sanitized TEST report distinct from Linux receipts.

## What the open PRs contribute

This is an adjacency scan of the open PR list. The links identify the revisions inspected on 24 December. The first four rows draw on diffs. The last two use PR descriptions and file lists to identify possible controls. No proposal here assumes these changes are merged or deployed on TEST.

| Open work | Connection to the workload | Evidence boundary |
| --- | --- | --- |
| [PR 5526](https://github.com/apache/solr/pull/5526) · [f2b61b6d2](https://github.com/apache/solr/commit/f2b61b6d219073a8a1c96a92a22bd28645a37b8f) | Retain the last error and capture thread state on timeout. The description mentions a timer. In the [actual shell function](https://github.com/apache/solr/blob/f2b61b6d219073a8a1c96a92a22bd28645a37b8f/solr/bin/solr#L529-L546) the status command returns before the dump runs. The [background subshell](https://github.com/apache/solr/blob/f2b61b6d219073a8a1c96a92a22bd28645a37b8f/solr/bin/solr#L1428-L1436) wraps the whole wait. | Startup diagnostics alone cannot observe a blocked update. Give a separate observer a bounded deadline and its own execution capacity. Record process identity, capture time, exit and fresh output for that attempt. Keep dumps private. |
| [PR 5540](https://github.com/apache/solr/pull/5540) · [1ecf1d046](https://github.com/apache/solr/commit/1ecf1d0469b6dba9e25ffad0bc5ed7d51a310634) and [PR 5546](https://github.com/apache/solr/pull/5546) · [a2f655f2a](https://github.com/apache/solr/commit/a2f655f2a4198a9fbe9fe1c1d0d0fdf87718fa49) | Distinguish retained older transaction logs from the proposed current log size. These can contextualize storage pressure after checking availability on the running binary. | Neither gauge identifies a stream, replication backlog for a particular write, or a durable effect. |
| [PR 5543](https://github.com/apache/solr/pull/5543) · [0128545ee](https://github.com/apache/solr/commit/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab) | The proxy disconnect at Jetty request commit provides a timing control for external LB traffic. The add case is marked `@AwaitsFix`. | A local commit callback cannot establish server application. Compare refusal and dropped replies after a known effect. Neither simulates a follower making slow progress. |
| [PR 5513](https://github.com/apache/solr/pull/5513) · [60b392604](https://github.com/apache/solr/commit/60b392604da6339d9557e38813d5a99846e5312e) | Vary query shape, concurrent clients and search threads independently of the upgrade workload. | A search executor limit applies to query fan-out. Avoid attributing query contention to update streaming without matched load. |
| [PR 5476](https://github.com/apache/solr/pull/5476) · [24c756f97](https://github.com/apache/solr/commit/24c756f97d7970b11eacc6b7b6a7fd197964c877) and [PR 5474](https://github.com/apache/solr/pull/5474) · [92d529f7b](https://github.com/apache/solr/commit/92d529f7ba16ee9d3ad3ef5cd2edb0fb43f85cc7) | Preserve the cause of failed recovery preparation and check TLOG replication after failed leadership changes. | These are additional failure cases outside the two-NRT traffic check. |
| [PR 5297](https://github.com/apache/solr/pull/5297) · [1ae960f9b](https://github.com/apache/solr/commit/1ae960f9b7f6ca3548c17069cb04c26e20c38051), [PR 5322](https://github.com/apache/solr/pull/5322) · [444b25c9a](https://github.com/apache/solr/commit/444b25c9ad9f649a5e8c74d1e3a7e8bfa750a9ac) and [PR 5527](https://github.com/apache/solr/pull/5527) · [540853603](https://github.com/apache/solr/commit/540853603eb267c8e274b4e547a34b6165d3333e) | Count LB attempts separately from Cloud attempts. Record connection configuration and topology. External ZooKeeper loss is a separate control. | Changing connection lifetime or topology while testing batch size would make the cause ambiguous. |

The [trace investigation](../index-upgrade-adjacent-code-survey-2026-12-16.md) connected receiver reads and sender errors to one operation. One operation can contain several streams. For the paired controls, join operation ID, shard, batch, destination, attempt and stream on both ends. Record sender queue depth and completions, receiver byte progress, leader effects and replica results separately. A receiver still reading with no completed response differs from a receiver that stopped reading. If the stream identities cannot be matched, record the observation as inconclusive. Keep unique IDs in bounded diagnostic records to avoid unbounded metric label cardinality.

## Original six jobs and gate handoffs

Run `research\scratch\run-v3-board.ps1 census` for the board-wide queue. From the Windows workspace root, run [status.ps1](status.ps1) in this archive checkout for just the six jobs here. It verifies the local board script against the live v3 blob, calls the existing wrapper's `show` for each job and returns PowerShell objects with record links, prerequisites, tags, lease, command count and verdict. If the board changes mid-read, refresh. A past claim owner can remain visible after release. The view cannot verify a running process or activate a watcher. A stalled lease requires execution checks before reassignment.

```powershell
.\wt\upgrade-lanes-map\reviews\writable-upgrade-2026-12-24\status.ps1
```

```text
Gate handoff: writable-upgrade-solrj-traffic-linux-r1-20261224
  assignment: records/assignment/writable-upgrade-solrj-traffic-linux-r1-20261224.json
  gate record: records/gate/writable-upgrade-solrj-traffic-linux-r1-20261224.json
  claim path: records/claim/writable-upgrade-solrj-traffic-linux-r1-20261224.json
  source: nick-boss-tech/solr branch writable-upgrade-solrj-workload
  head: 035261ea7cfd76e863695aa5131bfe60d5eeba78
  base: 526d6254779b47fe3d7beaea7c653d64a26163c4
  receipt path: records/receipt/writable-upgrade-solrj-traffic-linux-r1-20261224-receipt.json
```

```text
Gate handoff: writable-upgrade-distribution-linux-r1-20261224
  assignment: records/assignment/writable-upgrade-distribution-linux-r1-20261224.json
  gate record: records/gate/writable-upgrade-distribution-linux-r1-20261224.json
  claim path: records/claim/writable-upgrade-distribution-linux-r1-20261224.json
  source: nick-boss-tech/solr branch writable-upgrade-solrj-workload
  head: 035261ea7cfd76e863695aa5131bfe60d5eeba78
  base: 526d6254779b47fe3d7beaea7c653d64a26163c4
  receipt path: records/receipt/writable-upgrade-distribution-linux-r1-20261224-receipt.json
```
