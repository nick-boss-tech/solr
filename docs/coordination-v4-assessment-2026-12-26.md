# Coordination board refactor and v4 assessment

> **Authority update:** This assessment began as a proposal. The authorized 2026-12-26 cutover moved the live board to private `nick-boss-tech/solr-coordination` / `main`; public `coordination-v3` is now a read-only historical source. No v4 authority was activated: private main retains the v3 record model. Follow the current private [START-HERE](https://github.com/nick-boss-tech/solr-coordination/blob/main/START-HERE.md) and [WORKFLOW](https://github.com/nick-boss-tech/solr-coordination/blob/main/WORKFLOW.md), and do not use this public branch to post records.

## Historical v3 assessment

At board snapshot `68386a70a9ce4fda8bb29bdbe13eca509fbba519`, `tools/board.py` checked required and unknown top-level fields but did not load JSON schemas, and its census checked only orphan claims. It did not implement all checks listed in the then-current `WORKFLOW.md`. Those observations are tied to that snapshot; the current private client and schemas are maintained in the private repository.

The documented stalled-claim successor conflicted with the then-current writer: claims were written at one job path, but the non-heartbeat writer did not supply the existing blob SHA. An existing claim path could be refused rather than replaced. A release or expired lease never established that a worker stopped. Heartbeats updated one path, so the layout did not preserve every heartbeat as a separate immutable record.

The old gate writer used the job as the filename while `handoff` treated its argument as a filename stem. If gate and job IDs differed, generated paths needed to be checked against the actual records. This was a correctness and usability issue, not evidence of a particular failed gate.

The read-only census observed 531 jobs at the cited assessment date, including claimed and stalled work. Those counts were a moving observation, not a worker inventory. API reads could span a changing branch tip; consistency and performance needed measurement rather than assumption.

## Historical recommendation, superseded by the cutover

The original proposal recommended preserving v3 as the only authority while inventorying active claims, host locks, unreported work, current gate heads, and late writes; prototyping changes on an isolated branch; testing concurrent claims, heartbeats, lost responses, stalled takeover, different gate/job IDs, supersession, receipt matching, malformed records, snapshot drift, and late writes; and activating a new version only after a demonstrated benefit and verified executor reconciliation.

The current cutover instead preserves public history on private `archive/public-v3` and routes new coordination to private `main`. The private cutover note documents the actual refs, active-work map, tests, late-write reconciliation, and rollback. Do not treat this historical proposal or its snapshot-specific findings as authorization to reopen public v3 or migrate again.
