# PR 5483 review

SOLR-12937: [child] sort and start; make [child] faster. [Apache Solr PR](https://github.com/apache/solr/pull/5483)

| Reviewed revision | Value |
| --- | --- |
| Author | `squallsama` |
| State | OPEN |
| Head | [`933bd6cdb27406a9d7258444b666d8f942b16773`](https://github.com/apache/solr/commit/933bd6cdb27406a9d7258444b666d8f942b16773) |
| Base snapshot | `main` at `59b8570c3c312de0ce55dc622813aacd4f0559de` |
| Merge base | `966af5603f68452a6eeb7121993f9d8271bfa1a8` |
| Scope | 6 files, 965 additions, 155 deletions |

## Code assessment

- **Correctness.** The sort and start path ranks matches before building the nested result, and the uncached filter optimization works within page blocks. The new eager setup also runs for an empty result page.
- **Architecture.** The patch uses Lucene sort collectors and the existing transformer context, but moves part of the work into context setup, which runs before response iteration.
- **Maintenance and reuse.** The existing transformer suites cover hierarchy, sort, pagination and uncached matching. They do not exercise setup on a fresh empty index.

## Finding

### P2 · Keep child transformer queries working on an empty index

A normal [child] query against a fresh collection with _nest_path_ reaches setContext through DocsStreamer even when the result page is empty. The new preprocessing allocates SparseFixedBitSet with maxDoc() equal to zero. Lucene 10.6.1 rejects that size, so response serialization can fail on a query that previously returned zero hits. Skip page preprocessing when the result page is empty. [Reviewed code](https://github.com/apache/solr/blob/933bd6cdb27406a9d7258444b666d8f942b16773/solr/core/src/java/org/apache/solr/response/transform/ChildDocTransformer.java#L496) [Current diff](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5483&path=solr%2Fcore%2Fsrc%2Fjava%2Forg%2Fapache%2Fsolr%2Fresponse%2Ftransform%2FChildDocTransformer.java&line=496&side=right) [Response streamer](https://github.com/apache/solr/blob/933bd6cdb27406a9d7258444b666d8f942b16773/solr/core/src/java/org/apache/solr/response/DocsStreamer.java#L107) [Lucene 10.6.1 constructor](https://github.com/apache/lucene/blob/releases/lucene/10.6.1/lucene/core/src/java/org/apache/lucene/util/SparseFixedBitSet.java#L64)

## Verification evidence and CI

Sonar passed. The Solr Core tests and precommit were awaiting maintainer approval. Author profiling is reported in GitHub. The review ran no builds or tests.

- SonarCloud reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/runs/149411954468)
- SonarCloud Code Analysis reported `SUCCESS`. [GitHub check](https://sonarcloud.io/dashboard?id=apache_solr&pullRequest=5483)
- Validate Changelog reported `action_required`. [GitHub check](https://github.com/apache/solr/actions/runs/48618714950)
- Solr Core Tests reported `action_required`. [GitHub check](https://github.com/apache/solr/actions/runs/48618715008)
- Gradle Precommit reported `action_required`. [GitHub check](https://github.com/apache/solr/actions/runs/48618715193)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48618714392)

[Captured GitHub metadata](evidence/PR-5483/metadata.json) · [Diff](evidence/PR-5483/diff.patch) · [Inline discussion](evidence/PR-5483/inline-comments.json) · [Workflow runs](evidence/PR-5483/workflow-runs.json)

## Description and disposition

Needs work. One actionable finding.
