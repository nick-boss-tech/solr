# PR 5466 review

CLI: find Solr processes having a long command line on Linux. [Apache Solr PR](https://github.com/apache/solr/pull/5466)

| Reviewed revision | Value |
| --- | --- |
| Author | `dsmiley` |
| State | MERGED |
| Head | [`cf2b994aa0d99025f7d1580cb0b1e267f9caace3`](https://github.com/apache/solr/commit/cf2b994aa0d99025f7d1580cb0b1e267f9caace3) |
| Base snapshot | `main` at `b95d7aff75602ea6427eadd7dfba39bd4fcd29d7` |
| Merge base | `adaed2fe3cbb73e988c14b3f81da5f0b1cb7680c` |
| Scope | 4 files, 41 additions, 22 deletions |

## Code assessment

- **Correctness.** The Linux process scan reads the full NUL-delimited /proc command line, and a process that disappears before argument inspection can be skipped. The Windows process discovery path still reads the existing WMI result.
- **Architecture.** Process selection and creation stay in SolrProcessManager. The test policy grants reads to the CLI code needed by the Linux probe.
- **Maintenance and reuse.** The test extends the existing process manager fixture with a long argument.

## Verification evidence and CI

Gradle precommit and both CATS jobs passed. The failed search job lists TestThinCache failures, outside the changed CLI path. [Source](https://github.com/apache/solr/actions/runs/47975750062/job/147172693755) The review ran no builds or tests.

- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47975749983/job/147172694628)
- CATS (bash) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47975749989/job/147172619225)
- Run Solr Core Tests (cloud) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47975750062/job/147172693488)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47975750059/job/147172578477)
- Run Solr Core Tests (search) reported `FAILURE`. [GitHub check](https://github.com/apache/solr/actions/runs/47975750062/job/147172693755)
- CATS (cmd.exe) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47975749989/job/147172619524)
- Run Solr Core Tests (handler) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47975750062/job/147172693859)
- Run Solr Core Tests (other) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/47975750062/job/147172693779)
- SonarCloud reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/runs/147528725518)
- SonarCloud Code Analysis reported `SUCCESS`. [GitHub check](https://sonarcloud.io/dashboard?id=apache_solr&pullRequest=5466)
- PR Triage (LLM) reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/47984818945)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/47975746203)

[Captured GitHub metadata](evidence/PR-5466/metadata.json) · [Diff](evidence/PR-5466/diff.patch) · [Inline discussion](evidence/PR-5466/inline-comments.json) · [Workflow runs](evidence/PR-5466/workflow-runs.json)

## Description and disposition

No additional actionable findings in the reviewed scope.
