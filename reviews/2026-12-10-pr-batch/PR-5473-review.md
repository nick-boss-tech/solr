# PR 5473 review

SOLR-18696: Reject Schema API values that XML cannot store. [Apache Solr PR](https://github.com/apache/solr/pull/5473)

| Reviewed revision | Value |
| --- | --- |
| Author | `sigram` |
| State | OPEN |
| Head | [`d0c294282fc910025edee33010f8415c7d876ada`](https://github.com/apache/solr/commit/d0c294282fc910025edee33010f8415c7d876ada) |
| Base snapshot | `main` at `430afbfc3754a7e8507c9b923dda6239183a0e00` |
| Merge base | `430afbfc3754a7e8507c9b923dda6239183a0e00` |
| Scope | 11 files, 802 additions, 33 deletions |

## Code assessment

- **Correctness.** The serialization path rejects unstoreable XML 1.0 characters before replacing the schema and preserves whitespace with character references. The cloud and standalone paths serialize before they write.
- **Architecture.** Persistence and schema output share the writer. Metadata size validation still occurs before storage, after serialization has produced a contextual error for invalid values.
- **Maintenance and reuse.** The patch uses the existing schema API and metadata suites and adds focused writer and persistence fixtures. The existing review already covers the specification references and docs length.

## Verification evidence and CI

Precommit and the four core groups passed. The new tests cover invalid values, whitespace round trips and rejecting a whole batch. The review ran no builds or tests.

- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48367168358/job/148529156921)
- Run Solr Core Tests (cloud) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48367168131/job/148529156522)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48367167978/job/148529155554)
- Run Solr Core Tests (search) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48367168131/job/148529156802)
- Run Solr Core Tests (handler) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48367168131/job/148529156623)
- Run Solr Core Tests (other) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48367168131/job/148529156041)
- SonarCloud reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/runs/148530054933)
- SonarCloud Code Analysis reported `SUCCESS`. [GitHub check](https://sonarcloud.io/dashboard?id=apache_solr&pullRequest=5473)
- PR Triage (LLM) reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48368350145)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48367167623)

[Captured GitHub metadata](evidence/PR-5473/metadata.json) · [Diff](evidence/PR-5473/diff.patch) · [Inline discussion](evidence/PR-5473/inline-comments.json) · [Workflow runs](evidence/PR-5473/workflow-runs.json)

## Description and disposition

No additional actionable findings in the reviewed scope.
