# [PR 5530](https://github.com/apache/solr/pull/5530) · Stop blank-line drift in the generated CLI pages

**No actionable finding**

`checkCliDocsUpToDate` normalizes both generated and committed content. Removing the collapse of internal blank-line runs exposes the extra line after the title. Line ending handling, trailing whitespace removal and outer trim remain.

[build.gradle, line 675](https://github.com/apache/solr/blob/a5b1fe190ccabb46d45b78c99337dfefd0f14385/solr/solr-ref-guide/build.gradle#L675) · [SOLR-18561](https://issues.apache.org/jira/browse/SOLR-18561) · [Captured diff](evidence/PR-5530/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 43 changed files |
| Head | `a5b1fe190ccabb46d45b78c99337dfefd0f14385` |
| Base reported by GitHub | `5ba0785b606f02e552604c069c76b8de327e175a` |
| Merge base | `5ba0785b606f02e552604c069c76b8de327e175a` |

## Architecture

The stricter comparison sits in the existing documentation check. The generator does not need to change. Cosmetic output changes on a future picocli upgrade will require regeneration, a reasonable tradeoff for reproducible pages.

## Maintenance and reuse

The 42 generated page edits remove one blank line apiece. Main already carries those removals. The remaining page differences against main are separate start and restart port-help corrections. This PR's merge-base diff does not revert them.

## Verification and description

The author describes a before/after generation check. I verified the shape of the committed diff and comparison call, without regenerating or rendering pages.

[GitHub checks](evidence/PR-5530/checks.txt) at capture showed 6 successful. [Snapshot](evidence/PR-5530/summary.txt) · [Conversation and reviews](evidence/PR-5530/metadata.json) · [Inline discussion](evidence/PR-5530/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.
