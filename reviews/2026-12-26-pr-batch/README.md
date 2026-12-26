# Solr PRs 5560 through 5562 · 26 December 2026

Reviewed all three open, non-draft PRs. The independent pass on 5560 includes its earlier approval. Each review links to the captured diff, checks and discussion.

| PR | Head | Prior review | Assessment |
| --- | --- | --- | --- |
| [5560](PR-5560-review.md) | [d8f4c431](https://github.com/apache/solr/pull/5560) | [Approved on this head](https://github.com/apache/solr/pull/5560#pullrequestreview-6501842236) | **Needs work.** The change redirects plaintext health probes to dedicated TLS ports on dual-port ensembles. |
| [5561](PR-5561-review.md) | [bc514613](https://github.com/apache/solr/pull/5561) | None found | **Close.** Clarify the null exception and release history. |
| [5562](PR-5562-review.md) | [61b61ced](https://github.com/apache/solr/pull/5562) | None found | **Needs work on the test.** Keep each index in one segment for the expected run boundaries. |

The fetched heads matched the [captured evidence](evidence/). The comparison target was [main at 00452236](https://github.com/apache/solr/commit/004522363321349776d0082f0573027d718d536b). Each diff was checked from its own merge base. The [prior review archive](https://github.com/nick-boss-tech/solr/tree/08eab82ca5bdd3937d14013f3923c57a9a6b2b81/reviews) and [coordination records](https://github.com/nick-boss-tech/solr/tree/8cd91275e54732ce88c95fcd524ab34e5ea984af/records) yielded no matching earlier standalone review or Linux receipt. Automated comments were counted separately from reviews.

These are source reviews with GitHub CI snapshots. No Solr builds, tests, formatting, live probes, source edits or upstream submissions were performed.

This folder also contains a [separate review of PR 5563](PR-5563-review.md) outside this batch.
