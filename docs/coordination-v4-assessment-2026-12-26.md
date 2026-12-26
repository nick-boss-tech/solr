# Coordination board refactor and possible v4

This is a proposal, not a cutover. The live board remains coordination-v3. Inspect the current branch and actual execution before any migration.

## Why consider a change

The v3 documentation promises schema enforcement and several consistency checks. At board snapshot `68386a70a9ce4fda8bb29bdbe13eca509fbba519`, `tools/board.py` checks required and unknown top-level fields but does not load the JSON schemas, and its census checks only orphan claims. It does not implement all checks listed in WORKFLOW.md. Confirm against the current tip before changing or relying on these observations.

The documented stalled-claim successor conflicts with the writer: claims are written at a single job path, but the non-heartbeat writer does not supply the existing blob SHA. Thus an existing claim path is refused rather than replaced. Reconcile actual execution and locks; an expired lease is not proof that a worker stopped. Heartbeats update one path, so the current layout also does not preserve every heartbeat as a separate immutable record.

The gate writer uses the job as the filename while `handoff` treats its argument as a filename stem. If gate and job IDs differ, generated paths must be checked against the actual records. This is a correctness and usability issue, not evidence of a particular failed gate.

The read-only census observed 531 jobs, including claimed and stalled work, on 26 December. Its counts are a moving observation, not a worker inventory. Current API reads can span a changing branch tip; consistency and performance should be measured rather than assumed.

## Recommended path

1. Preserve v3 as the only write authority while inventorying active claims, host locks, unreported work, current gate heads and late writes. Do not interpret missing claims or expired leases as an idle worker.
2. Prototype on an isolated branch using a pinned v3 snapshot. Define immutable event IDs, exact gate/job mapping, lease ownership and successor semantics, schema versions, idempotent writes and a snapshot-consistent read model. Keep source-head and per-leg proof requirements intact.
3. Add contract tests for concurrent claims, heartbeats, lost responses, stalled takeover, different gate and job IDs, supersession, receipt command matching, malformed records, snapshot drift and late writes. Compare generated state against representative v3 records and investigate every difference. Measure census and show behavior before optimizing.
4. Decide between repairing v3 in place and activating v4 only after the prototype demonstrates a concrete benefit. A v4 cutover should include a freeze window, verified executor reconciliation, immutable snapshot and mapping, a single authoritative writer, a late-write reconciliation process, documented rollback and a human-approved announcement. Never let v3 and v4 accept independent claims for the same work.

Do not mark a migration complete from a record copy alone. Verify active jobs, evidence pointers and execution status after cutover. Keep the old board readable as history.
