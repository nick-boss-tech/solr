# Apache Solr PRs 5499–5540

Reviewed December 18, 2026. Of 42 PRs, 12 had merged and nine open PRs already had a review. This batch covers the remaining 21, including drafts. Bot feedback and author replies alone did not exclude a PR. [PR 5540 received an independent approval](https://github.com/apache/solr/pull/5540#pullrequestreview-6419496609) during the pass.

## Findings to consider

- [5537](PR-5537-review.md) can overwrite metadata changed since the page loaded, even when the final read and write happen without interruption. The guide describes a shorter window.
- [5527](PR-5527-review.md) can reuse an old Docker test result when only the selected image changes.
- [5526](PR-5526-review.md) can direct an operator to an old dump or a tool error after startup fails.
- [5539](PR-5539-review.md) changes Boolean precedence on six schema reads. Its sibling draft preserves the raw values. The compatibility choice remains open.
- [5525](PR-5525-review.md) advertises a different CLI invocation from the two implementations. [5536](PR-5536-review.md) overstates the evidence of a leak.

[5513](PR-5513-review.md) already acknowledges a missing concurrency check. [5524](PR-5524-review.md) has existing threads on process ownership and failure reporting. Repeating these points upstream would add little.

## Reviews

| PR | State | Subject | Assessment |
| --- | --- | --- | --- |
| [5513](PR-5513-review.md) | Open draft | Bound shared executor work per request | Coverage gap already acknowledged |
| [5516](PR-5516-review.md) | Open | Fall back to default response writer when wt is omitted | No actionable finding |
| [5518](PR-5518-review.md) | Open | CI: Remind committers to set a Milestone for backport automation | Checkout failures limit verification |
| [5519](PR-5519-review.md) | Open | Test: fix flaky CloudSolrClientCacheTest.testCaching | No actionable finding |
| [5521](PR-5521-review.md) | Open | Add v2 API for SQL queries | No new actionable finding |
| [5523](PR-5523-review.md) | Open | Always show a message in the admin UI error banner | No actionable finding |
| [5524](PR-5524-review.md) | Open | Fix CATS flakes on Windows and keep failure snapshots | Existing threads remain relevant |
| [5525](PR-5525-review.md) | Open | Add bin/solr assert --cloud-nodes N | PR description disagrees with both parsers |
| [5526](PR-5526-review.md) | Open draft | Say why a Solr node failed to start, and probe Java less | Low · A failed dump can be reported as successful |
| [5527](PR-5527-review.md) | Open draft | Add a Docker test for SolrCloud on an external ZooKeeper ensemble | Medium · Gradle can reuse a result for different Docker images |
| [5528](PR-5528-review.md) | Open | {!vectorSimilarity} decay param for Lucene's adaptive graph traversal | No actionable finding |
| [5529](PR-5529-review.md) | Open | Remove unused name attribute from directoryFactory in configs | No source finding · CI unresolved |
| [5530](PR-5530-review.md) | Open | Stop blank-line drift in the generated CLI pages | No actionable finding |
| [5532](PR-5532-review.md) | Open | [child] sorts children by score | No actionable finding |
| [5534](PR-5534-review.md) | Open | Build: Fix 'gradlew tidy check' rat vs versionCatalogFormat ordering | No actionable finding |
| [5535](PR-5535-review.md) | Open | Keep child documents when RealTime Get rebuilds a block for an atomic update | No actionable runtime finding |
| [5536](PR-5536-review.md) | Open | Close Files.walk stream in IndexFetcher.makeTmpConfDirFileList | Correct cleanup · Leak claim overstated |
| [5537](PR-5537-review.md) | Open draft | Admin UI support for schema metadata | Medium · A stale editor can erase newer metadata |
| [5538](PR-5538-review.md) | Open | count only successfully indexed files in solr post | No actionable finding for file mode |
| [5539](PR-5539-review.md) | Open draft | Declare includeMetadata and showSolrMetadata on the v2 field, dynamic field and field type APIs | Compatibility decision · Raw v2 Boolean values change |
| [5540](PR-5540-review.md) | Open | Improve documentation and help text for update log "remaining" metrics | No actionable finding · Independent approval arrived during review |

## Exclusions

- Merged when selected — [5504](https://github.com/apache/solr/pull/5504), [5506](https://github.com/apache/solr/pull/5506), [5507](https://github.com/apache/solr/pull/5507), [5509](https://github.com/apache/solr/pull/5509), [5510](https://github.com/apache/solr/pull/5510), [5511](https://github.com/apache/solr/pull/5511), [5514](https://github.com/apache/solr/pull/5514), [5515](https://github.com/apache/solr/pull/5515), [5517](https://github.com/apache/solr/pull/5517), [5522](https://github.com/apache/solr/pull/5522), [5531](https://github.com/apache/solr/pull/5531), [5533](https://github.com/apache/solr/pull/5533).
- Existing [December 14 archive](https://github.com/nick-boss-tech/solr/tree/428a587f2c5572f139ada92e76563bee0fb19903/reviews/2026-12-14-latest-pr-batch) — [5499](https://github.com/nick-boss-tech/solr/blob/428a587f2c5572f139ada92e76563bee0fb19903/reviews/2026-12-14-latest-pr-batch/PR-5499-review.md), [5500](https://github.com/nick-boss-tech/solr/blob/428a587f2c5572f139ada92e76563bee0fb19903/reviews/2026-12-14-latest-pr-batch/PR-5500-review.md), [5501](https://github.com/nick-boss-tech/solr/blob/428a587f2c5572f139ada92e76563bee0fb19903/reviews/2026-12-14-latest-pr-batch/PR-5501-review.md), [5502](https://github.com/nick-boss-tech/solr/blob/428a587f2c5572f139ada92e76563bee0fb19903/reviews/2026-12-14-latest-pr-batch/PR-5502-review.md), [5503](https://github.com/nick-boss-tech/solr/blob/428a587f2c5572f139ada92e76563bee0fb19903/reviews/2026-12-14-latest-pr-batch/PR-5503-review.md), [5505](https://github.com/nick-boss-tech/solr/blob/428a587f2c5572f139ada92e76563bee0fb19903/reviews/2026-12-14-latest-pr-batch/PR-5505-review.md). These records explain selection. They do not certify later revisions.
- Independent GitHub reviews — [5508](https://github.com/apache/solr/pull/5508) by dsmiley and HoustonPutman, [5512](https://github.com/apache/solr/pull/5512) by risdenk and [5520](https://github.com/apache/solr/pull/5520#pullrequestreview-6411789695) by dsmiley.

## Evidence and limits

All 21 fetched PR refs matched their captured head SHAs. The reviews use the merge-base diff, with path comparisons against [main](https://github.com/apache/solr/commit/9bc9b0b167a336a5090169ea623ef63502762c6c). The [coordination snapshot](https://github.com/nick-boss-tech/solr/tree/1af0bec88659552953a6317d90901928c9e95633) contained no matching gate receipt. This was a standalone source review. There were no source edits, local builds, test runs, formatting runs or upstream posts. Suggestions in the records are drafts only.

GitHub showed failed checks on 5518, 5526, 5529 and 5537. The individual reviews distinguish checkout failures, observed test failures and unknown causes. Workflows on 5528, 5532, 5535, 5536, 5538 and 5540 required maintainer action. Those are unexecuted checks. No review here constitutes merge approval.
