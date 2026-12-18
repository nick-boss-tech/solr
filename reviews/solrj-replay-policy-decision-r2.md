# When should SolrJ repeat a request?

**Decision proposal for [SOLR-18341][ticket] · 18 December 2026 · AI-assisted draft** · [Assignment][boardsource]

**Stop automatic replay of a split update once any part may have applied.** Keep safe first-send recovery. For the wider redesign, require explicit permission to repeat a write whose result is unknown. Let ordinary read-only queries keep recovering automatically. A caller should be able to tell when some work may already have completed.

Bring the [design and recovery controls][brief] to the development list and a SolrCloud reviewer first. Keep the initial code change limited to Cloud. It addresses a demonstrated duplicate write without requiring a new public API or an answer to every shutdown failure. The wider default would expose more errors, especially on single-route writes. Decide its release and migration separately.

## What must stay recoverable

A refusal before the first send can be harmless if an alternate destination is healthy and the writer still has the complete body. In that case require a successful retry and one application. Pair that case with a write applied before its response is lost. The latter must surface the uncertainty without a second increment. Preserve [randomized replica coverage][random] alongside both controls. A test suite that stays green with every retry disabled cannot support this proposal.

The [503 change][widen] was intentional. Treat a first-route 503 in a split update as a separate review choice from replay after a completed route. The [current guard][routecheck] can decline recovery even before a single write applies. Measure that cost against the unchanged single-route path and show it in the migration notes.

## Evidence for the Cloud change

A client sends two increments. Shard A applies its increment. A test double at the load balancer rejects the first attempt on B before sending it. B would accept a second attempt. A successful response ought to leave one increment on each shard.

| Linux run | Evidence | Decision |
| --- | --- | --- |
| Baseline | Both [parallel][parallel] and [sequential][sequential] runs reported success. A reached 2 and B reached 1. The suite had [12 failures in 25 tests][basecount]. | A failure that describes B cannot justify repeating A. |
| [Candidate][candidate] | The [core log][core] reports 25 tests successful. The [test][assertions] permits either safe recovery with A=1 and B=1 or an explicit failure with A=1 and B=0. | For this injected fault the [guard][candidateguard] selects the failure path. The summary alone cannot tell us which branch ran. Preserve the per-request output. |
| [Sequential guard removed][mutation] | The [duplicate returned][mutdup] with A=2, B=1 and caller success. The [parallel control][mutcontrol] reported A=1, B=0 and an exception. [One of three tests failed][mutcount]. | The sequential regression detects removal of the guard. This mutation does not validate every parallel condition. |

The core test sources match across the three revisions. The mutation removes only the completed-shard check. The logs use the same seed. This experiment establishes a failure mode under injection. It does not measure its production frequency or reproduce the original shutdown race.

**Availability cost.** Stopping leaves B unfinished even though a second try would work here. Retrying B alone could recover both writes. Adopt that alternative only when the client can identify the remaining operations after a leader or routing change, reconstruct B, account for outstanding attempts and preserve later commit or delete-by-query semantics. Until then, return the cause, refresh stale routing information and let the application reconcile the batch. An application that blindly retries the exception can still duplicate A.

## Apply the decision ladder to each retry

The [decision ladder][ladder] settles one issue with the failed baseline and mutation. One route’s refusal cannot authorize replay of a batch. [The ticket][ticket] asks requests to declare whether repetition is acceptable. That answers the effect question below. Choosing how much recovery to give up still requires a policy judgment.

1. **Choose the work.** Identify the exact endpoint attempt, logical route or full request that would repeat. Exclude work known to have completed. If the only available operation repeats completed work, stop. A planned route that never started does not count as sent.
2. **Check the history of that work.** Include earlier endpoints, parallel futures and earlier Cloud rounds. A final refusal cannot clear an earlier lost response. An outstanding attempt can still finish. Stop on cancellation or interruption and preserve the interrupt flag.
3. **Check the body.** Require an untouched or reproducible payload, including parameters and every part. A writer can consume input before the connection succeeds. Stop if an equivalent next body cannot be provided.
4. **Check the effect.** If every relevant attempt was unprocessed, even an increment can be sent. If any attempt has an unknown result, require explicit permission to repeat its effects. Completed and outstanding routes still block full replay.
5. **Check the failure and budget.** Retry only a recoverable failure with a valid destination, time and attempts left. Pass the remaining budget down. Count actual sends across layers, preserve the cause and stop when the budget expires. Refreshing a cache need not send another write.

### Scope and input to that decision

