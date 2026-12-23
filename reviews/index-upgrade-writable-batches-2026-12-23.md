# Writable index upgrade: bounded-batch candidate

This is an experimental candidate, not a demonstrated fix. The public draft and our prototype have different collection coordinators. The public draft is still being reworked to keep writes enabled; all observations below concern our fork unless stated otherwise.

## Evidence and hypothesis

The earlier [two-node TEST experiment](index-upgrade-recovery-overlap-result-2026-12-16.md) on fork `72990bfdeb4c84cb75ec1fded7f2f7ee39aa5d1b` ended in a failed collection upgrade with queue-stall errors, one old follower segment, and a retained leader policy. Five observed recovery-overlap writes were preserved; that does not establish whole-index integrity. The run did not identify the exact stream at the detector threshold. It does not prove concurrent writes caused the failure.

The [isolated HTTP/2 fixture](index-upgrade-stream-http2-2026-12-16.md) shows the same response-completion-based detector reports a stall both while a synthetic receiver is reading the same request and while a receiver is blocked. Its one-second timeout and synthetic receiver do not establish what happened in the cloud run.

In the fork, upgrade re-adds use one distributed processor per eligible segment and finish it only after iterating the segment. A stream can continue to accept many updates before producing a response; the detector counts completed responses, not receiver progress. This makes a long segment a plausible way to encounter the ambiguity, not proof that it explains the observed cloud failure.

## Candidate and limitations

The [experimental branch](https://github.com/nick-boss-tech/solr/tree/526d6254779b47fe3d7beaea7c653d64a26163c4) finishes and closes the SolrCloud processor after at most 64 document re-add attempts, then opens a new request and processor for the next batch. Standalone keeps the existing per-segment batch size in ordinary cases. Each re-add still carries the version from the searcher snapshot and uses the same distributed update path. The collection is not switched to read-only, and the shared detector code is unchanged. The new tests attempt writes between batches and inject failure after one completed batch; they also check replica results and failure policy retention. They have not run yet.

This may shorten a continuously produced stream and periodically force response/error handling, but 64 bounds documents, not bytes, time, or the number of requests in flight elsewhere. A slowly consumed or genuinely blocked batch may still trigger the same queue-stall check; conversely an empty queue suppresses that particular check while a stream is still in flight. Shorter batches can therefore change which timeouts are exercised, and the unchanged detector alone is not proof that blocked replicas are still detected promptly. The batching threshold is a prototype choice, not a measured optimum. Recreating processors also changes per-request lifecycle for custom update chains and may affect performance or side effects. Failure while finishing a batch, concurrent updates at a boundary, and downstream recovery need explicit evidence.

## Next evidence

1. Run [the focused functional gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/index-upgrade-bounded-batches-linux-r1-20261223.json) on the exact candidate and inspect the new tests' XML as well as the existing core suites, formatting and root check. A pass is only small, simulated-segment correctness.
2. Build a deterministic isolated control that actually exercises the candidate's upgrade path with a receiver that makes slow bounded progress and one that stops reading. Compare against the base at matched settings, document sizes and timing. Verify task termination, error propagation and cleanup in the blocked case; do not call client-side queue acceptance a replicated write. The earlier loopback fixture does not invoke this upgrade batching implementation and cannot serve as the candidate test by itself.
3. If the targeted control supports the candidate, run an isolated representative genuine old-segment collection upgrade with concurrent writes, per-replica document/version and policy checks, and failure handling. A live TEST rerun uses the separate operation runbooks and fresh authorization/preflight as applicable; historical state or a prior backup cannot be assumed current.

No Gradle tests, live workload, or upstream post were made during this investigation. The separate policy gate targets the parent commit; its result cannot prove this new head. No choice is made here to disable timeouts, generalize a shared-client change, or report the historical stream failure as resolved.
