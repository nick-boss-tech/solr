# PR 5469 review

SOLR-18652: start -e honours SOLR_HOME and --solr-home. [Apache Solr PR](https://github.com/apache/solr/pull/5469)

| Reviewed revision | Value |
| --- | --- |
| Author | `iprithv` |
| State | OPEN |
| Head | [`886ae08544f4d39801f34dafc24bae7d903fb778`](https://github.com/apache/solr/commit/886ae08544f4d39801f34dafc24bae7d903fb778) |
| Base snapshot | `main` at `3c3a73ca5ca27682069caa66979edac76322432c` |
| Merge base | `3c3a73ca5ca27682069caa66979edac76322432c` |
| Scope | 5 files, 101 additions, 5 deletions |

## Code assessment

- **Correctness.** The shell entry points now forward the configured Solr home and the Java fallback reads the canonical property. The cmd.exe forwarding breaks when the value contains spaces.
- **Architecture.** The shell should preserve the argument boundary until RunExampleTool parses the option. No separate example directory configuration is needed.
- **Maintenance and reuse.** The test extends the existing Java example suite, but bypasses the changed launchers.

## Finding

### P2 · Preserve spaces in the Windows Solr home argument

Both the explicit --solr-home branch and the SOLR_HOME fallback drop the argument quotes before adding the value to PASS_TO_RUN_EXAMPLE. The Java invocation expands that variable into separate arguments, so an ordinary path such as C:\Solr Data\example is split before RunExampleTool can use it. The new tests call initDirs directly and miss both cmd.exe forwarding paths. [Reviewed code](https://github.com/apache/solr/blob/886ae08544f4d39801f34dafc24bae7d903fb778/solr/bin/solr.cmd#L521) [Current diff](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5469&path=solr%2Fbin%2Fsolr.cmd&line=521&side=right) [Environment fallback](https://github.com/apache/solr/blob/886ae08544f4d39801f34dafc24bae7d903fb778/solr/bin/solr.cmd#L799) [Windows CATS job](https://github.com/apache/solr/actions/runs/48150118418/job/147797577935)

## Verification evidence and CI

All reported jobs passed, including the Windows CATS job. No Windows CATS case in the patch covers a spaced example home. The review ran no builds or tests.

- Build and test Docker image (full) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48150118624/job/147797596078)
- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48150118406/job/147797562324)
- CATS (bash) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48150118418/job/147797579656)
- Run Solr Core Tests (cloud) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48150118419/job/147797578477)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48150118499/job/147797562029)
- Build and test Docker image (slim) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48150118624/job/147797595653)
- CATS (cmd.exe) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48150118418/job/147797579989)
- Run Solr Core Tests (search) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48150118419/job/147797578509)
- Run Solr Core Tests (handler) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48150118419/job/147797578483)
- Run Solr Core Tests (other) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48150118419/job/147797577935)
- SonarCloud reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/runs/147775593628)
- SonarCloud Code Analysis reported `SUCCESS`. [GitHub check](https://sonarcloud.io/dashboard?id=apache_solr&pullRequest=5469)
- PR Triage (LLM) reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48150117834)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48150114949)

[Captured GitHub metadata](evidence/PR-5469/metadata.json) · [Diff](evidence/PR-5469/diff.patch) · [Inline discussion](evidence/PR-5469/inline-comments.json) · [Workflow runs](evidence/PR-5469/workflow-runs.json)

## Description and disposition

Needs work. One actionable finding.
