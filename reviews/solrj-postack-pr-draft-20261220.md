# CloudSolrClient update response | PR draft

**Fork only, 20 December 2026.** [Source diff](https://github.com/nick-boss-tech/solr/compare/9f8635aa711fb8757bcf11a9311dd5cce3fe8052...93c1cb86de7c2eafa4ec3d9681b1e5fcd50554d9) · [Evidence and decision](solrj-update-response-cases-20261220.md) · [Proposed Jira issue](solrj-postack-jira-draft-20261220.md)

- Base `apache/solr:main` at `9f8635aa711fb8757bcf11a9311dd5cce3fe8052`
- Head `nick-boss-tech:solrj-keep-update-result-submit` at `93c1cb86de7c2eafa4ec3d9681b1e5fcd50554d9`

Before opening, confirm the Jira key and add it to the title and body. Add the changelog fragment when the identifier is available. Recheck the gate against the final head. Human review remains unconfirmed. No upstream submission is authorized.

## Proposed title

CloudSolrClient: Avoid resending an update when state refresh fails after the response

## Proposed PR body

🤖 *AI text below* 🤖 *(prepared on behalf of Nick Shanin)*

This is a draft. Human review and understanding of all changes have yet to be confirmed.

## What happens today

**One increment can change a counter from 0 to 2 even after SolrJ receives the first response.**

With `setSendToLeaders(false)`, Solr can apply the update and [return a newer collection version](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/servlet/HttpSolrCall.java#L809-L818). [On main](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L688-L781), SolrJ sends the update and looks up that version inside the same retry block. If the lookup fails with a 503 as the root cause and routing recovers, the client can send the update again.

Another request on the same client can [remove the cache entry](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L795-L811) before the lookup. In that case, [PR 5484's fallback](https://github.com/apache/solr/blob/6885e7142f4d086bbae1fe12ba16a55024e5e72f/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1132-L1162) has no state to return. The usual direct update path [combines shard replies](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L543-L591) without forwarding the hint.

## What this change does

**[Keep the update response](https://github.com/nick-boss-tech/solr/blob/93c1cb86de7c2eafa4ec3d9681b1e5fcd50554d9/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L688-L720) if a lookup for a trailing `_stateVer_` hint throws `SolrException`.**

SolrJ still waits for the lookup, removes the hint as usual and logs the failure. The response can contain errors. A later request can use stale state or need a fresh lookup. Reads and failures during the send keep their retry rules.

## Tests

**[Three regression tests](https://github.com/nick-boss-tech/solr/blob/93c1cb86de7c2eafa4ec3d9681b1e5fcd50554d9/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L208-L285) check one send and the original response with cached state, after invalidation and on interruption.**

<details>
<summary>Partial Linux verification at 93c1cb86de7c2eafa4ec3d9681b1e5fcd50554d9</summary>

20 December 2026, seed `AC04756118EE9E42`. [Receipt](https://github.com/nick-boss-tech/solr/blob/75602887cc44fb9ae1062319a32bcea363514a82/records/receipt/solrj-keep-update-result-linux-r1-20261220-receipt.json) · [Commands](https://github.com/nick-boss-tech/solr/blob/75602887cc44fb9ae1062319a32bcea363514a82/records/gate/solrj-keep-update-result-linux-r1-20261220.json) · [Logs](https://github.com/nick-boss-tech/solr/tree/772b0a71cbb4b117b5c6bfbb89a076462cf42e1f/evidence-solrj-keep-update-result-linux-r1-20261220/solrj-keep-update-result-linux-r1-20261220)

- `CloudSolrClientCacheTest` on [main plus tests](https://github.com/nick-boss-tech/solr/blob/772b0a71cbb4b117b5c6bfbb89a076462cf42e1f/evidence-solrj-keep-update-result-linux-r1-20261220/solrj-keep-update-result-linux-r1-20261220/01-main-control/console.log#L76-L185) failed 3 of 11. Both lookup failures caused a second send. Interruption raised an exception. [The proposed head](https://github.com/nick-boss-tech/solr/blob/772b0a71cbb4b117b5c6bfbb89a076462cf42e1f/evidence-solrj-keep-update-result-linux-r1-20261220/solrj-keep-update-result-linux-r1-20261220/02-submit/console.log#L71-L88) passed 12 tests including `CloudHttp2SolrClientTest.testRetryUpdatesWhenClusterStateIsStale`.
- [Separate builds with the fallback](https://github.com/nick-boss-tech/solr/compare/1fe78f1df0fd98c7e1f9799cbbff04141dab5411...11d8e91764fbfd0db1bd4fe467e9bf67b6557f5a) ran 16 cache tests. [Two failed without this fix](https://github.com/nick-boss-tech/solr/blob/772b0a71cbb4b117b5c6bfbb89a076462cf42e1f/evidence-solrj-keep-update-result-linux-r1-20261220/solrj-keep-update-result-linux-r1-20261220/03-fallback-control/console.log#L77-L134), after invalidation and on interruption. [All 16 passed with it](https://github.com/nick-boss-tech/solr/blob/772b0a71cbb4b117b5c6bfbb89a076462cf42e1f/evidence-solrj-keep-update-result-linux-r1-20261220/solrj-keep-update-result-linux-r1-20261220/04-fallback-check/console.log#L70-L85).
- `CloudReadRecoveryTest` failed 4 of 6 with fallback alone. In the two cases with a metadata change, the test removed the cache entry and injected one 503 during refresh. [HTTP](https://github.com/nick-boss-tech/solr/blob/772b0a71cbb4b117b5c6bfbb89a076462cf42e1f/evidence-solrj-keep-update-result-linux-r1-20261220/solrj-keep-update-result-linux-r1-20261220/05-fallback-control/console.log#L509-L519) and [ZooKeeper](https://github.com/nick-boss-tech/solr/blob/772b0a71cbb4b117b5c6bfbb89a076462cf42e1f/evidence-solrj-keep-update-result-linux-r1-20261220/solrj-keep-update-result-linux-r1-20261220/05-fallback-control/console.log#L729-L738) both showed version 4 sent, version 5 returned, two sends and a leader counter of 2. [All six passed with the fix](https://github.com/nick-boss-tech/solr/blob/772b0a71cbb4b117b5c6bfbb89a076462cf42e1f/evidence-solrj-keep-update-result-linux-r1-20261220/solrj-keep-update-result-linux-r1-20261220/06-fallback-check/console.log#L81-L101). [The assertions](https://github.com/nick-boss-tech/solr/blob/11d8e91764fbfd0db1bd4fe467e9bf67b6557f5a/solr/core/src/test/org/apache/solr/cloud/CloudReadRecoveryTest.java#L134-L178) require one send, counter 1 and a successful read. Core tests ran with SSL off.
- SolrJ Spotless and tidy passed. [`check -x test` stopped at a UI ZIP checksum mismatch](https://github.com/nick-boss-tech/solr/blob/772b0a71cbb4b117b5c6bfbb89a076462cf42e1f/evidence-solrj-keep-update-result-linux-r1-20261220/solrj-keep-update-result-linux-r1-20261220/08-submit/console.log#L560-L576). Error Prone was off. The archive lacks JUnit XML and passing counter traces. Console totals show no skipped tests. [Repeat verification](https://github.com/nick-boss-tech/solr/blob/d691faed710c79a19819fb68890b0991ccbfeeb0/records/gate/solrj-keep-update-result-linux-r2-20261220.json) is pending.

</details>

## Interruption

**I recommend returning the response with the interrupt flag set.** The caller can see what Solr returned. SolrJ stops processing further hints. Throwing instead preserves the previous cancellation signal but hides the result. Should cancellation take precedence?

## Related work

**[Open PR 5484](https://github.com/apache/solr/pull/5484) covers the warm cache case.** This change also works without it. [PR 4829](https://github.com/apache/solr/pull/4829) concerns transport retries.

## Limits

**The server-hint cases use a real metadata change and a [controlled provider failure](https://github.com/nick-boss-tech/solr/blob/11d8e91764fbfd0db1bd4fe467e9bf67b6557f5a/solr/core/src/test/org/apache/solr/cloud/CloudReadRecoveryTest.java#L266-L283).** The [built-in HTTP provider](https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/BaseHttpClusterStateProvider.java#L103-L140) can instead throw a non-retryable exception after it tries every node. The frequency of this failure sequence is unknown. Lost responses and partial batches remain outside this change.

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
