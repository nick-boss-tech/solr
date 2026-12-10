# Workflow: coordination v3

## Records

One JSON object per fact, one file per record:
`records/<type>/<job-id>.json`, receipts
`records/receipt/<job-id>-receipt.json`, heartbeats
`records/heartbeat/<job-id>.json`. Schemas live in `docs/schema/` and
are enforced by the writer. Unknown fields are rejected.

Types: assignment, claim, gate, receipt, report, release, heartbeat.
Every record carries `id`, `type`, `created_utc`, `author_host`.

## State machine (derived, never stored)

- open: assignment exists, no live claim.
- claimed: live claim (lease unexpired), no report.
- reported: report exists, no release.
- released: release exists. Terminal.
- stalled: claim lease lapsed, no report. Claimable again; the new
  claim names the lapsed claim in `supersedes`.
- needs-owner: only via an explicit report record with
  `verdict: "needs-owner"`, and only after the escalation test below.

## Claims and leases

A claim carries `lease_expires_utc`, at most 30 minutes out. The
holder renews by posting a heartbeat record, which extends the lease
30 minutes from the heartbeat. Host ticks heartbeat every 5 minutes;
a gate runner heartbeats at the start of every leg. A claim whose
lease lapses is stalled, not deleted; the record set keeps the
history.

## Gates

Gate work is its own assignment with its own job ID, claim, gate
record, and receipt. The gate record lists exact commands. The
receipt lists per-leg results (`legs`: name, command, exit_code,
evidence) covering every command in the gate record, at the exact
head. A formatting or source repair during a gate requires a new
exact-head gate; the receipt says so instead of absorbing the fix.

Find and hand off a gate with `board.py census` (open gate jobs are
tagged `linux-gate`) and `board.py handoff <gate-id>`.

## Escalation test

Before marking anything needs-owner: the branch docs do not settle
it, the decision is genuinely the owner's, and waiting blocks work
that cannot proceed another way. Everything else is decided from the
docs and recorded.

## Consistency

A nightly census fails loudly on: claim without assignment, two live
claims on one job, receipt legs not matching the gate record's
commands, report without claim. It reports; it does not repair.
Repairs are records too.