| Situation | Recommended behavior |
| --- | --- |
| First sequential attempt refused before send | If the body is available and there was no earlier ambiguous attempt, allow bounded failover. A second planned shard does not prevent this. |
| All parallel routes failed before processing | Require evidence for every submitted route and every underlying attempt. Allow a bounded retry if all bodies are available. Missing evidence makes delivery unknown. |
| Several endpoints, only the last error visible | Keep the route outcome unknown. The [candidate][routecheck] conservatively declines split replay even when every endpoint might have refused. Carry complete attempt history to recover that availability later. |
| A succeeds, B fails, or a later commit or delete-by-query fails | Preserve the error and refresh stale state where appropriate. Never restart the completed writes. Check all causes for stale state. The candidate [separates later operations][later] and [returns the cause][result]. |
| HTTP 503, 404 or stale state | A status can justify refreshing the destination. It cannot by itself establish non-processing. The candidate keeps existing single-route recovery and can expose more shutdown errors on split writes, even when a node really did reject the write before applying it. The broader policy would stop ambiguous writes by default there too. |
| HTTP/2 GOAWAY or REFUSED_STREAM | [HTTP/2][rfc] lets a client treat an excluded stream above the last stream ID or a valid REFUSED_STREAM as unprocessed. Require a reliable signal for this request. An in-range stream can still finish. Preserve the narrower meaning of [RequestNotSentException][unsent] for zero bytes written. |
| Lost response, EOF or closed channel | Treat delivery as unknown absent stronger evidence. A missing callback or empty direct read cannot settle it. Preserve the distinction between a known partial batch and an unknown single-write outcome. |

## Three defaults on the same requests

The table holds scope, body availability, destination and budget constant. It compares a lost response after one attempt, with a repeatable body and no outstanding work. For the current-default column, assume an eligible Cloud collection request and a socket error that the existing retry loop accepts. The opt-out in C would stop that replay. These are design predictions.

| Request | A · Explicit permission for writes | B · Classify contents as proposed in the ticket | C · Keep current rules with an opt-out |
| --- | --- | --- | --- |
| Ordinary read-only query | Retry | Retry | Retry |
| Atomic increment or scalar list append | Stop by default | Stop, including inside nested documents | May repeat silently |
| Replacement, atomic set or delete by ID | Stop unless the application accepts last-write-wins | Retry | May retry |
| Delete by query | Stop by default | Retry, potentially deleting newly matching documents | May retry with the same risk |
| Mixed request with a nested increment | Stop | Stop the entire request if the scan finds it | May repeat the increment |
| Replacement with a processor that emits an external event | Stop by default | Payload alone suggests retry and can emit twice | May emit twice |

**Choose A.** Both A and B would stop the observed increment. The reason to prefer A is the missing information about other writers and processors. B recovers more ordinary writes. C reduces disruption during upgrades. The [consistency guide][guide] explicitly accepts last-write-wins for replacements and deletes by ID and warns about concurrent writers. A caller can knowingly accept that contract. SolrJ cannot infer it from a document. The [intervening-write test][vtests] makes the tradeoff concrete. It sets a field to 3, sets it to 7, then repeats the first write. The assertion expects 3. In another case a repeated delete removes a document that a writer recreated. A custom processor can repeat an external effect even if the final document looks identical.

For A, classify only operations whose read-only semantics the implementation can establish. Treat admin, security, streaming and unspecified calls as conservative by default. A GET verb or a caller-supplied type cannot certify a custom handler. Even a [query request][qpath] can select a different handler. B would require recursive inspection of child documents, mixed operators and future extensions, with unknown cases rejected. C leaves existing applications exposed until they opt out.

## Smallest public contract worth considering

Keep the first Cloud fix internal. For the subsequent request-policy change, give [SolrRequest][request] one overridable answer to the ticket's question. The name below is illustrative.

```java
/** May SolrJ repeat this operation if its previous outcome is unknown? */
public boolean isRetriable() {
  return false;
}
```

A known read-only operation can override this to return true. A caller can opt in through a request subclass or policy wrapper. A transparent wrapper delegates the answer. A wrapper changing the operation must reassess it. Carry the answer from the original operation through route construction. Capture the permission once per logical operation. A true result grants permission only. It cannot make a stream reusable, authorize restarting a partial batch or turn a permanent error into a transient one.

Internally, record whether each attempt was unprocessed, completed, still running or uncertain. Keep the writer's ability to supply the next body separate. Preserve existing failure types and causes in the Cloud patch. For the wider change, expose a machine-readable distinction between possible partial completion and an unknown outcome, with the original cause. Neither result should tell a caller to resubmit automatically. Avoid putting payloads or credentials into diagnostics.

### Bodies and version checks

