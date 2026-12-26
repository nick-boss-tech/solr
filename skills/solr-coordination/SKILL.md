---
name: solr-coordination
description: Inspect or operate the private Solr coordination board. Use for job lookup, claims, leases, reports, supersession, Linux gate handoffs and exact-head receipt checks.
---

# Solr coordination

Separate the recorded job state, actual execution, and evidence for the requested result. Answer each only as far as the records support it. A status lookup or handoff draft is read-only; change records only within the authorized task and role.

## Select the live board

Read the verified private `main` tip and `docs/board-activation.json` before any board write. While the marker is `prepared`, public `nick-boss-tech/solr` `coordination-v3` remains the sole writer during transition. After the marker is `active`, private `nick-boss-tech/solr-coordination` `main` is the sole writer and public v3 is an archive. Follow the current [private START-HERE](https://github.com/nick-boss-tech/solr-coordination/blob/main/START-HERE.md), [WORKFLOW](https://github.com/nick-boss-tech/solr-coordination/blob/main/WORKFLOW.md), and [AGENTS](https://github.com/nick-boss-tech/solr-coordination/blob/main/AGENTS.md). Never create parallel claims or gates on both boards.

## Recover and reconcile work

Use `census` and `show <job-id>` at one verified snapshot. Follow assignments, claims, heartbeats, gates, receipts, reports, releases, successors, source heads, phases, and evidence. If the tip moves during reads, inspect changed paths and refresh affected records before deciding. A missing claim, expired lease, release, or heartbeat is not proof that a process or host lock stopped.

For gates, match assignment and gate by job, source repository, branch, full SHA, base, phase, and supersession. Compare receipt commands with the gate record and inspect per-leg evidence, skips, and exclusions. A receipt covers only its named head and completed legs. Preserve uncertain or contradictory status as unknown; do not resolve it by inventing a new claim or gate.

The private cutover note maps active work to the exact public records and source heads. Worker-specific private access and host process state remain unverified unless directly checked through authorized evidence. Do not infer inactivity or duplicate a running job. A continuation requires a safe ownership handoff and explicit links to the original records, source head, phase, and evidence.

## Authorized board changes

Use the schema-validating `tools/board.py` or the private repository's Windows wrapper. The client defaults to private `main`; writes to `main` require an active marker. Test writes are limited to an isolated `cutover/client-test-*` branch with `BOARD_TEST_WRITE_ENABLED=1`. Do not use the old local v2 wrapper or point the client at public v3 after activation.

Inspect current state before claiming, maintain the prescribed lease and heartbeat cadence, and read every write back. If a write response is ambiguous, inspect the path and current ref before retrying. Never overwrite a claim, alter an old receipt, or post a stale-base record.

A public-v3 commit after cutover is a late write from a stale client or direct API path, not a second authority. Preserve the record and public history; compare it with the archived cutoff, validate its claim, job, head, phase, and evidence, and reconcile any needed continuation only on private main. Resolve conflicts with the owner before any duplicate execution.

Follow the [Linux gate procedure](references/linux-gates.md). Never run Solr builds or tests on Windows. Keep local CRT, build, and deployment instructions in the host workspace. Board access does not authorize upstream code changes, public PR or Jira posts, or deployment.

When reporting, give the snapshot SHA, relevant record links, evidence or gaps, action taken, and next eligible role. Say when a claim, execution, worker access, or result remains unverified. A handoff is not a claim.
