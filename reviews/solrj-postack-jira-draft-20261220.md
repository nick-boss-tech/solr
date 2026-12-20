# Proposed Jira issue | SolrJ

**Fork draft only, 20 December 2026.** [PR draft](solrj-postack-pr-draft-20261220.md) · [Scope and Linux results](solrj-update-response-cases-20261220.md). No issue number assigned. Suggested type **Bug**.

**I recommend waiting for evidence from a built-in provider.** This is a proposed issue about the result exposed to the caller. The cluster reproduction below deliberately forces the separate retry case.

## Summary

CloudSolrClient can lose an update response when it refreshes collection state

## Description

🤖 *AI text below* 🤖 *(prepared on behalf of Nick Shanin)*

Solr can apply an update and include a newer collection version in its reply. CloudSolrClient looks up that version before returning the response. A lookup exception can reach the caller even after SolrJ received the reply. The caller then has to decide whether to repeat a write that may already have succeeded.

[On main](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L688-L781), the send and lookup share one retry block. An [HTTP provider that runs out of nodes](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/BaseHttpClusterStateProvider.java#L103-L140) can throw a runtime exception without the original 503. A [ZooKeeper lookup](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj-zookeeper/src/java/org/apache/solr/common/cloud/ZkStateReader.java#L1443-L1454) can fail with a KeeperException as the cause. These failures can hide the response without causing SolrJ to send the update again. The proposed [cache fallback](https://github.com/apache/solr/blob/6885e7142f4d086bbae1fe12ba16a55024e5e72f/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1132-L1162) helps when the client still has the entry.

### Controlled reproduction of a retry

A supplied provider that throws a retryable exception can also cause SolrJ itself to repeat an update. The following test forces that exception.

The [cluster test](https://github.com/nick-boss-tech/solr/blob/11d8e91764fbfd0db1bd4fe467e9bf67b6557f5a/solr/core/src/test/org/apache/solr/cloud/CloudReadRecoveryTest.java#L95-L178) uses a single shard and a counter set to zero.

1. Warm the client's collection cache. Change the collection's replication factor so that Solr has a newer version. Keep the same leader.
2. Send one atomic increment using `UpdateRequest.setSendToLeaders(false)`. Check that Solr returns a newer `_stateVer_` in the response.
3. [Remove the client's cache entry](https://github.com/nick-boss-tech/solr/blob/11d8e91764fbfd0db1bd4fe467e9bf67b6557f5a/solr/core/src/test/org/apache/solr/cloud/CloudReadRecoveryTest.java#L205-L231) before it processes the hint. This simulates another request invalidating the entry.
4. Have the [provider wrapper](https://github.com/nick-boss-tech/solr/blob/11d8e91764fbfd0db1bd4fe467e9bf67b6557f5a/solr/core/src/test/org/apache/solr/cloud/CloudReadRecoveryTest.java#L266-L283) throw `SolrException` with code 503 once on `getState`. Allow later lookups to succeed.
5. Count queued update requests and read the counter directly from the leader with `distrib=false`.

### Observed

With the proposed [SOLR-18741 fallback](https://github.com/apache/solr/pull/5484) alone, the [HTTP](https://github.com/nick-boss-tech/solr/blob/772b0a71cbb4b117b5c6bfbb89a076462cf42e1f/evidence-solrj-keep-update-result-linux-r1-20261220/solrj-keep-update-result-linux-r1-20261220/05-fallback-control/console.log#L509-L519) and [ZooKeeper](https://github.com/nick-boss-tech/solr/blob/772b0a71cbb4b117b5c6bfbb89a076462cf42e1f/evidence-solrj-keep-update-result-linux-r1-20261220/solrj-keep-update-result-linux-r1-20261220/05-fallback-control/console.log#L729-L738) cases both sent version 4 and received version 5. Both sent two updates and read 2 from the leader. The same [cluster suite passed](https://github.com/nick-boss-tech/solr/blob/772b0a71cbb4b117b5c6bfbb89a076462cf42e1f/evidence-solrj-keep-update-result-linux-r1-20261220/solrj-keep-update-result-linux-r1-20261220/06-fallback-check/console.log#L81-L101) with the [response handling change](https://github.com/nick-boss-tech/solr/compare/1fe78f1df0fd98c7e1f9799cbbff04141dab5411...11d8e91764fbfd0db1bd4fe467e9bf67b6557f5a). Its assertions require one send and a counter of 1.

This test controls invalidation and throws the 503 before the built-in lookup runs. It does not show SolrJ resending an update with a built-in provider during an outage. The normal direct update path combines shard responses without this hint.

### Expected

Return the received update response without the internal version hint. Log a lookup failure separately. Keep the existing handling of failures during the send. Missing network responses and partially applied batches raise [different retry questions](https://issues.apache.org/jira/browse/SOLR-18341).

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*

## Suggested changelog text

SolrJ preserves the update response if a subsequent collection state lookup throws a SolrException. The client logs the lookup failure and does not repeat the update because of that exception.
