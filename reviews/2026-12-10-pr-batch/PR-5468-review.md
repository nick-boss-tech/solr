# PR 5468 review

SOLR-18667: stop double-decoding managed resource paths. [Apache Solr PR](https://github.com/apache/solr/pull/5468)

| Reviewed revision | Value |
| --- | --- |
| Author | `iprithv` |
| State | OPEN |
| Head | [`f605746d9537ce2fccb531b90de42e371c81931f`](https://github.com/apache/solr/commit/f605746d9537ce2fccb531b90de42e371c81931f) |
| Base snapshot | `main` at `3c3a73ca5ca27682069caa66979edac76322432c` |
| Merge base | `3c3a73ca5ca27682069caa66979edac76322432c` |
| Scope | 6 files, 254 additions, 10 deletions |

## Code assessment

- **Correctness.** The managed resource resolver uses the raw HTTP URI when it matches the servlet path and keeps embedded requests on the one-decode path. The plus behavior preserves compatibility with clients that form-encode spaces.
- **Architecture.** The resolver is shared by endpoint lookup, creation and listing. It uses the existing request context to obtain the raw URI.
- **Maintenance and reuse.** The added tests cover escaped plus, space and Unicode, an embedded lookup, and an HTTP stopword round trip. Review discussion already reconciled the alias/core prefix case and the compatibility choice.

## Verification evidence and CI

Precommit and the handler, search and other groups passed. The cloud log lists RecoveryAfterSoftCommitTest.test as the failure, outside the changed managed resource path. [Source](https://github.com/apache/solr/actions/runs/48321388748/job/148566330786) The review ran no builds or tests.

- Run Solr Core Tests (cloud) reported `FAILURE`. [GitHub check](https://github.com/apache/solr/actions/runs/48321388748/job/148566330786)
- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48321388980/job/148566335434)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48321388717/job/148566338653)
- Run Solr Core Tests (search) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48321388748/job/148566330858)
- Run Solr Core Tests (handler) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48321388748/job/148566330667)
- Run Solr Core Tests (other) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48321388748/job/148566330250)
- SonarCloud reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/runs/148365312827)
- SonarCloud Code Analysis reported `SUCCESS`. [GitHub check](https://sonarcloud.io/dashboard?id=apache_solr&pullRequest=5468)

[Captured GitHub metadata](evidence/PR-5468/metadata.json) · [Diff](evidence/PR-5468/diff.patch) · [Inline discussion](evidence/PR-5468/inline-comments.json) · [Workflow runs](evidence/PR-5468/workflow-runs.json)

## Description and disposition

No additional actionable findings in the reviewed scope.
