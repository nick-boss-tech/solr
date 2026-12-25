# Second pass on the SolrJ retry reply

25 December 2026 · AI-assisted review · Draft; nothing posted upstream

## Decision

Revise the proposed reply before posting. Address the lost randomized coverage in the recovery test directly. Keep the broader partial-update design example for a separate developer-list discussion. An upgrade operation's status lookup is related by the uncertain-outcome theme, but its administrative-task and retention semantics are a different contract, so it does not strengthen this particular reply enough to justify the detour.

## Premise checks

- [Smiley's comment](https://github.com/apache/solr/pull/5098#issuecomment-7776975230) describes randomized endpoint selection as a guard against a broad set of failures. The merged change sends post-cut updates only to leaders. His concern is not simply that one deterministic failure case is absent.
- [The dropped-connection test](https://github.com/apache/solr/pull/5543) provides complementary controlled load-balancer coverage; its update case is `@AwaitsFix` and does not restore randomized coverage in the recovery test. It demonstrates an ordering, not a general safe update-retry rule. Do not claim a replacement has already been implemented.
- [Smiley's earlier review](https://github.com/apache/solr/pull/4714#pullrequestreview-4875014616) supports a developer-list design discussion and warns that exception-based retry decisions may duplicate non-idempotent updates. It does not endorse a SIP, a framework, a specific fix or the scope of this draft. Discuss first; decide with maintainers whether a SIP is warranted.
- The [two-shard survey](https://github.com/nick-boss-tech/solr/blob/e20d55787b692956a29613e5bf7b44708d87ebb7/reviews/solrj-update-survey-20261222.md) reports two earlier controlled baseline runs: A=2, B=1 and caller success when an injected first attempt on B was reported unsent. The failure result A=1, B=0 was observed with an experimental guard, not the unchanged baseline. Retrying only B is an unproven design option, not a demonstrated solution. The experiment does not reproduce the original proxy-close race, establish current-main behavior, or estimate frequency. [Detailed decision record](https://github.com/nick-boss-tech/solr/blob/e20d55787b692956a29613e5bf7b44708d87ebb7/reviews/solrj-replay-policy-decision-r2.md).
- Stopping and returning a partial failure reduces silent replay but costs availability and can leave the application to reconcile. Route-only retry may preserve recovery but requires complete attempt histories, stable routing, reproducible bodies and the ability to account for outstanding and subsequent work. Neither option follows from the test alone.
- The count of 22 tickets adds breadth but no direct answer to the reviewer's concern; the inventory is useful background, including existing fixes. No independent recount was performed in this pass. Avoid presenting it as evidence of a single defect or as support for a framework.

## Suggested reply on the merged recovery-test PR

> 🤖 *AI text below*
>
> @dsmiley, I see the concern: my change takes the disconnected replica out of the post-cut client's choices, so this test no longer provides that randomized coverage. The focused [dropped-connection test](https://github.com/apache/solr/pull/5543) exercises a particular case but doesn't replace the wider coverage.
>
> What would be the best way to restore the randomized coverage while keeping the recovery test useful? I'll also take the broader retry-safety question to the developer list, as you suggested in [the earlier review](https://github.com/apache/solr/pull/4714#pullrequestreview-4875014616).

This is a draft, not a commitment that a replacement test exists or a request to retry all failed updates. Check live discussion for additional replies before any authorized post.

## Separate developer-list question

Use the two-shard case as a controlled example of a different retry boundary from the failed endpoint in the recovery test. Cite the exact revisions and tests; distinguish baseline and guard outcomes and known-unsent from unknown delivery. Ask whether maintainers prefer reporting a partial failure, or recovering only provably untouched work where technically possible, and what compatibility and availability costs matter. Include controls for safe first-send failover, lost responses, multiple endpoints, concurrent attempts, one-shot bodies, and intervening writes. Treat a SIP as a possible outcome of discussion, not a prerequisite or an already agreed design.

This was a review of the proposed comment and its stated evidence, not a full review of the merged source patch or an independent rerun. No Linux tests, public comments or other upstream writes were performed.
