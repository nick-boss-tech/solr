# Review assignment: SOLR-16398 core-commands and reindex v2 branches
Claim-first: add host and date under Claim, push, then work. Verdict file
VERDICT.md on this branch when done.
## Claim
windows-codex, 2026-12-12. Live claim: coordination-v3 records/claim/solr-16398-core-reindex-prep-20261212.json.
## Context
PR 5482 (move replica v2) merged 2026-12-12. Two prepared siblings from
2026-10-29, gated green then, stale now:
- solr-16398-core-commands at cf2bbb0558: 34 files, +1128/-899. Migrates
  core split, recovery, leader-election APIs to JAX-RS.
- solr-16398-reindex at 528a9eb954: 9 files, +394. Reindex-collection and
  overseer-status APIs.
Initial review 2026-12-12 (phone agent):
- Rebase onto current main conflicts both. Reindex: one file,
  CollectionsHandler.java. Core-commands: CoreAdminHandler.java plus
  add/add on SplitCoreApi.java and SplitCoreRequestBody.java because
  SplitCore already merged upstream (PR 4179, commit 1c673ce5b4). Drop the
  SplitCore slice from core-commands; scope is recovery, election,
  updates, overseer-operation.
- Apply lessons from merged siblings: bare @RequestBody needs
  @RequestBody(description=...) or OpenAPI loses the body (5265);
  v1 handler delegation to the v2 method per Eric's 5482 prototype where
  it fits; guide tabs state POST with -X POST and keep v1/v2 notes inside
  tabs (5482 review).
## Work
1. Rebase each branch onto current main in its own worktree, resolve
   conflicts, drop SplitCore from core-commands.
2. Review each diff against dev-docs/apis-v2-conventions.adoc and the
   merged 5265/5284/5482 shapes; fix findings as patches on the branch.
3. Gate each: tidy, Error Prone compile, focused API tests, module
   check -x test. Confirm JUnit XML counts per class.
4. Push prepared branches to fork (new names solr-16398-core-commands-prep,
   solr-16398-reindex-prep), draft PR bodies per pr-formula, do not open
   PRs; openings wait for Nick.
## Verdict
