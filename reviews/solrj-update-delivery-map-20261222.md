# How a SolrJ update reaches Solr

22 December 2026 · [Design choices](solrj-update-design-decisions-20261222.md) · [Research index](solrj-retry-index.md) · AI-assisted source and evidence guide

**Start with two IDs.** Seed document D. Construct a fresh `UpdateRequest` with an iterator that supplies document I. Add `deleteById(D)`. The IDs are different so that the outcome does not depend on add/delete ordering. Look for I and D on their leaders after the call. The [two-shard fixture][fixture] also records which request got serialized and whether the iterator was consumed.

| Same logical request | Caller saw | I added | D deleted | Where to look |
| --- | --- | --- | --- | --- |
| Cloud direct shard routing, either writer | Success | No | Yes | The route builder produced a delete request. The original iterator never reached the writer. |
| Direct HTTP or general Cloud, JavaBin | Success | Yes | Yes | The original body reached the codec with no document map. |
| Direct HTTP or general Cloud, XML | Multiple roots error | Yes | No | The writer emitted separate elements. The first effect was visible when parsing failed. |

The [matched runs](solrj-mixed-delivery-receipt-review-20261222.md) used two heads and two seeds with sequential Cloud dispatch. All 30 normalized outcomes agreed across the four runs. The table selects one case family. In [two of eight routed observations](solrj-mixed-delivery-receipt-review-20261222.md#second-pass-on-the-fixture), the delete route targeted the same shard as I. The omission still occurred. There was no injected transport failure. Replaying the same routed request would still lack I. Rejecting every iterator with a delete would break the second row.

## Trace one call

The diagram follows built-in clients and the principal decisions for an ordinary collection update. The arrows show who makes each choice. A writer may run during transmission.

```mermaid
flowchart TD
  U["UpdateRequest — docs, iterator, deletes, options"] --> C{"Client entry point"}
  C -->|Direct HTTP| H["HTTP client and request writer"]
  C -->|Standalone LB| L
  C -->|Cloud| O["Cloud outer attempt — resolve collection and state"]
  O --> R{"Use direct shard requests?"}
  R -->|Yes| S["Per-shard requests, then any later commands"]
  R -->|General path| G["Original request"]
  S --> L["Load balancer — choose an endpoint for this request"]
  G --> L
  L --> H
  H --> P["Solr loader → processors → leader and replicas"]
  H -.->|LB transport failure| F{"Try another endpoint for this route?"}
  F -->|Eligible| L
  F -->|Cloud request failed| A["Cloud collects outcomes"]
  P -->|Cloud route result| A
  P -->|Standalone result| Z["Caller"]
  H -.->|Direct HTTP failure| Z
  F -->|Standalone failure| Z
  A -->|Failure| B{"Refresh state or repeat the whole request?"}
  B -->|Replay| O
  A -->|Response| V["Check any state hint and return result"]
  V -.->|Lookup throws| B
  V -->|Result| Z
  B -->|Stop| Z
```

Direct HTTP has no Cloud or load-balancer retry loop. A standalone load balancer stops at its own boundary. For those calls, read only the applicable part of the diagram. Cloud can also fail locally before dispatch, for example when configured to require leaders. Parallel route submission can leave work in flight when a caller is interrupted.

## Source landmarks

Links below pin [Apache main at 6cc87d2][main]. The Linux experiments each used their own recorded revisions. Comparing this source with the [Apache anchor of the mixed test][base] shows the same request, writer, route builder and transport paths inspected here. Collection and HTTP provider fallback changed. This comparison does not substitute for running the tests on the new revision.

| Decision | Source | What a reviewer should check |
| --- | --- | --- |
| What did the caller supply? | [Iterator add][add], [bean iterator][beans], [request fields and clear][clear], [setter][setter] | Both helpers start fresh. A caller building a request can set more than one source. `clear()` empties existing maps and leaves the iterator field alone. Keep empty, absent and consumed distinct. |
| Which request reaches the writer? | [Builder defaults][defaults], [Cloud selection][choose], [route construction][route], [fallback][fallback] | The default builder prefers leaders and parallel updates, and permits alternatives. Iterator alone supplies no route. A routable document or delete ID can create a child request without the iterator. A null route normally falls back, subject to the leaders-only check. |
| What goes into the body? | [Default HTTP writer][defaultwriter], [empty check][empty], [JavaBin writer][binwriter] and [codec][codec], [XML writer][xml] | A non-null iterator passes the empty check. JavaBin selects a non-null map even if empty. XML gathers the iterator and can write successive top-level elements. Inspect actual document IDs and per-document options before considering replay. |
| Can this endpoint be replaced? | [Synchronous LB][lb], [async LB][async], [Jetty sync send][jetty], [unsent marker][marker] | The LB can change endpoints within one request. Check the exact failure chain, any earlier attempts and whether a second serialization is possible. A local commit callback does not establish receipt or application at Solr. |
| What took effect? | [XML loader][loader], [distributed add][process], [forwarding][forward], [server retry][distributor] | Parsing can trigger processors before the entire stream is valid. A receiving node can forward. A leader can apply before a downstream failure. Server retries have their own state and version rules. Inspect leader effects separately from responses and replication. |
| What else may have run? | [Parallel and sequential routes][routes], [later commands][later], [outer replay][outer], [stale-state recovery][stale] | Record all routes, including pending futures and later delete-by-query or commit work. A failure on one route can reach the outer loop, which has the original request. A fresher address says nothing about prior effects. |
| Did a reply already arrive? | [State hint after send][hint], [collection fallback][cache], [merged change][merged] | The general path can refresh before returning an existing reply. A refresh error can reach the send catch. Cached state can now keep the lookup working. A missing entry or interruption can still surface an exception. |

A search for `setDocIterator` under `solr/` at this revision found the setter and the two fresh-request helpers above. [TestUpdateRequestCodec.testIterable][iterable] puts an iterable in a field on one document. It does not exercise a request-level iterator. The [earlier batching discussion][history] shows that people considered mixed operations. Neither source establishes current use in external clients.

## Follow the evidence across failures

| Observation | Inference the client can make | Limit |
| --- | --- | --- |
| [Real peer, seed A][peerA] and [seed B][peerB] gave the synchronous LB a closed channel both before and after an increment. The core counter was 0 or 1. | The error alone cannot decide whether another increment is safe. | The effect came from the fixture's independent counter. A caller normally lacks that observation. |
| In the same runs, connection refusal recovered at the alternate with one effect. An excluded GOAWAY stream had a typed Jetty failure. REFUSED_STREAM surfaced as I/O failure in the synchronous LB. Neither rejection triggered that failover. | Separate [peer evidence of non-processing][rfc] from the no-bytes marker. Bind it to the exact stream. | A second write of the consumed iterator did not reproduce the body. These [controlled h2c tests][peer] used a single core. They did not establish TLS, replication or Cloud behavior. |
| In [two-shard controls](solrj_retry_maintainer_brief_20261219.md), A applied, B failed before sending, and whole-batch replay returned success with A=2 and B=1. An earlier guard left A=1, B=0 and returned an error. | Knowing B did nothing cannot authorize repeating A. | A controlled failure demonstrated the risk. The guard prevented a duplicate but left the caller with incomplete work. |
| [An outage comparison](solrj-update-outage-r2-review-20261221.md) observed a reply followed by a refresh error with one send and one effect. | The update outcome and the state lookup outcome are separate. | A controlled general path, incomplete execution provenance and older heads. It did not demonstrate a duplicate during that outage. |

The [SolrCloud guide][consistency] describes per-document atomicity and partial batches. A full replacement can converge under last-write-wins while still overwriting an intervening change. An increment can repeat. [Server processors](solrj-replica-loss-recovery-20261221.md#second-pass-on-server-side-processing) can also turn plain input into non-idempotent work. Do not infer a universal replay policy from the shape of an add.

## How to extend the map

For each new case, record the source commit and client configuration, then follow one logical call through **original operations → route and phase → endpoint attempt → serialized operations → observed effects → caller result**. Include pending work and the recovery control. Use distinct IDs, iterator read counts, a seeded delete target and an increment where repetition matters. Keep an unobserved effect marked unknown. A writer copy is not a packet trace. A leader real-time get establishes visibility at that instant, without proving replication or durability.

Use the [decision guide](solrj-update-design-decisions-20261222.md) to decide which evidence warrants changing a default. The [earlier map](solrj-retry-internals-map-2026-12-18.md) covers additional server and version details on older sources.

[add]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/SolrClient.java#L183-L197
[beans]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/SolrClient.java#L365-L388
[clear]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/request/UpdateRequest.java#L51-L81
[setter]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/request/UpdateRequest.java#L349-L351
[defaults]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1314-L1323
[choose]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L901-L931
[route]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/request/UpdateRequest.java#L222-L320
[fallback]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L282-L312
[defaultwriter]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/impl/HttpSolrClient.java#L92-L100
[empty]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/request/RequestWriter.java#L75-L82
[binwriter]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/request/JavaBinRequestWriter.java#L34-L62
[codec]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/request/JavaBinUpdateRequestCodec.java#L65-L85
[xml]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/request/XMLRequestWriter.java#L76-L199
[lb]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L571-L704
[async]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBAsyncSolrClient.java#L181-L240
[jetty]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L498-L566
[marker]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/RequestNotSentException.java#L22-L31
[loader]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/core/src/java/org/apache/solr/handler/loader/XMLLoader.java#L112-L230
[process]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/core/src/java/org/apache/solr/update/processor/DistributedUpdateProcessor.java#L221-L249
[forward]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/core/src/java/org/apache/solr/update/processor/DistributedZkUpdateProcessor.java#L265-L344
[distributor]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/core/src/java/org/apache/solr/update/SolrCmdDistributor.java#L406-L411
[routes]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L315-L377
[later]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L378-L417
[outer]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L707-L781
[stale]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L795-L883
[hint]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L688-L709
[cache]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1131-L1164
[iterable]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solrj/src/test/org/apache/solr/client/solrj/request/TestUpdateRequestCodec.java#L117-L155
[consistency]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solr-ref-guide/modules/deployment-guide/pages/solrcloud-update-consistency.adoc#L56-L93
[fixture]: https://github.com/nick-boss-tech/solr/blob/78b7c278bc4a97ae6b14de3818273bf9ab24a596/solr/core/src/test/org/apache/solr/cloud/MixedUpdateDeliveryDiagnosticTest.java#L274-L343
[main]: https://github.com/apache/solr/tree/6cc87d2fdef8dabaf26fdb34991a39de90af71bf
[base]: https://github.com/apache/solr/tree/9bc9b0b167a336a5090169ea623ef63502762c6c
[merged]: https://github.com/apache/solr/commit/ea14881e1f048e141790e11386b03d82aee551ce
[history]: https://issues.apache.org/jira/browse/SOLR-1162?focusedCommentId=12708789#comment-12708789
[peer]: https://github.com/nick-boss-tech/solr/blob/f2b31b9a998b7f6d586a21a083f1f731adf4b229/records/receipt/solrj-real-peer-linux-r1-20261221-receipt.json
[peerA]: https://github.com/nick-boss-tech/solr/blob/75c12d84b0a6fac5b30059935ca7eb610e3a3f41/solrj-real-peer-linux-r1-20261221/01-seed-a/rows.json
[peerB]: https://github.com/nick-boss-tech/solr/blob/75c12d84b0a6fac5b30059935ca7eb610e3a3f41/solrj-real-peer-linux-r1-20261221/02-seed-b/rows.json
[rfc]: https://www.rfc-editor.org/rfc/rfc9113.html#section-8.7
