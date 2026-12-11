# PR 5474 review

SOLR-18690: Resume TLOG replication after a failed leader attempt. [Apache Solr PR](https://github.com/apache/solr/pull/5474)

| Reviewed revision | Value |
| --- | --- |
| Author | `HoustonPutman` |
| State | OPEN |
| Head | [`92d529f7ba16ee9d3ad3ef5cd2edb0fb43f85cc7`](https://github.com/apache/solr/commit/92d529f7ba16ee9d3ad3ef5cd2edb0fb43f85cc7) |
| Base snapshot | `main` at `d9327b45f817b1a8d3050adc2b38347ad67c6248` |
| Merge base | `b95d7aff75602ea6427eadd7dfba39bd4fcd29d7` |
| Scope | 5 files, 99 additions, 0 deletions |

## Code assessment

- **Correctness.** The TLOG replica reopens replication when it rejoins after a failed leadership attempt. It can follow the elected leader without needing a separate recovery request.
- **Architecture.** The change reuses the ZkController replication lifecycle, on the existing election rejoin path for replicas that follow the leader.
- **Maintenance and reuse.** The targeted test extends TestTlogReplica and uses the shared test-injection mechanism for failed leader registration.

## Verification evidence and CI

Precommit and the four core groups passed. The injected timeout scenario is covered in the diff. The review ran no builds or tests.

- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384039252/job/148589506730)
- Run Solr Core Tests (cloud) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384039350/job/148589509263)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384039270/job/148589508609)
- Run Solr Core Tests (search) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384039350/job/148589510029)
- Run Solr Core Tests (handler) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384039350/job/148589510157)
- Run Solr Core Tests (other) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48384039350/job/148589509864)
- SonarCloud reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/runs/148591925428)
- SonarCloud Code Analysis reported `SUCCESS`. [GitHub check](https://sonarcloud.io/dashboard?id=apache_solr&pullRequest=5474)
- PR Triage (LLM) reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48384041063)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48384038123)

[Captured GitHub metadata](evidence/PR-5474/metadata.json) · [Diff](evidence/PR-5474/diff.patch) · [Inline discussion](evidence/PR-5474/inline-comments.json) · [Workflow runs](evidence/PR-5474/workflow-runs.json)

## Description and disposition

No additional actionable findings in the reviewed scope.
