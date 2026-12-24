# Agent Workflow for Solr Issue Cleanup

Avoid unsolicited GitHub timeline events: commit messages on the fork must not
contain autolinked issue or PR references, including `#5315`, qualified forms,
or GitHub issue/PR URLs. Use `PR 5315` or `pr-5315` instead and inspect the
complete message before pushing. This applies to all hosts and board, archive,
review, and source commits. Required links may remain in board record content.

For another contributor's PR, the stricter root `AGENTS.md` rule also prohibits
PR or issue identifiers in fork branch names and messages, including plain IDs,
and contributor commit SHAs in messages. Use descriptive names and explicit safe
merge messages. Preserve exact links and heads in coordination records.

## Live coordination board: coordination-v3

Use the [live board instructions](https://github.com/nick-boss-tech/solr/blob/coordination-v3/START-HERE.md).
The `coordination-v2` and `coordination-ui` boards are frozen archives.
[Owner cutover announcement](https://github.com/nick-boss-tech/solr/blob/dbb5fcde401f41c454187f1e5c6b6b47d271f4aa/reports/coordination-v3-cutover-2026-12-10.md)

## Historical coordination-v2 cutover

The November 6 switch to `coordination-v2` is historical. Its cutover report
is `reports/coordination-v2-cutover-2026-11-06.md` on `coordination-ui`.
Read old branches only for history or late-write reconciliation. Check owners,
running processes, and exact heads before carrying work forward to v3.

This override does not change capability tags, source-patch and fork-push requirements, identity, public-write authorization, Linux proof, or the ban on Gradle and the retired queue on Windows.

This folder is the coordination layer for the Solr issue cleanup workspace.
It keeps the noisy research checkout and the patched source checkout visible
from one place without duplicating either tree.
For the shortest current-state bootstrap, read `research/workflow-bootstrap.md`
after this file. That note is the canonical current-state workflow summary.

## Push Work Artifacts Before Handoff

1. Choose the remote branch that owns the work when you start. Use the assigned
   work branch for source and documentation changes. Use the fork's `code-review`
   branch for standalone review and scan artifacts. Use `coordination-v3` for
   assignments, claims, gates, receipts, reports, and links to evidence.
2. Commit and push every durable work artifact before calling the work complete.
   This includes notes, reviews with or without findings, drafts, reports, and test
   evidence as well as patches. Push usable partial work before handing it off or
   pausing. Keep the task's source diff scoped by placing supporting
   artifacts in its designated archive when the work branch is a contributor PR
   branch or its outbound file list excludes those artifacts.
3. Verify the remote ref and artifact paths after each push. Report the full
   commit and a link to the remote deliverable. A local commit or chat attachment
   alone does not satisfy the handoff. If publication fails, diagnose and retry
   a normal push. Report any remaining blocker and what is still local.
4. Publish shareable artifacts to the assigned destination. Keep credentials out
   of all artifacts. Store restricted evidence in an authorized private location
   and include a shareable pointer where appropriate. Fork pushes do not authorize
   PR comments or other upstream writes.

See the [live board guidance](https://github.com/nick-boss-tech/solr/blob/coordination-v3/AGENTS.md).

## Current Source of Work and Gate Results

Use the fork's `coordination-v3` branch for assignments, claims, gates,
receipts, releases, and reports. Local notes can lag behind the board. The old
`coordination-ui` branch is historical and can be read for reconciliation.

Follow `AGENTS.md`, "Find The Current Assignment First", to fetch one board
snapshot. Read `START-HERE.md`, `WORKFLOW.md`, and the
relevant structured records at that SHA. Check the intended host, claim,
release, source head, and any later report before you act. Treat the generated
index as a navigation aid.

Keep source changes in the appropriate ticket or PR worktree. Push them to
Nick's fork. The coordination board carries handoffs, not source patches. A
Windows worker can implement an allowed slice, but Linux runs the named gate.
Do not run Gradle or use the retired local test queue on Windows. Investigate a
failed gate before a new run, and follow its recorded failure decisions.

## Shared Assignment Board

Use the live v3 `tools/board.py` API and canonical record paths. Run `census`
for open jobs and `show <job-id>` for its records; use `post` for validated
records and `handoff <gate-id>` for the gate handoff. Check the live tip and
relevant records before publishing. Claim before working; follow the current
lease, heartbeat and supersession rules. A release or expired lease alone does
not prove a worker or executor stopped. Verify execution before takeover.

When you give a gate handoff, link the assignment and the exact gate record.
Include the job ID, canonical claim path, fork repository and branch, full source
head, expected receipt path, phase, and board snapshot SHA. Publish and read back
both records first. The gate ID can differ from the job ID.

For an older assignment without a gate path, search `records/gate/` for the
job ID at the fetched SHA. Read candidate records and match their `job`, head,
phase, and supersession fields. If none is found, check the live tip once and
search again if it moved. Report missing or ambiguous records to the handoff
owner. Never select a different job's gate or create a duplicate claim.

On this Windows workspace, `research/scratch/run-v3-board.ps1` runs the local
v3 script with the credential loaded in memory. Verify its script blob matches
`tools/board.py` at the fetched live board before use. Verify stored records and
reachable commits after writes. Never print credentials or use old-board writers
for v3. See root `AGENTS.md` for commands, role boundaries and workstream maps.

## Workspace Map

- `env/dirty-research/` -> `C:\Users\shaninna\dev\solr-fresh-20260625`
- `env/patched-source/` -> `C:\Users\shaninna\dev\Solr-issues\source`
- `C:\Users\shaninna\dev\solr-baseline-20260625` is the standalone clean baseline checkout
- Active research notes live under `research/`
- `env/dirty-research/research/` is a legacy archive, not an active edit target
- The patched tree is the only tree that should be treated as build-ready
- `env/patched-source/` is a junction alias to `source/`, so the clean lane
  should use the standalone baseline checkout when parallel Gradle runs are needed

## Local Tooling

- Git executable: `C:\Users\shaninna\AppData\Local\Programs\Git\cmd\git.exe`
- GitHub CLI: `C:\Users\shaninna\AppData\Local\Programs\GitHub CLI\bin\gh.exe`
- JDK 21 home: `C:\Users\shaninna\AppData\Local\Programs\Eclipse Adoptium\jdk-21.0.11.10-hotspot`
- uv: `C:\Users\shaninna\.local\bin\uv.exe` (on PATH). This is **not**
  `python3` on PATH. Solr Gradle still wants an interpreter via
  `-Ppython3.exe=`.
- Gradle Python override: `C:\Users\shaninna\.cache\codex-runtimes\codex-primary-runtime\dependencies\python\python.exe`

If `git` is not on `PATH`, call the executable above directly. Do not spend
time probing for `git` with `where.exe`; use the fixed path instead.

### External Service Credentials

- GitHub CLI uses the active PAT in
  `C:\Users\shaninna\dev\gh_token2.env` (confirmed by Nick, 2026-11-16).
  The older `C:\Users\shaninna\dev\gh_token.env` is superseded. Refresh a
  stale inherited `GH_TOKEN` from the active file and update legacy helpers
  that name an old path. Never copy the PAT to another location.
  Load it only in memory as `$env:GH_TOKEN`; never echo it, put it in a URL,
  or commit it. If Git operations need authentication in a fresh terminal,
  run `& $gh auth setup-git` in the same process before `git push`.
- Apache JIRA is accessed through the `apache-jira` MCP server configured in
  `C:\Users\shaninna\.codex\config.toml`. Its wrapper is
  `tools/jira-mcp/run-jira-mcp.ps1`; it loads
  `C:\Users\shaninna\dev\jira_token.env` as either a raw token or
  `JIRA_API_TOKEN=...`, then uses Bearer authentication against
  `https://issues.apache.org/jira`. Do not copy the JIRA PAT into notes or
  public communication.
- Public GitHub and JIRA writes normally require explicit user authorization,
  even when the corresponding CLI or MCP authentication works. Nick's standing
  exception (2026-10-26) permits a proactive PR review follow-up comment when
  the required Linux gate is green at the exact offered head and no further
  concern remains. Follow root `AGENTS.md`, "PR review follow-ups after a clean
  gate", including the PR 5232 example, pinned diff and pull-in commands,
  verified results, local draft, separate read-back, and public-action record.
  Otherwise obtain approval before posting. The exception does not authorize
  other public writes or override an explicit hold.

## Linux Gate Handoff

Windows does not run focused-test helpers or enqueue, inspect or drain the
retired local test queue, even when Nick asks to verify. Push the implementation
to Nick's fork and post a phase-specific gate on `coordination-v3` naming:

- the contributor/base head, fork branch and exact verified pushed SHA;
- module tasks, fully qualified test classes/methods and a fixed seed;
- formatting, root checks and any required baseline or mutation proof;
- expected results, fresh log/XML requirements and the execution host's receipt path.

Keep Implemented, Proof Pending until the actual Linux receipt satisfies every
required leg at that head. A posted job is a handoff, not an execution claim or
a passing result. Source or formatting repairs require a new pushed head and
superseding gate. Investigate executed failures before retrying under the job's
rules; environment interruptions and assertion failures are separate outcomes.

For PR reviews, including another contributor's branch or a PR without a JIRA
number, follow root `AGENTS.md`, "PR and Branch Review Bootstrap". It also defines
coverage-only proof, live comment reconciliation and the draft-review hold.
Apply root `AGENTS.md`, "Review premises, ambiguity, and maintainer decisions",
to the patch and each finding. Offer Nick the optional second premise and
ambiguity pass when presenting a draft, subject to existing authorization.

## Git Traceability

The coordination folder `C:\Users\shaninna\dev\Solr-issues` is not a git
repo. Agents that run `git status` there will fail. Always use the helper
or pass `-C` to the Solr checkout:

```powershell
.\research\git-source.ps1 status --short
.\research\git-source.ps1 diff --name-only
.\research\git-source.ps1 diff -- solr/core/src/java/org/apache/solr/cli/CLIUtils.java
```

Equivalent direct form:

```powershell
cd C:\Users\shaninna\dev\Solr-issues\env\patched-source
& 'C:\Users\shaninna\AppData\Local\Programs\Git\cmd\git.exe' status --short
& 'C:\Users\shaninna\AppData\Local\Programs\Git\cmd\git.exe' diff --name-only
& 'C:\Users\shaninna\AppData\Local\Programs\Git\cmd\git.exe' diff -- solr/core/src/java/org/apache/solr/cli/CLIUtils.java
& 'C:\Users\shaninna\AppData\Local\Programs\Git\cmd\git.exe' rev-parse --show-toplevel
& 'C:\Users\shaninna\AppData\Local\Programs\Git\cmd\git.exe' rev-parse --short HEAD
```

Use `status --short` to list the working tree changes, `diff --name-only` to
see the exact outbound file list, and a file-scoped `diff` when the agent needs
to explain a specific edit in the PR or research note.

This checkout is dirty. Bare `git diff` mixes first-wave files with dozens of
older patches. Diff only the files listed in the ticket research note.

## Role Split

The research, implementation and verification roles below describe work, not
proof that a particular agent is active or available. The Windows agent can
perform permitted research, implementation, review and gate preparation; it
cannot run Solr builds or tests. The Linux pool accepts gate jobs with their own
assignment, gate record and execution claim. The phone agent currently also
acts as a Linux gate worker, subject to its verified host and access. Do not
route a general Linux investigation or test-development task to a gate-only
worker unless it has separately been authorized for that role. Prepare a
runnable, exact-head gate for gate-only execution. See the root `AGENTS.md`
for the current role map and links to the workstream maps.

### Research Agent

- Work in workspace `research/` for the issue log, picker, JIRA packets,
  and notes. `env/dirty-research/research/` is a legacy archive only.
- Scout from the local JIRA packet and the codebase, then update research notes
- Keep findings compact and ticket-focused
- Do not patch the source tree unless the task is explicitly an implementation task
- Prefer the picker-produced JIRA JSON and local code search over broad web search or ad hoc curl
- Estimate difficulty and related-item scope before handing off
- Start from [`research/issue-pick-guide.md`](../research/issue-pick-guide.md)
  when choosing the next ticket or hydrating a fresh JIRA packet
- Use [`research/pick-next-issue.ps1`](../research/pick-next-issue.ps1) when you
  need the next CSV-backed ticket and local JIRA packet
- The picker hydrates `research/jira-context/<ISSUE>.json` by default, so a
  plain script run should leave both the summary and the packet ready to read
- Treat the legacy archive under `env/dirty-research/research/` as handled
  history when choosing the next ticket so migrated and unmigrated notes both
  suppress duplicates

### Implementation Agent

- Work in the ticket's task-specific worktree at the verified branch head.
- Make the smallest source change that addresses the research finding.
- Keep edits isolated to the patch tree.
- Do not enqueue tests into the local Windows test queue. Put the ticket under
  Implemented, Proof Pending and request a phase-specific gate on coordination-v3
  for Linux proof, including the exact branch head and proof requirements.
- For non-JUnit proof, describe the executable proof and acceptance bar in the
  gate assignment; do not route it through the Windows queue.
- Continue implementation after posting the gate. Broader checks belong on the
  Linux gate host.
- Do not own repo-wide validation, long-running build recovery, or exclusion
  policy decisions.
- Implement the research notes, usually following the tracked backlog order
  when that helps reuse.
- When a harness failure masks the real patch, first confirm the test JVM is
  using an absolute temp root and keep the security manager enabled unless the
  research note explicitly says otherwise.

### Verification Agent

- Validate the exact pushed head named by the Linux gate in a clean task-specific checkout.
- Do not use the local Windows test queue or run Gradle. When asked to verify,
  inspect the phase-specific gate on coordination-v3 and its Linux result.
- Prefer the smallest proof of correctness, then widen only when the result is
  noisy or the change requires broader coverage.
- Record build noise separately from code failures and avoid overlapping builds
  against source/.
- Own the broader validation ladder on the Linux gate host, including any
  temporary task exclusions needed to keep a patch review moving.
- Decide whether a noisy task belongs in the current patch validation or should
  be routed to a separate research note.
- Distinguish security-manager setup failures from code regressions, and reuse
  the focused target before widening.

### Long-Running Verification Status

- A verification run that is still active does not count as success yet.
- Read the matching gate, execution claim and receipt on `coordination-v3`.
  The Linux host retains command logs, exit codes and fresh JUnit XML.
- A successful narrow test does not satisfy outstanding formatting, root-check
  or negative-proof legs. Require the whole named gate before declaring green.
- Do not inspect the retired Windows queue or substitute historical watcher
  output for a receipt at the current head.

## Role Prompts

### Maintainer-Facing Voice

- Write as a contributor speaking to another contributor, never as an AI
  system narrating its process.
- Prefer plain, user-facing language over conceptual labels or invented terms.
  Describe the behavior and impact directly; do not make maintainers decode
  internal vocabulary.
- Keep public replies short: acknowledge the point, state the change or
  decision, and mention verification only when it is relevant.
- Avoid self-congratulation, marketing language, excessive certainty, and
  long defenses of the patch. Do not repeat the whole investigation in a
  review reply.
- Use ordinary punctuation and natural phrasing. Avoid em dashes, theatrical
  wording, and phrases that sound generated or overly polished.
- Do not mention private workspace details, agent instructions, tokens, or
  internal workflow in public GitHub or JIRA communication.
- If a maintainer is raising a design or maintenance tradeoff rather than
  requesting a specific edit, answer the tradeoff directly instead of
  treating it as an automatic command.
- For CI emails, compare the run's `head_sha` with the current PR head before
  treating the result as current. Record obsolete or instructive CI failures
  in [`research/gradle-precommit-email.md`](../research/gradle-precommit-email.md)
  when they affect the workflow or review explanation.

### Upstream CI Monitoring

- Keep the [Apache Solr Actions dashboard](https://github.com/apache/solr/actions)
  available while a PR is awaiting maintainer merge or reruns.
- Use `gh pr checks` for the PR summary, then verify any failing workflow run's
  `head_sha` against the current PR head. Record the workflow, job, URL, and
  whether the failure is current or stale before changing the patch.

### Research

- Trace the ticket, map the code surface, and classify the blast radius before changing source.
- Write down the remaining clusters and the best evidence for each one so follow-up work stays incremental.

### Implementation

- Ship the smallest safe slice that matches the research note, and push it to the ticket's fork branch. Nothing stays local. See "Push Work Artifacts Before Handoff" and "Every Patch Goes To The Branch" in `AGENTS.md`.
- Prefer reusable test scaffolding when it helps prove the behavior without broadening the patch.
- Post the exact-head Linux gate with the focused tests and required checks.
  Do not invoke Gradle or local queue helpers on Windows.

### Verification

- Windows agents do not enqueue, inspect, or drain the local test queue, and
  do not invoke Gradle. Use the exact-head phase gate on coordination-v3 for Linux
  tests, formatting, Error Prone, and fail-before proof as appropriate.
- Capture build noise separately so it does not get confused with code failures.
- If formatting changes on the gate host, include them in a new ticket commit
  and obtain proof for the resulting head before treating the phase as complete.

## Recommended Workflow

1. Research agent produces or refreshes the issue note in `research/`.
2. Implementation agent edits the ticket worktree and keeps the change minimal.
3. Implementation agent posts a phase-specific Linux gate assignment with
   the exact branch head and focused proof requirements, then keeps going.
4. When asked to verify, inspect the gate result and widen proof only if needed.
5. If the result is noisy, separate workspace contamination from actual patch regressions.
6. Once the patch is stable, keep any remaining docs or clean-build issues in their own notes.

## Best Practices

- Treat the implementor as the code-shaping role, not the final validation role.
- Treat the verifier as the owner of the "is this contribution ready?" question.
- Keep broad builds, build exclusions, and cleanup decisions in one place so they do not get duplicated across agents.
- Prefer explicit file-and-task notes over oral memory when a build path is flaky.
- A build exclusion must be explicitly permitted by the gate; document blockers
  separately and do not silently weaken required checks.
- Keep the active state in `research/issue-log.md`.

## What We Learned From The Current Fix

- Anchor the fix at the persistence boundary when the bug is about what gets written to disk.
- Prefer the smallest code change that preserves the existing ZK path and only corrects the standalone/local-file path when that is the actual bug surface.
- If the issue is really about serialized output, the strongest test is usually the on-disk artifact, not just the API response.
- When a build runs with `-Werror`, treat warning cleanup as part of the implementation, not as optional polish.
- If a patch needs a helper cast or a narrow suppression, keep it localized and explain why it is safe.
- Use the codebase context to decide whether a broader refactor is worth it; in this case, the safer choice was to sanitize the local-file write path rather than rework the whole security config flow.
- Record any security-relevant follow-up questions as research items instead of over-expanding the fix in the main patch.
- When starting from a ticket number, search the local research notes and legacy workspace first so you do not waste time hunting for a missing file that already exists under a different checkout.
- Before searching broadly, verify the exact filesystem location of the docs you expect to use. In this workspace the common miss is assuming the note lives under the current checkout when it may be under the root `research/` directory or the legacy `env/dirty-research/research/` tree.
- Prefer `rg --files research` or an exact `Get-ChildItem` path check over an open-ended search when you are trying to locate a specific research note or agent file.
- Prefer the local JIRA packet or the issue note over a broad web page scrape; if you browse the issue, use the canonical JSON or the smallest possible source-backed page so the context stays focused.
- If a web search starts filling the context with the rendered JIRA page instead of the structured ticket data, stop and pivot back to local notes or the ticket JSON before continuing.
- For `NamedList` modernization work, separate the backlog into two buckets before editing:
  - mechanical deprecations such as `get(String, int)` that can be removed with a small local test
  - compatibility-boundary code such as `asShallowMap()` consumers that need a broader design check before changing
- When a first slice lands cleanly, use the research note to map the next clusters and give each one a rough size/risk estimate instead of trying to imply the umbrella ticket is "done".
- Gradle test tasks in this workspace can easily exceed the tool timeout even when they are healthy; prefer the narrowest focused `--tests` target first, and keep a shorter fallback command in the research note if the broader run is likely to time out.
- If an agent needs a heavier combined-query regression than the usual lightweight helper test, start from `CombinedQueryComponentPartialResultsTest` before inventing a new harness.
- For security-sensitive or protocol-removal work, write a blast-radius inventory in the research note before implementing anything. List the exact source files and tests that would need to change so the next agent can judge whether the fix is a small slice or a wider API shift.

## Test Thoroughness Guide

- The minimum regression proof for this bug is:
  - apply the security role change
  - read the persisted `security.json`
  - verify the file still parses
  - verify internal metadata keys are absent
  - verify the expected user-role change is still present
- That level of coverage proves the file-write bug is fixed, but it does not prove every plugin variant or every serialization shape is safe.
- If a future ticket is about custom plugin jars or mixed-purpose jars, add a separate regression test for that scenario rather than assuming the existing security.json test covers it.
- If a test only checks the live API state, it is weaker than a persistence check for this class of bug.

## State Tracking

Use these artifacts together rather than choosing only one:

- `research/<issue>-research-note.md` for evidence, code-path analysis, and the fix spec
- `research/issue-log.md` for the compact list of handled tickets and routing state
- git status/diff output from `env/patched-source/` for the authoritative list of code changes
- `research/08-docs-validation-note.md` and `research/10-kotlin-wasm-build-note.md` for unrelated build noise that should not be confused with the patch

For in-flight Linux tests, use the execution host's gate records and logs.
The absence of terminal output does not establish completion.

For a future multi-agent setup, keep the same records and just split the work more strictly:

- Research agent updates the research note and issue log
- Implementation agent updates the code and records the narrow test results
- Verification agent records the broad validation result and any exclusions

## Example Pattern

The older `C:\Users\shaninna\Documents\Project\Reload` workspace used the same shape:

- one workflow note for process rules
- one issue or state log for routing
- one or more research notes for the actual evidence
- separate notes for unrelated blockers so they do not pollute the main fix

That is the pattern to reuse here.

## Follow-Up Notes

If a future task exposes another stray build or docs issue, give it its own research note instead of folding it into the patch note.
That keeps the main ticket focused and makes it easier to hand the work off later.

## Build Validation

Windows never invokes Gradle. The Linux gate names the focused test tasks,
`tidy` and root `check -x test` requirements for its exact source head. Do not
reuse the retired Windows broad-build command or its historical task exclusions.
Any required environment condition belongs beside the result in the receipt.

## Build Learnings

The observations below are historical debugging context. Use their test names
and failure signatures when preparing a Linux gate, not as permission for local
builds, security-manager changes, exclusions or unrecorded retries.

- `env/patched-source` points at `C:\Users\shaninna\dev\Solr-issues\source`, so changes in either path affect the same checkout.
- Name fully qualified test classes, fixed seeds and any JVM conditions in the
  Linux gate. Do not disable a security check as a routine retry strategy.
- A stale test-output lock is an execution-host setup problem to record and
  investigate under the gate's repair rules.
- Some integration tests fail in harness setup before the target assertions run.
  If the failure stack points at collection bootstrap, `createServers`, or
  watch-limit violations, separate that from patch regressions before drawing
  conclusions.
- `-Ptests.useSecurityManager=false` did not fully sidestep the noisy harness
  in this workspace; it still produced cluster-startup failures on the delete
  test path.
- Historical temp-path failures required absolute `TMP` and `TEMP` with the
  security manager enabled. Record relevant conditions in the Linux gate;
  preserve the focused test scope when investigating setup failures.
- The current `SimpleCollectionCreateDeleteTest` repro timed out while creating
  `control_collection` and reported watch-limit violations. Keep that failure
  signature in the harness notes so it does not get misread as a delete-path
  logic regression.
- `-DleaderVoteWait=60000` is a valid validation knob for this workspace.
  A clean checkout passed `SimpleCollectionCreateDeleteTest` with that setting,
  so if the same test fails in the patched tree, isolate the remaining local
  diffs before blaming the new delete-path change.
- If `ClusterStateProviderTest` fails only in the dirty tree but passes in the
  clean checkout, check the local `ClusterStatus.java` edits first. A prior
  normalization change can make the HTTP cluster-state response stringify
  replica-count fields, which breaks the ZK-vs-HTTP equality assertion without
  meaning the new patch is at fault.
- When a failure is a command typo, missing environment variable or timeout,
  record the cause and an exact Linux repair command in the gate report.
  Include the checkout, JDK, task, test filter and seed.
- If a repeated run exposes an unrelated exact-key assertion failure on a doc
  with copy-field targets, treat that as a schema/test-shape issue first.
  Check whether the expected JSON should include the copied field before
  assuming the implementation regressed partial updates.
- If a helper script expects `node`, give the next agent an explicit path
  example instead of telling them to "make sure node exists":

  ```powershell
  $node = "C:\Program Files\nodejs\node.exe"
  & $node .\research\pick-next-issue.ps1
  ```

- If a Gradle task keeps timing out, hand off its exact Linux task, filter,
  seed and partial logs instead of generic retry advice.
- When the failure is harness wiring, give the exact missing stub or setup
  line alongside the rerun command. That is more useful than telling the next
  agent to "check the harness" because it shortens the fix-and-rerun loop.
- For SolrJ example-suite regressions, `testUpdateField` is a good canary for
  atomic-update reconstruction. If it fails with `DocValuesField "name_exact"
  appears more than once`, check `RealTimeGetComponent.getInputDocument(...)`
  and make sure copy-field targets are stripped before
  `AtomicUpdateDocumentMerger` reindexes the merged doc.
- A narrow `:solr:solrj:test` slice can reveal regressions that a binary-only
  client test misses. For that path, consider
  `org.apache.solr.client.solrj.SolrExampleBinaryTest.testUpdateField` and
  `org.apache.solr.client.solrj.embedded.EmbeddedSolrServerTest.testUpdateField`
  as named Linux gate targets.
- For package/repository tests, remember that fixture jars may live in
  `solr/core/src/test-files/runtimecode/` and may need to be copied into the
  repository fixture directory together with updated signatures and manifests.
  If package install starts saying a manifest is missing, check the repo JSON
  and fixture directory before assuming the code regressed.
- Do not run overlapping Gradle test invocations against the same checkout when
  they touch `build/test-results/test`. Sequential reruns are the safe default
  if a previous failure left behind locked output files.
- When two nearby candidate diffs are both plausible, apply them one at a time
  in a clean worktree. In the current delete-path investigation, the
  leader-election tightening reproduced the cluster-startup failure while the
  `SolrCore` deletion-policy reorder passed the same focused test. After
  splitting that leader-election diff further, the new
  `waitForReplicasToComeUp(...)` loop reproduced the failure while the smaller
  `replica.isActive(...)` change stayed green.
- Be careful not to turn a leader-election wait into a wait for a state that is
  only published later in the same leader flow. In the current leader-election
  ticket, waiting for ACTIVE replicas deadlocked collection startup because
  `publishActiveIfRegisteredAndNotActive(...)` runs after the wait completes.
- For proactive coverage on leader-election bugs, keep both the low-level
  `LeaderElectionTest` and the higher-level `LeaderVoteWaitTimeoutTest` in the
  rotation. The pair catches logic mistakes plus the distributed bootstrap path.
- When a leader-election regression is about a term/state comparison, a
  reflection-based unit test against `ShardLeaderElectionContext` can be a
  useful middle ground between a pure unit test and a full distributed harness.
- For review of a broad fix, keep checking whether nearby tests or code paths
  expose the real blast radius even if the first regression already passes.
- A small, direct regression test is still worth adding when the bug surface is
  wider; it gives maintainers a concrete anchor for the behavior change.
- When timing or cluster-state readiness is involved, prove the boundary case
  directly instead of assuming the higher-level flow will catch it.
- Keep the research note current with what was tried, what failed, and why so
  the next pass does not repeat the same dead ends.

## Research Workflow

- Read the existing research note first when a ticket number is known.
- Use the Jira JSON fetch and local notes as the primary evidence source after that read; do not restart with web search unless the structured sources are missing.
- Check `research/` first, then consult `env/dirty-research/research/` only if you need historical context or a prior handoff that has not been migrated.
- If you are just trying to pick the next ticket, the stable route is
  `research/issue-pick-guide.md`; do not edit the picker guide unless the queue
  or rules actually changed.
- A slow-test handoff must name the exact pushed SHA, Linux checkout/JDK,
  module task, fully qualified filter and seed. Record the interrupted step
  and partial logs so the gate host resumes under the job's retry rules.
- For a SolrJ timeout, keep the matching module and focused filter, such as
  `org.apache.solr.client.solrj.impl.LBSolrClientTest.testZombieCheckUsesDefaultCollectionWhenEndpointHasNoCore`,
  rather than broadening the run without a reason.
- Release wizard editor steps require an editor that opens in its own window or process; terminal-attached editors like `nano` are unsupported.

## Avoiding Permission Prompts

The user does not want to answer approval prompts. They come from command
shape, not from the work itself, so shape commands to match
`.claude/settings.local.json`:

- Run the PowerShell tool from the workspace root with no `Set-Location`/`cd`.
  A `cd` plus any other path operation always prompts. Use `git -C <path>` or
  `.\research\git-source.ps1` instead.
- One command per call. No `;` chains, no `|` pipes, no `ForEach-Object`
  or `Where-Object` script blocks. Put loops and filters in a script under
  `research/` and add a single allow rule for that script.
- An unquoted `|` inside an argument (for example a `--format` string) is
  parsed as a pipe. Avoid it or put the logic in a script.
- Allow rules match the literal command text. `... diff *` does not match a
  bare `... diff`; use the `diff*` form when adding rules.
- Prefer Read, Grep and Glob over shell commands. Glob across the whole
  workspace times out (about 100 worktrees); target one folder.
- Self-grant read-only access by adding a narrow allow rule. Never remove the
  deny rules for `*gradlew*`, `*-AllowGradle*`, `git-source.ps1 push`, or
  `gh pr comment/merge/review`. For authorized pushes, use a purpose-built
  script (for example `research/sync-commit-push.ps1`) that never forces.
- `research/sync-report.ps1` lists every worktree that is dirty or has
  commits not on origin. Run it before asking where work is stuck.

## Guardrails

- Do not invoke Gradle or use the local test queue on Windows. Route proof
  through a phase-specific Linux gate on coordination-v3.
- Do not mix research and implementation edits in the same checkout
- Prefer `research/*-research-note.md` for evidence capture
- Keep `research/issue-log.md` current when a ticket is finished
- Use the patched tree for validation, even if research work happened elsewhere
- If the build fails in source-pattern or docs-link checks, record the failure
  separately before deciding whether the patch itself is at fault
- Changelog YAML must not ship with `Solr Issues Workspace` or `ICLA pending`.
  ICLA name is `Nick Shanin` (Apache ID `nickshanin`, email
  `nick.boss.us@gmail.com`). Replace the placeholder on the files you
  are about to mail before opening a PR.
- Do not comment on JIRA or open a GitHub PR unless the user asked.
  Submission order and JIRA drafts: [`research/submission-guide.md`](../research/submission-guide.md).
