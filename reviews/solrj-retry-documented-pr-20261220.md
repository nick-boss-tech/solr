# Integrated SolrJ retry proposal · 20 December 2026

[Full diff](https://github.com/nick-boss-tech/solr/compare/9f8635aa711fb8757bcf11a9311dd5cce3fe8052...437ee932228dc995f15226a6b6849baed4221eef) from `apache/solr:main` at `9f8635aa711fb8757bcf11a9311dd5cce3fe8052` to `nick-boss-tech/solr:solrj-acknowledged-response-submit` at `437ee932228dc995f15226a6b6849baed4221eef`. This draft describes the current 13 files. The [scope review](solrj-retry-maintainer-scope-20261220.md) recommends offering the [response fix](solrj-postack-pr-draft-20261220.md) first. The two descriptions cover overlapping work. No upstream PR has been opened from this branch.

## Proposed title

SOLR-18402: Classify transport failures and stop CloudSolrClient from repeating a partially applied batch

## Proposed PR body

🤖 *AI text below* 🤖 *(prepared on behalf of Nick Shanin)*

**Draft. Human review and understanding of all changes have yet to be confirmed.** The current patch changes a retry that an existing test expects. Linux verification of the combined changes is pending.

https://issues.apache.org/jira/browse/SOLR-18402

## What happens today

**One call can return success after applying an increment twice.** A client sends one increment to shard A and one to shard B. A applies its increment. B's first attempt fails before transmission. If `CloudSolrClient` sends the whole batch again, the counters finish at 2 and 1.

A separate path can repeat an update after Solr has already replied. A 503 from a subsequent collection state lookup can enter the same retry loop as a 503 from the update itself.

## What this change does

**The transport reports what happened to one attempt. Cloud must account for the whole batch.** This branch preserves @chan-dx's commits from [PR 4829](https://github.com/apache/solr/pull/4829) and addresses the [split batch concern raised there](https://github.com/apache/solr/pull/4829#issuecomment-5920255594).

| Where the failure occurs | Behavior on this branch | Cost or limit |
| --- | --- | --- |
| One endpoint | The load balancer can try another endpoint for an `UPDATE` if the transport reports that attempt as unsent. | An iterator may already have been consumed. A fresh connection cannot restore the body. |
| Cloud handles a communication failure, 503, 404 or `INVALID_STATE` | It can still refresh routing information. It suppresses automatic replay of the whole `UPDATE`. | Even a single update can now fail during shutdown or a leader change when a retry might have worked. |
| A state lookup fails after an `UPDATE` response | Cloud returns the response and conditionally removes the prior cache entry. It logs runtime failures at debug level. | The next read may need an unavailable provider. Unexpected runtime faults can also be hard to see. |

**The guard depends on the declared request type.** A collection-aware `GenericSolrRequest` can POST to `/update` with type `UNSPECIFIED`. Jetty now recognizes more disconnects, including `ClosedChannelException`. This can give such a write another Cloud retry after an ambiguous failure. [The earlier review raised the same concern about non-update types](https://github.com/apache/solr/pull/4829#discussion_r3964736900). This risk still needs a focused check.

## Proof

Earlier Linux runs reproduced both duplicate paths under controlled failures. The [split batch test on this branch](https://github.com/nick-boss-tech/solr/blob/437ee932228dc995f15226a6b6849baed4221eef/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L144-L198) uses a mock load balancer. It checks for two calls in both dispatch modes. The earlier cluster traces below measured the actual document values.

<details>
<summary>Results, revisions and limits as of 20 December 2026</summary>

- The earlier [sequential](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L3086-L3097) and [parallel](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L1001-L1012) controls returned success with A at 2 and B at 1. Each route had one endpoint. The second route's failure was injected.
- [Response fix receipt](https://github.com/nick-boss-tech/solr/blob/810d4c26465a1bca45dc8978d1f02fad246beb6d/records/receipt/solrj-post-ack-refresh-linux-r2-20261220-receipt.json) and [archived results](https://github.com/nick-boss-tech/solr/blob/500f0f7d140f63155e0446f8b766fbb9ea91e97d/reviews/solrj-postack-r2-review-20261220.md). Control `83e0625f15dc99b298c6551cd6c12849b9a19115` sent twice and the counter reached 2. Candidate `2d4c81784d95a5b73b08e91be9dd666af6115a7d` sent once and the counter reached 1. `CloudReadRecoveryTest` passed 2/2 with HTTP and ZooKeeper providers. The next read got the injected 503 and later recovered. `CloudSolrClientCacheTest` passed 4/4 selected cases. That candidate still retried a server 503. The fixture disabled direct leader routing and injected a version hint and lookup failure. The archive records supplied checkout IDs.
- The [Linux run for this branch](https://github.com/nick-boss-tech/solr/blob/810d4c26465a1bca45dc8978d1f02fad246beb6d/records/gate/solrj-retry-integration-linux-r2-20261220.json) targets `437ee932228dc995f15226a6b6849baed4221eef`. It covers the cache, load balancer, classification and cluster tests, formatting and the guide build. Results are pending. The earlier runs do not cover this revision.

</details>

## A choice to check

[PR 3851](https://github.com/apache/solr/pull/3851) let the client recover from stale routing while state refresh runs. [PR 5315](https://github.com/apache/solr/pull/5315) widened 503 recovery for graceful shutdown. The patch gives up some of that recovery for writes. An [existing test](https://github.com/nick-boss-tech/solr/blob/437ee932228dc995f15226a6b6849baed4221eef/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L352-L377) expects a second attempt without `_stateVer_` after `INVALID_STATE`. The new guard declines it.

I favor keeping recovery when [local route selection finds no eligible node](https://github.com/nick-boss-tech/solr/blob/437ee932228dc995f15226a6b6849baed4221eef/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1070-L1080) before the first send. The current guard stops there too. Once any route could have applied, a status code alone cannot justify sending the whole batch again. **Should Cloud retry route selection before the first send and report the failure once any route may have applied?**

## Related work and limits

| Work | Relationship |
| --- | --- |
| [PR 4805](https://github.com/apache/solr/pull/4805) and [PR 5098](https://github.com/apache/solr/pull/5098), merged | Jetty gained an unsent signal. The recovery test changed how it routes adds after a proxy cut. Its offer to check similar tests was conditional on a request. |
| [PR 4829](https://github.com/apache/solr/pull/4829), open draft | The original proposal allows Cloud to retry an unsent update and retains stale rejection retries. This branch goes further. The [author's planned follow-up](https://issues.apache.org/jira/browse/SOLR-18402?focusedCommentId=18109921&page=com.atlassian.jira.plugin.system.issuetabpanels:comment-tabpanel#comment-18109921) covers `SolrCmdDistributor` and streaming clients separately. |
| [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341) and [PR 5543](https://github.com/apache/solr/pull/5543), open | A request policy could restore some retries. The dropped-connection add case remains `@AwaitsFix`. This branch does not establish whether a write reached the server after a lost response. |
| [PR 5484](https://github.com/apache/solr/pull/5484), open | Keeping the last known state may help reads during an outage. Here a server version hint prompted the lookup. |

The synchronous and asynchronous load balancers share a failure check. The synchronous client can now fail over on a bare `IOException` for requests it considers retryable. External subclasses may need changes. `LBSolrClient.getClient` now returns `HttpSolrClient`. The protected `LBSolrClient.isConnectException` and `CloudSolrClient.wasCommError` methods are removed.

An application that receives an error should check which effects already occurred before resending a batch. Concurrent writes can make that hard to determine. This change cannot guarantee exactly-once delivery.

Changelog entries cover [classification](https://github.com/nick-boss-tech/solr/blob/437ee932228dc995f15226a6b6849baed4221eef/changelog/unreleased/SOLR-18402-consolidate-retry-classification.yml) and [response handling](https://github.com/nick-boss-tech/solr/blob/437ee932228dc995f15226a6b6849baed4221eef/changelog/unreleased/solrj-preserve-acknowledged-update.yml).

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
