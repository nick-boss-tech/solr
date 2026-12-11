# PR 5475 review

SOLR-18733: Don't restart recoveries that are already at the current term. [Apache Solr PR](https://github.com/apache/solr/pull/5475)

| Reviewed revision | Value |
| --- | --- |
| Author | `HoustonPutman` |
| State | OPEN |
| Head | [`72b70bad2f7fd6efc833ccad49f45920ec166ffa`](https://github.com/apache/solr/commit/72b70bad2f7fd6efc833ccad49f45920ec166ffa) |
| Base snapshot | `main` at `d9327b45f817b1a8d3050adc2b38347ad67c6248` |
| Merge base | `b95d7aff75602ea6427eadd7dfba39bd4fcd29d7` |
| Scope | 4 files, 224 additions, 6 deletions |

## Code assessment

- **Correctness.** The leader skips redundant recovery requests only for live replicas already recovering at the highest term, and a failed candidate restarts recovery it had cancelled.
- **Architecture.** The leader decision uses a consistent shard-terms snapshot for each candidate. The restart uses the existing SolrCoreState recovery path.
- **Maintenance and reuse.** The test exercises a leader transition while recovery is paused. The separate TLOG and PrepRecovery changes are adjacent work with different failure paths.

## Verification evidence and CI

Precommit and the four core groups passed. The three independent PRs were reviewed individually. The review ran no builds or tests.

- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384046783/job/148589534744)
- Run Solr Core Tests (cloud) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384047011/job/148589534798)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384046807/job/148589535413)
- Run Solr Core Tests (search) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384047011/job/148589535705)
- Run Solr Core Tests (handler) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384047011/job/148589535569)
- Run Solr Core Tests (other) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384047011/job/148589535530)
- SonarCloud reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/runs/148591548737)
- SonarCloud Code Analysis reported `SUCCESS`. [GitHub check](https://sonarcloud.io/dashboard?id=apache_solr&pullRequest=5475)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48384048921)
- PR Triage (LLM) reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48384045914)

[Captured GitHub metadata](evidence/PR-5475/metadata.json) · [Diff](evidence/PR-5475/diff.patch) · [Inline discussion](evidence/PR-5475/inline-comments.json) · [Workflow runs](evidence/PR-5475/workflow-runs.json)

## Description and disposition

No additional actionable findings in the reviewed scope.
