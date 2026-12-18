# [PR 5538](https://github.com/apache/solr/pull/5538) · count only successfully indexed files in solr post

**No actionable finding for file mode**

`postFile` now returns the posting result. Only successful attempts increment the count, while failed attempts accumulate across directories and globs. After execution the CLI raises failure even with `--skip-commit`. Dry runs retain the separate would-be-indexed message.

[PostTool.java, line 772](https://github.com/apache/solr/blob/37fd19934e248b22c6effe8c41cdc177e80fc777/solr/core/src/java/org/apache/solr/cli/PostTool.java#L772) · [SOLR-18653](https://issues.apache.org/jira/browse/SOLR-18653) · [Captured diff](evidence/PR-5538/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 5 changed files |
| Head | `37fd19934e248b22c6effe8c41cdc177e80fc777` |
| Base reported by GitHub | `9bc9b0b167a336a5090169ea623ef63502762c6c` |
| Merge base | `9bc9b0b167a336a5090169ea623ef63502762c6c` |

## Architecture

The change propagates the existing HTTP success signal, including authentication and I/O failures. A lost response can leave the server outcome unknown. This counts successful file submissions and cannot guarantee durable document counts. Argument and standard-input modes are separate paths.

## Maintenance and reuse

The existing PostTool and packaging fixtures cover a missing collection, zero indexed files and process failure. A mixed batch would be a useful additional check. No in-tree override of the old void method surfaced. External binary callers of the CLI implementation were not assessed.

## Verification and description

The description matches the failure path examined. The shell check is a stronger assertion than a generic nonzero exit because it also inspects the count. No end-to-end request was made here.

[GitHub checks](evidence/PR-5538/checks.txt) at capture showed 2 successful. [5 workflows](evidence/PR-5538/workflow-runs.json) required maintainer action. The visible successes do not establish a passing build. [Snapshot](evidence/PR-5538/summary.txt) · [Conversation and reviews](evidence/PR-5538/metadata.json) · [Inline discussion](evidence/PR-5538/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.
