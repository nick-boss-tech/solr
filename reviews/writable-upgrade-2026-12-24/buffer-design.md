# Writable upgrade with stale search and protected writes

24 December 2026 · [Scope and assignments](README.md) · [Earlier design review](design-check.md) · [Capacity and failure experiments](buffer-experiments.md) · [Fork under review][head]

**A stale search result is acceptable. Losing a write after acknowledging it is a failure.** With two replicas we can design for both while the two durable copies are healthy. With one copy unreachable, a system that requires two durable copies must wait or refuse new writes. Continuing durable intake through that outage requires another independent data store. A metadata voter alone cannot recover missing document bytes.

The smallest useful comparison is an ordinary pair of TLOG replicas under load versus a design that deliberately stops foreground indexing. TLOG alone may remove enough follower work to avoid the observed bottleneck. It leaves the leader indexing, relies on ordinary Solr acknowledgement rules and does not supply a durable queue across both cores. Even if that comparison runs fast, it cannot establish the stronger write contract.

## What a caller gets

A single asynchronous collection request identifies the operation, with repeat submission by the same ID returning its status. The following is **a proposed contract**, not an endpoint present on this branch.

| Event | Proposed meaning |
| --- | --- |
| Upgrade accepted | A durable operation record exists. It may still be waiting for a consistent starting point. |
| Write accepted during buffering | Its validated effect, identity, version and order have been durably recorded on both data copies and committed by the current owner. It must survive loss of either data host. Ordinary searches can lag. |
| Write rejected before admission | No effect. Return a specific conflict, unsupported operation or pressure reason. Under pressure, include a bounded retry delay. |
| Reply lost or commit outcome unknown | Query the original write identity against the authoritative record. A timeout is never evidence of rejection. A repeat with the same identity and body resolves the same outcome. |
| Upgrade failed or cancelled | Stop maintenance. Recover and apply the accepted writes to a valid base. Keep reporting progress and uncertainty until this is done. |
| Upgrade complete | Both replicas have a durable verified index through the cutover position, required searchers are serving, no old segments remain, ownership and cleanup are resolved, and subsequent writes have an unambiguous destination. |

