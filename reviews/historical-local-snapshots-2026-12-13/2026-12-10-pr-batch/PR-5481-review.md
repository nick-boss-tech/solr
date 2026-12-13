# PR 5481 review

SOLR-18721: CrossDC Producer - expand and mirror delete-by-query on shard leaders. [Apache Solr PR](https://github.com/apache/solr/pull/5481)

| Reviewed revision | Value |
| --- | --- |
| Author | `sigram` |
| State | OPEN |
| Head | [`b9d87f15b81ea881e2436d2e3f1ba10cd270d819`](https://github.com/apache/solr/commit/b9d87f15b81ea881e2436d2e3f1ba10cd270d819) |
| Base snapshot | `main` at `59b8570c3c312de0ce55dc622813aacd4f0559de` |
| Merge base | `430afbfc3754a7e8507c9b923dda6239183a0e00` |
| Scope | 9 files, 832 additions, 176 deletions |

## Code assessment

- **Correctness.** The producing shard leaders now apply native DBQ and asynchronously send the snapshot matches as delete-by-ID. For nested roots, expansion cannot preserve the explicit choice to retain descendants.
- **Architecture.** The change reuses Solr’s normal update path at the source, but the source and target now use different delete semantics.
- **Maintenance and reuse.** The test suite extends the existing Kafka and SolrCloud fixtures for routing, ordering and uncommitted documents. The documented child-only limitation was reconciled before recording the separate root opt-out case.

## Finding

### P1 · Preserve descendants when the source query opts out of deleting them

A source delete-by-query that matches a root and explicitly sets withDescendants=false keeps its children. Expansion sends that root ID to the target as a delete-by-ID, which deletes the entire _root_ block. A successful request can therefore remove extra documents at the target under the default expansion mode. The guide already acknowledges the separate child-only mismatch, but says queries matching a parent mirror correctly. Keep the source and target semantics aligned for the opt-out or explicitly decline to expand it. [Reviewed code](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/modules/cross-dc/src/java/org/apache/solr/crossdc/update/processor/MirroringUpdateProcessor.java#L450) [Current diff](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5481&path=solr%2Fmodules%2Fcross-dc%2Fsrc%2Fjava%2Forg%2Fapache%2Fsolr%2Fcrossdc%2Fupdate%2Fprocessor%2FMirroringUpdateProcessor.java&line=450&side=right) [Source query application](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/modules/cross-dc/src/java/org/apache/solr/crossdc/update/processor/MirroringUpdateProcessor.java#L351) [Target delete term](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/core/src/java/org/apache/solr/update/DirectUpdateHandler2.java#L1248) [Source descendant handling](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/core/src/java/org/apache/solr/update/DirectUpdateHandler2.java#L689) [Documented limitation](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/solr-ref-guide/modules/deployment-guide/pages/cross-dc-replication.adoc#L231)

## Verification evidence and CI

The Ops Modules tests and precommit passed. The nested root opt-out finding is source-traced. The review ran no builds or tests.

- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48633318151/job/149462809058)
- Run Ops Modules Tests reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48633318267/job/149462808545)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48633318172/job/149462809150)
- SonarCloud reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/runs/149463518351)
- SonarCloud Code Analysis reported `SUCCESS`. [GitHub check](https://sonarcloud.io/dashboard?id=apache_solr&pullRequest=5481)
- PR Triage (LLM) reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48633369905)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48633310977)

[Captured GitHub metadata](evidence/PR-5481/metadata.json) · [Diff](evidence/PR-5481/diff.patch) · [Inline discussion](evidence/PR-5481/inline-comments.json) · [Workflow runs](evidence/PR-5481/workflow-runs.json)

## Description and disposition

Needs work. One actionable finding.
