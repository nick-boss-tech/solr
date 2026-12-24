# One upgrade call and a retry contract for V2

24 December 2026 · [Source inventory](v2-source-index.md) · [Candidate and gates](v2-handoff.md) · [Project wish list](wishlist.md) · [Shell acceptance](shell-acceptance.md)

**Expose one collection operation. Carry its identity across timeouts. Give SolrJ enough information to decide whether to repeat a read, check a command or return an uncertain outcome.** Keep buffering, replica selection, upgrade and replay inside the server's recovery boundary. Operators should never have to sequence these by hand.

The new [fork adapter](https://github.com/nick-boss-tech/solr/blob/bd6448d4e9cd52d768c05270db124ed8cc92e5af/solr/core/src/java/org/apache/solr/handler/admin/api/UpgradeCollectionIndex.java) implements the submission step. The durable operation record, shared retry rules and stronger write guarantees below are proposals. They require separate reviews and failure tests.

## What the tracker measures

[SOLR-15781](https://issues.apache.org/jira/browse/SOLR-15781) is the migration umbrella. [SOLR-16398](https://issues.apache.org/jira/browse/SOLR-16398) points to the [working spreadsheet](https://docs.google.com/spreadsheets/d/1HAoBBFPpSiT8mJmgNZKkZAPwfCfPvlc08m5jz3fQBpA/edit?usp=sharing). The 24 December read-only Excel export has SHA-256 `860f61fa38ee1a73ed0c4d9aadcb8d6159f2ebfc736e8da4436d1ca0dd758166`. The shared sheet can change. No workbook was posted to the fork.

| Tracker tab and rows | Scored | V2 exists | REST | JAX-RS | SolrJ | What to test for replay |
| --- | ---: | ---: | ---: | ---: | ---: | --- |
| Resource CRUD APIs 12–98 | 64 | 64 | 58 | 58 | 56 | Resource generation, alias resolution, count-based deletes |
| Schema APIs 12–72 | 38 | 38 | 31 | 36 | 36 | Appends, bulk partial effects, concurrent schema changes |
| Config APIs 11–80 | 56 | 55 | 14 | 13 | 13 | Commands inside one body, overlays and concurrent writers |
| Document APIs 11–28 | 18 | 13 | 7 | 2 | 2 | Increments, streams, processors, ambiguous batches and routing |
| CollCore Misc APIs 11–34 | 24 | 19 | 14 | 14 | 14 | Task owner, replication generation, partial file reads |
| "Command" APIs 9–43 | 35 | 32 | 26 | 26 | 26 | Operation ID, child owner, phase, completion and cleanup |
| Cluster Misc APIs 8–50 | 43 | 38 | 37 | 27 | 27 | Read status vs delete status, permissions and retention |
| **Overall Progress AE3–AE7** | **278** | **259** | **187** | **176** | **174** | **All five totals recomputed from the seven tabs** |

The total counts populated G cells. The other columns count true flags in G through J. Overall Progress AG3 averages the four coverage dimensions. It measures migration progress only. The dated summaries, proposals and individual PR tracking sheets overlap these capabilities and are excluded from that total. A scored row can represent several HTTP handlers or one operation inside a shared handler.

[Source inventory](v2-source-index.md) examines the separately pinned revisions. The candidate and main share 171 typed declarations by verb, path template and Java method. Main adds 19, including typed buffer, apply, move and real-time get operations. Only the candidate has the typed collection upgrade. Source registration, build output and actual runtime behavior need their own checks.

### The few rows that change this design

| Tracker location | Source and implication |
| --- | --- |
| ["Command" 15](https://docs.google.com/spreadsheets/d/1HAoBBFPpSiT8mJmgNZKkZAPwfCfPvlc08m5jz3fQBpA/edit?gid=1549066254#gid=1549066254&range=A15:K15) | REINDEXCOLLECTION creates a separate design question. The sheet uses POST and [SOLR-18635](https://issues.apache.org/jira/browse/SOLR-18635) discusses PUT for `/reindex`. Neither defines UPGRADEINDEX. No explicit upgrade row was found in the export. Keep the in-place operation distinct. |
| ["Command" 26–28](https://docs.google.com/spreadsheets/d/1HAoBBFPpSiT8mJmgNZKkZAPwfCfPvlc08m5jz3fQBpA/edit?gid=1549066254#gid=1549066254&range=A26:K28) | Buffer and apply are core transitions with node-local task status. Main has [buffer](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/handler/admin/api/RequestBufferUpdates.java#L58) and [apply](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/handler/admin/api/RequestApplyCoreUpdates.java#L61). The installed source and V2 candidate retain the previous command forms. Dispatch a core operation only on its owning node. |
| Cluster Misc 10–12 | [Cluster status](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/handler/admin/api/ClusterCommands.java#L74) supports collection command lookup. DELETE removes evidence. A polling helper must never perform it implicitly. |
| CollCore Misc 11–13 | Listing, inspecting or cancelling a running task is distinct from looking up a collection command. Never infer rollback from cancellation or a missing task. |
| Document 11–23 | Search, real-time get and update are distinct. Successful query counts do not account for accepted increments or tombstones. Guard per-route effects independently. |
| Resource CRUD 35–36 | [PUT scale](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/handler/admin/api/DeleteReplica.java#L151) sends a count to [replica selection](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/cloud/api/collections/DeleteReplicaCmd.java#L121). If the first request applied, a second can select additional survivors where topology permits. This is a counterexample to granting replay based on PUT alone. It does not show that SolrJ currently repeats this command. |

## The contract a caller should see

1. Persist a fresh request ID with the exact cluster, collection and intended options before the first attempt. Submit one `POST /api/collections/{collectionName}/upgrade-index` with `{"async":"books-upgrade-01"}`. The [V2 conventions](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/dev-docs/apis-v2-conventions.adoc) use a resource suffix and POST for this kind of command. A successful submission returns `requestid`. Completion is separate.
2. Poll `GET /api/cluster/commands/{requestId}` with bounded backoff and a caller deadline. After a lost reply, use the original ID even if no response object exists. On submitted or running keep observing. On completed verify the result and cleanup. On failed inspect partial effects. On missing, expired, conflicting or unreadable status preserve uncertainty. A new ID, a V1 fallback or a second mutating call could duplicate the work.
3. A future typed SolrJ helper can return a handle containing the ID and status scope. Let a fresh client reconstruct the handle and wait independently. A wait timeout ends that wait. It grants no authority to cancel, clean up or reissue the command.

**Present limit.** The fork rejects a duplicate tracked ID. The registry does not establish permanent deduplication, ownership of an arbitrary ID or equality of two payloads. A stale record from a different command can be just as misleading as no record. Enforce separate submit and status permissions.

**Proposed next contract.** Before dispatch, atomically bind the command ID to the authorized principal or tenant, operation type, immutable target generation and normalized options. Recheck authorization on every lookup. An exact duplicate within retention returns the original handle, while different intent conflicts without disclosing another caller's work. Fence the coordinator by ownership epoch, journal each child ID and node before dispatch, and reconcile an accepted child after a crash before advancing. Preserve terminal outcome and a deduplication tombstone across result deletion for a specified window. After expiry report uncertainty. These semantics require a server change and migration plan. A client-generated key alone cannot deliver them.

## A shared decision for generated and generic requests

Current [generated Java requests](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/solrj/src/resources/java-template/api.mustache#L126) use ADMIN. [CloudSolrClient](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L710) excludes admin and non-GET V2 requests from its outer stale-state retry path and [picks one live entry node](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L945) for V2. The [synchronous](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L574) and [asynchronous](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBAsyncSolrClient.java#L66) load balancers also classify requests and distinguish some connection and unsent failures. An outer check cannot rule out a lower-level attempt. A live HTTP entry node says nothing about which replica accepted an update.

Use one small operation description on the typed API, carried through OpenAPI to generated requests. Specify effect, target scope, status lookup when supported and any server-enforced deduplication window. Use one shared decision function across Cloud, synchronous and asynchronous load balancing. Runtime inputs include actual delivery evidence, reusable body, response consumption, effective target, operation ID, previous route outcomes and remaining attempt/time budget. The transport reports evidence. It cannot grant semantic replay. Unknown or generic operations default to no automatic repeat after a possible send. Check wrappers, raw V2 and version skew explicitly.

| Evidence at failure | Allowed next action under the proposal | Counterexample to exercise |
| --- | --- | --- |
| Proven unsent for this attempt and all earlier attempts accounted for | Rebuild an equivalent body and retry within budget on a valid target. Stop if the body cannot be reproduced. | Input iterator consumed locally before a connection failure |
| Repeatable observation, no bytes exposed | Retry within budget at the correct scope. A node-local status read stays on that node. | Choosing another node for `/node/commands` returns unrelated or missing status |
| Possibly accepted tracked mutation | Look up the operation. Keep polling transient status failures within budget. Return the ID and uncertainty if lookup cannot resolve it. | Disconnect after acceptance, duplicate ID, deleted record |
| Untracked mutation, unknown effect or partially successful batch | Return per-route known results and unknowns. Reconcile before further writes. | Atomic increment applied twice or one shard accepted while another timed out |
| Bytes already exposed or non-repeatable stream | Fail explicitly unless the protocol verifies resumability and the source generation. | Download interrupted mid-file or callback already observed documents |
| Definite validation, permission or unsupported-route error | Surface the original error without a second mutation. | New client hitting an older server and falling back to V1 |

**One attempt budget spans all layers.** Bound elapsed time, attempts and backoff with jitter. Keep transport retries distinct from polling. Preserve the original exception, target scope and any prior success. An HTTP code, exception type, request ID or read-like verb alone cannot prove that nothing ran. A POST query can be observational while a PUT can remove resources. Check query handlers, parameters, plugins, user callbacks and repeatability before opting in.

## Core recovery and RF2

On main the [buffer handler](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/handler/admin/api/RequestBufferUpdates.java#L114) checks ACTIVE before calling [UpdateLog.bufferUpdates](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L1985). Under its own lock that method also accepts BUFFERING and drops the previous buffer. A sequential duplicate is normally rejected at the handler. Test two concurrent entrants paused after validation, with a forwarded write between transitions. Determine whether higher-level locking already prevents this interleaving. This is a race to disprove, not a demonstrated lost write.

[Apply](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/handler/admin/api/RequestApplyCoreUpdates.java#L100) checks BUFFERING and the replay failure flag. [UpdateLog](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L2042) can return null for a state change or an empty buffer. [Replay telemetry](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L2177) also counts errors. Exercise a state race, record error, final commit failure and interruption separately. Compare live replica publication, counters and actual document effects. Any new transition must check operation ownership and phase under the same lock as the state change. Separate ordinary recovery from an upgrade's buffer.

With two replicas, keep updates on the normal shard-leader path. Prefer an eligible searchable copy for reads and measure staleness independently. Pin diagnostic reads to each copy. Keep the old searcher available where possible. A replica preference cannot create a second durable copy. If either host may disappear immediately after acknowledgement, the design needs two independent durable records of each acknowledged effect before returning success. While only one is available, backpressure or reject before acceptance, or introduce an independently durable journal. The candidate supplies no such mechanism. Ordinary TLOG replication, a successful HTTP response and a requested replication factor are insufficient evidence of this property. See [buffer premises](buffer-design.md) and [capacity experiments](buffer-experiments.md).

## Experiments that can change the decision

| Owner and fixture | Inject or compare | Acceptance evidence |
| --- | --- | --- |
| SolrJ developer, synthetic transport | Same request through generated, generic, wrapped, sync and async clients. Break before send, after acceptance and mid-response. | Record actual wire attempts and server effect count. No second submission after uncertain acceptance. Same decision and total budget across layers. |
| Collection developer, Linux RF2 | Drop submission reply after durable registration. Read with a second client, lose coordinator after first child, expire or delete status, race identical and conflicting IDs. | Exactly one child effect per intended phase or explicit unresolved status. Never infer success from absence. Verify permissions and policy restoration independently. |
| Core recovery developer, disposable Linux | Race buffer and apply, forward real writes and inject replay errors. | Every acknowledged effect reconciles after restart or the operation stays failed and recoverable. No silent reset of another owner's buffer. |
| TEST workload owner after authorization | Restore matched old segments. Compare no upgrade, V1 control and V2. Step sustained ingest and a slow follower while tracking writes and stale reads on both copies. | Require measured overlap, complete query responses, per-ID effect reconciliation and final segment convergence. Keep fault injection on disposable fixtures. |

Join phase and attempt events by operation, child, owner epoch, shard and attempt in bounded traces. Use low-cardinality metrics for outcome, retry reason, phase, backlog bytes, oldest age, last progress age, replay rate, acknowledged write latency, query errors and freshness lag. Keep document IDs, request IDs and private paths out of metric labels. Compare offered rate with accepted and replayed rates. If drain cannot outpace arrivals, there is no finite catch-up time under sustained load. Publish the highest passing and first failing step with a fixed disk reserve and staleness budget. Any missing acknowledged effect fails the run regardless of latency.

### Decisions still open

* Maintain the existing duplicate rejection contract or introduce fingerprint-bound handle reuse. Specify retention, deletion semantics, authorization and recovery across leader changes.
* Decide which handlers can attest to side-effect-free observations and how older clients discover capability. Test a narrow explicit allowlist before relaxing existing fail-closed paths.
* Define which writes the initial durability promise covers, the tolerated stale interval and the degraded-mode write policy. Agree on status and cleanup guarantees before allowing automatic takeover.
* Keep the release criteria separate. A compiled API, successful traffic test, packaged binary, observed shell workload and fault-tested acknowledgement guarantee answer different questions.
