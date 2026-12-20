# First proposed change · 20 December 2026

**Fork draft only.** This [two-file revision](https://github.com/nick-boss-tech/solr/compare/9f8635aa711fb8757bcf11a9311dd5cce3fe8052...93c1cb86de7c2eafa4ec3d9681b1e5fcd50554d9) replaces the [earlier four-file proposal](https://github.com/nick-boss-tech/solr/compare/9f8635aa711fb8757bcf11a9311dd5cce3fe8052...f6baf5c128b88b685d339f0d33400c8a703575b8). See the [case analysis and decision criteria](solrj-update-response-cases-20261220.md). Keep the integrated retry-policy branch separate.

- Base `apache/solr:main` at `9f8635aa711fb8757bcf11a9311dd5cce3fe8052`
- Head `nick-boss-tech:solrj-keep-update-result-submit` at `93c1cb86de7c2eafa4ec3d9681b1e5fcd50554d9`

No matching issue was identified for losing an update response during state refresh. If the comparison demonstrates the remaining bug, file a focused Jira before submission and add its key to the title. Add a changelog once an issue or PR number exists. Human review is unconfirmed.

## Proposed title

CloudSolrClient: Preserve an update response when collection state refresh fails

## Proposed PR body

🤖 *AI text below* 🤖 *(prepared on behalf of Nick Shanin)*

**Draft. Human review and understanding of all changes have yet to be confirmed.**

## Description

A client asks Solr to increment a counter once. Solr applies the increment and returns a response with a newer collection state version. If the client's lookup of that version fails with a 503, [the same retry loop that sent the update](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L688-L781) can send it again. If the lookup wait is interrupted, the caller can get an exception even though the client already has the response.

This can occur on the general update path, for example with `setSendToLeaders(false)`. [A node serving the collection](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/servlet/HttpSolrCall.java#L329-L342) can process the request and [append the version hint](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/servlet/HttpSolrCall.java#L813-L817) to its reply. The usual direct update path [combines shard responses](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L543-L591) and drops the hint.

[PR 5484](https://github.com/apache/solr/pull/5484) should cover the ordinary case where the client still has cached state. Its [fallback](https://github.com/apache/solr/blob/6885e7142f4d086bbae1fe12ba16a55024e5e72f/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1145-L1162) rethrows when the entry is missing or the waiting thread is interrupted. Another request using the same client can [remove the entry](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L795-L811) while the update is in flight.

## Solution

For an `UPDATE` with a trailing `_stateVer_` map, [keep the response](https://github.com/nick-boss-tech/solr/blob/93c1cb86de7c2eafa4ec3d9681b1e5fcd50554d9/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L688-L720) if a subsequent collection lookup throws `SolrException`. Log a warning. On interruption, stop processing hints and leave the interrupt flag set. Return the server's response with the internal hint removed as usual.

The caller still waits for refresh. A later request may use an old route or need a fresh lookup. This change leaves that choice to the existing cache logic, including the background refresh work in [PR 3851](https://github.com/apache/solr/pull/3851). The caller loses the refresh exception as a failure signal. In particular, an interrupted caller now receives the update result with the interrupt flag set.

**Should an interrupted caller receive that result, or should cancellation take precedence even after the response arrived?**

## Tests

[Three tests](https://github.com/nick-boss-tech/solr/blob/93c1cb86de7c2eafa4ec3d9681b1e5fcd50554d9/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L208-L285) use the existing recording client. They check a failed refresh with and without a cached entry, and interruption while waiting. They verify a single send and the original response. The interruption test also checks the flag.

<details>
<summary>Linux verification pending for this revision</summary>

Candidate `93c1cb86de7c2eafa4ec3d9681b1e5fcd50554d9`. The [test plan](https://github.com/nick-boss-tech/solr/blob/b483222ca280d25020ca62374f7cafba4f61fd54/records/gate/solrj-keep-update-result-linux-r1-20261220.json) compares the change on main and with the proposed cache fallback. The fallback comparison also exercises real increments with the HTTP and ZooKeeper providers, including cases that require Solr to return the version hint after a metadata change. The test controls cache removal and lookup failure.

In an [earlier Linux run](https://github.com/nick-boss-tech/solr/blob/810d4c26465a1bca45dc8978d1f02fad246beb6d/records/receipt/solrj-post-ack-refresh-linux-r2-20261220-receipt.json), the control sent two updates and the leader's counter reached 2. A different fix sent one and the counter reached 1. That fix evicted the cached route and the next read failed with the injected 503. This revision omits that eviction. The [earlier logs](https://github.com/nick-boss-tech/solr/tree/36391822be77d48fec64e9e279ec52445e58fa51/evidence-solrj-post-ack-refresh-linux-r2-20261220/solrj-post-ack-refresh-linux-r2-20261220) cover an injected hint and lookup failure with `setSendToLeaders(false)`. They cannot establish the result for this revision.

</details>

## Scope

How often a version mismatch coincides with invalidation and a failed lookup is unknown. Reads and failures during the send retain their current retry behavior. That includes updates rejected because a cached route is stale.

Lost responses and partially applied batches still require separate work. [PR 4829](https://github.com/apache/solr/pull/4829) and [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341) discuss transport failures and retry policy. This change makes no guarantee about delivery when the client lacks a response.

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