| Input | What the client must establish |
| --- | --- |
| Materialized documents | The actual writer can recreate the same logical update from stable data. A mutable document map is insufficient. The [writer probes][btests] compare built-in writers and a custom writer that consumes its source. |
| Iterator or one-shot stream | After consumption, decline automatic replay unless a supplier can recreate the original input. [Iterator-only updates][routes] lack routable entries. The routing condition checks document and delete maps, so handle mixed iterator and materialized inputs explicitly. |
| Streaming or wrapped request | A [string can be written again][stream]. Reopening a file only works if its content stayed stable. [Wrappers][wrapper] delegate content. Check the configured [writer][writer] for the actual request. Avoid unbounded buffering. |
| Version preconditions | [Version 1][versions] means the document must exist. A second increment can succeed. A value greater than 1 requires an exact match. A 409 could mean the first attempt succeeded or someone else wrote. With `failOnVersionConflicts=false`, success can hide skipped documents. The [version tests][vtests] illustrate why a positive version cannot establish batch safety. |

## Where the rule must apply

The [pinned diagnostic source][source] adds only body probes to [the reproduction base][base]. Several details differ from the original ticket description.

- **Load balancer.** [Synchronous request lists][sync] and [asynchronous lists][async] restrict updates and admin calls that do not require a collection. They do not give every security or unspecified request that protection. Inspect both [synchronous][syncfail] and [asynchronous][asyncfail] exception handling. The separate [live-server overload][live] can move on after I/O failures without the same type check. Apply the decision at all three entry points, including the path used when a caller passes a request directly instead of supplying an endpoint list.
- **Cloud.** [Leader routing and parallel updates default on][defaults]. [Direct updates][direct] submit synchronous load-balancer requests in parallel or sequentially, then may send a separate final operation. The [outer loop][outer] excludes some requests, including admin without a collection and non-GET V2 calls. It checks [nested causes][cause] and has [five retries by default][budget]. The [503 expansion][history] deliberately improved recovery. Keep that benefit for safe operations. Apply the decision before each repeat, including [stale-state retries][stale].
- **Transport.** [Synchronous Jetty][jetty] consults the commit callback for selected failures. [Asynchronous Jetty][jettyasync] has a different completion path. [JDK body publication][jdk] also needs independent checks. Do not infer equivalent behavior across transports. Keep error classification separate from permission to repeat the operation.

## Proof and remaining choices

The [Linux archive][archive] records [nine Jetty tests][protocol], body runs of [four][body1] and [twenty][body2] tests, and [two intervening-write tests][versionrun] as successful. The log checksums match the manifest. The archive lacks per-test XML and output for these runs. It cannot substantiate individual callback orders, stream IDs, exact exceptions or skipped methods. The [protocol fixture][protocoltest] checks rejection and counts applications at a synthetic peer. Its alternate-endpoint control exercises that endpoint separately. A green suite alone cannot demonstrate successful failover.

1. **Before presenting the Cloud patch as verified**, complete the [six SolrJ suites][gate] that the [runner omitted][cfixed], the focused caller observations and the [repository check][bs]. The [formatter passed][spots] in both modules. See the [new assignments][index] for exact scopes. Preserve per-command exits, XML, per-test output, route attempts, counters and caller errors. Record receipts at the tested heads.
2. **Before enabling new transport retries**, show the exact rejection survives each supported path and sends the same body to a second peer once. Pair it with an applied-write/lost-response control that never replays. Check one-shot writers after a connection failure and verify the last refusal cannot hide an earlier ambiguous attempt. The [shutdown smoke checks][shutdown] can investigate ambiguous events separately.
3. **Before changing the default**, test the proposed policy across both load-balancer APIs, Cloud, wrappers, custom writers, processors and concurrent updates. Include a mutation that bypasses each new decision. Document that an application retry starts a new history. For an ambiguous increment, reconcile against an application operation record if available. Reading a shared counter alone cannot attribute an increment.

## Decisions for maintainers

For the [Cloud draft][pr], decide whether the availability cost on a first-route 503 is acceptable. A more selective implementation must distinguish an explicit refusal before processing from a lost response. A later request policy should give read-only queries and known replayable writes useful recovery without creating a blanket exception for all non-updates.

Should the conservative write default ship immediately in the target release or first as an opt-in with a scheduled default change? I recommend the safer default in the next release that permits the migration, with explicit last-write-wins opt-in. If transparent recovery of B is essential, require the route-only proof above before offering it. Durable operation IDs and server deduplication would need a separate design.

[PR 4829][overlap] was open at review. The [existing coordination note][hold] holds overlapping public policy work until it lands. Recheck the merged code and agree on the scope before proposing an upstream change. This decision record makes no claim of maintainer approval.

