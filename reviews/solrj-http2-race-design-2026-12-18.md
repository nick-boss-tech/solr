# Designing the Jetty shutdown-race fix

> **21 December follow-up.** The [connection trace](solrj-jetty-connection-liveness-20261221.md) separates the immediate close from the commit-triggered reproducer and examines recovered per-request events. Use it for the timing evidence and [the index](solrj-retry-index.md) for later work. The evidence status below dates to December 18.

Status: design and source audit, not a validated patch. Solr source is pinned to
`58394005b2cb595be3d4df1e22855ba4ccf7d476`; Jetty source is tag `jetty-12.1.14`.
See [the evidence and decision map](solrj-next-decision-2026-12-18.md) for the
current gate reports, raw-log limitations and already-published coordination on
the separate transport PR.

## The actual goal and impossibility boundary

Isaric's HTTP/2 `SocketProxy` loop reported 33 of 200 immediate close races
with a `ClosedChannelException`, no `RequestNotSentException`, and no document
found afterward. This is evidence of unnecessary failures in that setup, not
proof that the original CI write or every matching exception was unapplied.
The controlled applied-then-response-lost diagnostic was reported passing,
but its raw callback and test files have not yet been recovered. A real
two-shard test independently observed an applied increment repeat six times
when another route or subsequent commit failed.

