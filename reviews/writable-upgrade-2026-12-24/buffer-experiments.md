# Where does a buffered upgrade stop keeping up?

24 December 2026 · [Design and write contract](buffer-design.md) · [Solr source][head] · [Example results](capacity-example.csv)

**The safety threshold is zero lost acknowledged effects. The throughput threshold depends on the slowest shard.** The two Python files here are offline models. No Solr cluster, actual disk, network, clock, ZooKeeper implementation or failure injection is involved. The earlier [Linux test][test] exercises two NRT replicas and the existing Collections command. It has no protected journal implementation to benchmark.

## What we know from the earlier run

The [16 December TEST record](../index-upgrade-recovery-overlap-result-2026-12-16.md) observed 2,471 acknowledgements over approximately 551 seconds, about 4.48/s across that run. The test stopped on a combined log guard. Five final markers survived recovery. The upgrade failed. This was an older build with a bounded writer and two NRT copies. It measured neither saturation nor buffered replay capacity.

If those 2,471 writes had accumulated behind a frozen snapshot, and if arrivals continued at 2,471/551 per second while replay sustained **10/s** on the same shard, draining would take another **448 seconds**. The 10/s rate is hypothetical. The earlier 551 seconds is a workload window, not a successful upgrade duration. Replay needs to exceed twice the arrival rate (about **8.97/s**) to drain in less than another 551 seconds at that average arrival rate. Measure peak bursts and the busiest shard before sizing.

## Capacity model

Let λ be committed application operations per second on one shard. Count logical items, not HTTP requests. Let μ be total operations applied and checkpointed per second at the slower copy **under concurrent intake**, with the intended commit, search, merge, replication and validation load. If measuring shrinkage of the queue, that slope is already net of arrivals. Let T be seconds with no replay while still accepting writes. For a conservative projection include fixed replay stalls in T. Assume an initially empty queue, constant rates and one accepted operation per record.

| Quantity | Estimate | Interpretation |
| --- | --- | --- |
| Queue when replay begins | λ × T | Accepted effects still absent from the new index. |
| Drain time D | λ × T / (μ − λ) | Finite only when μ > λ. At μ = λ the backlog stays constant. |
| Frozen window W | T + D | Budget final admission fence and routing delay separately. |
| Pinned bytes on each copy | b × λ × W | b includes resolved documents and record overhead. Keep every entry until verification. Two independent copies cost twice this much in aggregate. |
| Time to consume journal budget | H / (b × λ) | H is the smaller remaining per-copy allocation **after** reserving both index generations, merges, metadata, receipt retention, other shards and emergency recovery space. |
| Maximum rate for a window S | μ × (1 − T / S) | If S ≤ T there is no room for positive continued intake and catch-up within S. |
| Maximum rate for journal space | μ × K / (μ × T + K), with K = H / b | This applies to full retention until cutover. A falling pending count can coincide with a growing file. |

A safe operating point must also stay under the measured two-copy durable admission rate at the chosen tail latency, the hot-key processing limit and any shared node limits. Use the lowest limit with headroom. For a shared disk, sum concurrent shard demands. If validation continues accepting writes, include that time and its replay rate. Budget any post-cutover writes retained on the same storage separately. Fixed rates cannot capture stalls, payload variance, throttling, skew or simultaneous catch-up. During a run, sample per interval and track `Q_next = max(0, Q + accepted − applied)` from continuous positions. Track retained bytes independently.

### Illustrative sweep

Assume a 600-second pause, 1,000 operations/s replay, 1,500/s durable intake, 4 KiB per resolved record, 8 GiB per copy and 30 minutes for pause plus drain. These are illustrative inputs, not service objectives or TEST measurements.

| Arrivals/s | Queue at resume | Drain | Frozen window | Required per copy | First issue |
| ---: | ---: | ---: | ---: | ---: | --- |
| 250 | 150,000 | 3m 20s | 13m 20s | 0.76 GiB | Inside example limits |
| 500 | 300,000 | 10m | 20m | 2.29 GiB | Inside |
| 650 | 390,000 | 18m 34s | 28m 34s | 4.25 GiB | Little time margin |
| 750 | 450,000 | 30m | 40m | 6.87 GiB | Age |
| 800 | 480,000 | 40m | 50m | 9.16 GiB | Age, then space |
| 1,000 | 600,000 | Never | Unbounded | Unbounded | No net progress |

In this example the age limit binds at **666.67/s**, well below the **777.54/s** storage limit and **1,000/s** replay rate. A 900-second pause lowers the age limit to 500/s. Keeping the original pause but doubling record bytes lowers the storage limit to **636.05/s**. In particular a small wire increment may expand into a large resolved document. Record actual encoded bytes.

### Reproduce offline

