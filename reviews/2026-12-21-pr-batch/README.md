# Apache Solr reviews · December 21, 2026

**[Second pass on all four findings](second-pass-four-findings.md)** · Raise the polling race on 5544 and keep the low-priority portability comment on 5542. The 5543 assertion is optional. The 5541 schema comment is withdrawn.

| Review | Subject | Assessment | GitHub checks |
| --- | --- | --- | --- |
| [5538](PR-5538-review.md) | CLI file posting | File count and exit status now agree for rejected submissions. | 11 passed, 2 failed, 1 skipped |
| [5539](PR-5539-review.md) | Schema metadata | Merged. No new follow-up on Boolean spellings. | 13 passed |
| [5540](PR-5540-review.md) | Update log metrics | The metrics describe older retained logs. | 10 passed |
| [5541](PR-5541-review.md) | Kotlin client | Schema comment withdrawn. Coordinate the shared date changes with 5544. | 12 passed |
| [5542](PR-5542-review.md) | Paused proxy cleanup | Low. The socket test can mix IPv6 and IPv4 loopback. | 10 passed |
| [5543](PR-5543-review.md) | Jetty failover | Low. An optional port assertion would establish which attempt triggered the callback. | 9 passed, 1 failed |
| [5544](PR-5544-review.md) | V2 dates and replication | Medium. Concurrent disable can duplicate the v1 polling key. | 11 passed, 1 skipped |
| [5545](PR-5545-review.md) | Nightly file fetches | New responses isolate the successful fetches. | 10 passed |

## Merge order

[5541](PR-5541-review.md) and [5544](PR-5544-review.md) each merge cleanly with the inspected main. The heads contain identical versions of SolrJacksonMapper and its test. A separate Git merge simulation between the two heads conflicts in [the upgrade note](https://github.com/apache/solr/blob/3d46f5fb68e8b42b10f37a5884b3363cc7a4d558/solr/solr-ref-guide/modules/upgrade-notes/pages/major-changes-in-solr-10.adoc#L189-L198). Preserve the full replication migration text and apply the serializer once. The smaller proxy cleanup in [5542](PR-5542-review.md) would let 5543 remove its manual latch workaround.

## Review scope

The range includes every pull request from 5538 through the newest at capture, including merged PR 5539. Each review compares the fetched head with its Git merge base and checks drift against [main](https://github.com/apache/solr/commit/b72611dff06fa3de2b1b6b38016ff3fc511626ac). The file sets, hunk coordinates, additions and deletions agree with the captured GitHub diffs. The six linked Jira issues, existing conversations, inline threads and CI were checked. The [coordination snapshot](https://github.com/nick-boss-tech/solr/tree/a4629354e4a229d5f56abed5e6964e279ed84dd8) includes a separate SolrJ audit. Its evidence does not verify these heads.

The failed cloud jobs on 5538 and 5543 report ZkControllerTest leaks. Windows CATS on 5538 reports SslTest failures. The logs do not implicate the changed paths. See each review for direct links. Checks are a snapshot and author test reports are attributed separately.

This Windows review left source unchanged. No compilation, tests or formatting ran. See the [second pass](second-pass-four-findings.md) for current comment drafts. None was staged or submitted upstream.
