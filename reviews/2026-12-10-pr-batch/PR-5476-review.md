# PR 5476 review

SOLR-18734: Fail recovery attempts when PrepRecovery fails. [Apache Solr PR](https://github.com/apache/solr/pull/5476)

| Reviewed revision | Value |
| --- | --- |
| Author | `HoustonPutman` |
| State | OPEN |
| Head | [`24c756f97d7970b11eacc6b7b6a7fd197964c877`](https://github.com/apache/solr/commit/24c756f97d7970b11eacc6b7b6a7fd197964c877) |
| Base snapshot | `main` at `d9327b45f817b1a8d3050adc2b38347ad67c6248` |
| Merge base | `b95d7aff75602ea6427eadd7dfba39bd4fcd29d7` |
| Scope | 3 files, 173 additions, 2 deletions |

## Code assessment

- **Correctness.** Retrieving the FutureTask result now propagates a failed PrepRecovery before the same attempt proceeds. The caller still handles explicit cancellation.
- **Architecture.** The change retains the existing cancellation for the leader request and uses the existing recovery retry path.
- **Maintenance and reuse.** The added integration test checks retry with a new leader. The separate suggestion to simplify the FutureTask is already in GitHub discussion.

## Verification evidence and CI

Precommit and the four core groups passed. The review ran no builds or tests.

- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384057294/job/148589575337)
- Run Solr Core Tests (cloud) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384057267/job/148589574548)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384057712/job/148589575128)
- Run Solr Core Tests (search) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384057267/job/148589574377)
- Run Solr Core Tests (handler) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384057267/job/148589574581)
- Run Solr Core Tests (other) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384057267/job/148589574567)
- SonarCloud reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/runs/148590693339)
- SonarCloud Code Analysis reported `SUCCESS`. [GitHub check](https://sonarcloud.io/dashboard?id=apache_solr&pullRequest=5476)
- PR Triage (LLM) reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48384059983)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48384056905)

[Captured GitHub metadata](evidence/PR-5476/metadata.json) · [Diff](evidence/PR-5476/diff.patch) · [Inline discussion](evidence/PR-5476/inline-comments.json) · [Workflow runs](evidence/PR-5476/workflow-runs.json)

## Description and disposition

No additional actionable findings in the reviewed scope.
