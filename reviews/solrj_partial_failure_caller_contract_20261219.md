# What a caller can learn from a partially failed update

Source assessment of diagnostic candidate
[`63fad0ff02e7ba855fefc5c3d420f10aac2ebb64`](https://github.com/nick-boss-tech/solr/commit/63fad0ff02e7ba855fefc5c3d420f10aac2ebb64).
This is not a public API guarantee or an executed proof for that head. The
candidate still needs its [Linux gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/solrj-cloud-integrated-streaming-linux-r16-20261219.json).

## Finding

The guard can prevent CloudSolrClient's whole-batch retry and return a failure
after a shard has applied work. It does not give every caller a complete,
uniform account of which operations were applied or can safely be repeated.
The current PR draft says the caller must reconcile possible partial work; it
should also say that the exception alone may not make that possible.

These information limits are largely present in the parent too. The proposed
change makes them newly relevant in some cases where the old client instead
retried and returned success or a different error. It does not prove that an
existing public contract promised per-operation recovery.

## What reaches the caller

| Case | Candidate source behavior | What that does and does not tell the caller |
| --- | --- | --- |
| Parallel direct routes complete, one or more fail | The client waits for the submitted futures, accumulates successful responses locally, builds a `RouteException` with the failed-route throwables and all route requests, and returns it without the merged success response when the guard blocks replay. | `getThrowables()` identifies failed route keys and `getRoutes()` exposes the route request map. In this ordinary completed-futures path, route keys missing from the failures correspond to calls that returned normally. It does not expose those responses, provide per-document outcomes or prove durability. A failed route may itself have applied some or all work. |
| Sequential direct routes, one succeeds before another fails | Earlier responses remain local; the client stops on the first exception and returns the underlying Solr exception or a `SolrServerException` with that failure as its cause. | No `RouteException` or list of the successful and not-yet-sent routes is supplied by this path. The exception alone does not identify every operation to retry. |
| Caller interrupted while waiting for parallel routes | The interrupt flag is restored and the client returns a `SolrServerException` with `InterruptedException` as cause. Submitted tasks are not awaited by that caller before it returns. | Other original routes can still finish afterward. A read immediately after the exception is only a snapshot and does not prove that no later effect will occur. |
| Routed writes complete, later commit or delete-by-query phase fails | The candidate wraps the later failure, suppresses outer replay, and returns a server error with the underlying cause. | Earlier writes may already have succeeded; the caller does not receive their normal per-route responses through this exception. The later operation's effect can be ambiguous too. |

See [route dispatch and collection](https://github.com/nick-boss-tech/solr/blob/63fad0ff02e7ba855fefc5c3d420f10aac2ebb64/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L393-L502),
the [unwrap path](https://github.com/nick-boss-tech/solr/blob/63fad0ff02e7ba855fefc5c3d420f10aac2ebb64/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L792-L800),
and [RouteException](https://github.com/nick-boss-tech/solr/blob/63fad0ff02e7ba855fefc5c3d420f10aac2ebb64/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1789-L1824).
`parallelUpdates` defaults to true, but clients can opt for sequential mode.
The ordinary parallel result above does not describe an interrupted wait or an
executor submission failure.

The route map contains `LBSolrClient.Req` objects whose public `getRequest()`
and `getEndpoints()` methods expose the subrequest and its eligible endpoints.
That can help diagnose a failed parallel route, but an endpoint list is not an
attempt history. Do not assume every eligible endpoint was tried, that a 404
proves every prior attempt was unsent, or that one exception describes every
operation in its subrequest.

## The unsent-cause trap

`RequestNotSentException` describes a particular request that failed before it
was written. It does not automatically describe the original multi-shard batch.
The [r6 controlled trace](https://github.com/nick-boss-tech/solr/blob/0c7c09a1bb47068cccf2c15be05be1b2d40a3532/traces/ROUTE_OBSERVATION.txt)
records an applied A=1 and an unsent B=0, followed by a caller failure. In the
sequential case, the error is a `SolrServerException`; in parallel it is a
`RouteException`. The relevant tests check for an unsent cause in the failure.
This evidence is for r6, with the failure injected at the load-balancer seam;
it is not an r16 runtime result.

An application that scans the cause chain for `RequestNotSentException` and
retries the entire original batch could repeat A even though that cause is
accurate for B. The private `RoutedUpdateFailure` marker is stripped before the
exception reaches the caller. Any wording or future marker must distinguish
the failed attempt, its route, and the original logical request.

## A real caller to examine

The cross-data-center manager is an in-repository example, not proof of a
particular production incident. Its [Kafka consumer](https://github.com/nick-boss-tech/solr/blob/63fad0ff02e7ba855fefc5c3d420f10aac2ebb64/solr/cross-dc-manager/src/java/org/apache/solr/crossdc/manager/consumer/KafkaCrossDcConsumer.java#L482-L528)
can combine updates, and its [message processor](https://github.com/nick-boss-tech/solr/blob/63fad0ff02e7ba855fefc5c3d420f10aac2ebb64/solr/cross-dc-manager/src/java/org/apache/solr/crossdc/manager/messageprocessor/SolrMessageProcessor.java#L95-L162)
submits the resulting request through a CloudSolrClient. It marks exceptions
other than version conflicts for resubmission; the consumer
[resubmits the item](https://github.com/nick-boss-tech/solr/blob/63fad0ff02e7ba855fefc5c3d420f10aac2ebb64/solr/cross-dc-manager/src/java/org/apache/solr/crossdc/manager/consumer/KafkaCrossDcConsumer.java#L620-L640).
So a failure returned by the Cloud guard can be followed by an outer batch
retry. The source establishes that control flow; it does not establish which
mirrored operations are non-idempotent, the effect of intervening updates, or
whether the end-to-end system duplicates data under a specific failure. Those
require a separate workload and execution.

## Maintainer choices and next proof

1. **Narrow contract:** retain the existing exception types, document that a
   failed batch can be partially applied and that nested unsent causes are
   route-scoped. The caller needs application-specific reconciliation or an
   independently justified replay strategy. This limits API changes but does
   not provide automatic recovery or a reliable partial-outcome signal.
2. **Expose partial outcomes:** design a stable result or exception that reports
   what the client knows, including unknown and in-flight states, without
   claiming an applied-or-unsent answer that the protocol cannot supply.
   Consider source/binary compatibility, existing exception catches, privacy,
   and the meaning of non-routable phases. A new API is not justified merely
   by the existence of `RouteException`; it needs a real consumer and tests.
3. **Recover selectively:** only retry subrequests when both the complete
   attempt history and body repeatability establish it is safe. Failed-route
   information alone is insufficient for ambiguous sends. Server-side operation
   identity or deduplication is a larger alternative, not a guarantee today.

My recommendation for this candidate is choice 1 as a minimum, with choice 2
presented as a maintainer decision rather than bundled without an API review.
Do not promise that reads, generic retries, IDs, or version checks always
reconstruct the original operation outcome: concurrent writes, lost replies and
late in-flight work can make that ambiguous. A version precondition can be a
useful part of a specifically designed application protocol, but is not a
general deduplication token.

The smallest additional behavioral proof would pin, on the final head and its
base, the exception class and full cause chain, the two maps and their keys,
per-route attempts, direct counters before and after outstanding tasks finish,
and the result of a deliberate caller retry in a controlled fixture. Cover
sequential and parallel partial success, a B-only unsent cause, an applied B with
lost response, and interruption. This shows the caller boundary; it does not
prove safety for arbitrary external consumers. A separate cross-data-center
integration experiment should only claim actual replay consequences for the
payload and ordering it exercises.
