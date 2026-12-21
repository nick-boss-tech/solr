# [PR 5540](https://github.com/apache/solr/pull/5540) · Improve documentation and help text for update log "remaining" metrics

**No actionable finding**

The revised help text and reference guide accurately describe retained transaction logs. The exported byte unit is reflected in the documented metric name.

[UpdateLog.java L648–655](https://github.com/apache/solr/blob/1ecf1d0469b6dba9e25ffad0bc5ed7d51a310634/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L648-L655) · [SOLR-18770](https://issues.apache.org/jira/browse/SOLR-18770) · [Earlier assessment](../2026-12-18-pr-batch/PR-5540-review.md) · [Diff](evidence/PR-5540/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 3 files |
| Head | [`1ecf1d0469b6dba9e25ffad0bc5ed7d51a310634`](https://github.com/apache/solr/commit/1ecf1d0469b6dba9e25ffad0bc5ed7d51a310634) |
| GitHub base and verified merge base | `9bc9b0b167a336a5090169ea623ef63502762c6c` |
| Upstream main inspected | `b72611dff06fa3de2b1b6b38016ff3fc511626ac` |

## Code assessment

The count reads `logs.size()`. [getTotalLogsSize](https://github.com/apache/solr/blob/1ecf1d0469b6dba9e25ffad0bc5ed7d51a310634/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L310-L329) traverses the same deque under synchronization. The active log has a separate accessor. Startup can add old logs, and [retention](https://github.com/apache/solr/blob/1ecf1d0469b6dba9e25ffad0bc5ed7d51a310634/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L742-L770) and [commit rotation](https://github.com/apache/solr/blob/1ecf1d0469b6dba9e25ffad0bc5ed7d51a310634/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L1094-L1101) determine deque membership. These gauges cannot tell an operator how many logs still need replay.

## Architecture, maintenance and reuse

Only the descriptions, [reference rows](https://github.com/apache/solr/blob/1ecf1d0469b6dba9e25ffad0bc5ed7d51a310634/solr/solr-ref-guide/modules/deployment-guide/pages/performance-statistics-reference.adoc#L150-L155) and changelog change. The OTEL instrument names and `OtelUnit.BYTES` registration stay intact. The Prometheus suffix correction matches the export reported on the ticket. There is no reason to change retention code or add a fixture for a wording change.

## Verification, CI and description

The PR description correctly separates the documentation correction from the metric implementation. I checked the registration and storage path without scraping a live exporter or evaluating custom exporter naming. [Existing approval](https://github.com/apache/solr/pull/5540#pullrequestreview-6419496609) is independent of this assessment.

[GitHub checks](evidence/PR-5540/checks.txt) at capture showed 10 passes. [Workflow runs](evidence/PR-5540/workflow-runs.json) · [PR and reviews](evidence/PR-5540/metadata.json) · [Inline discussion](evidence/PR-5540/inline-comments.json) · [Snapshot](evidence/PR-5540/summary.txt)

## Disposition

No new upstream comment recommended.

Source review only. No Solr compilation, formatting or tests ran on Windows. No source changes or upstream actions were made.
