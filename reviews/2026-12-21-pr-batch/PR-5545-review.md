# [PR 5545](https://github.com/apache/solr/pull/5545) · Fix CoreReplicationAPITest file-fetch tests failing in nightly runs

**No actionable finding**

A fresh response per successful file fetch removes the fixture's duplicate key and preserves the nightly uniqueness check.

[CoreReplicationAPITest.java L80–86](https://github.com/apache/solr/blob/e129659e3d21b5f5f234d82d0ca5ec6fc59e4981/solr/core/src/test/org/apache/solr/handler/admin/api/CoreReplicationAPITest.java#L80-L86) · [Diff](evidence/PR-5545/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 1 file |
| Head | [`e129659e3d21b5f5f234d82d0ca5ec6fc59e4981`](https://github.com/apache/solr/commit/e129659e3d21b5f5f234d82d0ca5ec6fc59e4981) |
| GitHub base and verified merge base | `9f8635aa711fb8757bcf11a9311dd5cce3fe8052` |
| Upstream main inspected | `b72611dff06fa3de2b1b6b38016ff3fc511626ac` |

## Code assessment

[doFetchFile](https://github.com/apache/solr/blob/e129659e3d21b5f5f234d82d0ca5ec6fc59e4981/solr/core/src/java/org/apache/solr/handler/admin/api/ReplicationAPIBase.java#L142-L166) builds the selected stream, adds it to the response as `filestream` and returns it. The previous tests issued multiple valid fetches on one response. [SimpleOrderedMap](https://github.com/apache/solr/blob/e129659e3d21b5f5f234d82d0ca5ec6fc59e4981/solr/solrj/src/java/org/apache/solr/common/util/SimpleOrderedMap.java#L51-L59) defaults its [unique-key assertion](https://github.com/apache/solr/blob/e129659e3d21b5f5f234d82d0ca5ec6fc59e4981/solr/solrj/src/java/org/apache/solr/common/util/SimpleOrderedMap.java#L105-L115) to the nightly setting. Separate real requests have separate responses.

The helper now allocates a response per call. It retains the existing mock core and request, the stream types and the nested-path checks. The other direct calls exercise rejection during construction before the add. I found no remaining repeated successful fetch on the shared response.

## Architecture, maintenance and reuse

A local factory around the existing CoreReplicationAPIMock is proportionate. It keeps stream construction and path validation intact without weakening the shared assertion, clearing response state or adding another node fixture. The successful cases [select the same stream types](https://github.com/apache/solr/blob/e129659e3d21b5f5f234d82d0ca5ec6fc59e4981/solr/core/src/test/org/apache/solr/handler/admin/api/CoreReplicationAPITest.java#L210-L214) and [use the existing temporary tree](https://github.com/apache/solr/blob/e129659e3d21b5f5f234d82d0ca5ec6fc59e4981/solr/core/src/test/org/apache/solr/handler/admin/api/CoreReplicationAPITest.java#L328-L339). No production code changes.

## Verification, CI and description

The [reviewer's confirmation](https://github.com/apache/solr/pull/5545#pullrequestreview-6441802168) reports the two failures on main with nightly seed `9676DF277141DBD3`, passing nightly and ordinary runs on the patch and additional stream tests. This agrees with the description and the baseline observation in [PR 5544](https://github.com/apache/solr/pull/5544). These are reported results. The [merge readiness trigger](https://github.com/apache/solr/actions/runs/50819318740) requires action and is separate from the successful test checks.

[GitHub checks](evidence/PR-5545/checks.txt) at capture showed 10 passes. [Workflow runs](evidence/PR-5545/workflow-runs.json) · [PR and reviews](evidence/PR-5545/metadata.json) · [Inline discussion](evidence/PR-5545/inline-comments.json) · [Snapshot](evidence/PR-5545/summary.txt)

GitHub shows this PR as open for review with the human-review box unchecked. This source review does not supply that confirmation.

## Disposition

No new upstream comment recommended.

Source review only. No Solr compilation, formatting or tests ran on Windows. No source changes or upstream actions were made.
