# First reviews, batches and follow-ups

## Recover scope before counting work

Extract the requested repository, range or list, state filter, exclusions, depth and intended deliverable from Nick's latest directions. If a range is open-ended, record the upper bound and capture time used. Page through the actual PR list. Issue numbers can occupy gaps. Apply a skip-merged or skip-reviewed rule when requested. A draft is an open PR. Distinguish closed without merge from merged.

Search [the archive](https://github.com/nick-boss-tech/solr/tree/code-review/reviews) and the board for the PR number, ticket and topic. Inspect the actual records. A newer batch summary can contain a second pass even when there is just one file named for that PR. Conversely a copied snapshot, an evidence folder, a proposed test and a bot review do not constitute four reviews.

For a batch, keep one row per candidate with its state, live head, prior head and scope, latest conclusion, links and action. Count unique PRs separately from review passes. Track a second look at one finding separately from a second review of the full change. Reconcile included, excluded and unresolved rows. State whether the work covered the full range or a selection.

| What you find | How to proceed |
| --- | --- |
| Prior full review of the same head | For new-only work, skip it and link the record. For a requested second pass, challenge its assumptions and record the change in judgment. |
| Prior sampled review or unresolved question | Identify the unexamined behavior. If choosing a subset, prioritize material uncertainty, consequential paths and weak controls. Explain the selection. |
| Head moved or base drifted | Compare old and new heads and the relevant base paths. Recheck reachability, anchors, CI and prior evidence. If Nick excluded previously reviewed PRs, flag a stale review separately without silently expanding scope. |
| Prior public comment | Read the thread, author response and current code. Distinguish addressed, partial, obsolete and still open. Do not present published text as a new draft. |
| Old handoff conflicts with live state | Preserve the historical conclusion and date. Act on the live state and the current request. Record discrepancies explicitly. |

## Establish the revision pair

For a contributor's PR use the [workspace map](workspace-map.md) and the root PR-ref procedure. Run these independently from the workspace root. Substitute the actual base branch. Choose a fresh batch path to preserve prior captures.

```powershell
.\research\gh.ps1 pr view <n> --repo apache/solr --json 'number,state,isDraft,mergedAt,headRefOid,headRefName,headRepositoryOwner,baseRefName,baseRefOid,updatedAt,comments,reviews'
.\research\git-source.ps1 fetch upstream <base-branch>
.\research\git-source.ps1 rev-parse FETCH_HEAD
.\research\git-source.ps1 fetch upstream pull/<n>/head
.\research\git-source.ps1 rev-parse FETCH_HEAD
.\research\branch-reviews\collect-pr.ps1 -Number <n> -Batch <fresh-batch-path>
.\research\git-source.ps1 merge-base <base-sha> <head-sha>
.\research\git-source.ps1 diff --stat <merge-base> <head-sha>
.\research\git-source.ps1 diff --stat <merge-base> <inspected-base-tip> '--' <relevant-paths>
```

Record each fetch result immediately. Reconcile a moving head or changed capture before using it. Distinguish GitHub's recorded base, the current target tip and the common ancestor. Use the merge base to attribute changes. If Nick wants a comparison to another revision, identify it separately.

Read the collector's metadata, patch, checks and inline comments. The conversation and review summaries alone omit inline threads. Verify thread resolution separately when relevant. A collector's legacy receipt lookup cannot rule out a v3 gate. Use `git-source.ps1 show <sha>:<path>` and scoped `grep '-n' <term> <sha> '--' <path>` for context beyond diff hunks. Check for truncated output. Review the actual diff after any anchor movement.

## Inspect the change

Start from the ticket and proposed benefit. Trace the path from a concrete user action to observable behavior. Apply the [premise check](premise-checks.md) to every candidate finding, including the ones inherited from earlier reviews.

| Dimension | Questions that change a Solr verdict |
| --- | --- |
| Correctness | What happens at defaults, opt-in settings, empty input, partial results, retries or recovery? Can the configuration and timing coexist? |
| Architecture | Which layer owns the behavior? Check v1, v2, SolrJ, embedded and distributed paths as applicable. For a new hook or API find a second real consumer and inspect related ticket work. |
| Maintenance and reuse | Look for existing helpers, fixtures and conventions. What would two implementations have to keep consistent? Justify a new fixture against real alternatives. |
| Performance | Identify the hot operation, workload and measured metric. Can an allocation result on a different branch support this performance claim? Does the optimization change responses? |
| Compatibility | Compare documented contracts, shipped behavior, defaults and client assumptions. State which are established and which remain unknown. |
| Verification | Which test would distinguish the two explanations? Inspect assertions, setup, CI head and missing legs. Use the [evidence guide](evidence-and-linux-gates.md) to assess proof. |

For a report or documentation change, verify claims against the revision it describes. Distinguish tracked configuration, a reported local run and external enforcement. Identify the sampling boundary. Check the description, upgrade guidance and changelog against the actual scope.

## Save a review that answers the next question

Use the local review layout and verdict vocabulary for branch work. Store a dated record such as `PR-<n>-review.md` with links to prior rounds and evidence. Keep separate sections for correctness, architectural fit, maintenance and reuse, and verification. Include performance and compatibility where material. State the exact revisions, configuration, exclusions, ranked findings, unresolved decisions and limits on the overall verdict.

For each follow-up record the earlier claim, new evidence, revised disposition, outstanding question, and any posted or superseded draft. Keep frozen rounds intact. If a patch follows, link its parent, tested head, diff, gate and receipt separately from the original finding. Archive and verify as described in the [workspace map](workspace-map.md). Give Nick the decisions and caveats first, then the pinned record and full commit.
