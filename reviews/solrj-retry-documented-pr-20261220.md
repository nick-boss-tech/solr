# SolrJ retry contribution: revised PR draft

Prepared 2026-12-20. This replaces the earlier integrated draft. Proposed base `apache/solr:main` at `9f8635aa711fb8757bcf11a9311dd5cce3fe8052`; head `nick-boss-tech/solr:solrj-acknowledged-response-submit` at `437ee932228dc995f15226a6b6849baed4221eef`. Draft status; human review not confirmed. No public PR has been opened. The head differs from `69a8b232d461ab30d22e570410ebde0244723dc3` only in the reference-guide page.

The previous author explicitly said on [SOLR-18402](https://issues.apache.org/jira/browse/SOLR-18402?focusedCommentId=18109921&page=com.atlassian.jira.plugin.system.issuetabpanels:comment-tabpanel#comment-18109921) that the server-side and streaming follow-up had been started on a branch based on their PR. That is their stated plan, not a claim that it was completed or a promise on their behalf. Request-level retriability, real outages, default multi-replica paths, async paths and streaming replay are proposed or open work, not delivered by this branch. Availability impact, frequency and external subclass usage are not quantified.

## Proposed title

SOLR-18402: Classify transport failures and avoid replaying applied updates

## Proposed PR body

🤖 *AI text below* 🤖 *(prepared on behalf of Nick Shanin)*

Draft: human review and understanding have not yet been confirmed. Linux verification of the combined branch is pending.

https://issues.apache.org/jira/browse/SOLR-18402

## What happens today

**A whole-update retry can repeat effects that have already succeeded.** `CloudSolrClient` can split one update across shards. If shard A applies an increment and shard B reports an unsent attempt, a 503 or a stale-state error, B's failure does not establish that A was unsent. Retrying the original batch can increment A again. A separate path can retry after the update response has already arrived if the subsequent collection-state refresh fails.

## What this change does

**Separate transport failure classification from Cloud's whole-request replay decision.** Transports classify communication failures and evidence that an attempt was unsent. The load-balancing client can use that information for endpoint failover. Cloud invalidates stale state, but does not automatically resend an update after a communication error, 503 or stale-state rejection. After an update response, a failed local state refresh preserves that response and conditionally removes the previous cache entry. [Caller guidance](https://github.com/nick-boss-tech/solr/blob/437ee932228dc995f15226a6b6849baed4221eef/solr/solr-ref-guide/modules/deployment-guide/pages/solrcloud-update-consistency.adoc) explains reconciliation and concurrency limits.

## Tradeoffs and compatibility

**The guard favors avoiding an automatic duplicate over retry availability.**

| Situation | Consequence |
| --- | --- |
| A failure proves only one route was unsent | Cloud returns the failure rather than replaying other routes that may have applied. The LB can still fail over an individual update attempt when its transport indicates it was unsent. |
| A single-route or idempotent update actually was unsent | The same Cloud rule can return an error even when replay would have worked. This patch does not add an opt-in to restore that retry. |
| A response arrived but the later refresh fails | The update response is returned; the next request may need an unavailable state provider even if a Solr node could serve it. The refresh catches runtime failures and logs them at debug level. |
| A caller receives an error | Some or all effects may already exist. Reconcile before retrying. Exact-version conditions can prevent reapplying against a changed version, but a conflict alone does not identify who changed it. This is not an exactly-once guarantee. |
| An application subclasses `LBSolrClient` | The protected `getClient(Endpoint)` return type changes from `SolrClient` to `HttpSolrClient`; existing external subclasses can face source or binary compatibility problems. |

We recommend the conservative Cloud default because a route-local delivery signal cannot establish the outcome of the complete batch. Would maintainers prefer a different default, or a separate mechanism for restoring retries when whole-request safety can be established?

## Prior and related work

**This builds on existing fixes and contributors' proposals.** [PR 4805](https://github.com/apache/solr/pull/4805) added the Jetty `RequestNotSentException` signal. [PR 5098](https://github.com/apache/solr/pull/5098) changed a recovery test's routing; it did not solve ambiguous delivery for SolrJ updates. Thanks to @chan-dx for [PR 4829](https://github.com/apache/solr/pull/4829), which develops transport-owned classification and LB failover; this branch preserves its commits and authorship and adds the Cloud batch and post-response protections. [PR 5543](https://github.com/apache/solr/pull/5543) reproduces an ambiguous dropped-connection case and leaves its update case awaiting a fix. [PR 5484](https://github.com/apache/solr/pull/5484) proposes last-known-state fallback; its availability benefit and the risk of stale routing need to be considered alongside cache eviction here.

## Proof

**The post-response behavior was observed in a paired Linux run; the combined branch is pending.** In the earlier injected-failure fixture, the control sent the update twice and observed two increments; the narrow candidate sent it once and observed one increment with both HTTP and ZooKeeper providers. Four focused candidate unit cases passed. Those observations do not establish the result of the combined head or a natural provider outage.

<details>
<summary>Verification details</summary>

The earlier candidate was `2d4c81784d95a5b73b08e91be9dd666af6115a7d`; the control was `83e0625f15dc99b298c6551cd6c12849b9a19115`. [Evidence review and archive links](https://github.com/nick-boss-tech/solr/blob/500f0f7d140f63155e0446f8b766fbb9ea91e97d/reviews/solrj-postack-r2-review-20261220.md) describe the injected hint and provider failure and the capture limitations. [The Linux gate for the current head](https://github.com/nick-boss-tech/solr/blob/26d353dc6a7d427ed1a1f7f1a60de61d5916365d/records/gate/solrj-retry-integration-linux-r2-20261220.json) requests the Cloud, transport, load-balancer and real-cluster tests, formatting, and a reference-guide build. Results are pending.

</details>

## Follow-up work and limits

**This is a conservative step, not a complete retry contract.** [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341) proposes request-level retriability; a follow-up could restore safe retries where the complete request, replayable body and effects are understood. Concurrent writes, iterators, streams and multi-route outcomes make a blanket idempotence assumption unsafe. The original [SOLR-18402 discussion](https://issues.apache.org/jira/browse/SOLR-18402?focusedCommentId=18109921&page=com.atlassian.jira.plugin.system.issuetabpanels:comment-tabpanel#comment-18109921) also planned follow-up for `SolrCmdDistributor` and streaming clients; async classification and real dropped-connection behavior remain separate. PR 5098 offered a follow-up on request for other tests using a cut replica proxy. These are open directions, not changes delivered or scheduled by this PR.

The integrated Linux checks, default multi-replica behavior, natural provider outages, and interaction with last-known-state fallback remain unverified. This patch does not guarantee exactly-once delivery, make an application retry safe, or solve every non-update retry decision. Follow-up scope and ownership remain for discussion.

Changelogs: [retry classification](https://github.com/nick-boss-tech/solr/blob/437ee932228dc995f15226a6b6849baed4221eef/changelog/unreleased/SOLR-18402-consolidate-retry-classification.yml) and [post-response recovery](https://github.com/nick-boss-tech/solr/blob/437ee932228dc995f15226a6b6849baed4221eef/changelog/unreleased/solrj-preserve-acknowledged-update.yml).

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
