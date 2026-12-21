# [PR 5544](https://github.com/apache/solr/pull/5544) · Return v2 API dates as ISO-8601 strings

**Needs work · Medium severity v1 response regression**

A polling toggle can leave a scheduled date and the disabled marker under the same v1 key. Read the flag once when constructing the follower details.

[ReplicationHandler.java L1014](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/core/src/java/org/apache/solr/handler/ReplicationHandler.java#L1014) · [Diff](evidence/PR-5544/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 11 files |
| Head | [`3d46f5fb68e8b42b10f37a5884b3363cc7a4d558`](https://github.com/apache/solr/commit/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558) |
| GitHub base and verified merge base | `9f8635aa711fb8757bcf11a9311dd5cce3fe8052` |
| Upstream main inspected | `b72611dff06fa3de2b1b6b38016ff3fc511626ac` |

## Code assessment

**Medium · A concurrent disable can duplicate `nextExecutionAt`.** Consider a follower with a poll interval that has [already run a scheduled poll](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/core/src/java/org/apache/solr/handler/ReplicationHandler.java#L1310-L1330). A v1 `command=details` request enters [the shared details path](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/core/src/java/org/apache/solr/handler/ReplicationHandler.java#L347-L366). The first read sees polling enabled and [captures the scheduled date](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/core/src/java/org/apache/solr/handler/ReplicationHandler.java#L1014-L1016). An operator disables polling through [setPollingEnabled](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/core/src/java/org/apache/solr/handler/ReplicationHandler.java#L777-L799) before [the second read](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/core/src/java/org/apache/solr/handler/ReplicationHandler.java#L1020). The flag is atomic, but the two reads can disagree.

[V1 conversion](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/core/src/java/org/apache/solr/handler/api/V2ApiUtils.java#L157-L176) stringifies the Boolean and retains the Date. [The new adapter](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/core/src/java/org/apache/solr/handler/ReplicationHandler.java#L1117-L1131) sees `"true"`, adds `nextExecutionAt = "Polling disabled"` before the first non-prefix field and then copies the existing `nextExecutionAt` date. [SimpleOrderedMap.add](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/solrj/src/java/org/apache/solr/common/util/SimpleOrderedMap.java#L105-L116) appends both entries with uniqueness checks off and can assert when they are enabled. A v1 reader can therefore receive contradictory values for one key. V2 can also send a date alongside a disabled flag despite the new omission contract.

The [base](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/handler/ReplicationHandler.java#L1007-L1016) could already report inconsistent fields, but it assigned one field and had no second insertion step. The new duplicate is the regression. The overlap window is small and no incident or measured frequency is known. Reusing one local Boolean for both decisions gives a consistent snapshot without locking the entire handler. It does not freeze scheduling or delay the operator's change.

## Architecture, maintenance and reuse

The [mapper serializer](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/core/src/java/org/apache/solr/jersey/SolrJacksonMapper.java#L113-L130) matches the schema expected by the Kotlin environment reader. [IndexFetcher](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/core/src/java/org/apache/solr/handler/IndexFetcher.java#L979-L1004) records the same millisecond value in the history and failure entries, supporting [numeric matching and sorting](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/webapp/web/js/angular/controllers/replication.js#L121-L153) in the classic UI. V1 still needs its historical text and marker. Preserving the marker position makes the adapter sensitive to field order. The existing order check has value.

[PR 5541](PR-5541-review.md) contains the same mapper and test. Combining the two reviewed heads produces a Git conflict in the upgrade note. Keep the replication-specific paragraph. The separate drift in main initializes a leader configuration map and merges cleanly with this head.

## Verification, CI and description

The [mapper test](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/core/src/test/org/apache/solr/jersey/SolrJacksonMapperTest.java#L88-L100) checks literal JSON and a round trip. [Polling tests](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/core/src/test/org/apache/solr/handler/admin/api/SetReplicationPollingAPITest.java#L122-L144) cover steady states and marker order. The [replication history test](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/core/src/test/org/apache/solr/handler/TestReplicationHandler.java#L330-L339) exercises the client but a decoded Date alone cannot distinguish milliseconds from an ISO string. A deterministic check would switch the flag between the two reads after a schedule exists and count v1 key occurrences. The description's steady-state examples are consistent. Its unconditional claim about unchanged v1 output misses the race. This is a source finding without a runtime reproduction.

[GitHub checks](evidence/PR-5544/checks.txt) at capture showed 11 passes and 1 skipped check. [Workflow runs](evidence/PR-5544/workflow-runs.json) · [PR and reviews](evidence/PR-5544/metadata.json) · [Inline discussion](evidence/PR-5544/inline-comments.json) · [Snapshot](evidence/PR-5544/summary.txt)

GitHub shows this PR as open for review with the human-review box unchecked. This source review does not supply that confirmation.

## Disposition

**Proposed inline comment at [ReplicationHandler.java L1014](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/core/src/java/org/apache/solr/handler/ReplicationHandler.java#L1014) · Unposted**

> Could both fields use a single read of `isPollingDisabled()`, since disabling polling between the reads can leave a scheduled date in the response and make `toV1FollowerDetails` add a second `nextExecutionAt` with “Polling disabled”?

Source review only. No Solr compilation, formatting or tests ran on Windows. No source changes or upstream actions were made.
