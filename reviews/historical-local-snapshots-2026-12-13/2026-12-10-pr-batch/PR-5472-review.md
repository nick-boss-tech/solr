# PR 5472 review

SOLR-18737: Remove obsolete warning logs when parameter 'unmap' is set in MMapDirectoryFactory. [Apache Solr PR](https://github.com/apache/solr/pull/5472)

| Reviewed revision | Value |
| --- | --- |
| Author | `psalagnac` |
| State | OPEN |
| Head | [`69f5a6e04953252e31c5005c7b3b6bcf50c090e0`](https://github.com/apache/solr/commit/69f5a6e04953252e31c5005c7b3b6bcf50c090e0) |
| Base snapshot | `main` at `430afbfc3754a7e8507c9b923dda6239183a0e00` |
| Merge base | `430afbfc3754a7e8507c9b923dda6239183a0e00` |
| Scope | 1 files, 2 additions, 10 deletions |

## Code assessment

- **Correctness.** The removed warnings pointed at an obsolete unmapping control. The supported mmap factory arguments keep their existing behavior.
- **Architecture.** This is a local cleanup in MMapDirectoryFactory initialization.
- **Maintenance and reuse.** The change removes an unused logger and avoids new code or configuration. The changelog choice is already covered in the review discussion.

## Verification evidence and CI

Precommit and the four core groups passed. The review ran no builds or tests.

- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48558487455/job/149194081479)
- Run Solr Core Tests (cloud) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48558487616/job/149194082522)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48558487554/job/149194081873)
- Run Solr Core Tests (search) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48558487616/job/149194081790)
- Run Solr Core Tests (handler) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48558487616/job/149194082611)
- Run Solr Core Tests (other) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48558487616/job/149194082324)
- SonarCloud reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/runs/149195064308)
- SonarCloud Code Analysis reported `SUCCESS`. [GitHub check](https://sonarcloud.io/dashboard?id=apache_solr&pullRequest=5472)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48558478233)

[Captured GitHub metadata](evidence/PR-5472/metadata.json) · [Diff](evidence/PR-5472/diff.patch) · [Inline discussion](evidence/PR-5472/inline-comments.json) · [Workflow runs](evidence/PR-5472/workflow-runs.json)

## Description and disposition

No additional actionable findings in the reviewed scope.
