# PR 5457 review

Docs: clarify replica name (coreNodeName) vs core name. [Apache Solr PR](https://github.com/apache/solr/pull/5457)

This review updates the findings from the December 7 batch. [Earlier premise audit](https://github.com/nick-boss-tech/solr/blob/dbb5fcde401f41c454187f1e5c6b6b47d271f4aa/records/report/solr-review-premise-audit-comments-20261207-report.json)

| Reviewed revision | Value |
| --- | --- |
| Author | `dsmiley` |
| State | MERGED |
| Head | [`b54908c73bf4bd0e085900d6c4bee1ad49005fdc`](https://github.com/apache/solr/commit/b54908c73bf4bd0e085900d6c4bee1ad49005fdc) |
| Base snapshot | `main` at `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Merge base | `51bb3a6ed782fba09c1430992296cb6014943f7f` |
| Scope | 4 files, 23 additions, 9 deletions |

## Code assessment

- **Correctness.** The prior review checked the documentation and JavaDoc distinction between core name and replica name. Its source head is unchanged and the PR merged.
- **Architecture.** The distinction agrees with the existing replica object model.
- **Maintenance and reuse.** The guide, glossary, and JavaDoc use the existing terms.

## Verification evidence and CI

Seven reported checks passed. The review ran no builds or tests.

- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47693788918/job/146222026964)
- Run Solr Core Tests (cloud) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47693789061/job/146222027121)
- Run SolrJ Tests reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47693788890/job/146222026887)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47693788999/job/146222026910)
- Run Solr Core Tests (search) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47693789061/job/146222026827)
- Run Solr Core Tests (handler) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47693789061/job/146222027182)
- Run Solr Core Tests (other) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47693789061/job/146222027203)
- PR Triage (LLM) reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/47693788786)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/47693790059)

[Captured GitHub metadata](evidence/PR-5457/metadata.json) · [Diff](evidence/PR-5457/diff.patch) · [Inline discussion](evidence/PR-5457/inline-comments.json) · [Workflow runs](evidence/PR-5457/workflow-runs.json)

## Description and disposition

No additional actionable findings in the reviewed scope.
