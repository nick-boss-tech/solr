# Open Solr PR review coverage, December 12, 2026

Snapshot: 22:33 UTC. GitHub's first two pages of open apache/solr pull requests, default newest-first ordering, 25 per page. PRs can move between pages as the listing changes.

Compared the listing with completed local review records in research/branch-reviews and the fork code-review branch, including its concurrent update at `3500e07dffb8455018d168c1b04a7674711051ff`. A related issue review, a mention, an assignment, or a captured snapshot alone does not establish a review of the actual PR. This is historical review coverage, not confirmation that current heads were reviewed.

## No review of the PR found

| Page | PR | Title | Author | State |
|---|---|---|---|---|
| 1 | [5490](https://github.com/apache/solr/pull/5490) | AGENTS.md: PR descriptions should follow the PR template | dsmiley | Open |
| 1 | [5489](https://github.com/apache/solr/pull/5489) | SolrTestCase: cap test suites at 5 minutes | dsmiley | Open |
| 1 | [5488](https://github.com/apache/solr/pull/5488) | AssertToolTest: use a closed local port instead of www.google.com | dsmiley | Open |
| 1 | [5486](https://github.com/apache/solr/pull/5486) | SOLR-18703: Describe the default configsets with schema metadata | sigram | Open |
| 1 | [5485](https://github.com/apache/solr/pull/5485) | SOLR-18749: Label managed-resource request metrics with their core | sarkaramrit1993 | Draft |
| 1 | [5478](https://github.com/apache/solr/pull/5478) | Migration: Full rewrite of the Solr CLI | malliaridis | Draft |
| 1 | [5470](https://github.com/apache/solr/pull/5470) | Reflection writer: don't fail a response because a value's class isn't public | dsmiley | Draft |
| 2 | [5465](https://github.com/apache/solr/pull/5465) | SOLR-18731: Build collections offline as incremental backups | HoustonPutman | Open |
| 2 | [5450](https://github.com/apache/solr/pull/5450) | SOLR-18728: Add rolling-restart stability test | gerlowskija | Open |
| 2 | [5445](https://github.com/apache/solr/pull/5445) | SOLR-18727: Keep TLOG commitWithin hard commits across core reloads | liangkaiwen | Open |
| 2 | [5444](https://github.com/apache/solr/pull/5444) | Validate changelog author names | dsmiley | Open |
| 2 | [5443](https://github.com/apache/solr/pull/5443) | SOLR-13837: Audit log the request body of admin requests | janhoy | Draft |
| 2 | [5442](https://github.com/apache/solr/pull/5442) | SOLR-15358: CurrencyFieldType writes docValues for its sub-fields | aadrian | Open |
| 2 | [5440](https://github.com/apache/solr/pull/5440) | SOLR-16750: Grouping on EnumFieldType returns enum names | aadrian | Open |
| 2 | [5439](https://github.com/apache/solr/pull/5439) | SOLR-18726: PKI auth signature profiles and SolrAuthV3 header | janhoy | Open |
| 2 | [5436](https://github.com/apache/solr/pull/5436) | SOLR-14649: Package manager verifies SHA512 signatures, SHA1 is opt-in | janhoy | Open |
| 2 | [5435](https://github.com/apache/solr/pull/5435) | SOLR-17155: Distributed grouping with a docValues-only uniqueKey | aadrian | Open |
| 2 | [5434](https://github.com/apache/solr/pull/5434) | SOLR-17694: Write ZooKeeper session ID unsigned in election node names | aadrian | Open |
| 2 | [5433](https://github.com/apache/solr/pull/5433) | SOLR-18453: Deprecate json.command param; accept application/vnd.solr.commands+json | janhoy | Open |
| 2 | [5429](https://github.com/apache/solr/pull/5429) | [WIP] - fix CVE-2026-108106  | pranitatiwari-per | Draft |
| 2 | [5428](https://github.com/apache/solr/pull/5428) | SOLR-18712: use MatchAllDocsQuery/MatchNoDocsQuery INSTANCE | iprithv | Open |
| 2 | [5427](https://github.com/apache/solr/pull/5427) | SOLR-18722: REPLACENODE & MIGRATEREPLICAS account for nondata nodes | richardbadman | Open |
| 2 | [5424](https://github.com/apache/solr/pull/5424) | Add Aspen GH workflow + badge in README | jnioche | Open |
| 2 | [5423](https://github.com/apache/solr/pull/5423) | SOLR-18636: Enable graceful shutdown by default | gerlowskija | Open |
| 2 | [5411](https://github.com/apache/solr/pull/5411) | SOLR-18670: skip already-failed async Collection API sub-requests | iprithv | Open |
| 2 | [5408](https://github.com/apache/solr/pull/5408) | Adopt Apache Magpie for the security workflow | dsmiley | Open |
| 2 | [5406](https://github.com/apache/solr/pull/5406) | SOLR-18190: Add Collections API UPGRADEINDEX to upgrade a collection's index in place | rahulgoswami | Draft |
| 2 | [5405](https://github.com/apache/solr/pull/5405) | SOLR-18682: Continue the caller's trace in Overseer Collection API commands | sarkaramrit1993 | Open |
| 2 | [5402](https://github.com/apache/solr/pull/5402) | SOLR-18692: commitWithin no longer delays a commit past autoCommit / autoSoftCommit maxTime | liangkaiwen | Open |
| 2 | [5399](https://github.com/apache/solr/pull/5399) | SOLR-18650: Windows example nodes keep the caller's SOLR_* settings | janhoy | Open |
| 2 | [5397](https://github.com/apache/solr/pull/5397) | SOLR-18648: bin/solr.cmd returns the auth tool's exit code | janhoy | Open |

The December 10 batch explicitly skipped PR 5465 for size and PRs 5470 and 5478 as drafts; PR 5478 was also a large CLI rewrite. Local reviews of fork branches for SOLR-15358 and SOLR-17155 predate PRs 5442 and 5435 and examined separate branches, so these do not establish a review of the present contributor PRs. The SOLR-15358 local record is `research/branch-reviews/round-28/SOLR-15358-review.md`. The SOLR-17155 record is `research/branch-reviews/round-28/SOLR-17155-review.md`.

## Previously reviewed PRs

[5495](https://github.com/apache/solr/pull/5495), [5494](https://github.com/apache/solr/pull/5494), [5493](https://github.com/apache/solr/pull/5493), [5492](https://github.com/apache/solr/pull/5492), [5484](https://github.com/apache/solr/pull/5484), [5483](https://github.com/apache/solr/pull/5483), [5481](https://github.com/apache/solr/pull/5481), [5480](https://github.com/apache/solr/pull/5480), [5479](https://github.com/apache/solr/pull/5479), [5476](https://github.com/apache/solr/pull/5476), [5475](https://github.com/apache/solr/pull/5475), [5474](https://github.com/apache/solr/pull/5474), [5471](https://github.com/apache/solr/pull/5471), [5469](https://github.com/apache/solr/pull/5469), [5468](https://github.com/apache/solr/pull/5468), [5467](https://github.com/apache/solr/pull/5467), [5463](https://github.com/apache/solr/pull/5463).

The fork's [December 10 batch](https://github.com/nick-boss-tech/solr/blob/2848be0eb23e2d3ddcb7027feec9f10ebfbe3500/reviews/2026-12-10-pr-batch/README.md) covers the December 10 entries; individual reviews of 5492–5495 are in [the December 12 batch](https://github.com/nick-boss-tech/solr/tree/2848be0eb23e2d3ddcb7027feec9f10ebfbe3500/reviews/2026-12-12-pr-batch). [PR 5487](https://github.com/nick-boss-tech/solr/blob/3500e07dffb8455018d168c1b04a7674711051ff/reviews/2026-12-12-pr-5487-review.md) also has a review, published on the fork during this scan. PR 5463 has a local review at `research/branch-reviews/2026-12-07-pr-batch/PR-5463-review.md`.

## Nick's own PRs tracked separately

[5491](https://github.com/apache/solr/pull/5491) and [5487](https://github.com/apache/solr/pull/5487) are drafts authored by nick-boss-tech. PR 5487 has a [full source review](https://github.com/nick-boss-tech/solr/blob/3500e07dffb8455018d168c1b04a7674711051ff/reviews/2026-12-12-pr-5487-review.md); its earlier [slice review](https://github.com/nick-boss-tech/solr/blob/2848be0eb23e2d3ddcb7027feec9f10ebfbe3500/reviews/multiauth-single-scheme-authorization.md) covers only the single-scheme authorization branch.
