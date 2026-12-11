# PR 5454 review

Package API: wait for in-progress package refresh when syncing nodes. [Apache Solr PR](https://github.com/apache/solr/pull/5454)

This review updates the findings from the December 7 batch. [Earlier premise audit](https://github.com/nick-boss-tech/solr/blob/dbb5fcde401f41c454187f1e5c6b6b47d271f4aa/records/report/solr-review-premise-audit-comments-20261207-report.json)

| Reviewed revision | Value |
| --- | --- |
| Author | `dsmiley` |
| State | MERGED |
| Head | [`9af95eda2c9ddfc4a1f9df418a2a8a20a26cabed`](https://github.com/apache/solr/commit/9af95eda2c9ddfc4a1f9df418a2a8a20a26cabed) |
| Base snapshot | `main` at `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Merge base | `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Scope | 3 files, 20 additions, 9 deletions |

## Code assessment

- **Correctness.** The earlier review identified a race when the loader read one package snapshot to compute its diff and another to mark it applied. The merged revision captures a single snapshot for both operations.
- **Architecture.** The synchronization still uses the loader monitor and the existing package listener path.
- **Maintenance and reuse.** The fix keeps the existing refresh and adds a local variable rather than introducing another coordination mechanism.

## Verification evidence and CI

The author confirmed the fix in the original thread. The six reported checks passed, including the four Solr Core groups. [Source](https://github.com/apache/solr/pull/5454#discussion_r4836265087) The review ran no builds or tests.

- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47984473209/job/147201427759)
- Run Solr Core Tests (cloud) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47984473141/job/147201428402)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47984473133/job/147201427372)
- Run Solr Core Tests (search) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47984473141/job/147201428736)
- Run Solr Core Tests (handler) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47984473141/job/147201428136)
- Run Solr Core Tests (other) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47984473141/job/147201428837)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/47984469748)

[Captured GitHub metadata](evidence/PR-5454/metadata.json) · [Diff](evidence/PR-5454/diff.patch) · [Inline discussion](evidence/PR-5454/inline-comments.json) · [Workflow runs](evidence/PR-5454/workflow-runs.json)

## Description and disposition

The merged revision addresses the previous findings. No additional actionable findings in the reviewed delta.
