# Which adds failed, and which effects survived?

25 December 2026 · [Paused handoff](README.md) · Evidence review and investigation plan · No new test execution

**Decision for the next reviewer.** Can the caller recover a write without omitting or repeating an effect? Evaluate the upgrade separately. Can a second client inspect the original command, and did each acknowledged write survive the rewrite under the tested conditions?

A client exception, an assertion failure, a missing document, a rejected conditional edit and lost acknowledged data are five different observations. First identify the operation, the failing assertion, the point of failure and the last independently confirmed effect.

## Triage before selecting a fix

| Observation | Strongest supported conclusion | What would change the decision |
| --- | --- | --- |
| No document on one read after an exception | Missing at that instant. An earlier send may still complete. | Prove no dispatch for every relevant attempt, or let outstanding work settle and reconcile effects. |
| Server shows the increment before the reply is lost | A client error can accompany a completed write. | Before retrying, establish that repeating this effect is safe. Record the effect again after the deadline. |
| Success with a missing ID or doubled counter | Suspected false success. | Verify supported inputs, actual body, route, settled effects, version lineage and independent controls. Escalate a confirmed mismatch. |
| A newer version supersedes the requested one or a conditional edit returns 409 | Possible legitimate conflict. | Compare no rewrite, maintenance only and a real competing writer. Reconcile exact versions and request options. |
| An acknowledged effect disappears on a required copy | Potential safety failure. | Rule out a later accepted edit, delete, stale searcher or wrong collection generation. Block the affected guarantee until explained. |
| A test fails in setup, formatting, fixture parsing or cleanup | No verdict about delivery. | Preserve the first failure and suppressed exceptions. Repair the harness and repeat the same comparison if still needed. |

## First delivery before any retry

**Owner and input.** J1 test developer using the [existing assignment](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/assignment/solrj-cleared-request-regression-20261225.json) and [matched receipt review](../../solrj-mixed-delivery-receipt-review-20261222.md). Earlier heads `78b7c278bc4a97ae6b14de3818273bf9ab24a596` and `4a7657bc4a2d48aa0ea201471433f7a34be15c8a` agreed. After an add, `clear()` and a new iterator, JavaBin returned success with the iterator unconsumed and the new document absent. XML delivered the new document. The characterization tests could pass while recording that difference.

