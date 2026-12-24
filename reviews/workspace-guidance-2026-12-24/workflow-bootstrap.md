# Workflow Bootstrap

This note is the quick-start for the current Solr issue-cleanup workflow.
Read this first when you want the agent to understand how to bootstrap itself
into the RESEARCH / IMPLEMENT / VERIFY loop.

## Start Here

1. Read [AGENTS.md](../AGENTS.md) at the workspace root.
2. Read [env/agents.md](../env/agents.md) for the coordination rules.
3. Follow root `AGENTS.md` to the live `coordination-v3` board. Read its
   `START-HERE.md` and `WORKFLOW.md`, use `board.py census` and `show`, and
   inspect relevant assignments, claims, host fit and deliverables before
   working. V2 and `coordination-ui` are frozen historical archives; consult
   them when reconciling old or late work. Local notes and the issue log can lag.
4. Read [research/issue-log.md](issue-log.md) for handled issues and cluster hints.
5. Read [research/issue-pick-guide.md](issue-pick-guide.md) if you are picking a new ticket.
6. Open the relevant `research/*-research-note.md` file, if one exists, before
   changing code; otherwise use the assignment and its referenced board evidence.

## Role Bootstraps

### Research

- Work in workspace `research/` for the issue log, picker, JIRA packets,
  and research notes. `env/dirty-research/research/` is a legacy archive.
- Example:

  ```powershell
  cd C:\Users\shaninna\dev\Solr-issues
  Get-Content .\research\issue-log.md
  & .\research\pick-next-issue.ps1
  Get-Content .\research\jira-context\SOLR-18249.json
  ```

- Identify the code surface, the blast radius, and any cluster neighbors that matter.
- Record evidence and follow-up seeds in the research note rather than trying to solve everything in one pass.
- Leave the implementation details for the next role once the first safe slice is identified.
- Scout from the local JIRA JSON packet and the codebase; do not re-fetch JIRA unless the packet is missing or stale.
- The picker already handled the JIRA HTTP fetch, so the scout role should not repeat web search or curl as a default habit.
- Search the codebase for the path forward, then classify the difficulty level and related item scope.
- Capture the full cluster of related items when it helps the later roles work in smaller steps.

### Implementation

- Work in env/patched-source/ and keep edits isolated to the patch tree.
- Make the smallest safe slice that the research note supports.
- Prefer reusable test scaffolding when it helps prove behavior without
  broadening the patch.
- Preserve the research note's scope and avoid widening the fix unless evidence
  requires it.

### Verification

- The local test queue is retired on Windows hosts. Do not enqueue, inspect,
  or drain it here, and do not run Gradle.
- Request a phase-specific Linux gate on coordination-v3 with the exact branch
  head and required tests, formatting, and other proof legs.
- Treat the gate result as proof only for the recorded head. If code or tests
  change, update the assignment and obtain fresh proof.
- Widen only when the result is noisy or the change genuinely needs broader
  proof. Separate harness noise from code failures.

## How The Roles Fit Together

The roles are different, but they are not isolated.

- Research feeds Implementation with a sized problem and a first safe slice.
- Implementation feeds Verification with a concrete diff and the smallest test that proves it.
- Verification feeds Research and Implementation with the real validation result and any noise that should be tracked separately.

That means each role should understand the others' place in the workflow:

- Research should know what kind of proof Verification is likely to need.
- Implementation should know what the researcher already ruled in or out.
- Verification should know which parts of the patch are expected to be small and which are intentionally left for follow-up.

## Current Best Practices

- Keep current assignments and execution state on `coordination-v3`; use
  `research/issue-log.md` for historical context and cluster hints.
- Keep the issue picker stable; do not rewrite it for every new ticket.
- Put cluster and overlap hints in the issue log, not in the picker.
- Use the local JIRA packet and research notes before broad web search.
- Treat long builds as verification work, not as a reason to mix implementation and test duties.
- Keep one source of truth for each kind of state:
  - live routing and execution state in the v3 board records; historical
    routing and overlap hints in `research/issue-log.md`
  - issue selection rules in `research/issue-pick-guide.md`
  - workflow shape and role interlock in this note
  - patch details in the ticket research note