The goal is to recover requests when the evidence and operation semantics
permit it, while not duplicating non-idempotent effects. On an abrupt close
without a protocol-level indication, the client may be unable to determine
whether the server processed the request. [HTTP/2 RFC 9113 section 6.8](https://httpwg.org/specs/rfc9113#GOAWAY)
explicitly describes this uncertainty. A universal promise to transparently
retry the observed failure and never duplicate arbitrary updates requires a
stronger protocol/server contract, not just an exception classifier.

## Jetty-specific opportunity and its limit

Jetty 12.1.14's
[`HTTP2Session`](https://github.com/jetty/jetty.project/blob/jetty-12.1.14/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java)
distinguishes a GOAWAY case from unexpected shutdown: streams above the peer's
last accepted stream ID are failed with `RetryableStreamException`, while an
unexpected input shutdown can fail streams with `ClosedChannelException`.
The [HTTP/2 protocol](https://httpwg.org/specs/rfc9113#GOAWAY) defines the
former as unprocessed at that peer, and separately defines `REFUSED_STREAM`.

The previously missed detail is that Jetty's high-level
[`HttpChannelOverHTTP2`](https://github.com/jetty/jetty.project/blob/jetty-12.1.14/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/internal/HttpChannelOverHTTP2.java#L245-L252)
converts `RetryableStreamException` to
[`RetryableRequestException`](https://github.com/jetty/jetty.project/blob/jetty-12.1.14/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/RetryableRequestException.java).
Jetty's [high-level test](https://github.com/jetty/jetty.project/blob/jetty-12.1.14/jetty-core/jetty-http2/jetty-http2-tests/src/test/java/org/eclipse/jetty/http2/tests/RetryRequestTest.java)
checks that this reaches the client callback after a controlled GOAWAY. The
Solr base's synchronous `HttpJettySolrClient` ultimately wraps an otherwise
unrecognized `ExecutionException` cause in `SolrServerException`; the base
LB's update failover recognizes connect/`RequestNotSentException`, not this
Jetty type. Source reading supports a potentially useful integration point,
but does not establish that the exception reaches SolrJ in every route or
that Jetty has not already retried it. Test the actual SolrJ path.

Do not simply wrap that Jetty signal in the current
[`RequestNotSentException`](https://github.com/nick-boss-tech/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solrj/src/java/org/apache/solr/client/solrj/RequestNotSentException.java):
its documented meaning is that no bytes were written. GOAWAY may instead
establish that a transmitted stream was **not processed**. A separate
known-unprocessed classification, or a carefully reviewed contract change,
preserves that distinction. Check direct versus intermediate server semantics,
exception propagation, sync/async clients and body reconstruction.

This cannot be presented as a fix for Isaric's abrupt `ClosedChannelException`:
that path did not establish GOAWAY or `RetryableRequestException`. Generic EOF,
session shutdown and `ClosedChannelException` still mean unknown outcome
unless an independent guarantee applies.

## Audit the current unsent proof before relying on it

Solr's existing synchronous client observes Jetty's `onRequestCommit`; if its
local boolean is false when some exceptions are handled, it emits
`RequestNotSentException`. The implementation comment treats this as proof
that no bytes reached the server. Jetty's pinned
[`HttpSender`](https://github.com/jetty/jetty.project/blob/jetty-12.1.14/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/transport/HttpSender.java)
calls `sendHeaders(...)`, then advances to the commit notification after the
send callback succeeds. Its HTTP/2 sender can submit HEADERS and initial DATA
together. Solr's
[`JavabinLoader`](https://github.com/nick-boss-tech/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/core/src/java/org/apache/solr/handler/loader/JavabinLoader.java#L85-L134)
processes documents while decoding the input stream.

That ordering makes a specific safety question worth testing: can a concurrent
request-body write failure or response abort be observed while commit
notification is pending, after enough bytes have arrived for a streaming
update to apply? The source read does **not** prove that Jetty actually allows
that combination, that Solr's marker is incorrect, or that it occurred in
Isaric's loop. It does invalidate an unexamined assumption that absence of an
observed completion callback automatically proves no bytes ever reached the
peer. Consult Jetty maintainers if the callback/state-machine guarantee is not
clear. Until this is resolved, avoid widening reliance on that marker without
checking its contract and existing compatibility.

Build a deterministic adversarial test that delays commit notification and/or
the sender's completion, sends a streaming multi-document update with a
controlled partial body, independently verifies the first effect with RTG,
then triggers the client-side failure. Record whether `committed` was observed,
the full chain, marker, request/response callback ordering and final values;
use bounded latches and make sure delaying a callback does not itself prevent
the failure path or change which bytes are sent. An early disconnect that
never applies a document is a control, not proof of the adverse case. If the
adverse scheduling is impossible due to Jetty's state machine, document that
proof and add a test for its invariant.

## Proposed design direction

1. Represent delivery outcome per **attempt** as `known not processed` versus
   `unknown`; successful/error HTTP responses remain separately interpreted.
   Classify an actual documented Jetty retryable-request signal only after
   tracing it through the configured high-level Jetty version and all wrappers.
   Keep connection failures and HTTP/1, HTTP/2, sync and async cases distinct.
   A signal may apply to a stream, not the original Cloud request.
2. At the LB boundary, permit another endpoint for known-unprocessed attempts
   only if the body can be reconstructed; one-shot iterators and custom writers
   need explicit treatment. Keep attempt counts, deadlines, failure reporting,
   zombie-state handling and retry loops bounded.
3. At the Cloud boundary, never promote a failed route's classification to a
   conclusion that all routes and later non-routable work were unprocessed.
   As an initial conservative option, do not resend an entire update when any
   route or earlier phase might already have completed. A more available design
   could retry only the failed, known-unprocessed route after gathering
   concurrent outcomes, but must handle state refresh, new leaders, partial
   results, parallel failure ordering, commit/delete-by-query phases and API
   exception compatibility. Tests on real shard state are required.
4. For **unknown** outcomes, make an explicit operation-level replay decision.
   Options include conservative failure, opt-in, opt-out, or classifying the
   operations Solr documents as retryable under last-write-wins. Maintain the
   documented availability rationale and discuss intervening writes, atomic
   operations, custom processors, mixed requests and body replay. Do not treat
   `_version_=1` as an exact version. No choice produces universal exactly-once
   behavior. If arbitrary non-idempotent operations must be retried even after
   a lost acknowledgment, a durable server-side deduplication protocol would
   need request identity, per-shard atomic recording, replica/leader failover,
   retention and processor-side-effect semantics; that is substantially larger.
5. Keep transport classification coordination with the open
   [transport PR](https://github.com/apache/solr/pull/4829); our existing public
   follow-up says overlapping policy work is held. The experimental `f2aa...`
   candidate is not yet an exact-head green production patch.

## Required regression evidence

* Deterministic high-level Jetty GOAWAY case, followed by the real SolrJ/LB
  integration: observe the exact typed failure, request body, target endpoint,
  alternate endpoint, attempt count and RTG. Verify no duplicate. Add protocol
  `REFUSED_STREAM` separately only if its signal is genuinely preserved; the
  high-level HTTP/2 receiver turns reset errors into an `IOException` text,
  so do not infer typed support from the RFC.
* Immediate proxy close matching Isaric's sequence: preserve exception stack,
  commit/stream callbacks, RTG and attempt count. Repetition may characterize
  the race but zero sightings does not prove it impossible.
* Controlled applied/response-lost and fresh-refused controls, including raw
  XML, per-case event logs and before-replay RTG; compare actual errors, not
  assumed identical stacks. The present tests were reported green but event
  files and a receipt are still missing.
* The adversarial pre-commit/streaming case above and one-shot body/custom
  writer controls, for sync and async LB as applicable.
* Real two-shard sequential and parallel partial success, 503 and invalid
  state, first-error order, one-route known-unprocessed and post-route commit/
  delete-by-query; include base negative proof and a targeted mutant. Preserve
  compatibility of returned errors and show persisted counters.
* Non-idempotent `inc`, full-document last-write-wins with an intervening
  writer, exact version and special values 1/0/-1, suppressed conflicts, mixed
  batches, and update processors. These justify an actual policy decision.

Only after the scope and default are decided should an exact-head Linux gate
cover the production patch, formatting, focused tests and required checks.