Run from this review directory with Python 3 and no dependencies. The calculator writes CSV to standard output and equality limits to standard error.

```text
python buffer_capacity.py --check
python buffer_capacity.py
python buffer_capacity.py --replay 10 --pause 551 --rates 2471/551 5 7 9 10
python buffer_capacity.py --pause 900 --rates 500 650 750
python buffer_capacity.py --size 8192 --rates 500 650 750
python buffer_crash_model.py
```

* [Capacity model](buffer_capacity.py) checked zero net drain, overload, exact threshold arithmetic and 11 discrete one-second queue traces. [Default CSV](capacity-example.csv) shows demand assuming all offered writes are accepted. Beyond the admission rate the model leaves projections blank. Unbounded demand means the system must intervene before filling the disk.
* [Crash model](buffer_crash_model.py) exercised 20 schedules and 840 survivor checks, including repeated starting states. It permutes disk write order and checkpoint order with no checkpoint or one checkpoint at one of four positions. It reconstructs one key from either remaining disk before and after publishing, replying, checkpointing and trimming. It checks replacement, increment, deletion, recreation, receipts and mismatched reuse. Negative controls expose one-copy acceptance, premature truncation, version shadowing and stale conditional evaluation. The model **assumes** atomic authority decisions, complete durable records and an intact baseline. It does not prove distributed consensus, persistence, production semantics or real crash behavior.

## Measurement plan

