# [PR 5540](https://github.com/apache/solr/pull/5540) · Improve documentation and help text for update log "remaining" metrics

**No actionable finding · Independent approval arrived during review**

`logs.size()` and `getTotalLogsSize()` read the deque of older transaction logs. The latter sums its members under synchronization. The current writer has a separate accessor. The new descriptions correctly avoid treating the deque as outstanding replay work.

[UpdateLog.java, line 655](https://github.com/apache/solr/blob/1ecf1d0469b6dba9e25ffad0bc5ed7d51a310634/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L655) · [SOLR-18770](https://issues.apache.org/jira/browse/SOLR-18770) · [Captured diff](evidence/PR-5540/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 3 changed files |
| Head | `1ecf1d0469b6dba9e25ffad0bc5ed7d51a310634` |
| Base reported by GitHub | `9bc9b0b167a336a5090169ea623ef63502762c6c` |
| Merge base | `9bc9b0b167a336a5090169ea623ef63502762c6c` |

## Architecture

The code keeps instrument names and units intact. The documentation adds the Prometheus bytes suffix to the size gauge, consistent with its existing `OtelUnit.BYTES` registration.

## Maintenance and reuse

The two help strings and reference rows now describe the same measurements. The patch changes no retention or replay logic and needs no new fixture.

## Verification and description

I did not scrape a running exporter or verify custom naming configurations. [epugh approved](https://github.com/apache/solr/pull/5540#pullrequestreview-6419496609) after initial selection. The review snapshot was refreshed.

[GitHub checks](evidence/PR-5540/checks.txt) at capture showed 2 successful. [5 workflows](evidence/PR-5540/workflow-runs.json) required maintainer action. The visible successes do not establish a passing build. [Snapshot](evidence/PR-5540/summary.txt) · [Conversation and reviews](evidence/PR-5540/metadata.json) · [Inline discussion](evidence/PR-5540/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.