1. Refresh main. Compare a fresh request with a separately built `add(old) → clear() → setDocIterator(new)` request. Use disjoint IDs, a counting iterator and no injected retry. Check [clear](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/solrj/src/java/org/apache/solr/client/solrj/request/UpdateRequest.java#L67-L88) and [JavaBin selection](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/solrj/src/java/org/apache/solr/client/solrj/request/JavaBinUpdateRequestCodec.java#L70-L91).
2. Cross JavaBin and XML with direct HTTP, general Cloud and routing-enabled Cloud. Record the actual dispatch path, fallback, writer invocations, IDs consumed, wire IDs, response and direct leader reads. Preserve empty, delete-only, map-only, iterator-only, prior iterator, per-item options and retained-reference controls. A routing flag alone cannot prove a route was used.
3. Require the fresh request to work and the new ID exactly once with no discarded ID. A precise missing-new-ID failure on reuse supports J2 investigation. A pass on a verified path can close it. An unexercised path stays unknown. Keep the two-active-source policy, iterator plus delete, XML errors after partial application and retry injection out of J1.

## Replica selection and dropped connections

**Owners.** Cloud test reviewer and transport reviewer. Begin with [the merged recovery test](https://github.com/apache/solr/pull/5098/files), [the contributor's separate probe](https://github.com/apache/solr/pull/5098#issuecomment-7833242264) and [the controlled Jetty test](https://github.com/apache/solr/pull/5543/files). Distinguish test randomization from production defaults.

The [transport receipt](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/receipt/solrj-06-transport-linux-r20b-20261220-receipt.json) and [delivery receipt](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/receipt/solrj-07-delivery-linux-r20c-20261220-receipt.json) name control `365fca4e8fc44ab5b336468fb3660e98bc21368e` and candidate `931815fca8ab17bd3c7325aeee406b22dca3ed22`. Both are retrospective. The [capture audit](../../solrj-eight-gates-evidence-review-20261220.md) found unverified checkout identity and stale XML risks. Use the [matched observations and linked logs](../../solrj-replica-loss-recovery-20261221.md#what-the-archived-runs-actually-show) as diagnostics. Do not accept either build for release on that basis.

| Case | What was observed | Next discriminating check |
| --- | --- | --- |
| Normally skipped add enabled at Jetty request commit | The add failover assertion failed 20 of 20 on each build. Query controls succeeded. | Count actual peer arrivals, attempts and leader effects in addition to the selected alternate endpoint. This number counts test failures, not lost acknowledged writes. |
| Random Cloud selection | One run chose a healthy target. The other chose the cut follower and failed. | Save seed and target. Pair equivalent client configurations and topology, including a forced follower and healthy leader. Different target choices cannot isolate a patch effect. |
| Forced follower cut | One attempt and no document on the observed leader read in both builds. The observation test permitted failed calls. | Check failures and successes with independent reads after pending work settles. Keep the original recovery assertions reachable. |
| Connection refused before send | With an alternate the counter reached one. Without an alternate it remained zero. | Keep a complete, repeatable request as a positive failover control. A policy disabling every retry would fail this comparison. |
| [Response held after application](https://github.com/nick-boss-tech/solr/blob/931815fca8ab17bd3c7325aeee406b22dca3ed22/solr/core/src/test/org/apache/solr/cloud/ReplicaFailoverSafetyTest.java#L169-L229) | The leader was already at one before the cut. The caller observed a closed channel. | Require a single effect, account for every attempt and check the unknown result visible to the caller. Compare a deliberately repeated increment only in a disposable control. |

An unmarked `ClosedChannelException` and a synthetic `RequestNotSentException` exercise different decisions. A local commit notification cannot certify server application. A healthy preflight cannot prevent a later lost reply. See [the Jetty event sequence](../../solrj-jetty-connection-liveness-20261221.md).

## Partial application across shards

**J3 reviewer.** A and B start at zero. [The fixture](https://github.com/nick-boss-tech/solr/blob/4ddf60e1cf75c8c5b655dd2683ffbaaec546a619/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L469-L540) lets A apply and injects `RequestNotSentException` before B's first send. The [classifier](https://github.com/nick-boss-tech/solr/blob/4ddf60e1cf75c8c5b655dd2683ffbaaec546a619/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L211-L215) treats this as a communication error. Within its budget, [the outer Cloud retry](https://github.com/nick-boss-tech/solr/blob/4ddf60e1cf75c8c5b655dd2683ffbaaec546a619/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L732-L781) re-enters `requestWithRetryOnStaleState` with the original request. That can repeat A.

| Evidence | Caller and settled counters (A, B) | Limit |
| --- | --- | --- |
| [Test-only baseline](../../solrj_cloud_replay_candidate_r2_20261218.md) `4ddf60e1cf75c8c5b655dd2683ffbaaec546a619` on `58394005b2cb595be3d4df1e22855ba4ccf7d476`. [Parallel](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L1001-L1012) and [sequential](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L3086-L3097) logs | Success, **(2, 1)**. Two attempts per route. | Real counters with an injected unsent failure. This is separate from the original proxy failure. |
| [Experimental guard receipt](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/receipt/solrj-cloud-pr-core-tests-linux-r6-20261219-receipt.json) at `93ae9643f4f062adf2bb50558c0016d252f44f38`. [Per-route observations](https://github.com/nick-boss-tech/solr/blob/0c7c09a1bb47068cccf2c15be05be1b2d40a3532/traces/ROUTE_OBSERVATION.txt) | Error, **(1, 0)** on both paths for `UNSENT_ONCE`. | A modified client prevented the duplicate and left work incomplete. These historical runs use different revisions. |
| [Retry just B](../../solrj_retry_route_only_design_20261220.md) | Desired success, **(1, 1)**. | Proposed behavior. Requires stable operation identity, complete attempt history, preserved order, no unaccounted siblings and a reconstructible body. |

The [reviewed main retry block](https://github.com/apache/solr/blob/004522363321349776d0082f0573027d718d536b/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L732-L781) matched the baseline at lines 731 through 781. Source similarity leaves runtime behavior open. The earlier [paired TLS result](../../solrj_retry_maintainer_brief_20261219.md#evidence-a-reviewer-can-check-in-two-minutes) also matters. Five of nine collection recreation setups failed on the broader guard while its parent passed all nine.

**Shortest useful repeat after restart.** Use one unchanged test overlay on freshly pinned main. Run both dispatch orders with a no-fault control. Preserve the entire trace and compare the same fixture on any separately selected candidate. Vary first-route refusal, earlier successful route, response loss, a delayed sibling and a changed target generation individually. Count attempts, accepted versions, duplicate effects, recoverable calls lost and the final exception or result. Distinguish routing refresh for future work from replay of the current batch. If main no longer reproduces, identify what changed and narrow the recommendation.

**Body and availability controls.** Use [the existing iterator comparison](../reference-checks.md#iterator-controls). Cross materialized list and counting iterator with failure immediately before encoding and after full encoding, keeping the same no-dispatch error, writer, route and two IDs. Count reads, encodes and deliveries on every attempt. Compare read recovery, refusal, collection recreation and outage behavior. Keep synchronous and asynchronous observations distinct. Treat leader forwarding as its own attempt chain. Use [existing assignments](../backlog.md#board-routing) only where the remaining question warrants work.

## Upgrade command and concurrent writes

**6B reviewer.** Trace user writes, maintenance re-adds and the parent POST separately. The [earlier wrapper runs](../../writable-upgrade-2026-12-24/round-five-and-create-20261224.md) saw both copies retain a newer marker after a stale maintenance attempt. Returning from a re-add cannot prove that it applied. The stricter wrapper timing condition remained unmet. [Version conflicts](../../writable-upgrade-2026-12-24/design-check.md) can occur when maintenance wins first.

| Run | What happened | What remains |
| --- | --- | --- |
| [Initial gate](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/report/writable-upgrade-r6b-reconnect-linux-r1-20261225.json) | An interceptor consumed the form body before parsing. | Isolate the harness error from product behavior. |
| [Focused r2](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/report/writable-upgrade-r6b-reconnect-focus-linux-r2-20261225.json) and [r3](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/report/writable-upgrade-r6b-reconnect-focus-linux-r3-20261225.json) | Formatting stopped r2. In r3 a lowercase status lookup returned null. Cleanup could obscure the first assertion. | Preserve first cause and inspect the raw response. Neither result proves a lost document. |
| [Focused r4](https://github.com/nick-boss-tech/solr/blob/08bac4026d391b89996e35eb0be18a37c801b749/r6b-focus-r4/reduced-evidence.md) | Two Overseer tests passed in the recorded evidence. | Resolve the [release discrepancy and missing full receipt](README.md#upgrade-restart). |

The [repaired 6A safety base](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/report/writable-upgrade-r6a-safety-resumed-20261225.json) has its own completed proof. Preserve that result separately from the later reconnect tests.

At [the 6B head](https://github.com/nick-boss-tech/solr/blob/ba76ea17645f1dbcf1dc14e8ba44454cca889233/solr/core/src/test/org/apache/solr/handler/admin/RealCloudRewriteOverlapTest.java#L583-L614), the writer expects successful responses, replication factor two and assigned versions. [Per-copy validation](https://github.com/nick-boss-tech/solr/blob/ba76ea17645f1dbcf1dc14e8ba44454cca889233/solr/core/src/test/org/apache/solr/handler/admin/RealCloudRewriteOverlapTest.java#L706-L755) checks the resulting documents. A lost parent response does not inject a failed application add.

For the [full comparison](https://github.com/nick-boss-tech/solr/blob/9b86748b19e1b86add9a061b16bf0cbd99dcb116/records/gate/writable-upgrade-r6b-reconnect-full-linux-r2-20261225.json), require a single POST and execution, expected child counts and repeated non-deleting reads of the retained ID from another node. Compare delivered, lost, failed restoration and uncertain running child arms. Check both copies for exact acknowledged values, versions and the delete. Require real unpaused overlap, follower observations and actual restored policies. Preserve `UNKNOWN` and `DEFERRED` when required. No witness means inconclusive. Coordinator death and loss of either data host require separate experiments.

## Evidence to return

For each comparison attach a small table with one row per logical item and attempt. Keep sensitive traces in approved restricted storage. Publish sanitized evidence linked to the exact receipt.

| Record | Required detail |
| --- | --- |
| Provenance | Job, base and tested heads, fixture blob, clean state, JVM, transport, mode, seed, fresh logs and XML, skips and exclusions |
| Input | Request and item IDs, initial value and version, handler or processor, route, generation, alternate, writer and body consumption |
| Timeline | Injection point, send, peer receipt, application, acknowledgement, sibling completion, subsequent attempts and final independent reads |
| Outcome | Caller result, counters and versions per copy, uncertainty, availability cost, competing explanation and smallest remaining check |

Return **observed**, **inferred** and **unknown** separately. Report whether the evidence supports closing a hypothesis, isolating a fix, changing a public contract or withholding a safety claim. Preserve failures and negative controls even if a later pass succeeds.
