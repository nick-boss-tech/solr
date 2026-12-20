# Contribution preparation: post-response state refresh

Prepared 2026-12-20. This is a proposed description, not a public PR.

- Base: `apache/solr:main` at `9f8635aa711fb8757bcf11a9311dd5cce3fe8052`.
- Head: `nick-boss-tech/solr:solrj-acknowledged-response-submit` at `f6baf5c128b88b685d339f0d33400c8a703575b8`.
- Proposed status: draft; a human review has not been confirmed.
- The first submission commit `8c28b038ba05a3d70a3e10a885933eb7e1be1826` has exactly the tree of the Linux candidate `2d4c81784d95a5b73b08e91be9dd666af6115a7d`. The subsequent commit adds only the changelog fragment. Neither submission commit was itself run in the reported gate.
- Related issue [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341) proposes a broader request-level retry contract; this patch does not implement it. No existing ticket was established as an exact match. The changelog is deliberately not linked to an unrelated ticket; add the appropriate issue or PR link when known.
- Nick previously [said related retry-policy work would wait](https://github.com/apache/solr/pull/4829#issuecomment-5920255594) for PR 4829. This post-response fix addresses a different trigger but also prevents a replay and touches overlapping code. Whether offering it separately conflicts with that commitment needs Nick's direction. The PR remains open. No public PR has been opened.
- PR [5484](https://github.com/apache/solr/pull/5484) proposes last-known-state fallback. Simulated merges of the candidate against the current heads of PR 4829 and PR 5484 both conflict in `CloudSolrClientCacheTest`; the production file auto-merged but behavior was not tested together. Integration order and cache policy remain decisions for maintainers.
- The catch covers every `RuntimeException` from the refresh, including unexpected runtime failures, and logs at debug level. This avoids exposing a failure after an update response in the tested scenario, but can hide a programming failure. Consider whether narrower exceptions or stronger logging offer a better balance. The version hint and refresh failure were injected; the fixture used a real test cluster and non-leader-only routing, not a real outage. Frequency in production is unknown.
- Full repository checks, a natural outage, and the broader partially successful multi-route case have not been proved here. The archived receipt does not independently establish checkout identity; see the [evidence review](https://github.com/nick-boss-tech/solr/blob/500f0f7d140f63155e0446f8b766fbb9ea91e97d/reviews/solrj-postack-r2-review-20261220.md).

## Proposed title

CloudSolrClient: preserve an update response if state refresh fails

## Proposed PR body

🤖 *AI text below* 🤖 *(prepared on behalf of Nick Shanin)*

Draft: a human has not yet confirmed review and understanding of these changes.

Related work: [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341), [SOLR-18741](https://issues.apache.org/jira/browse/SOLR-18741).

## What happens today

**A refresh failure after a successful update response can trigger an update retry.** When the response carries a newer collection-state hint, `CloudSolrClient` refreshes its cache in the same retry scope as the request. If that refresh fails with a retryable error, an atomic increment can be sent and applied again.

## What this change does

**Return the received update response even if the subsequent refresh fails.** The client evicts the previous cached entry if it has not been replaced concurrently. Read refreshes and failures raised by the server remain on their existing retry paths. The refresh failure is logged at debug level.

## Proof

**The focused comparison shows the duplicate and its prevention.** On Linux on 2026-12-20, `CloudSolrClientCacheTest` passed 4/4 selected cases with the change; the control failed the two response-preservation cases and passed the two retry controls. `CloudReadRecoveryTest` passed 2/2 HTTP and ZooKeeper cases with one update send and counter value 1; the control recorded two sends and counter value 2 in each. SolrJ and core Spotless checks passed.

<details>
<summary>Verification details</summary>

The reported tested candidate was `2d4c81784d95a5b73b08e91be9dd666af6115a7d`, with control `83e0625f15dc99b298c6551cd6c12849b9a19115`. Submission commit `8c28b038ba05a3d70a3e10a885933eb7e1be1826` has the identical tree; the PR head adds only a changelog entry. The tests injected the state-version hint and provider failure against a real test cluster. The capture records supplied heads but does not independently establish checkout identity. [Evidence and limitations](https://github.com/nick-boss-tech/solr/blob/500f0f7d140f63155e0446f8b766fbb9ea91e97d/reviews/solrj-postack-r2-review-20261220.md); [archived test outputs](https://github.com/nick-boss-tech/solr/tree/36391822be77d48fec64e9e279ec52445e58fa51/evidence-solrj-post-ack-refresh-linux-r2-20261220/solrj-post-ack-refresh-linux-r2-20261220).

</details>

## A choice to check

**Prefer avoiding a repeated acknowledged write, while discarding the stale cache entry.** A subsequent request may fail if its state provider remains unavailable; retaining last-known state could improve availability at the cost of routing with stale information. The related [last-known-state proposal](https://github.com/apache/solr/pull/5484) explores that availability tradeoff. Would returning the response and evicting the old entry be the right default here?

## Limits

**This covers only failures after an update response.** It does not prevent all duplicate updates, settle replay after partial multi-shard delivery, or establish behavior during a natural provider outage. The broader retry and availability work can be followed separately.

Changelog: [acknowledged update recovery](https://github.com/nick-boss-tech/solr/blob/f6baf5c128b88b685d339f0d33400c8a703575b8/changelog/unreleased/solrj-preserve-acknowledged-update.yml).

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
