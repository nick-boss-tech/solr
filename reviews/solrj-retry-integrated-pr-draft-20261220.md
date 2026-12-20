# Integrated SolrJ retry contribution: draft and handoff

Prepared 2026-12-20. This supersedes the earlier post-response-only draft for the submission branch, which now includes the broader retry-classification work at Nick's direction. No public PR has been opened. Linux verification is pending.

- Base: `apache/solr:main` at `9f8635aa711fb8757bcf11a9311dd5cce3fe8052`.
- Head: `nick-boss-tech/solr:solrj-acknowledged-response-submit` at `69a8b232d461ab30d22e570410ebde0244723dc3`.
- The merge preserves the commits and authorship from [PR 4829](https://github.com/apache/solr/pull/4829) at `84ebe75e482516bfda9ef4a39fa09340e79086fe`. The PR remains open; thank and credit its author when offering this work.
- The combined implementation blocks whole-update Cloud retries after communication errors, 503 and stale-state rejection. An endpoint-local unsent indication does not prove every route was unsent. Individual endpoint failover in the LB remains. This is a deliberate availability change even when a whole update actually was unsent, and can affect single-route and non-idempotent and idempotent updates alike.
- A stale-state rejection on one shard likewise does not establish that other shards did not apply. The cache is invalidated even though the update is not replayed. Some separately retryable non-update requests remain classified by request type; admin and other request contracts need separate assessment.
- `LBSolrClient.getClient(Endpoint)` narrows its protected return type from `SolrClient` to `HttpSolrClient`, which the earlier PR author identified as a potential binary compatibility break for external subclasses. A maintainer accepted the direction in the earlier discussion; that is not proof that external users are unaffected.
- The post-response helper catches `RuntimeException` and logs at debug; it can hide unexpected runtime failures. It evicts the prior entry if still present, so a subsequent read may need an available provider. Compare with the last-known-state proposal [PR 5484](https://github.com/apache/solr/pull/5484); the two branches conflict in their cache test and combined behavior has not been verified.
- Earlier Linux evidence at candidate `2d4c81784d95a5b73b08e91be9dd666af6115a7d` supports the post-response slice only; see [round-two review](https://github.com/nick-boss-tech/solr/blob/500f0f7d140f63155e0446f8b766fbb9ea91e97d/reviews/solrj-postack-r2-review-20261220.md). It is not a result for this integrated head. The new [Linux gate](https://github.com/nick-boss-tech/solr/blob/f1fe73dff15606d4affc099c3c1a26dfce18dd08/records/gate/solrj-retry-integration-linux-r1-20261220.json) is pending. No Linux results or human review are implied.

## Proposed title

SOLR-18402: Classify transport failures and avoid replaying applied updates

## Proposed PR body

🤖 *AI text below* 🤖 *(prepared on behalf of Nick Shanin)*

Draft: a human has not yet confirmed review and understanding of these changes, and Linux verification of the combined branch is pending.

https://issues.apache.org/jira/browse/SOLR-18402

## What happens today

**Cloud retries can repeat an update that a shard has already applied.** A split update can succeed on one route while another reports a communication error or stale state. An unsent indication for the failed route does not establish that the other routes were unsent. Separately, a failed state refresh after an update response can enter the retry path.

## What this change does

**Classify transport failures at the transport and avoid whole-update replay on these failures.** Cloud invalidates stale state but returns the error instead of resending the entire update after communication errors, 503 or stale-state rejection. Endpoint-level failover remains in the load balancer. If an update response has already arrived, a later refresh failure leaves that response intact and evicts the prior cache entry if it has not been concurrently replaced.

Thank you to @chan-dx for the transport-classification work and discussion in [PR 4829](https://github.com/apache/solr/pull/4829); this branch preserves that work's commits and authorship and adds the whole-batch guard and post-response handling.

## Proof

**Focused Linux verification of the combined branch is pending.** The earlier paired post-response run observed two sends and two increments on the control and one of each with the narrow fix, using injected state hints and refresh failures. That result does not test this combined branch.

<details>
<summary>Verification details</summary>

The [prior evidence review](https://github.com/nick-boss-tech/solr/blob/500f0f7d140f63155e0446f8b766fbb9ea91e97d/reviews/solrj-postack-r2-review-20261220.md) covers candidate `2d4c81784d95a5b73b08e91be9dd666af6115a7d`, not the integrated head. The [integrated Linux gate](https://github.com/nick-boss-tech/solr/blob/f1fe73dff15606d4affc099c3c1a26dfce18dd08/records/gate/solrj-retry-integration-linux-r1-20261220.json) requests cache, transport, load-balancer, cluster and formatting checks. Results will be added when available.

</details>

## A choice to check

**Avoid whole-batch replay when individual route outcomes are ambiguous.** This can return a failure even if an update was in fact not applied, including for a single-route request. Retrying automatically would preserve availability in those cases but can repeat successful routes in others. Is this conservative Cloud-level default appropriate while the LB continues its individual endpoint failover?

## Limits

**The change does not promise exactly-once updates or cover every retry path.** Applications can still retry a partially applied update. A later request may require a working state provider; [PR 5484](https://github.com/apache/solr/pull/5484) explores last-known-state fallback. The narrowed protected `LBSolrClient.getClient` return type may affect external subclasses. Real outages and the integrated branch have not yet been verified.

Changelogs: [retry classification](https://github.com/nick-boss-tech/solr/blob/69a8b232d461ab30d22e570410ebde0244723dc3/changelog/unreleased/SOLR-18402-consolidate-retry-classification.yml) and [post-response recovery](https://github.com/nick-boss-tech/solr/blob/69a8b232d461ab30d22e570410ebde0244723dc3/changelog/unreleased/solrj-preserve-acknowledged-update.yml).

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
