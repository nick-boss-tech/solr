# PR 5467 review

SOLR-18736: Closeable cluster plugins are now closed when they are updated or removed. [Apache Solr PR](https://github.com/apache/solr/pull/5467)

| Reviewed revision | Value |
| --- | --- |
| Author | `raviranjanjha` |
| State | OPEN |
| Head | [`ed768d504ae56b249ff48f494b6a976abe1fb41a`](https://github.com/apache/solr/commit/ed768d504ae56b249ff48f494b6a976abe1fb41a) |
| Base snapshot | `main` at `b95d7aff75602ea6427eadd7dfba39bd4fcd29d7` |
| Merge base | `b95d7aff75602ea6427eadd7dfba39bd4fcd29d7` |
| Scope | 4 files, 98 additions, 4 deletions |

## Code assessment

- **Correctness.** On replacement and removal, the registry now closes the instance it owns, and API-side validation closes its temporary instance. Initialization failure takes the registry cleanup path.
- **Architecture.** The patch adds cleanup at the existing ownership boundaries and uses the existing package/core lifecycle facilities.
- **Maintenance and reuse.** The added test extends TestContainerPlugin with a Closeable fixture and checks replacement and removal. The focused behavior is separate from the precommit formatting failure.

## Finding

### P2 · Fix the formatting failure in the plugin registry

The exact-head precommit job fails at :solr:core:spotlessJavaCheck. Its formatter diff removes the whitespace-only line immediately above closeInstance. The separate search job failed in TestTaskManagement, and the PR discussion already calls out that search failure. [Reviewed code](https://github.com/apache/solr/blob/ed768d504ae56b249ff48f494b6a976abe1fb41a/solr/core/src/java/org/apache/solr/api/ContainerPluginsRegistry.java#L264) [Current diff](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5467&path=solr%2Fcore%2Fsrc%2Fjava%2Forg%2Fapache%2Fsolr%2Fapi%2FContainerPluginsRegistry.java&line=264&side=right) [Precommit job](https://github.com/apache/solr/actions/runs/48029108424/job/147443793739) [Search job](https://github.com/apache/solr/actions/runs/48029108515/job/147443789226)

## Verification evidence and CI

Core handler and other groups passed. Precommit failed at Spotless on the changed file. The separate search job failed in TestTaskManagement. The review ran no builds or tests.

- gradle check reported `FAILURE`. [GitHub check](https://github.com/apache/solr/actions/runs/48029108424/job/147443793739)
- Run Solr Core Tests (cloud) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48029108515/job/147443788757)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48029108442/job/147443796098)
- Run Solr Core Tests (search) reported `FAILURE`. [GitHub check](https://github.com/apache/solr/actions/runs/48029108515/job/147443789226)
- Run Solr Core Tests (handler) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48029108515/job/147443789418)
- Run Solr Core Tests (other) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48029108515/job/147443789065)
- SonarCloud reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/runs/147528927196)
- SonarCloud Code Analysis reported `SUCCESS`. [GitHub check](https://sonarcloud.io/dashboard?id=apache_solr&pullRequest=5467)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48029105661)
- PR Triage (LLM) reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48029103157)

[Captured GitHub metadata](evidence/PR-5467/metadata.json) · [Diff](evidence/PR-5467/diff.patch) · [Inline discussion](evidence/PR-5467/inline-comments.json) · [Workflow runs](evidence/PR-5467/workflow-runs.json)

## Description and disposition

Needs work. One actionable finding.