Separate baseline evidence from evidence for a new protocol. No new execution assignment or live change is implied by this plan. The [TEST preparation assignment](https://github.com/nick-boss-tech/solr/blob/977b6d031ead4fe38a36cf07d44c69b37d4b8f12/records/assignment/writable-upgrade-test-readiness-20261224.json) owns private runbook and transport checks. Existing workload permissions and caps apply. The old five-writer fixture cannot be assumed to accept increments or saturation traffic. Use synthetic data and a separately isolated Linux environment for destructive failure tests and saturation. No production load.

### What the existing fork can establish

| Paired control | Observation to collect |
| --- | --- |
| Same restored older index, same data and query mix, two NRT vs two TLOG, each with and without upgrade | Confirm actual roles, recovery state and which cores rewrote documents. Compare leader CPU, sender and receiver progress, disk writes, transferred bytes, successful writes, `rf`, query age, stalls and remaining old segments. Keep topology distinct from client routing. The [two-TLOG unit test][testleader] is a starting point. |
| Ordinary hard commit vs successive upgrade commits on the TLOG leader | Capture timestamp, `commitCommandVer`, actual fetch, [listener decision][listener], number and bytes of [copied entries][carry] and promotion time. Observe before client cleanup commits. Check the [zero command version hypothesis](design-check.md#a-tlog-checkpoint-to-test) and separate intervening automatic commits. |
| Ordinary leader add vs cross-collection forwarded add, recovering follower vs active TLOG follower | In a disposable instrumented fixture inspect the file appended, lookup visibility, response, force call and subsequent restart. Pair [processor routing tests][testbuffer] and [PeerSync buffering][peer] with direct checks. Show which branch handled every marked operation. |
| Normal replay vs a deliberately failed record or final commit | Collect exception, failed flag, error count, returned status, actual effects and retained files. Reproduce or falsify the status gap. Include [in-place ancestry][testinc], [recovery overlap][testreplay] and [a frozen previous leader][testelection]. |

### Only a candidate implementation can establish these results

1. **Create an independent oracle.** Persist intent before send, unique operation and route, expected precondition, predecessor, normalized payload, every attempt, definitive response or unknown, accepted position and version. Observe application results outside the system under test. For controlled same-key concurrency use returned serialization order and validate every precondition against the prior state. Use unique inserts, replacement chains, deletes followed by recreation, repeated increments, competing exact versions and same-ID retries. Include duplicate IDs with different bodies and a timed-out split batch. Preserve every receipt, including overwritten effects. Compare a full field-level reference state and tombstones at checkpoints and after restart. A final count or counter can hide offsetting failures.
2. **Find the rate limits independently.** On matched data measure durable admission with two actual force operations and metadata publication. Repeat under rebuild and replay load. Measure μ by draining a known queue while arrivals continue. Derive it from applied position differences per second at the slower durable checkpoint. Include cold cache, hot keys, large payloads, ordinary distribution, simultaneous shards and slower disk or receiver. Record resource competition and actual group sizes.
3. **Locate the first violated limit.** In the isolated load environment, target 25%, 50%, 75%, 90%, 100% and 110% of measured replay capacity with open-loop arrivals and a bounded sender. Include a burst and a replay pause. Hold load through handover or a guard. Count refused, late and unsent work against offered demand. Repeat on fresh restores, bracket the first failure with smaller steps, and publish the last repeatable passing rate and first failing rate with run-to-run spread. Stop safely before hard disk or memory exhaustion. Use a deliberately small test quota to exercise the refusal path. Never remove safety guards to reach a rate.
4. **Exercise crash boundaries independently.** At each row below run the no-fault control and a fault with the same input. Run both data-host orientations. Keep a surviving manifest, client history and evidence outside the failed process. A process kill does not simulate loss of unforced filesystem buffers. Verify actual storage semantics separately.
5. **Prove recovery after the job.** Test both completion and rollback with writes arriving throughout. Restart each replica, promote each eligible copy, replay a previously acknowledged ID and compare the entire supported state. Verify recovery artifacts cannot be reclaimed early. Confirm one generation serves traffic, ownership is current, cleanup is correct and unsupported operations received explicit responses.

| Inject fault at | Required outcome |
| --- | --- |
| Baseline fence with in-flight ordinary request or stale route | Every request belongs to one path. No operation crosses the cut twice or disappears. |
| After one force, or both forces before manifest publication | No success. Quarantine ambiguous tails. Reconcile identity before retry. |
| After publication before reply | Both single-host survivors recover the same committed result. A retried increment changes the value once. |
| Ownership change or partition, delayed old owner resumes | Stale publication, truncation and routing are rejected. With only one durable destination no new two-copy acknowledgement is issued. |
| Same ID within a group, precondition collision, delete and retry | One ordered effect per accepted identity and correct conflicts. Reject conflicting ID reuse. |
| Corrupt or missing committed record, torn uncommitted tail, replay exception | Detect the boundary. Restore a damaged committed range from a verified peer or block. Discard only proven uncommitted bytes. No false completion. |
| Between index commit and checkpoint publication, or one replica behind | Recover from a verified generation and prefix. No skipped position or repeated raw side effect. |
| Cancellation, disk guard or stale observer | Stop risky work and conserve recovery space. Test recovery of all accepted writes without an upgraded index. |
| During cutover, after publication, during cleanup | Resolve one generation, reject stale traffic, retain deduplication and recover writes accepted on both sides of the boundary. |

### Evidence for every run

* **Safety** — committed and verified continuous positions per shard, gaps, duplicate effects, version conflicts, ledger mismatches, invalid accepts, stale owners, unresolved replies and replay errors. Any lost acknowledged effect, divergent survivor, duplicated effect or false completion fails immediately. Unreconciled unknowns preclude a pass.
* **Availability** — offered, attempted, accepted, refused and unknown operations per second, independent search probes per active copy and collection, time since visible generation, partial results, latency p50/p95/p99 with counts, and longest success gap. A protected refusal can pass safety while failing availability. Keep the observer independent of writers and record timeouts.
* **Recovery and cost** — contiguous replay rate, net queue change, oldest pending age, retained and reclaimable bytes per copy, time to reserve, group force and metadata latency, overlay and dedup memory, disk throughput, file replication progress, final fence duration, promotion time and cleanup time. Retain high-cardinality IDs in private traces. Use bounded phase and role labels for metrics.
* **Cross-check existing telemetry.** [UpdateLog metrics][metrics] are useful signals. During APPLYING_BUFFERED the gauge uses the normal tlog record count and recovery counters. [Replay counters][counter] can advance before durable commit. The [copy counter][carry] increments on entry to a copy operation. None is a verified journal position. The [distributed update notes][internal] explain where a successful response can coexist with degraded replication.

Publish separate verdicts for safety, admission availability, search availability, maximum staleness, recovery and upgrade convergence. The pass criteria for latency, staleness and degraded intake remain operator decisions. Until a candidate passes these controls, the calculated boundaries above are **planning estimates**.

[head]: https://github.com/nick-boss-tech/solr/tree/035261ea7cfd76e863695aa5131bfe60d5eeba78
[test]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/test/org/apache/solr/handler/admin/UpgradeCoreIndexCloudTest.java#L454-L555
[testleader]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/test/org/apache/solr/cloud/TestTlogReplica.java#L540-L606
[listener]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/cloud/ReplicateFromLeader.java#L93-L125
[carry]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L1554-L1576
[testbuffer]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/test/org/apache/solr/update/processor/DistributedUpdateProcessorTest.java#L65-L78
[peer]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/test/org/apache/solr/update/PeerSyncWithBufferUpdatesTest.java#L63
[testinc]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/test/org/apache/solr/update/UpdateLogTest.java#L68-L155
[testreplay]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/test/org/apache/solr/cloud/TestTlogReplayVsRecovery.java#L113
[testelection]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/test/org/apache/solr/cloud/TlogLeaderElectionFrozenLeaderTest.java#L55-L63
[metrics]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L632-L709
[counter]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L2367-L2392
[internal]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/dev-docs/distributed-update-internals.adoc#L79-L123
