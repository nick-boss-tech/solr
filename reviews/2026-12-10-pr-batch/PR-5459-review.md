# PR 5459 review

Build: let test tasks be up-to-date by default. [Apache Solr PR](https://github.com/apache/solr/pull/5459)

This review updates the findings from the December 7 batch. [Earlier premise audit](https://github.com/nick-boss-tech/solr/blob/dbb5fcde401f41c454187f1e5c6b6b47d271f4aa/records/report/solr-review-premise-audit-comments-20261207-report.json)

| Reviewed revision | Value |
| --- | --- |
| Author | `dsmiley` |
| State | MERGED |
| Head | [`d35d3022d8c74f6bad7b0b28b66fba50717446cf`](https://github.com/apache/solr/commit/d35d3022d8c74f6bad7b0b28b66fba50717446cf) |
| Base snapshot | `main` at `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Merge base | `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Scope | 5 files, 54 additions, 16 deletions |

## Code assessment

- **Correctness.** The earlier finding was that identical beast invocations could skip cloned tasks. The merged revision marks the clones explicitly out of date.
- **Architecture.** The exception sits in beast task creation and leaves the normal test task default in place.
- **Maintenance and reuse.** It uses the existing Gradle output predicate and leaves the seed hook in place.

## Verification evidence and CI

The board report records the prior failure with equivalent PR 5437 wiring. The merged diff contains the fix and its three reported checks passed. No fresh paired beast invocations were run here. [Source](https://github.com/apache/solr/pull/5459#discussion_r4831097551) The review ran no builds or tests.

- Run Admin UI browser tests reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47972567026/job/147162024098)
- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47972566872/job/147162023728)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47972566998/job/147162024257)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/47972563267)

[Captured GitHub metadata](evidence/PR-5459/metadata.json) · [Diff](evidence/PR-5459/diff.patch) · [Inline discussion](evidence/PR-5459/inline-comments.json) · [Workflow runs](evidence/PR-5459/workflow-runs.json)

## Description and disposition

The merged revision addresses the previous findings. No additional actionable findings in the reviewed delta.
