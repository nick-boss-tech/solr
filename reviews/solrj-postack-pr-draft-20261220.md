# First proposed change · 20 December 2026

[Four-file diff](https://github.com/nick-boss-tech/solr/compare/9f8635aa711fb8757bcf11a9311dd5cce3fe8052...f6baf5c128b88b685d339f0d33400c8a703575b8) from `apache/solr:main` at `9f8635aa711fb8757bcf11a9311dd5cce3fe8052` to fork commit `f6baf5c128b88b685d339f0d33400c8a703575b8`. This is an ancestor of the integrated branch. Use a separate branch at this commit if selecting this version. The live submission branch contains additional changes. [Scope decision](solrj-retry-maintainer-scope-20261220.md).

No matching Jira specific to this failure was identified. The related issues below describe adjacent work. The proposed title has no issue key pending a filing decision. Human review is unconfirmed. This is a proposal for a draft PR.

## Proposed title

CloudSolrClient: Keep the update response when a collection state refresh fails

## Proposed PR body

🤖 *AI text below* 🤖 *(prepared on behalf of Nick Shanin)*

**Draft. Human review and understanding of all changes have yet to be confirmed.**

## What happens today

**Solr can apply one increment twice even when the client received the first response.** The response can tell `CloudSolrClient` that its routing information is out of date. The client refreshes that information inside the same retry loop that sent the update. If the lookup throws a 503, the loop can send the increment again.

## What this change does

For requests classified as `UPDATE`, the client returns the response it received if the subsequent [state lookup throws a runtime exception](https://github.com/nick-boss-tech/solr/blob/f6baf5c128b88b685d339f0d33400c8a703575b8/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L911-L925). It logs the failure at debug level. It removes the previous cache entry only if that same entry is still present.

A 503 from **sending** the request still follows the existing retry rules. So do read failures.

## Proof

**The control sent two updates and the leader's counter reached 2. The fix sent one and the counter reached 1.** Both the HTTP and ZooKeeper state providers gave these results. The next read succeeded on the control. With the fix, that read returned the injected 503 before reaching a Solr node. Both clients recovered when the lookup worked again.

<details>
<summary>Linux verification on 20 December 2026</summary>

The [test plan](https://github.com/nick-boss-tech/solr/blob/810d4c26465a1bca45dc8978d1f02fad246beb6d/records/gate/solrj-post-ack-refresh-linux-r2-20261220.json) names control `83e0625f15dc99b298c6551cd6c12849b9a19115` and candidate `2d4c81784d95a5b73b08e91be9dd666af6115a7d`. The [receipt](https://github.com/nick-boss-tech/solr/blob/810d4c26465a1bca45dc8978d1f02fad246beb6d/records/receipt/solrj-post-ack-refresh-linux-r2-20261220-receipt.json) and [archive](https://github.com/nick-boss-tech/solr/tree/36391822be77d48fec64e9e279ec52445e58fa51/evidence-solrj-post-ack-refresh-linux-r2-20261220/solrj-post-ack-refresh-linux-r2-20261220) report the results without an independent checkout record. The proposed commit `f6baf5c128b88b685d339f0d33400c8a703575b8` differs from the tested candidate only by the changelog.

- `CloudSolrClientCacheTest` passed 4/4 selected cases. The control failed the response and interruption cases. Its read and server 503 controls passed.
- [CloudReadRecoveryTest](https://github.com/nick-boss-tech/solr/blob/f6baf5c128b88b685d339f0d33400c8a703575b8/solr/core/src/test/org/apache/solr/cloud/CloudReadRecoveryTest.java#L84-L132) passed 2/2. Both control cases failed on the duplicate increment. The test uses a real cluster with `setSendToLeaders(false)`. It injects the version hint and the lookup failure. It permits either outcome for the intervening read and checks recovery.
- SolrJ and core Spotless checks passed. [Test output and limitations](https://github.com/nick-boss-tech/solr/blob/500f0f7d140f63155e0446f8b766fbb9ea91e97d/reviews/solrj-postack-r2-review-20261220.md).

</details>

## A choice to check

**Should the client discard an entry that the server has flagged as stale if the refresh fails?** I favor discarding it because the next request could otherwise use obsolete routes. Keeping the entry until it expires could let reads continue during an outage. Either choice allows the client to return the update response without sending the update again.

## Related work and limits

[PR 3851](https://github.com/apache/solr/pull/3851) lets requests use cached state during background refresh. [PR 5484](https://github.com/apache/solr/pull/5484) proposes retaining the last known state on lookup failure. This case starts with a version hint from Solr.

The usual direct update path merges shard responses and drops that hint. The test does not measure how often the general path sees it or simulate a natural outage. Catching all runtime exceptions here can also hide an unexpected client bug at normal log levels.

[PR 4829](https://github.com/apache/solr/pull/4829) addresses transport failures. [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341) proposes a request retry policy. Lost responses and partial shard failures still need separate handling.

[Changelog](https://github.com/nick-boss-tech/solr/blob/f6baf5c128b88b685d339f0d33400c8a703575b8/changelog/unreleased/solrj-preserve-acknowledged-update.yml)

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
