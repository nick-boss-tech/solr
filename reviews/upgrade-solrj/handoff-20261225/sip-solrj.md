# SolrJ update delivery and retries

Unnumbered SIP discussion draft · 25 December 2026 · [Paused handoff](README.md) · [Developer list draft](communications.md#developer-list-draft)

**Decision requested.** When one shard may already have applied an update and another is demonstrably untouched, should SolrJ return a partial failure or try to complete the untouched work? What should callers learn when the outcome cannot be established?

## Motivation and proposed boundary

An application increments counters on A and B. A succeeds. B fails before sending. [Earlier controlled runs](failure-investigation.md#partial-application-across-shards) show success with A incremented twice after whole-batch replay, and incomplete work with an error under a guard. Stopping can also disrupt useful recovery. Current-main reproduction and the prevalence of affected applications remain open.

**Proposed default for discussion.** Preserve bounded recovery before dispatch when the client can reproduce the request. Once part of a non-idempotent update may have applied, prevent automatic whole-request replay unless the operation has an explicit safe replay contract. Apply the same reasoning at endpoint failover and at the outer Cloud retry. Refreshing stale routing information can still benefit later requests.

| Information available | Proposed behavior | Caller consequence |
| --- | --- | --- |
| All relevant attempts are known unsent and the body is intact | Retry within the existing deadline and attempt budget, preserving cancellation. | Ordinary failover can succeed. |
| A completed, B never sent | Initially return partial failure. Consider B alone if its identity, ordering and payload are intact and all attempts are accounted for. | Reconcile B without repeating A. |
| A reply disappears or a sibling may still apply | Preserve ambiguity and original cause. No inference from an exception name alone. | A caller may have to inspect state or reconcile externally. |
| The client has consumed a one-shot input | Refuse an incomplete resend. | Surface the delivery limit instead of success with missing IDs. |

A request may have side effects hidden behind server processors. A document ID, HTTP verb, cached route or observed status code alone cannot establish replay safety. Investigate [transport classification](https://issues.apache.org/jira/browse/SOLR-18402), [request semantics](https://issues.apache.org/jira/browse/SOLR-18341) and [attempt limits](https://issues.apache.org/jira/browse/SOLR-18613) separately. Keep [the existing hold](https://github.com/apache/solr/pull/4829#issuecomment-5920255594).

## Choices for maintainers

1. Can existing exceptions carry enough trustworthy information about completed, unattempted and unknown work? Add a structured outcome only if a named caller needs it. Avoid reporting per-item success from route-level evidence.
2. Which existing recovery cases would be unacceptable to lose? Should the first change be limited to a split update after success on another route? Keep first-route failures, 503 responses and ordinary reads as separate controls.
3. Who may explicitly permit replay, and what happens with a generic request, an old client or an unknown handler? Specify compatibility for synchronous and asynchronous calls. Document applications that currently retry any exception.

## Evidence, rollout and stop condition

The J3 reviewer returns the [matched comparison](failure-investigation.md#partial-application-across-shards), including dropped replies, consumed bodies, alternate endpoints and collection recreation. Record wrong effects alongside newly exposed failures. Give a public caller example and the strongest contrary case for each proposed change.

Start with test coverage and documented behavior. If a default changes, provide migration examples, release scope and a rollback plan that identifies the duplicate risk of restoring the prior behavior. Keep J1's first-send omission independent. No durable server ledger, upgrade coordinator or general transaction API belongs in this proposal.

**Stop** if an existing issue and narrow regression settle the decision. Use the [SIP process](https://cwiki.apache.org/confluence/spaces/SOLR/pages/135862979/Solr+Improvement+Proposals) if maintainers want a common public retry contract or a significant change in defaults. [The design invitation](https://github.com/apache/solr/pull/4714#pullrequestreview-4875014616) establishes the case for discussion only.