[ticket]: https://issues.apache.org/jira/browse/SOLR-18341
[boardsource]: https://github.com/nick-boss-tech/solr/blob/49161987ab573ad771847c700ca770ebc04645a3/records/assignment/solrj-replay-policy-design-r2-20261218.json
[brief]: solrj_retry_design_choices_20261218.md
[random]: https://github.com/apache/solr/pull/5098#issuecomment-7776975230
[widen]: https://github.com/apache/solr/pull/5315
[routecheck]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L256-L279
[parallel]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L1001-L1012
[sequential]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L3086-L3097
[basecount]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L3314-L3318
[candidate]: https://github.com/nick-boss-tech/solr/compare/4ddf60e1cf75c8c5b655dd2683ffbaaec546a619...5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3
[core]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/boundary.log#L81-L105
[assertions]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L216-L278
[candidateguard]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L413-L455
[mutation]: https://github.com/nick-boss-tech/solr/commit/f6e13864cad76186380565715a997c35d7b5d497
[mutdup]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/mutation.log#L549-L560
[mutcontrol]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/mutation.log#L405-L412
[mutcount]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/mutation.log#L673-L677
[ladder]: https://github.com/nick-boss-tech/solr/blob/0d91325c0c618abb14f4be29884fc681cf07886b/material/decision-ladder.md
[later]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L471-L492
[result]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L787-L795
[rfc]: https://www.rfc-editor.org/rfc/rfc9113.html#section-8.7
[unsent]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/RequestNotSentException.java#L22-L32
[guide]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solr-ref-guide/modules/deployment-guide/pages/solrcloud-update-consistency.adoc#L86-L93
[vtests]: https://github.com/nick-boss-tech/solr/blob/0bc0f16823acf220ad8880c9a692f06c6c41c212/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/HttpJettySolrClientProxyTest.java#L183-L326
[qpath]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/request/QueryRequest.java#L36-L64
[request]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/SolrRequest.java#L97-L120
[btests]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/test/org/apache/solr/client/solrj/request/UpdateBodyReconstructionTest.java#L35-L102
[routes]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/request/UpdateRequest.java#L222-L266
[stream]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/request/StreamingUpdateRequest.java#L28-L74
[wrapper]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/WrappedSolrRequest.java#L104-L162
[writer]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/request/JavaBinRequestWriter.java#L35-L50
[versions]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solr-ref-guide/modules/indexing-guide/pages/partial-document-updates.adoc#L338-L347
[source]: https://github.com/nick-boss-tech/solr/tree/106879d20323d38d9f74262fbd372d82169a72b2
[base]: https://github.com/nick-boss-tech/solr/tree/58394005b2cb595be3d4df1e22855ba4ccf7d476
[sync]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L571-L593
[async]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBAsyncSolrClient.java#L63-L91
[syncfail]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L633-L686
[asyncfail]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBAsyncSolrClient.java#L182-L238
[live]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L827-L920
[defaults]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1300-L1308
[direct]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L314-L410
[outer]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L706-L780
[cause]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L208-L215
[budget]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L96-L98
[history]: https://github.com/nick-boss-tech/solr/commit/3b22901c4ece2c2dd7bc9e4d3c34f651371e095b
[stale]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L795-L884
[jetty]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L503-L559
[jettyasync]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L388-L471
[jdk]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/impl/HttpJdkSolrClient.java#L299-L380
[archive]: https://github.com/nick-boss-tech/solr/tree/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218
[protocol]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/protocol3.log#L76-L91
[body1]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/solrj-body-reconstruction-linux-r1-20261218-1.log#L49-L62
[body2]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/solrj-body-reconstruction-linux-r1-20261218-2.log#L51-L64
[versionrun]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/solrj-intervening-writes-linux-r1-20261218-1.log#L52-L67
[protocoltest]: https://github.com/nick-boss-tech/solr/blob/2048998511118efe150b2f139ebcd1acd4c193e5/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/HttpJettyProtocolOutcomeTest.java#L72-L210
[gate]: https://github.com/nick-boss-tech/solr/blob/49161987ab573ad771847c700ca770ebc04645a3/records/gate/solrj-cloud-boundary-linux-r2-20261218.json
[cfixed]: https://github.com/nick-boss-tech/solr/blob/49161987ab573ad771847c700ca770ebc04645a3/records/report/solrj-cloud-boundary-linux-r2-20261218.json
[bs]: https://github.com/nick-boss-tech/solr/blob/b2c5b514a7a589412dccd7c9db69bad5efd5730d/records/report/solrj-cloud-boundary-build-linux-r2-20261218.json
[spots]: https://github.com/nick-boss-tech/solr/blob/da7fda94630cc7c847feff72f2c28d6ef08836f1/recovery-20261218/build-spotless.log#L7-L13
[index]: solrj_retry_round3_20261218.md
[shutdown]: https://github.com/nick-boss-tech/solr/blob/49161987ab573ad771847c700ca770ebc04645a3/records/report/solrj-shutdown-fixture-dev-r2-20261218.json
[pr]: solrj_retry_pr_body_20261218.md
[overlap]: https://github.com/apache/solr/pull/4829
[hold]: https://github.com/apache/solr/pull/4829#issuecomment-5920255594
