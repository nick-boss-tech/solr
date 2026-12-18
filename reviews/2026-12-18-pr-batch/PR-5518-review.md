# [PR 5518](https://github.com/apache/solr/pull/5518) · CI: Remind committers to set a Milestone for backport automation

**Checkout failures limit verification**

The merge-ready note is advisory. The push workflow selects merged PRs targeting main, rechecks the milestone and looks for its own bot marker before commenting. It now assigns the commit lookup separately, addressing the earlier failure-handling thread. A failed advisory lookup suppresses the note.

[pr-milestone-check.yml, line 45](https://github.com/apache/solr/blob/cf3bbe37b31b2f5e1793d2c406eaabd144542b3b/.github/workflows/pr-milestone-check.yml#L45) · [Captured diff](evidence/PR-5518/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 3 changed files |
| Head | `cf3bbe37b31b2f5e1793d2c406eaabd144542b3b` |
| Base reported by GitHub | `9bc9b0b167a336a5090169ea623ef63502762c6c` |
| Merge base | `9bc9b0b167a336a5090169ea623ef63502762c6c` |

## Architecture

The workflow reads the event and GitHub API without checking out PR code. Its write scope is limited to pull requests. The marker helps on repeat runs, without guaranteeing atomic delivery across concurrent jobs.

## Maintenance and reuse

It reuses the merge message workflow and separates post-merge handling. Bulk pushes and reruns are less representative than ordinary squash merges. I found no reason to repeat the existing discussion.

## Verification and description

Both [check](https://github.com/apache/solr/actions/runs/50378160456/job/155422827789) and [test](https://github.com/apache/solr/actions/runs/50378160461/job/155422823863) logs show GitHub fetch failures and Git exit 128. Neither establishes a failure in the new workflow. No live delivery was attempted.

[GitHub checks](evidence/PR-5518/checks.txt) at capture showed 2 failed, 4 successful. [Snapshot](evidence/PR-5518/summary.txt) · [Conversation and reviews](evidence/PR-5518/metadata.json) · [Inline discussion](evidence/PR-5518/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.
