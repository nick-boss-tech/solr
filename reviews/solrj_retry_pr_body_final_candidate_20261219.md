# Cloud split-update PR draft

Working draft for [candidate 54714b9e3914bf52c880d418086fab3059fa14e3](https://github.com/nick-boss-tech/solr/commit/54714b9e3914bf52c880d418086fab3059fa14e3) against [Apache base 9bc9b0b167a336a5090169ea623ef63502762c6c](https://github.com/apache/solr/commit/9bc9b0b167a336a5090169ea623ef63502762c6c). This head is still a candidate. Confirm the Jira key and final diff before submission. The issue and verification tracker is [here](https://github.com/nick-boss-tech/solr/blob/code-review/reviews/solrj_cloud_issue_tracker_20261220.md).

**Human review and understanding of all changes have not been confirmed.** Open only as a GitHub draft after Nick approves opening the PR. Refresh this body from the selected head and the completed Linux receipts first.

Proposed title

`SolrJ: prevent replay of partially applied Cloud updates`

---

🤖 **AI-assisted draft. Human review and understanding of all changes have not been confirmed.**

## Description

A distributed update can reach one shard and fail on another. Retrying the whole request can repeat the first shard's update. In a paired fixture with atomic increments, the original client returned success with one shard incremented twice and the other once. The fixture injects a route failure and does not establish production frequency.

For direct updates split across multiple shard routes, this candidate blocks replay of the original request when any route succeeded or may have taken effect. If all relevant attempts are known unsent, the existing bounded whole-request retry can still proceed. A failure in a later commit or delete-by-query phase also cannot replay completed routed writes.

The cache changes refresh routes after an observed collection replacement and use freshly fetched routes even if a recreated collection reuses its state version. After an update response, a failed state refresh preserves that response and conditionally removes the old cached entry.

## Issue status and decisions

| Issue | Status |
| --- | --- |
| Split-update replay | Guard implemented. Final-head verification and mutation are pending. A first-route 503 can cause failure even when no shard is known to have succeeded. |
| Recreated collections | Candidate refresh changes are implemented. The earlier r8 comparison passed its focused tests. Integrated verification is pending. |
| Read after a successful update | A failed refresh may leave the next read dependent on an unavailable provider. The paired candidate result is pending. |
| Stale-route streaming failure | Investigation and r16 evidence are outstanding. |
| HTTP/2 dropped connection | Delivery can remain unknown. [PR 5543](https://github.com/apache/solr/pull/5543) provides a reproducer. A general retry policy and exactly-once delivery remain separate work. |
| Other update paths | Single-route and general updates can still retry after 503 or qualifying communication errors; a partially applied batch could repeat an effect. An iterator-backed request's body can be consumed before a retry. These risks are pre-existing; the duplicate is source-derived and the iterator result is serialization-only. End-to-end proof and scope decisions are pending. [Retry path review](https://github.com/nick-boss-tech/solr/blob/code-review/reviews/solrj_cloud_other_retry_paths_20261220.md). |

Callers need to reconcile possible partial effects before resubmitting an update. The interaction with outage fallback also needs review.

## Related work

[PR 4829](https://github.com/apache/solr/pull/4829) by Chan Chan addresses transport failure classification. Its overlap with the Cloud retry decision needs coordinated review. [PR 5484](https://github.com/apache/solr/pull/5484) proposes using last known cluster state during a failed refresh. [PR 5098](https://github.com/apache/solr/pull/5098) changed the recovery test's routing, and [PR 5543](https://github.com/apache/solr/pull/5543) adds a dropped-connection reproducer. The [issue tracker](https://github.com/nick-boss-tech/solr/blob/code-review/reviews/solrj_cloud_issue_tracker_20261220.md) records their status, evidence and remaining work.

<details>
<summary>Verification and evidence</summary>

- Proposed candidate `54714b9e3914bf52c880d418086fab3059fa14e3` has not completed its required Linux verification.
- On a historical control, the mixed read fixture recorded two update sends and two increments, followed by a successful read, for both providers at two seeds. It injects a version hint and lookup failure. [Logs](https://github.com/nick-boss-tech/solr/tree/589e919da280739e432e56591302d1d56cc97044/r17r18-20261219/r18)
- The prior r17 and r18 candidate core runs stopped at an unused-resource compiler warning. The warning was repaired in the candidate. [Recovery report](https://github.com/nick-boss-tech/solr/blob/e4333287909542ded66bbb784272f276ad9c3a4b/records/report/solrj-cloud-recovery-linux-r17-20261219.json) and [read report](https://github.com/nick-boss-tech/solr/blob/e4333287909542ded66bbb784272f276ad9c3a4b/records/report/solrj-cloud-reads-linux-r18-20261219.json)
- [Recovery](https://github.com/nick-boss-tech/solr/blob/e4333287909542ded66bbb784272f276ad9c3a4b/records/gate/solrj-cloud-recovery-linux-r17b-20261219.json), [read compatibility](https://github.com/nick-boss-tech/solr/blob/e4333287909542ded66bbb784272f276ad9c3a4b/records/gate/solrj-cloud-reads-linux-r18b-20261219.json), [throughput](https://github.com/nick-boss-tech/solr/blob/e4333287909542ded66bbb784272f276ad9c3a4b/records/gate/solrj-cloud-performance-linux-r19-20261219.json) and [disconnect](https://github.com/nick-boss-tech/solr/blob/e4333287909542ded66bbb784272f276ad9c3a4b/records/gate/solrj-cloud-disconnect-linux-r20-20261219.json) gates were claimed at the recorded board snapshot. No receipts were present.
- Repeat the guard-removal mutation and full repository verification on the selected production head. Earlier results and their limits are in the tracker.

</details>

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.

*AI assistance was used for research, implementation and drafting. Nick Shanin directed the work and takes responsibility for this contribution.*
