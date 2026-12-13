# PR 5479 review

SOLR-18743: Expose maxDocValuesOverlays in indexConfig. [Apache Solr PR](https://github.com/apache/solr/pull/5479)

| Reviewed revision | Value |
| --- | --- |
| Author | `squallsama` |
| State | OPEN |
| Head | [`bc6527da698e79e15e401e3ea3c10579acd0356b`](https://github.com/apache/solr/commit/bc6527da698e79e15e401e3ea3c10579acd0356b) |
| Base snapshot | `main` at `966af5603f68452a6eeb7121993f9d8271bfa1a8` |
| Merge base | `966af5603f68452a6eeb7121993f9d8271bfa1a8` |
| Scope | 9 files, 233 additions, 0 deletions |

## Code assessment

- **Correctness.** The setting flows from indexConfig to Lucene IndexWriterConfig and validates negative values. Omitted configuration uses Lucene’s default.
- **Architecture.** The change uses the standard indexConfig parser, map export and writer construction path.
- **Maintenance and reuse.** Configuration tests check defaults and overrides, and an index test covers overlay creation and materialization after a merge.

## Verification evidence and CI

Precommit and all applicable reported tests passed. The review ran no builds or tests.

- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48477335203/job/149213831914)
- Run Misc Tests reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48477335237/job/149213841995)
- Run Solr Core Tests (cloud) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48477335273/job/149213812300)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48477335058/job/149213853795)
- Run Solr Core Tests (search) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48477335273/job/149213812086)
- Run Solr Core Tests (handler) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48477335273/job/149213811585)
- Run Solr Core Tests (other) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48477335273/job/149213812246)
- SonarCloud reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/runs/148917192878)
- SonarCloud Code Analysis reported `SUCCESS`. [GitHub check](https://sonarcloud.io/dashboard?id=apache_solr&pullRequest=5479)
- PR Triage (LLM) reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48477492297)
- PR Triage (LLM) reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48477336417)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48477334545)

[Captured GitHub metadata](evidence/PR-5479/metadata.json) · [Diff](evidence/PR-5479/diff.patch) · [Inline discussion](evidence/PR-5479/inline-comments.json) · [Workflow runs](evidence/PR-5479/workflow-runs.json)

## Description and disposition

No additional actionable findings in the reviewed scope.
