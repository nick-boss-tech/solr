# Durable duplicate suppression for document updates

Unnumbered SIP discussion draft · 25 December 2026 · [Paused handoff](README.md) · [Earlier design comparison](../../solrj_retry_durable_dedup_design_20261220.md)

**Decision requested.** Does a supported workload need to repeat an operation with an unknown outcome and still obtain one logical effect across leader changes? What cost and retention window would make that guarantee useful?

## The failure to solve

The leader applies an increment and its reply disappears. The caller cannot reliably distinguish this from an attempt that never arrived. Saving an operation key before applying the increment can suppress an operation that never happened. Saving it afterward can leave a window in which the increment runs twice. Concurrent copies can race even without a crash.

**Proposed experiment if the need is established.** Bound the first model to one shard, one named operation and a fixed retention window. Bind a caller-provided key to an authorized scope, target generation, item and canonical payload. Couple the recorded identity, effect and recoverable result through a demonstrated atomic commit or equivalent recovery protocol. An administrative async ID and a document version each serve other purposes.

| Retry condition | Candidate behavior to test |
| --- | --- |
| Same identity and payload within retention | Return the prior result once verified, without reapplying the effect. |
| Same key with incompatible payload, target generation or authorization | Reject the conflict or deny access without leaking the stored result. |
| Concurrent attempt, uncertain ownership or incomplete recovery | Prevent a second effect. Report pending or unknown when the result cannot be established. |
| Expired history, restore or unsupported peer | Make the guarantee boundary visible. Specify how an old key can be distinguished from a new one before promising rejection. |

## Questions that determine feasibility

1. Is identity per item, route or request? How do splits, alias changes, reordering, partial success and later commits preserve identity? A one-shard result establishes no cross-shard atomicity.
2. What survives a leader election, log replay, recovery, backup restore and loss of a data host? Must replicas retain outcomes with effects? Does the acknowledgement point have to move?
3. Are external processor effects, arbitrary scripts, deletes by query or streaming bodies supportable? Exclude effects the protocol cannot protect. Specify a safe response for unsupported clients and mixed-version clusters.
4. Can an application already satisfy the requirement with reconciliation, conditional writes or an application-owned ledger? What are the incremental storage, write latency and availability costs?

## Evidence and stop condition

The storage and replication reviewers should start with a written failure model and an independent record of intended edits. Consult [E1 and E2](../../writable-upgrade-2026-12-24/pr-sequence.md#e--durability-requires-its-own-decision) and the [longer-term durability goal](../../writable-upgrade-2026-12-24/wishlist.md). Track two separate invariants. An operation must not apply twice within the agreed scope. An acknowledged effect must survive the specific failures the project promises to tolerate. Either can fail independently.

On disposable clusters compare single send, concurrent duplicates, failure before and after each persistence boundary, lost response, isolation and election, restart, replay, expiry and key conflict. Include both NRT/NRT and TLOG/TLOG for a host-loss claim. Compare the old leader and survivor after convergence. Count missing, duplicate and unknown outcomes and measure latency, retained bytes, cleanup and recovery time against ordinary writes.

Seek a maintainer decision before changing persistence or acknowledgements. Require explicit opt-in, a way to stop admitting new keys while honoring active records, a mixed-version strategy and a rollback boundary. No implicit fallback to an unprotected write.

**Stop** if no concrete caller requires the guarantee, a simpler contract suffices, or atomic recovery remains unproved. Preserve explicit uncertainty in SolrJ. This research does not block J1, J3 or Round 6.
