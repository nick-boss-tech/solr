# Recoverable collection commands

Unnumbered SIP discussion draft · 25 December 2026 · [Paused handoff](README.md) · [Coordinator roadmap](../../writable-upgrade-2026-12-24/upgrade-coordinator-roadmap.md#when-to-propose-a-general-sip)

**Decision requested.** What should a second authorized operator be able to learn or safely finish after the submitting client disconnects? Which part, if any, requires common distributed infrastructure?

## The operator story

An operator saves a fresh command ID and submits one writable index upgrade. The HTTP reply disappears. A second client on another node asks about that same ID. It needs to know whether the command started, which shards finished, what is still active, and whether temporary policies remain. If the history is absent, the client must explain what remains unknown. Resending the command can create conflicting work.

Start with the existing cluster status path. Compare raw HTTP and generated clients. Keep node-local core tasks tied to the correct origin. Preserve evidence for a second observer. Distinguish a known rejection from a missing, expired, deleted or inaccessible record. A status lookup does not itself prove what happened on each replica.

## Decide how far to go

| Observed need | Smallest change to consider | Evidence that justifies the next step |
| --- | --- | --- |
| Client loses a reply while the coordinator is alive | Document save-ID, submit once and read-only lookup. Add a typed observer only for demonstrated repeated client work. | Delivered and lost replies have matching execution and dispatch counts. Repeated reads preserve history. |
| Coordinator disappears after a child accepts work | Prototype operation-specific durable inspection and operator-assisted reconciliation. | The R1 fault leaves a concrete gap after inspecting existing records and replica state. R2 and R3 identify what an operator can safely decide. |
| A second command has the same gap | Share the smallest inspection model. Keep command executors independent. | R5 compares REINDEXCOLLECTION checkpoints, daemon state and cleanup. R6 shows a common part with measured benefit. |
| A replacement must finish work automatically | Consider ownership transfer for one proven step only. | R4 demonstrates that an old owner cannot resume or undo the replacement's work, including stale callbacks and cleanup. |

A general distributed execution framework remains conditional. Client reconnect, persistent inspection and automatic takeover have different failure models. A shared lookup convention may be the entire outcome.

## Questions before an implementation proposal

- Which command identity survives failover, target recreation and alias changes? Which payload and collection generation are bound to it? How are conflicting reuse and concurrent submissions handled?
- Who can see, delete or resume a record after authorization changes? What are the retention, tombstone, storage and upgrade costs? When is the only honest answer unknown?
- Which steps can be checked against actual state? How should a failed restore be reported alongside successful shard validation? Who can release protection while a child may still be active?
- Which guarantees work under both Overseer and distributed execution? How will old clients, mixed-version clusters and downgrade handle new records?

## Evidence and rollout

The upgrade owner first completes [6B through 6D](README.md#upgrade-restart). Require an operator-readable success, uncertain child and failed cleanup, including policy identities and exact replica observations. Check formal Linux proof and independent review for the [independent CREATE control](../../writable-upgrade-2026-12-24/round-five-and-create-20261224.md#independent-create). For recovery research, introduce a coordinator crash separately from response loss. Verify stale-owner exclusion under a partition before assuming an expired lease makes takeover safe.

Compare documentation, typed lookup, operation-specific inspection, a shared read-only record and fenced takeover. Report latency, retained bytes, cleanup burden and an opt-in adopter. Keep readers compatible with older records and make any first extension removable without losing access to running commands. No change to document retry semantics or acknowledgement durability is implied.

**Stop** at the smallest option that lets an operator act safely. If UPGRADEINDEX is the sole beneficiary, keep its coordinator local to the operation. Bring a common component to dev@ only with the second example and the failure evidence.
