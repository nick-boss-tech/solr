# Linux gate handoff

## Choose the route

| Request | What to do |
| --- | --- |
| Assess a receipt or draft a gate | Read the records and evidence or prepare the proposed checks. Leave the board and hosts unchanged. |
| Post a Linux gate | Publish the pair below for an eligible pool worker to claim. Report the handoff and stop unless execution was also requested. |
| Build and test at home | Use `solr-build-test-deploy` for the Windows-driven Linux run. Report a direct run as such. For formal credit at home use the same assignment, gate, eligible executor claim and receipt as the pool. Keep it on one execution route. |

[Reconcile existing work](../SKILL.md#reconcile-before-acting) first. Reuse a matching pair. A gate-only worker needs runnable commands. Route open-ended investigation and test development to a capable developer. For a new comparison, use the installed `apache-solr-pr-review/references/evidence-and-linux-gates.md` to design the controls and define the expected observation.

## Prepare one assignment and gate per tested head and phase

1. Verify the pushed source and any shared probes. Follow the workspace rules for fork metadata and keep credentials and internal logs out of shared records. Match the repository, branch, full head, base and phase across both records. Use a distinct gate job from the implementation. Link the parent via `implementation_assignment` when applicable. Identify peers, prior attempts and superseded work in supported fields.
2. Tag the assignment `linux-gate`. Give the gate ID and exact gate, claim and expected receipt paths. Include required host capabilities. Check the current schema and writer. For a new pair prefer matching job and gate IDs so that the writer and handoff resolve the same path.
3. Specify commands runnable on this revision. Include cleanliness and source checks, task and method filters, seed, environment, limits, expected observations and failure decisions as applicable. Identify required formatting, root checks and negative proof or scope them out explicitly for a diagnostic run.
4. Require a fresh, clean, isolated checkout, an eligible Linux executor with its own claim and host lock, and heartbeats at the prescribed cadence and start of each leg. Preserve each command, exit, timestamps, host, JDK, seed, relevant output, fresh test XML and observations before another run. Follow the assigned retry and repair limits. Archive sanitized evidence with checksums and verified links.

## Verify the pair before announcing it

Use the [authorized board procedure](../SKILL.md#when-a-board-change-is-authorized). Reconcile each record independently after an uncertain reply. Confirm both records agree at the same snapshot. Check current claim state and the actual source ref again.

For an existing pair, resolve the assignment's gate path, gate `id` and `job`. Check how the verified tool resolves `handoff <gate-id>`. The current writer stores the gate under its job key and the helper uses its argument as a filename stem. If the IDs differ, use only the key established by the actual path and tool. Verify every generated path, head and base against the records. If the mapping stays ambiguous or conflicts, report the discrepancy and withhold the handoff.

Paste the verified helper block verbatim. Add clickable assignment and gate links, both IDs if different, the board SHA, claim state at that snapshot and any supersession. See the [four-job example](https://github.com/nick-boss-tech/solr/blob/f7fe5fd937884e6cd364281c035ca8e12a8d4dae/reviews/2026-12-24-query-schema-readiness/linux-probes/handoff.md). A handoff alone establishes neither a claim nor a run.