[Solr's normal update promise][contract] includes applying the change on the leader. A log receipt during deferred indexing changes that promise. Do not silently return the ordinary success response to clients that depend on immediate application, real-time get, version checks, explicit commits or `commitWithin`. Separate the upgrade ID from **per-write** identities. A one-call operator experience is feasible only where the write path already supplies stable identities and compatible semantics, or a trusted intake layer can supply them across retries. A random ID generated anew after a lost reply cannot identify the original increment.

Assume independent storage faults, honest nodes, working force-to-disk semantics and a durable coordination quorum. Fail closed on partition, ambiguous ownership, unresolved storage errors or an incomplete prefix. Cover either data host's permanent loss, coordinator replacement, process crashes, interrupted file writes and lost responses. Simultaneous loss of both durable copies, correlated volume or site loss, and storage that falsely reports persistence require a separate failure budget and protection. A stronger guarantee during the job cannot retroactively protect pre-existing one-copy writes or silently extend ordinary Solr's contract after the job.

## Three ways the obvious implementation can fail

1. **A valid replay can silently skip a write.** Suppose A at version 40 is copied into a candidate index. Imagine adding log-only intake that records a replacement at 41 without updating the leader's current version view. The [existing rewrite][readd] can still see 40 and [allocate 42][versions] to the old value. [Replay restores 41][decode] and uses [replica rules][replay]. The [full-add comparison][drop] skips it because 42 is newer. Two perfectly readable logs do not help. This is a counterexample to a proposed combination, not an observed loss on today's code. A current version overlay might instead reject the maintenance write and leave an old segment. A separate candidate preserving version 40 avoids both interactions.
2. **An increment can be lost before any crash.** Two increments read a stale 2, each produces 3. The second should have seen 3 and produced 4. The [buffer branch][buffer] returns before creating the normal lookup entry used for [real-time reads][lookup]. With conditional writes, the second request against the same old version should conflict. With unconditional increments, both effects must survive. Replaying raw increments after a lost reply risks a duplicate.
3. **Successful status can hide missing work.** The [replayer][errors] can count an error, including a final commit failure, without setting [the failure flag][flag]. The [core apply handler][apply] checks the flag and can publish ACTIVE and BUFFER_APPLIED. [The executor drops the buffer reference after replay returns][dropbuffer]. The counts can include commands seen before execution. Treat an unreadable record, a gap, a version drop without a matching effect, a failed commit or an unresolved task as incomplete even if status looks good. This is a source-level risk to test, not a reported production incident.

## How much of Solr can be reused?

| Mechanism in this fork | Reuse | Limit for this promise |
| --- | --- | --- |
| [MIGRATE][migrate] and [core buffer command][start] | Ordering of start, transfer and [apply][migrateend], orchestration tests | The leader buffers [adds][adds] and [ID deletes][deletes] in a specific cross-collection forwarding case. Ordinary client requests bypass that test. A [leader delete by query][dbq] takes another path. The [typed API work][typed] concerns command exposure and status. |
| [TLOG follower][tlog] | Replication target, supported topology control, promotion and file transfer tests | The leader still indexes. [TLOG recovery][recovery] can copy buffered entries into a normal log. [Promotion][promotion] replays the current log. Neither path establishes a replicated commit decision for arbitrary queued client requests. |
| [TransactionLog][codec] | JavaBin operation encoding, append and reader patterns, [force primitive][force] | Wrap records in a versioned, independently verifiable sequence with identity, payload fingerprint, schema and route, outcome, integrity check and segment manifest. [Normal request finish][finish] flushes the [current tlog][flush]. Buffered updates go to a different file. Setting FSYNC alone cannot certify that buffer on two hosts. |
| [UpdateLog retention][retain] | File lifecycle patterns, recovery hooks and metrics | [Startup selects at most two normal logs for replay][startup]. An old buffer [can cause recovery to skip PeerSync][skip]. [Buffering again][reset] drops the prior buffer and deletes buffer logs. This is appropriate when a leader can supply another copy. Keep acknowledged records outside that lifecycle. |
| [Versioning and update locks][clock] | Per-ID serialization, version checks, merge logic, existing schema validation | The clock is non-contiguous. A high version cannot demonstrate absence of gaps. [Partial updates][atomic] may consult the current document and [depend on a predecessor][prev]. Provide a current accepted-state view and independent ordered positions. |
| [LogReplayer][reader] | Decoding, per-key ordered execution, [delete barriers][barrier] and the [last locked read][tail] | [Full replacements can bypass a buffer being applied][bypass]. [REPLAY suppresses normal distribution][local]. A local drain cannot prove a second durable copy. [Sorted replay][sorted] builds an in-memory position map. Measure memory by distinct records. |
| [Upgrade coordinator][coord] and [segment checks][corecheck] | Authorization, task dispatch patterns, format detection, per-replica validation, scoped policy handling | The present core rejects read-only mode and nested documents. A private writable candidate can be built from a frozen source. Its physical rewrite must preserve logical versions. Existing re-add behavior cannot be used unchanged. |
| [SolrJ retry controls][retry] | Refusal before first send, lost reply, partial shard success, request identity tests | Transport retry is independent of durable effect tracking. Reconcile per routed item. Never resend all shards solely because one reply was lost. |

The most reusable components are **below** the API and **around** the protocol. The hard new work is authoritative replicated intake, the current view of accepted changes, checkpoint ownership and restart-safe handover. Changing replica type or wrapping REQUESTBUFFERUPDATES in V2 does not supply those properties.

## Candidate protocol for two data replicas

Use a pinned, independently recoverable starting index on each data host, an isolated replacement index and a dedicated replicated journal per shard. Ordinary searches keep using the old generation until the new generation is ready. This spends additional disk to separate maintenance writes from application ordering. It also avoids changing the replica type of an existing production collection. A suitable existing durable upstream ledger could own this journal if it already controls all writes and meets the same failure and replay tests. No such ledger is assumed.

### 1. Establish the boundary

* Acquire exclusive ownership of this collection operation. Persist the collection identity, schema and config versions, routing, expected replicas, owner epoch, task IDs, previous policies and phase outside the cores. Owner replacement must invalidate stale publishers on all write, commit, routing and cleanup paths. A lease timeout or cached cluster state alone cannot do this.
* Check disk and rollback space on **both** hosts. Validate the recoverability of all fields and version metadata against a restored sample. Block incompatible schema changes, shard moves, conflicting core operations and update paths that can bypass admission. Include aliases, stale clients, direct core requests, forwarding, background writers, custom processors, streaming batches and requests already in flight. If this cannot be enforced, decline the mode before changing routing.
* Bound the handover. Stop admitting ordinary mutations briefly, finish in-flight requests, reconcile uncertain outcomes and pin equivalent committed baselines on both copies including pending writes. Record the baseline identity and last accepted positions. Do not infer equivalence from counts. Open journal admission as soon as this fence is established. Keep incoming requests waiting only within a specified latency budget. If continuous acceptance through this barrier is mandatory, intake has to operate before the upgrade starts.

### 2. Accept a write once

1. The fenced shard owner deduplicates by collection identity, principal, client operation ID and routed item, independent of leader or upgrade epoch. Bind the normalized payload, routing, conditions and semantics. Serialize concurrent submissions of an ID. A reuse with different content fails. Return the original outcome on a match. Bound the retry period explicitly and reject expired identities instead of treating old requests as new.
2. Under per-ID ordering, validate against the frozen base plus all committed changes, including deletes. Serialize same-key updates even within a group. Resolve supported increments to deterministic replacement values once. Assign logical versions once. A separate consecutive shard position identifies each committed effect. Treat speculative changes as private until the whole group commits. A refused operation cannot leave a hole or influence later operations.
3. Append the same immutable group to two separate failure domains. Include the owner epoch, previous committed position, group identity, ordered records and integrity metadata. Force the data and necessary file and directory metadata on both. Require each reply to identify its durable range and matching content. Stop on short writes, a lost force result, corruption or a stale owner. Retain uncertain bytes until reconciled.
4. An independent durable metadata authority conditionally advances a compact per-shard manifest from the exact preceding prefix to the new group, checking owner epoch and both storage confirmations. This is the proposed commit point. A small ZooKeeper metadata transaction per group is a candidate to benchmark for contention and tail latency. Never store document payloads there. The group size trades acknowledgement time against coordination load. Neither existing collection locks nor `rf` implement this protocol.
5. Publish the accepted-state view, then acknowledge. Rebuild the overlay and receipt index from the committed prefix after restart before serving current reads or admitting writes. A crash after publication and before reply has a committed result. A stale owner cannot publish a different tail. An unpublished tail is quarantined until the old writer is fenced and authoritative state is known. Use immutable, epoch-specific paths to prevent an old writer from truncating newer data.

A committed prefix means **all positions through N are present and verified**. A maximum version, a file length, a task success or an operation count does not establish this. A write whose outcome cannot be determined stays unknown. If only one healthy copy remains, serve the last valid search generation, recover the prefix from the survivor, create and verify a replacement copy, then resume two-copy acknowledgements. If the system must keep accepting through a data-host outage, compare a separate replicated intake service with a three-data-voter quorum. The two Solr replicas can still serve search. The extra storage, availability and ownership dependencies need explicit evaluation.

### 3. Rewrite and replay safely

* Build a private new generation from the immutable baseline. Preserve each logical document's original version, routing and supported fields. Never feed maintenance re-adds into the client journal. Reject lossy reconstruction, unknown transformations and unsupported format combinations. Validate both the on-disk commit and the opened searcher.
* Apply only committed groups in order to the private generation. Start with full replacement and deletion by ID. Checksum, route, schema, previous position and application errors are mandatory checks. For simplicity apply in order within a shard. Later parallelism must preserve per-key order and publish only a continuous completed prefix.
* Store the applied position, generation, schema and receipt checkpoint identity atomically with a durable index commit. Advance the externally visible checkpoint only after the two committed copies and their receipt data have been verified. On a crash restore exactly the selected checkpoint and replay the suffix. If a candidate contains untracked partial effects, discard that candidate and rebuild it. Never replay a raw increment twice or guess which partial effects survived. Failure to validate a committed record blocks the shard and keeps both logs.
* Keep the complete journal and original snapshot pinned through cutover in the first design. Intermediate checkpoints reduce restart work. Reclaiming segments early would additionally require a verified replayable rollback base and receipt history covering them on both hosts.

### 4. Cut over or recover

Catch up under continued intake. At a small measured backlog, briefly fence new admissions, drain in-flight groups, record the final position per shard and verify both copies through that position. Require zero replay errors, complete receipt coverage, correct field values, versions and tombstones, current eligible segments and usable searchers. Publish one collection generation referencing all shard checkpoints with a conditional update. A single metadata update cannot by itself redirect cached or direct requests. Each serving core must verify its generation, redirect or reject obsolete writes, and prevent a distributed query from mixing generations. On restart consult that decision before exposing an index.

Release queued requests only to the chosen generation. Seed the normal version allocator above accepted versions and retain deduplication across cutover. Include tombstones and rejected stale traffic in this handover. If the stronger durability promise continues beyond the upgrade, keep the protected intake active. Track final policy restoration, live routing and resource cleanup independently. Retain recovery artifacts until validation and the recovery retention window pass. A missing status, cancellation or operator timeout cannot release them.

| Interruption | Authoritative recovery |
| --- | --- |
| Before journal admission | Keep normal routing only after ruling out an ambiguous switch. Resolve in-flight ordinary writes before retrying the boundary. |
| During build or catch-up | Keep accepting only while two copies, ownership and resource limits are intact. Resume a verified checkpoint or replay into a writable copy of the **old** base. Reopening a bare snapshot loses accepted writes. |
| After one index commits or the coordinator disappears | Inspect the authoritative generation, prefix and both manifests. Never advance based on the faster replica. Rebuild a damaged copy from a checked survivor. |
| After publishing the new generation | Complete the new routing decision. Any return to the old index is another migration that must include post-cutover writes. |
| Admission budget, disk or freshness limit reached | Stop new admissions before exhausting recovery reserve. Preserve the accepted prefix. Pause the build if it competes with recovery. Report degraded intake and begin catch-up or controlled fallback. |

### What still has to be agreed with the callers

| Operation | Proposed boundary |
| --- | --- |
| Search and facets | A coherent, explicitly aged view is allowed. Report its generation, age and lag. Define maximum tolerable age and handover delay separately. |
| RealTime Get, conditional adds and deletes | A stale search allowance does not cover /get. Route to the accepted-state view or fail explicitly. Enforce the precondition once, before acceptance. |
| Increments, partial updates | Support only when the complete latest value can be materialized and replayed deterministically, including dependencies. Reject a mandatory in-place-only request if that guarantee cannot be kept. |
| Batch writes and shard splits | Stable identity per item and a result for each shard, including partial success. No implied multi-shard transaction. Freeze routing changes while positions are live. |
| Delete by query, nested documents, processors with side effects, explicit commit promises | Require separate semantics and tests. With delete by query a predicate over a stale index may miss accepted documents. Either materialize against a consistent accepted view at a barrier or decline the operation. Refuse incompatible mode or requests explicitly. |

The first credible experiment is narrower than transparent support for every Solr update handler. If ordinary clients cannot change their acknowledgements or supply identities, compare a live authoritative source that continues normal indexing plus a journal of **resolved effects** for a shadow index. That retains leader work and needs a reliable capture boundary coupled to acceptance. Best-effort dual writes have a crash gap. Neither design should be called transparent before the actual client and processor inventory is known.

[head]: https://github.com/nick-boss-tech/solr/tree/035261ea7cfd76e863695aa5131bfe60d5eeba78
[contract]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/solr-ref-guide/modules/deployment-guide/pages/solrcloud-update-consistency.adoc#L30-L80
[readd]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/handler/admin/api/UpgradeCoreIndex.java#L744-L803
[versions]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/processor/DistributedUpdateProcessor.java#L409-L436
[decode]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L2320-L2334
[replay]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/processor/DistributedUpdateProcessor.java#L1147-L1154
[drop]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/processor/DistributedUpdateProcessor.java#L497-L507
[buffer]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L808-L836
[lookup]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/handler/component/RealTimeGetComponent.java#L701-L730
[errors]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L2384-L2428
[flag]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L2150-L2187
[apply]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/handler/admin/RequestApplyUpdatesOp.java#L41-L62
[dropbuffer]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L2042-L2079
[migrate]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/cloud/api/collections/MigrateCmd.java#L223-L251
[start]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/handler/admin/CoreAdminOperation.java#L171-L197
[migrateend]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/cloud/api/collections/MigrateCmd.java#L479-L490
[adds]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/processor/DistributedUpdateProcessor.java#L381-L438
[deletes]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/processor/DistributedUpdateProcessor.java#L1070-L1114
[dbq]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/processor/DistributedUpdateProcessor.java#L963-L995
[typed]: ../historical-local-snapshots-2026-12-13/misc/solr-16398-buffer-approved-body.md
[tlog]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/processor/DistributedUpdateProcessor.java#L509-L522
[recovery]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/cloud/RecoveryStrategy.java#L891-L921
[promotion]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L1454-L1477
[codec]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/TransactionLog.java#L421-L470
[force]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/TransactionLog.java#L616-L633
[finish]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/processor/RunUpdateProcessorFactory.java#L119-L124
[flush]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L1384-L1404
[retain]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L742-L770
[startup]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L598-L629
[skip]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/cloud/RecoveryStrategy.java#L621-L635
[reset]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L1985-L2009
[clock]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/dev-docs/distributed-update-internals.adoc#L155-L207
[atomic]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/processor/DistributedUpdateProcessor.java#L724-L784
[prev]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/processor/DistributedUpdateProcessor.java#L448-L497
[reader]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L2209-L2248
[barrier]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L2320-L2360
[tail]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L2280-L2314
[bypass]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/processor/DistributedUpdateProcessor.java#L537-L547
[local]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/processor/DistributedZkUpdateProcessor.java#L704-L716
[sorted]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/update/TransactionLog.java#L807-L835
[coord]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/cloud/api/collections/UpgradeCollectionIndexCmd.java#L73-L156
[corecheck]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/handler/admin/api/UpgradeCoreIndex.java#L162-L205
[retry]: ../solrj-replay-policy-decision-r2.md
