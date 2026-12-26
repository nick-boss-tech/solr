# Core recovery R15: PRS readiness investigation

Source reviewed: `nick-boss-tech/solr:solr-16398-core-recovery-readiness`,
`594fa6ccbde02e90101196c4771977cdd81f85d2`. R15 evidence:
[`8cfd9771341ebadcab9e1ffc71a9d162eaf5e9c6`](https://github.com/nick-boss-tech/solr/tree/8cfd9771341ebadcab9e1ffc71a9d162eaf5e9c6/evidence).
This is an analysis and repair specification; no fix was implemented or tested.

## Observation and mechanism

The R15 PRS change test fails in the target predicate with `PRS mixed versions
matched without a joint state`. Its XML shows one failure, no skips or errors;
the stable-snapshot probe passed. In the test, the same collection transitions
from A RECOVERING/B DOWN through A ACTIVE/B DOWN to A ACTIVE/B ACTIVE while a
single callback is running. The callback reads A's RECOVERING state before the
switch, and B's ACTIVE state after it. It accepts a combination which no one
of those three snapshots contains. The hook and state assertions describe the
controlled schedule; they do not measure its production frequency.

The source explains why this is possible. `DocCollection` shares one
`AtomicReference<PerReplicaStates>` with its slices and replicas and updates it
in place. Each `Replica.getState()` dereferences the reference afresh. The
`PrepareCoreRecovery` callback reads the requested replica's state, accesses
shard terms, then `isActiveInShard` independently reads the receiving replica.
`ZkStateReader` refreshes PRS in place and schedules collection notifications
on an executor; its initial `waitForState` cache check also invokes predicates
directly. Thus the probe's in-callback update is a controlled interleaving of
operations supported by the source, not a demonstration of a measured live
cluster incident. It does not establish how frequently the interleaving occurs.

The stronger receiver-in-shard check is v2-only when `onlyIfLeaderActive` is
true. Solr's own `RecoveryStrategy.sendPrepRecoveryCmd` currently constructs
`CoreAdminRequest.WaitForState`, the v1 PREPRECOVERY request. That fact limits
claims about the normal built-in recovery caller; v2 callers using the flag can
hit the tested path. We have not established external usage or actual damage.

## Proposed repair

For a v2 callback, obtain `c.getPerReplicaStates()` once and evaluate both
replica states against that same immutable PRS object. Keep checking membership
in the selected slice. Preserve `Replica.getState()` semantics when a PRS entry
is missing: it means DOWN, not ACTIVE and not a fallback to the replica's
embedded state. For a non-PRS collection, use the existing replica state reads.
The local `lastPublished` check, `checkLive`, core/leader and node-name checks,
terms refresh, special leader case, and v1 behavior should remain unchanged.
All predicate decisions that consume the requested replica state, including the
special leader case, should use the captured value. A small helper that accepts
the captured snapshot and replica can make the missing-entry behavior explicit.

A single `PerReplicaStates` reference gives a coherent view of those PRS entries;
it is not a transaction across ZooKeeper, the live-nodes set, shard terms and
the local cloud descriptor. It may already be stale or become stale before the
response. This repair addresses the demonstrated mixed-snapshot decision, not a
guarantee of continuously current state. Merely comparing versions before and
after two live reads can cause retries or miss subtleties; a captured object is
simpler for this bounded condition. Moving two `getState()` calls adjacent is
insufficient because an update can still occur between them.

## Verification needed on Linux

1. Retain the pinned R15 test and blob as an unchanged comparison. Its stable
   method must pass at both heads, and its mid-callback switch must fail on R15
   with the recorded assertion and pass on the repair, exercising the complete
   sequence through the joint matching state. Check the hook still fires and
   that the repair did not move or disable the exercised decision.
2. Add maintained regression coverage for a PRS change during the callback,
   missing target and receiver PRS entries (DOWN semantics), same replica as
   target and receiver, and normal non-PRS collections. Cover both flag values,
   local RECOVERING, the leader special case and v1 compatibility. Confirm the
   predicate can subsequently match a valid joint snapshot; avoid sleep-based
   races and skipped Mockito tests.
3. Run the focused existing core recovery suites and their relevant R15
   controls, tidy, compilation and requested module/root checks on the exact
   pushed repair head using a new Linux gate. Record skips and exclusions. The
   R15 archive states reference-guide subproject checks were omitted even
   though its gate says they were expected; reconcile this for the next gate.
   A new source head needs new proof; R15 is not a passing receipt for it.

At the inspected private-board snapshot there was no R15 record; the pre-cutover
claim remains in the public archive. Do not infer the original executor or
host lock has stopped from the absent private record. Reconcile its shutdown
and receipt through the active board before any related takeover or new run.
