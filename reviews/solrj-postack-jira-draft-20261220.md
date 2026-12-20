# Proposed Jira issue | SolrJ

**Fork draft only, 20 December 2026.** [PR draft](solrj-postack-pr-draft-20261220.md) · [Scope and Linux results](solrj-update-response-cases-20261220.md). No issue number assigned. Suggested type **Bug**.

## Summary

CloudSolrClient can send an update twice after receiving a response with a newer collection version

## Description

🤖 *AI text below* 🤖 *(prepared on behalf of Nick Shanin)*

Solr applies a single atomic increment and returns a response. When the response contains a newer collection state version, CloudSolrClient looks up that version. A retryable failure during this lookup can send the same update again. The caller can receive a successful response even though the counter increased twice.

### Reproduction

The [cluster test](https://github.com/nick-boss-tech/solr/blob/11d8e91764fbfd0db1bd4fe467e9bf67b6557f5a/solr/core/src/test/org/apache/solr/cloud/CloudReadRecoveryTest.java#L95-L178) uses a single shard and a counter set to zero.

1. Warm the client's collection cache. Change the collection's replication factor so that Solr has a newer version. Keep the same leader.
2. Send one atomic increment using `UpdateRequest.setSendToLeaders(false)`. Check that Solr returns a newer `_stateVer_` in the response.
3. [Remove the client's cache entry](https://github.com/nick-boss-tech/solr/blob/11d8e91764fbfd0db1bd4fe467e9bf67b6557f5a/solr/core/src/test/org/apache/solr/cloud/CloudReadRecoveryTest.java#L205-L231) before it processes the hint. This simulates another request invalidating the entry.
4. Have the [provider wrapper](https://github.com/nick-boss-tech/solr/blob/11d8e91764fbfd0db1bd4fe467e9bf67b6557f5a/solr/core/src/test/org/apache/solr/cloud/CloudReadRecoveryTest.java#L266-L283) throw `SolrException` with code 503 once on `getState`. Allow later lookups to succeed.
5. Count queued update requests and read the counter directly from the leader with `distrib=false`.

### Observed

With the proposed [SOLR-18741 fallback](https://github.com/apache/solr/pull/5484) alone, the [HTTP](https://github.com/nick-boss-tech/solr/blob/772b0a71cbb4b117b5c6bfbb89a076462cf42e1f/evidence-solrj-keep-update-result-linux-r1-20261220/solrj-keep-update-result-linux-r1-20261220/05-fallback-control/console.log#L509-L519) and [ZooKeeper](https://github.com/nick-boss-tech/solr/blob/772b0a71cbb4b117b5c6bfbb89a076462cf42e1f/evidence-solrj-keep-update-result-linux-r1-20261220/solrj-keep-update-result-linux-r1-20261220/05-fallback-control/console.log#L729-L738) cases both sent version 4 and received version 5. Both sent two updates and read 2 from the leader. The same [cluster suite passed](https://github.com/nick-boss-tech/solr/blob/772b0a71cbb4b117b5c6bfbb89a076462cf42e1f/evidence-solrj-keep-update-result-linux-r1-20261220/solrj-keep-update-result-linux-r1-20261220/06-fallback-check/console.log#L81-L101) with the [response handling change](https://github.com/nick-boss-tech/solr/compare/1fe78f1df0fd98c7e1f9799cbbff04141dab5411...11d8e91764fbfd0db1bd4fe467e9bf67b6557f5a). Its assertions require one send and a counter of 1.

The test controls cache removal and the 503. The [built-in HTTP provider](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/BaseHttpClusterStateProvider.java#L103-L140) can exhaust its nodes and throw an exception that does not trigger this retry. The usual direct update path combines shard responses without this hint.

### Expected

Once the client has the update response, a failure to refresh collection state should not cause another send. Return that response without the internal version hint and log the lookup failure. Retain current retry handling when the send itself fails.

[The retry block on main](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L688-L781) currently covers both operations. Lost responses and partially applied batches raise separate questions about retry policy, including [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341).

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*

## Suggested changelog text

SolrJ now keeps the update response when a collection state lookup fails after the response arrives. This prevents the client from resending the update because of that lookup failure.
