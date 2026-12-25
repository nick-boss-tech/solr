---
name: solr-coordination
description: Inspect or operate the Solr coordination-v3 board. Use for job lookup, claims, leases, reports, supersession, posting Linux gates, handoffs and checking receipts against assigned commands.
---

# Solr coordination

Separate the **recorded job state**, **actual execution** and **evidence for the requested result**. Answer each only as far as the records support it. Keep a status check, a handoff draft or a pasted instruction read-only. Change records only within the authorized task and role.

## Recover the relevant records

1. For a supplied historical or offline exercise, use its evidence and state the cutoff. For live work, follow the workspace instructions and read `START-HERE.md`, `WORKFLOW.md` and `AGENTS.md` at the verified board tip. On Windows use the [board commands and tool verification](references/windows-board.md).
2. Use `census` for open work and `show <job-id>` for the full record set. A linked status helper can narrow the search. Read any nonzero exit and inconsistencies. A failed lookup or null record leaves the fact unknown. Investigate affected jobs separately from unrelated warnings. Counts and missing claims cannot tell you who is free.
3. Search the pinned records in both directions for the job, branch, commit, phase, `origin`, `implementation_assignment` and replacement notes. Follow continuations and terminal releases. Confirm the actual prerequisites, role, tags, host and deliverable. Compare related records at one board SHA. If the tip moves during reads, check the changed paths and refresh affected records and rules before deciding. Refresh before acting. Avoid polling an unchanged tip.
4. For a gate, resolve the written path, job and gate IDs. If absent, search `records/gate` by job, phase, head and supersession. Compare `show` with the [verified handoff](references/linux-gates.md#verify-the-pair-before-announcing-it). If still missing or ambiguous after the workspace recheck, report the missing link.

## Reconcile before acting

| Question | Check |
| --- | --- |
| Who may continue? | Compare the claim and latest heartbeat expiry in UTC with the observation time. Check releases, reports and successors. A stalled lease or release leaves actual execution unknown. Before takeover verify the worker, process and host lock through authorized evidence. Keep duplicate execution on hold while unresolved. |
| Which head matters? | An implementation assignment can name its starting point. Find the reported output and current remote ref. Match each gate with its own assignment by job, repository, branch, full SHA, base and phase. Check the receipt's job and head. Keep focused and full runs distinct even on the same commit. |
| What ran? | Match the gate's commands to the receipt legs and inspect evidence, skips and exclusions. A heartbeat records a progress claim. Contradictory summaries require a check of the underlying evidence. Keep unresolved discrepancies visible. |

Use the [Linux gate procedure](references/linux-gates.md) to choose a route, prepare the pair or verify a handoff. Use `solr-build-test-deploy` for requested home execution. Never run Solr builds or tests on Windows.

To interpret the test results, consult the installed `apache-solr-pr-review/references/evidence-and-linux-gates.md`. To decide which milestone can advance, pass verified records and gaps to [solr-workstream-manager](../solr-workstream-manager/SKILL.md).

## When a board change is authorized

- Check the current [workflow](https://github.com/nick-boss-tech/solr/blob/coordination-v3/WORKFLOW.md), schema and verified writer for this transition. Check that the job and phase still need it. A changed source or formatting commit needs a separate gate. Use `post <record.json>` through the wrapper.
- Claim your own eligible assignment before working. Maintain the prescribed lease and heartbeat cadence. A stalled takeover requires reconciliation and the lapsed claim reference. If the writer refuses an occupied path, inspect what exists. Never overwrite a claim, invent a path or bypass the writer. A released job is terminal. Link a distinct successor when authorized and needed.
- Read each write back. Verify the canonical record content and that the writing commit is reachable from the live branch.
- If a board reply is lost, inspect the current path and history. A matching record stands. If it conflicts or the outcome remains unknown, stop that write and resolve the discrepancy. Post only a confirmed missing record that is still authorized and needed. Check both assignment and gate before announcing a handoff. This procedure applies only to board records.
- Verify the pushed deliverable and evidence, then publish the applicable report or receipt before releasing your own work. Use the workflow's escalation test for an owner decision. Keep separate executor work independent. Board access confers no upstream posting or deployment permission.

Give the snapshot SHA, relevant job links, evidence or gaps, action taken and next eligible role. Say when a claim, execution or result remains unverified. Do not present a handoff as a claim.
