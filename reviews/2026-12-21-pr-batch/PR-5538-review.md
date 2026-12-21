# [PR 5538](https://github.com/apache/solr/pull/5538) · count only successfully indexed files in solr post

**No actionable defect in file mode**

Both CLI entry points call `postDocuments`. A rejected file now contributes zero to the success count and forces a failing exit even with `--skip-commit`. The two failing CI jobs point elsewhere.

[PostTool.java L772–776](https://github.com/apache/solr/blob/37fd19934e248b22c6effe8c41cdc177e80fc777/solr/core/src/java/org/apache/solr/cli/PostTool.java#L772-L776) · [SOLR-18653](https://issues.apache.org/jira/browse/SOLR-18653) · [Earlier assessment](../2026-12-18-pr-batch/PR-5538-review.md) · [Diff](evidence/PR-5538/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 5 files |
| Head | [`37fd19934e248b22c6effe8c41cdc177e80fc777`](https://github.com/apache/solr/commit/37fd19934e248b22c6effe8c41cdc177e80fc777) |
| GitHub base and verified merge base | `9bc9b0b167a336a5090169ea623ef63502762c6c` |
| Upstream main inspected | `b72611dff06fa3de2b1b6b38016ff3fc511626ac` |

## Code assessment

[The Commons CLI entry](https://github.com/apache/solr/blob/37fd19934e248b22c6effe8c41cdc177e80fc777/solr/core/src/java/org/apache/solr/cli/PostTool.java#L513) and [the picocli entry](https://github.com/apache/solr/blob/37fd19934e248b22c6effe8c41cdc177e80fc777/solr/core/src/java/org/apache/solr/cli/PostTool.java#L1592-L1609) converge at [postDocuments](https://github.com/apache/solr/blob/37fd19934e248b22c6effe8c41cdc177e80fc777/solr/core/src/java/org/apache/solr/cli/PostTool.java#L517-L543). Direct files, directory traversal and globs share the same loop. Previously it incremented after every attempt. Now [postFile](https://github.com/apache/solr/blob/37fd19934e248b22c6effe8c41cdc177e80fc777/solr/core/src/java/org/apache/solr/cli/PostTool.java#L1107-L1135) returns the result and the [HTTP path](https://github.com/apache/solr/blob/37fd19934e248b22c6effe8c41cdc177e80fc777/solr/core/src/java/org/apache/solr/cli/PostTool.java#L1220-L1254) retains write, response and authorization failures. The failed count resets once per command and survives directory recursion. The default commit or optimize can still run and throw first. The skip-commit case no longer depends on it.

The unit of success is a file submission. A lost response can leave the stored outcome unknown, and a file can contain multiple documents. Dry run retains its conditional wording. A filtered file that was never submitted, raw arguments, stdin and web crawling are separate cases. The issue concerns attempted file posts.

## Architecture, maintenance and reuse

The existing counter and HTTP result suffice. The public method changes from void to boolean, which could affect an external precompiled caller or subclass. The source search found no in-tree override or binary compatibility promise for this CLI implementation. The [variable naming thread](https://github.com/apache/solr/pull/5538#discussion_r4984462283) already covers readability.

## Verification, CI and description

[PostToolTest](https://github.com/apache/solr/blob/37fd19934e248b22c6effe8c41cdc177e80fc777/solr/core/src/test/org/apache/solr/cli/PostToolTest.java#L118-L159) isolates the count and exit code. The [packaging test](https://github.com/apache/solr/blob/37fd19934e248b22c6effe8c41cdc177e80fc777/solr/packaging/src/test/org/apache/solr/shell/PostTest.java#L64-L73) checks both the process and the printed zero. A mixed accepted and rejected batch would further pin aggregation. The PR description fits that scope.

The [cloud job](https://github.com/apache/solr/actions/runs/50385405309/job/155529860832) reports a suite thread leak in `ZkControllerTest`. The [Windows CATS job](https://github.com/apache/solr/actions/runs/50385405481/job/155529864961) lists `SslTest` failures including a keystore alias already present. Neither log identifies a posting failure. The overall CI result remains red.

[GitHub checks](evidence/PR-5538/checks.txt) at capture showed 11 passes, 2 failures and 1 skipped check. [Workflow runs](evidence/PR-5538/workflow-runs.json) · [PR and reviews](evidence/PR-5538/metadata.json) · [Inline discussion](evidence/PR-5538/inline-comments.json) · [Snapshot](evidence/PR-5538/summary.txt)

## Disposition

No new upstream comment recommended.

Source review only. No Solr compilation, formatting or tests ran on Windows. No source changes or upstream actions were made.
