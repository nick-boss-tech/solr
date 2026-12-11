# PR 5462 review

SOLR-18720: CrossDC consumer - apply batches of a collection in offset order. [Apache Solr PR](https://github.com/apache/solr/pull/5462)

This review updates the findings from the December 7 batch. [Earlier premise audit](https://github.com/nick-boss-tech/solr/blob/dbb5fcde401f41c454187f1e5c6b6b47d271f4aa/records/report/solr-review-premise-audit-comments-20261207-report.json)

| Reviewed revision | Value |
| --- | --- |
| Author | `sigram` |
| State | MERGED |
| Head | [`8f30ac6aaa35f23f14dab58f814ed7ea4c97ad0a`](https://github.com/apache/solr/commit/8f30ac6aaa35f23f14dab58f814ed7ea4c97ad0a) |
| Base snapshot | `main` at `adaed2fe3cbb73e988c14b3f81da5f0b1cb7680c` |
| Merge base | `83c12a291439ba7edfabe45b51eed9099f96806a` |
| Scope | 11 files, 852 additions, 38 deletions |

## Code assessment

- **Correctness.** The merged revision groups the Error Prone condition, derives the Kafka key from the correct collection name for admin requests, and retains a failed-key entry after the queue drains.
- **Architecture.** The producer uses a common target-collection lookup, and the consumer keeps failure state with keyed scheduling.
- **Maintenance and reuse.** Producer key tests now include the Collections CREATE name convention. Consumer and executor tests exercise ordering and persistent key failure.

## Verification evidence and CI

Gradle precommit, the Ops Modules tests and changelog validation passed at the merged head. All three old review threads have author fix replies. [Source](https://github.com/apache/solr/pull/5462#discussion_r4843333450) The review ran no builds or tests.

- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48071142887/job/147493999450)
- Run Ops Modules Tests reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48071142910/job/147493999831)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48071143346/job/147493999979)
- PR Triage (LLM) reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48096152793)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48071138419)

[Captured GitHub metadata](evidence/PR-5462/metadata.json) · [Diff](evidence/PR-5462/diff.patch) · [Inline discussion](evidence/PR-5462/inline-comments.json) · [Workflow runs](evidence/PR-5462/workflow-runs.json)

## Description and disposition

The merged revision addresses the previous findings. No additional actionable findings in the reviewed delta.
