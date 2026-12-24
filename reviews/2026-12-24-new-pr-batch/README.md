# Apache Solr PRs 5512–5559 · December 24, 2026

The range has 48 PRs. Twenty lacked an earlier review in the archive and received a source pass here; 28 had an existing archived review and were not re-reviewed. Ten of the newly assessed PRs had already merged when selected. The [second pass](second-pass-findings-and-sql-authz.md) reassesses the findings and completes the requested source review of 5549; runtime and security-proof limits remain explicit.

## Findings and decisions

| PR | State at capture | Assessment |
| --- | --- | --- |
| [5551](PR-5551-review.md) | Open | Overlapping callbacks can race after synchronization is removed, potentially releasing a replica wait early. Draft inline comment; not reproduced. |
| [5547](PR-5547-review.md) | Open draft | Design question: a reconnect can yield cached state with a true connectivity flag. The draft asks whether the flag means connectivity or fallback; not reproduced. |
| [5520](PR-5520-review.md) | Open | Separate buffering finding withdrawn: the preexisting form path uses the same operator-controlled unlimited default. Existing thread covers the concern. |
| [5549](PR-5549-review.md) | Merged | Source review complete: method-specific and non-HTTP compatibility choices, plus limits of synthetic contexts. No vulnerability established or runtime test performed. |

The other newly assessed PRs are [5512](PR-5512-review.md), [5514](PR-5514-review.md), [5515](PR-5515-review.md), [5517](PR-5517-review.md), [5522](PR-5522-review.md), [5531](PR-5531-review.md), [5533](PR-5533-review.md), [5546](PR-5546-review.md), [5548](PR-5548-review.md), [5550](PR-5550-review.md), [5552](PR-5552-review.md), [5553](PR-5553-review.md), [5555](PR-5555-review.md), [5556](PR-5556-review.md), [5558](PR-5558-review.md), and [5559](PR-5559-review.md). Their no-finding conclusions are bounded by the stated review scope, particularly the large schema and readiness-report changes.

## Already reviewed

The earlier archive contains reviews for 5513, 5516, 5518, 5519, 5521, 5523–5530, 5532, 5534–5545, 5554 and 5557. See the [December 18](https://github.com/nick-boss-tech/solr/tree/code-review/reviews/2026-12-18-pr-batch), [December 21](https://github.com/nick-boss-tech/solr/tree/code-review/reviews/2026-12-21-pr-batch), [December 23](https://github.com/nick-boss-tech/solr/tree/code-review/reviews/2026-12-23-pr-batch) and [December 24](https://github.com/nick-boss-tech/solr/tree/code-review/reviews/2026-12-24-pr-batch) batches. Those reviews do not certify a later head.

## Evidence limits

Captured GitHub PR metadata, discussion, checks and diffs are under `evidence/`. All 20 fetched PR refs matched the captured heads. The open heads were refreshed after review. Historical GitHub check failures are preserved: notably 5515's precommit and 5522's Windows CATS failed at capture. No Solr compilation, tests or formatting ran on Windows, and no upstream comment or review was submitted. Source-level race scenarios are not executed reproductions.
