# Review: PR 5478 — CLI replacement (focused review only)

Reviewed draft head `abe757df04f835152bd3292fb2f0b5e3d1d45df6`, base snapshot `59b8570c3c312de0ce55dc622813aacd4f0559de`. [Pull request](https://github.com/apache/solr/pull/5478).

## Finding: Windows include migration silently drops @set assignments

`migrateIncludeFile` calls `isComment` before parsing, and that function treats every line beginning with `@` as a comment. In Windows batch, `@set SOLR_HEAP=2g` is an ordinary assignment with command echo suppressed, and the legacy `solr.in.cmd` is executed as a batch script. Such a line is silently ignored, with no migration note, so the generated YAML lacks that setting and the migrated node can start with a different default. The tests cover `@echo off` and ordinary `set`, not `@set`. The shipped template uses plain `set`, so this affects customized include files, not an established universal failure. Parse the optional echo-suppression prefix for assignments and report unhandled commands; verify on Windows and compare the migrated setting with the old include behavior. This is source-traced and was not run.

## Scope, decision and evidence limits

This is **not a complete review** of the 783 changed files (39,818 additions and 49,885 deletions). I inspected the proposed architecture and compatibility inventory, the include migration parser, selected start argument construction and collection creation, and the CI workflow. I did not review every command, packaging path, platform implementation, generated page or migrated test. The PR is explicitly a draft with its human-review checkbox unchecked. A maintainer has already questioned replacing the in-progress Picocli approach; compatibility, rollout and the architectural choice belong to maintainers.

GitHub's diff endpoint returned HTTP 406 because the PR exceeds its 300-file limit. The full exact head was fetched locally and compared using Git; the evidence snapshot records metadata and changed-file inventory rather than claiming an API diff was captured. GitHub reported the CLI tests green on Ubuntu and Windows and both Docker builds green; macOS is not in the CLI CI matrix. Core cloud failed `RecoveryAfterSoftCommitTest.test` with a closed channel, while core search failed `TestTaskManagement` with an unreleased HTTP client; neither has been attributed to the CLI change or ruled out without a matched comparison. I did not run tests. The head was verified current. No public review was posted.

A separate security-sensitive question is held in private local research pending triage; this public record deliberately omits the details.
