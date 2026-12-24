# Shell acceptance checks for writable upgrades

[Wish list](wishlist.md) · [Readiness report][ready] · [Integration assignment][integration] · [Crash and capacity tests](buffer-experiments.md)

**Current limit.** The [disposable Cloud rehearsal](disposable-cloud-rehearsal-20261224.md) completed on the [integrated snapshot](upgrade-rc3-20261224/README.md). Write overlap remains unknown. Verify the running revision on each target, reconcile the earlier failed collection task and account for missing child results before any shared TEST run. This checklist grants no operational authorization.

## Pick the right exercise

Exercise A has [private fixture evidence](workload-rehearsal.md). The [next steps](pr-sequence.md) separate transport approval from live execution. See the [adapter baseline](../writable-upgrade-v2-slim-shell-20261224.md) and [integrated candidate](upgrade-rc3-20261224/README.md) separately.

| Exercise | Build and environment | What a pass can establish |
| --- | --- | --- |
| A · Workload rehearsal | Private isolated fixture with fake endpoints | Stops on uncertainty and records usable evidence even when a worker hangs. [Simulator checks passed](workload-rehearsal.md). |
| [Disposable Cloud rehearsal](#disposable-cloud-rehearsal) | Isolated Solr 9 producer and two Solr 10 nodes on the pinned candidate | Real restore, sampled updates and replica convergence observed. Direct evidence of rewrite overlap remains open. |
| B · Core buffer contract | Disposable SolrCloud recovery fixture on a pinned upstream build containing [the merged change](https://github.com/apache/solr/pull/5498) | Sync and async API semantics and actual replay effects on one core. Never put the TEST collection into core buffering to simulate this. |
| C · Collection reference | Authorized disposable TEST restore on `035261ea7cfd76e863695aa5131bfe60d5eeba78` once its runtime is verified | Existing collection command under ordinary write traffic. |
| D · V2 comparison | Same logical restore on the V2 candidate after its API gate, package and runtime have been verified | Compare V1 and V2 on that same build, with a separate parent V1 reference. |
| E · Durable replay | Future protected-intake implementation in an isolated crash fixture | Acknowledged effects survive faults and retries. Requires the [separate protocol](buffer-design.md). |

### A · Turn the prototypes into a usable workload

1. Validate **without sending**. Reject any unexpected target, stale baseline, changed wrapper checksum, wrong collection, duplicate operation identity or unsupported payload. Restrict increments to the synthetic counter. Keep the original validator's other restrictions.
2. Give the writer, query observer and watchdog independent deadlines. Simulate refusal before send, failure after application, a hung response, stale monitor, stopped counter, partial query and revoked authorization. Inject a monitor failure while the writer is blocked. Require a bounded stop, no blind replay and a retained intent for every uncertain reply.
3. Provide a versioned private plan, immutable fixture and wrapper digests, offline test results and a machine-readable run summary. Verify an independent process can resume observation without submitting anything. The [previous eight prototype tests][ready] did not exercise this integrated transport.

### Disposable Cloud rehearsal

The steps below describe the [completed exercise](disposable-cloud-rehearsal-20261224.md) with the [repaired launcher](https://github.com/nick-boss-tech/solr/blob/a8bc206a7629add58349fe7308e5129c4a13a5e0/dev-tools/real-upgrade/CLOUD.md). For the next experiment, add the [rewrite and document version checks](handoff-after-cloud-rehearsal.md#what-to-test-next). Keep raw journals, recordings and operator details private.

1. Pin the launcher revision, client digest, runtime commit and distribution checksum. Verify the loaded version on both nodes. Require a single shard, a single leader, two ACTIVE NRT copies, expected listeners and healthy resource monitors.
2. Run a no-upgrade control first. Repeat V2 with fresh identities. Match 150,000 old documents, 1,000 new documents, seed, logical corpus digest and instrumentation. Record the backup manifest and segment layout separately for each run. Stop if the document counts differ or old segments disappear during preparation.
3. After population, verify each of 20 witness IDs in live 9.x segments on both copies. Capture the observation time. This establishes eligibility at that snapshot. Alternate 20 version-checked counter and marker updates on two old IDs. Record intent before send and require reported replication factor two. Stop on conflicts, unknown outcomes, topology changes or partial query results. Never replay an uncertain mutation.
4. Observe distributed and direct queries independently. In the V2 run submit once, poll from the second node and compare two retained terminal results. Reconcile every intent, both copies' final totals and sampled values. Require old segments to remain eligible in the control and zero eligible segments on both copies after upgrade.
5. Report actual operations completed, query sample counts, elapsed time, errors and incomplete runs. Separate coarse command status, samples bracketing a request and samples within its measured interval. Thread samples alone cannot demonstrate continuous progress or a particular document rewrite. If the command finishes early, report the shortfall. Do not count the rehearsal as the larger matched V1/V2 TEST comparison.

### B · Exercise the supported core API

Use a disposable core on its owning node with an update log. Test raw HTTP and the generated SolrJ client on the **same** pinned build. Exercise synchronous and asynchronous variants on separate fresh fixtures.

| Request shape | Expected check |
| --- | --- |
| [POST /api/cores/{coreName}/buffer-updates][main] | Verify the core enters BUFFERING. With `?async={bufferId}`, retain the acknowledgement and fetch its result on that node. |
| [POST /api/cores/{coreName}/apply-updates][apply] | Test EMPTY_BUFFER separately. With a known forwarded update, require BUFFER_APPLIED, the exact effect, correct version and verified replica state. Use a distinct apply ID. |
| [GET /api/node/commands/{requestId}][node] | Poll the accepting node. Distinguish request acceptance, task result and the effect. Node status can disappear after restart. |

Check [pre-queue validation][bufimpl] for a missing core (404), standalone mode and absent update log (400). Check denied access, wrong state, duplicate async ID, interrupted replay and a failed final commit. Never accept a success label alone. The [existing seeded test][inject] bypasses normal routing. A real forwarded-write control belongs in the instrumented Linux fixture. Do not forge internal distribution parameters from a shell.

### C and D · Run matched collection trials

Label each counter by the verified execution path. A stored or indexed field cannot satisfy the [in-place predicate](https://github.com/nick-boss-tech/solr/blob/bd6448d4e9cd52d768c05270db124ed8cc92e5af/solr/core/src/java/org/apache/solr/update/processor/AtomicUpdateDocumentMerger.java#L217-L223). First prove the ordinary atomic control preserves all fields. Use a separately validated numeric DocValues-only field and a suitable version field for an in-place trial. Do not change the live schema as part of a rehearsal.

**Preflight.** Follow the SecureCRT operating rules and operation runbook from the authorized workspace. Verify exact channel, host and runtime root, authenticated wrapper, service identity, running revision on every replica, enabled modules, topology, executor state, policy ownership, rollback point, disk reserve and a fresh old-format baseline. Stop on ambiguous children or a mismatched binary. Use a new restore for each trial. Keep sensitive inputs private.

**Work split.** These are independent roles. Their channel allocation follows the local runbook.

| Role | Before | During | After |
| --- | --- | --- | --- |
| Operator | Record source, control state, task ID and guards | Submit once. Save the acknowledgement or mark unknown. | Inspect terminal state, outstanding children and policy restoration. |
| Writer | Record baseline values and start bounded traffic | Log intent before each send, response, achieved replication and version. Include a frozen marker and isolated counter only when validated. | Reconcile every outcome against the expected effects. Never overwrite evidence to repair the result. |
| Observer | Measure normal search and fresh-read timings | Poll collection status independently. Probe complete distributed results and known keys on each core using local search. Record role changes and actual rewrite progress. | Compare real-time gets and search before any verifying commit, then confirm convergence on both copies. |
| Watchdog | Validate deadlines and resource limits | Stop new writes on unknown outcome, stale telemetry, unexpected topology, pressure or deadline. | Confirm stop and preserve the first error. A stopped writer does not cancel an upgrade. |

Run a matched no-upgrade baseline before comparing C and D. Never use different mutations as fallback attempts on the same trial.

* **C, existing fork.** The [tested request][submit] uses `GET /solr/admin/collections?action=UPGRADEINDEX&name={collection}&async={id}`. It mutates the collection despite GET. Prevent intermediary retries. Use [core checkOnly][check] on the correct node for before and after segment eligibility.
* **D, proposed only.** Candidate shape `POST /api/collections/{collectionName}/upgrade-index` with JSON `{"async":"{id}"}`, following the [collection reload adapter][reload]. Verify the actual generated spec before use. Keep [async and timeout validation][params] in one place. The operator should not supply a core list or change merge policies.
* **Observe.** Use the [collection status GET][cluster] at `/api/cluster/commands/{id}` on builds that expose it, or the documented Collections REQUESTSTATUS read for the baseline. A second client should see the same outcome. Avoid [the consuming wait helper][wait]. A missing status requires reconciliation. Never interpret it as permission to submit again.

### Sanitized result for one trial

Record the following fields separately from the Linux receipt. An unexercised check is **unknown**. Keep actual endpoints, identifiers, credentials, payloads, traces and dumps private.

```text
Trial and control | source revision | package digest | running revision match
Replica types and roles | starting old segments | baseline and policy verified
Approved budgets | offered / acknowledged / refused / conflicted / unknown
Acknowledgements by rf | duplicate or missing effects | unresolved intents
Verified overlap | search age | query errors / partials | p95 / p99 | longest gap
Parent / child outcome | remaining old segments by copy | cleanup | first stop cause
Verdicts | write correctness | availability | freshness | convergence | recovery
Evidence pointer | limitations | next owner
```

A run with no demonstrated overlap is inconclusive. A missing acknowledged effect is a safety failure. A completed operation with old segments or unresolved cleanup fails maintenance. Freshness and availability need the predeclared budgets. A pass on C or D cannot establish E.

[ready]: ../writable-upgrade-test-readiness-20261224.md
[integration]: https://github.com/nick-boss-tech/solr/blob/082451f7379d2fe945a5e03395fb46c53ea35067/records/assignment/writable-upgrade-workload-integration-20261224.json
[main]: https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/api/src/java/org/apache/solr/client/api/endpoint/RequestBufferUpdatesApi.java#L27-L40
[apply]: https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/api/src/java/org/apache/solr/client/api/endpoint/RequestApplyCoreUpdatesApi.java#L27-L40
[node]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/api/src/java/org/apache/solr/client/api/endpoint/GetNodeCommandStatusApi.java#L26-L49
[bufimpl]: https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/handler/admin/api/RequestBufferUpdates.java#L56-L122
[inject]: https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/test/org/apache/solr/handler/admin/api/RequestApplyCoreUpdatesAPITest.java#L163-L174
[submit]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/test/org/apache/solr/handler/admin/UpgradeCoreIndexCloudTest.java#L570-L583
[check]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/test/org/apache/solr/handler/admin/UpgradeCoreIndexCloudTest.java#L708-L733
[reload]: https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/core/src/java/org/apache/solr/handler/admin/api/ReloadCollectionAPI.java#L59-L83
[params]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/core/src/java/org/apache/solr/cloud/api/collections/UpgradeCollectionIndexCmd.java#L55-L71
[cluster]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/api/src/java/org/apache/solr/client/api/endpoint/ClusterCommandsApi.java#L28-L55
[wait]: https://github.com/nick-boss-tech/solr/blob/035261ea7cfd76e863695aa5131bfe60d5eeba78/solr/solrj/src/java/org/apache/solr/client/solrj/request/CollectionAdminRequest.java#L1946-L1959