## What To Do For A New Ticket

1. Pick from the related shortlist first.
2. Reuse the nearest research note when a cluster match exists.
3. Research enough to size the change and identify the first safe slice. Read
   packet comments and inspect mentioned commits before treating a ticket as
   untouched. See issue-pick-guide.md.
4. Implement that slice in the patched tree.
5. Write focused tests and describe the required proof in a phase-specific
   Linux gate assignment on coordination-v3. Do not use the local Windows test
   queue or run Gradle here. For non-JUnit proof, put the executable acceptance
   proof and expected result in the gate job.
6. Move the ticket to Implemented, Proof Pending and refresh issue-log.md.
7. Keep implementing the next phase or ticket without draining a local queue.
8. When asked to verify, inspect the exact-head Linux gate result. Move green
   tickets to Handled By Current Workspace only after the gate reports success
   for that head.
9. Do not comment on JIRA or open a PR. First-wave order lives in
   submission-guide.md.

Windows agents must not invoke Gradle or use the local test queue. The Linux
gate host runs only the tasks named in the phase-specific gate job.

Example start:

```powershell
cd C:\Users\shaninna\dev\Solr-issues
Get-Content .\research\issue-log.md
Get-Content .\research\issue-pick-guide.md
& .\research\pick-next-issue.ps1
```

## Current Doc Map

- `AGENTS.md` at the workspace root is the compact-safe entry point.
- `env/agents.md` is the coordination layer and tool map.
- `research/workflow-bootstrap.md` is the current-state workflow summary.
- `research/issue-log.md` holds historical routing and cluster hints; live
  assignments, claims, gates and receipts are on coordination-v3.
- `research/issue-pick-guide.md` holds the stable picker guidance.
- `research/pick-next-issue.ps1` picks the next issue and hydrates the next
  local JIRA packet from the active queue export by default.
- The picker also scans `env/dirty-research/research/` so historical handoffs
  still count as worked tickets unless the log explicitly says otherwise.
- `research/*-research-note.md` holds ticket-specific evidence and implementation notes.
- `research/pr-adjacency/README.md` defines the local PR adjacency scan workflow,
  campaign records, and cross-scan ingestion. Campaign results remain local
  until a later decision about board handoff.
- `research/pr-triage-integration.md` defines the opt-in, no-post LLM triage
  pilot and its limits. It does not replace JIRA scope, source review, or the
  exact-head Linux gate.
- `research/submission-workflow.md` is the short JIRA / PR submission runbook.
- `research/submission-gameplan.md` is the identity, gates, and first-wave
  checklist. `research/submission-guide.md` is the standing JIRA / PR policy.
  Changelog YAML is a Solr PR file, not a research-note format.
- `research/git-source.ps1` runs git against `source/`. The workspace root
  is not a git repo.
- The local test queue is legacy Windows tooling. Do not use it on Windows;
  route current proof through phase gates on coordination-v3 for Linux execution.

See root `AGENTS.md`, "Agents, work routing, and status" and "Workstream maps",
for Windows, gate-pool and phone roles and links to the SolrJ retry and writable
upgrade research. A Linux investigation is not automatically an executable gate.

- `.grok/config.toml` and `.grok/hooks/block-gradle.ps1` forbid direct
  Gradle during ticket work.

## Why This Exists

This workspace has enough history that an agent can lose time if it boots from memory
alone after compaction. This note gives the agent one short path back into the
current operating model.
# Commit messages and GitHub references

Do not place GitHub issue or PR autolinks in fork commit messages: they create
unwanted timeline events on other people's work. Use `PR 5315` or `pr-5315`
instead of hash-prefixed or URL references, and check the whole message before
pushing. This applies to every host, including evidence archives and manual
board commits. Required links may remain in board records.
