# Archived workflow: coordination v3

Public `coordination-v3` is a read-only historical board after the private-board cutover. The active board is private `nick-boss-tech/solr-coordination` / `main`; verify `docs/board-activation.json` is `active` and follow the private repository's [WORKFLOW](https://github.com/nick-boss-tech/solr-coordination/blob/main/WORKFLOW.md) before any board action. Do not use this file to claim or post on public v3.

## Historical record model

The preserved public records use one JSON object per fact under `records/<type>/<job-id>.json`; receipts use `records/receipt/<job-id>-receipt.json`, and heartbeats use `records/heartbeat/<job-id>.json`. Record types are assignment, claim, gate, receipt, report, release, and heartbeat. The schemas and derived-state rules in this branch describe the historical record set only. A release or expired lease does not prove that an executor, process, or host lock stopped.

For a historical gate, match assignment and gate by job, source repository, branch, full SHA, base, phase, and supersession. A receipt covers only its named head and completed legs; preserve the original receipt unchanged.

## Late public commits

A commit after the recorded cutover snapshot is a late write from a stale client or direct GitHub API path, not a second authority. Preserve the public history, compare changed paths from the recorded cutoff, and validate the job, claim, source head, phase, and evidence. Do not overwrite or delete the record, reissue a running job as a new claim, or duplicate a gate. Reconcile any necessary continuation only on private `main`, with explicit links to the original records and an authorized ownership handoff. Stop affected work if late evidence conflicts or its executor is uncertain, then resolve with the owner.

The public client guard does not revoke repository-level write permissions; it blocks the supported board client. Any further administrative restriction requires an explicit repository-policy change.
