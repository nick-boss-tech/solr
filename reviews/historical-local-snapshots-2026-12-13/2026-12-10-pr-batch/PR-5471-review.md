# PR 5471 review

SOLR-18739: Match MultiAuth scheme names case-insensitively. [Apache Solr PR](https://github.com/apache/solr/pull/5471)

| Reviewed revision | Value |
| --- | --- |
| Author | `sarkaramrit1993` |
| State | OPEN |
| Head | [`f55521a83062f3a22889f235c0861cde1ddfca04`](https://github.com/apache/solr/commit/f55521a83062f3a22889f235c0861cde1ddfca04) |
| Base snapshot | `main` at `430afbfc3754a7e8507c9b923dda6239183a0e00` |
| Merge base | `430afbfc3754a7e8507c9b923dda6239183a0e00` |
| Scope | 5 files, 139 additions, 8 deletions |

## Code assessment

- **Correctness.** Mixed-case scheme edits now use the actual wrapper value and find the configuration for the normalized v1 scheme while preserving the name stored in security.json.
- **Architecture.** The shared edit helper is used by both the authentication and authorization v1 paths, consistent with their existing normalized lookups.
- **Maintenance and reuse.** The new mixed-case fixture runs several configurations through the existing MultiAuth integration harness.

## Verification evidence and CI

Precommit and the four core groups passed. The PR discussion covers the iterator and case-loop changes already made. The review ran no builds or tests.

- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48495649992/job/148977140964)
- Run Solr Core Tests (cloud) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48495649983/job/148977141442)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48495649876/job/148977140594)
- Run Solr Core Tests (search) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48495649983/job/148977141154)
- Run Solr Core Tests (handler) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48495649983/job/148977141502)
- Run Solr Core Tests (other) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48495649983/job/148977141445)
- SonarCloud reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/runs/148977645132)
- SonarCloud Code Analysis reported `SUCCESS`. [GitHub check](https://sonarcloud.io/dashboard?id=apache_solr&pullRequest=5471)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48495644549)

[Captured GitHub metadata](evidence/PR-5471/metadata.json) · [Diff](evidence/PR-5471/diff.patch) · [Inline discussion](evidence/PR-5471/inline-comments.json) · [Workflow runs](evidence/PR-5471/workflow-runs.json)

## Description and disposition

No additional actionable findings in the reviewed scope.
