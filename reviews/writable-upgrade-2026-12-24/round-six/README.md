# Offline rewrite witness contract

This reference classifier and its tests use synthetic packets only. They do not
implement a producer, prove nonblocking capture, establish a real same-batch
observation, or supply a stress result. Run from this directory with
`python -m unittest -v test_witness_check`. The optional CLI accepts one JSON
packet: `python witness_check.py packet.json`.

## Producer and boundary

A future private fixture must independently implement and validate this contract
before a trial. One producer assigns a monotonically increasing sequence to each
event in one run and generation, with a bounded, nonblocking capture path.
The sequence assignment and snapshots must share a linearizable atomic order;
never wait for an exporter, disk, network, or a contended lock in the rewrite
path. An entry event is sequenced immediately before invoking the re-add; a
return event is sequenced immediately after it returns. Each includes a unique
attempt, monotonically increasing positive batch number, target and actual
command version. Producer failure, full buffer, dropped event, overflow, restart,
or inability to allocate a sequence must be detectable and invalidate proof.
The producer must not silently overwrite events. Measure and test its bounded
behavior separately; this Python classifier does not validate that property.

Take four atomic sequence snapshots in the same run, generation and linearizable
producer ordering domain: immediately before client send (`send_seq`); at server
request ingress (`ingress_seq`); before the server sends its response
(`response_seq`); and immediately after the client observes the successful
response (`ack_seq`). The fixture must establish the causal chain
send <= ingress <= response <= acknowledgement, including the cross-process
sampling mechanism, without relying on clock epochs or publication order.
An attempt counts during the request only if its entry is after the ingress
snapshot and its return is at or before the pre-response snapshot. It counts
after acknowledgement only if its entry is after the post-ack snapshot. Attempts
in the outer boundary gaps or straddling either inner boundary are excluded.
Pre-send and post-ack snapshots alone cannot establish during-request movement.
Queued publication may emit an old event after the acknowledgement; late export
alone is never proof of post-ack order. Wait for a sealed, complete export with
contiguous sequence identities and explicit zero loss and overflow. A blocked,
truncated, unsealed, gapped or mismatched generation is inconclusive.

Keep a separate durable intent log, persisted before the one permitted send,
containing run, generation, target, old version and expected value. Record the
response and achieved RF separately. A timeout, missing response or interrupted
intent is unknown; preserve it and stop, never infer application from a return or
resend to resolve it. Durability means the fixture has actually established its
required crash boundary, not just flushed a user-space buffer. Reconcile the
exact acknowledged value and version directly on two distinct copies (RF=2).
The target entry must carry the exact old command version, distinct from the
acknowledged version. A returned re-add is an attempt, not evidence it applied.

## Packet and verdicts

The JSON packet contains `run`, `generation`, `sealed`, `loss`, `overflow`,
`last_seq`, `events`, `send_seq`, `ingress_seq`, `response_seq`, `ack_seq`, `snapshots_causal`, `intent` and
`copies` and `reconciled_after_target`. See `packet()` in the synthetic tests for the complete shape. The
booleans asserting sealing, causal snapshots, reconciliation order and durable intent are attestations
the private fixture must substantiate, not properties the checker can discover
from JSON. Events start at one and the sealed pass contains every event through
`last_seq`; an empty or partial pass cannot establish a witness. The independent
reconciliation occurs after the target attempt. The fixture must attest that
ordering and preserve immutable records; the example is a model, not an input
authentication or tamper-evidence mechanism.

Each entry and return must agree on attempt, target, positive integer command
version and positive integer batch. IDs and values are nonempty strings; counts
and sequence boundaries are nonnegative integers, excluding booleans. All
attempts must be complete and uniquely identified; batches cannot go backwards.
Old packets lacking inner snapshots are inconclusive. The checks run under
normal Python and `python -O`; classification is linear in the event count.

`same_batch: observed` means a fully bracketed during attempt and a fully
returned post-response attempt share a batch. `target: observed` means a fully
bracketed during attempt and a fully returned post-response attempt for the
frozen target with its exact old version, plus RF=2 acknowledgement and both
copy readbacks. These are independent claims; neither establishes application
of the re-add. All missing, invalid, ambiguous or nonmatching evidence is
`inconclusive`, not a negative result or permission to replay. The original
same-batch criterion is not silently replaced by target-specific evidence.
