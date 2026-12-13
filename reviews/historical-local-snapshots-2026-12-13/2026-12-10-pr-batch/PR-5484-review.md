# PR 5484 review

SOLR-18741: CloudSolrClient can keep its last known cluster state when refresh fails. [Apache Solr PR](https://github.com/apache/solr/pull/5484)

| Reviewed revision | Value |
| --- | --- |
| Author | `sijuv` |
| State | OPEN |
| Head | [`b4bdfbdea227d83eaffbf1e99a2eecad5fd87f5c`](https://github.com/apache/solr/commit/b4bdfbdea227d83eaffbf1e99a2eecad5fd87f5c) |
| Base snapshot | `main` at `59b8570c3c312de0ce55dc622813aacd4f0559de` |
| Merge base | `59b8570c3c312de0ce55dc622813aacd4f0559de` |
| Scope | 10 files, 509 additions, 10 deletions |

## Code assessment

- **Correctness.** The opt-in fallback preserves a cached physical collection and adds HTTP live-node and alias cache fallback. The request entry point still probes an alias as if it were a physical collection before using any cached alias.
- **Architecture.** The builder propagates the setting through the provider interface. The failure is at the join between existing client name resolution and the new provider fallback.
- **Maintenance and reuse.** Provider unit tests and a ZooKeeper outage integration test cover independent fallback paths. An end-to-end HTTP test should warm an alias and its target before exercising the outage.

## Finding

### P2 · Use the cached alias when the collection probe fails

An HTTP-backed client probes the requested name as a collection before resolving an alias. During a ZooKeeper outage the probe fails on every node, and an alias has no DocCollection entry of its own, so this branch rethrows before the client consults the cached alias map. Even a warmed alias and target collection remain unusable. The new tests exercise the provider alias cache in isolation and the client fallback by physical collection name. [Reviewed code](https://github.com/apache/solr/blob/b4bdfbdea227d83eaffbf1e99a2eecad5fd87f5c/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1155) [Current diff](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5484&path=solr%2Fsolrj%2Fsrc%2Fjava%2Forg%2Fapache%2Fsolr%2Fclient%2Fsolrj%2Fimpl%2FCloudSolrClient.java&line=1155&side=right) [Alias resolution order](https://github.com/apache/solr/blob/b4bdfbdea227d83eaffbf1e99a2eecad5fd87f5c/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1075) [HTTP provider failure](https://github.com/apache/solr/blob/b4bdfbdea227d83eaffbf1e99a2eecad5fd87f5c/solr/solrj/src/java/org/apache/solr/client/solrj/impl/BaseHttpClusterStateProvider.java#L128)

## Verification evidence and CI

Sonar passed. SolrJ, Core and precommit workflows were awaiting maintainer approval. The author reports a locally passing direct collection outage test. The review ran no builds or tests.

- SonarCloud reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/runs/149535238542)
- SonarCloud Code Analysis reported `SUCCESS`. [GitHub check](https://sonarcloud.io/dashboard?id=apache_solr&pullRequest=5484)
- Gradle Precommit reported `action_required`. [GitHub check](https://github.com/apache/solr/actions/runs/48653454325)
- SolrJ Tests reported `action_required`. [GitHub check](https://github.com/apache/solr/actions/runs/48653454315)
- Solr Core Tests reported `action_required`. [GitHub check](https://github.com/apache/solr/actions/runs/48653454374)
- Validate Changelog reported `action_required`. [GitHub check](https://github.com/apache/solr/actions/runs/48653454390)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48653450603)

[Captured GitHub metadata](evidence/PR-5484/metadata.json) · [Diff](evidence/PR-5484/diff.patch) · [Inline discussion](evidence/PR-5484/inline-comments.json) · [Workflow runs](evidence/PR-5484/workflow-runs.json)

## Description and disposition

Needs work. One actionable finding.
