# [PR 5520](https://github.com/apache/solr/pull/5520) · SQL statements in request bodies

**Second-pass disposition · No separate actionable finding.** The configured body limit is effectively unlimited in the shipped configsets, but the existing form-encoded SQL path already uses that same operator-controlled default. This qualifies the author's response to the existing buffering thread; it is not a separate suggested duplicate comment. See the [second pass](second-pass-findings-and-sql-authz.md#pr-5520--sql-body-buffering).

| Item | Snapshot |
| --- | --- |
| State | Open |
| Head | [`368c5fc54869c0046d8fe5092097f7db00e80cba`](https://github.com/apache/solr/commit/368c5fc54869c0046d8fe5092097f7db00e80cba) |
| Base and merge base | `5ba0785b606f02e552604c069c76b8de327e175a` |
| Inspected main | `99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3` |

## Correctness and design

`getStatement` chooses a named parameter or a matching unnamed content stream, rejects conflicting nonblank inputs, and uses the existing read permission. It handles empty bodies, multipart parts and declared encodings. The separate `ContentStreamBase` change also affects other stream readers, so its charset parsing is wider than SQL; the included unit tests cover a quoted charset and a trailing parameter, not all possible media-type syntax.

The [body reader](https://github.com/apache/solr/blob/368c5fc54869c0046d8fe5092097f7db00e80cba/solr/modules/sql/src/java/org/apache/solr/handler/sql/SQLHandler.java#L270-L286) reads up to the configured form upload limit plus one into a byte array, then constructs a string. A [prior inline comment](https://github.com/apache/solr/pull/5520#discussion_r4974912221) already raised large-body buffering, and the [author replied](https://github.com/apache/solr/pull/5520#discussion_r4976085982) that the new limit prevents a large body being buffered in full. That reply is only true for installations with a suitably small configured limit. [`SolrConfig`](https://github.com/apache/solr/blob/368c5fc54869c0046d8fe5092097f7db00e80cba/solr/core/src/java/org/apache/solr/core/SolrConfig.java#L352-L359) treats omitted or `-1` as `Integer.MAX_VALUE` KB, and the shipped `_default`, `_multilingual`, and sample configsets use `-1`; the reader caps this at roughly 2 GiB. A large accidental upload can therefore allocate substantial heap before rejection in those configurations. This is a source-level risk, not a reproduced outage or a claim about frequency. The threat model assigns resource/rate limits to operators; I have not established an authorization-boundary violation.

The old `application/x-www-form-urlencoded` SQL path also buffers request parameters under the same default. The raw body can carry a large upload without URL encoding, but this review has not established a materially new resource guarantee or measured an outage. Maintainers can choose a SQL-specific finite default, rely on the existing operator-controlled limit and document the default, or use a different bounded/streaming approach. A new default may reject unusually large statements and needs an explicit compatibility choice. The existing discussion already owns the concern, so no duplicate inline comment is drafted here.

## Maintenance and verification

The HTTP test exercises both media types, conflicting and empty inputs, a quoted non-UTF-8 charset, a multipart part and an oversized body. Its configset sets the limit to 64 KiB, so it proves that configured boundary, not the effective default. Existing human feedback also questions some test choices. Captured GitHub checks show ten successes and five skipped approval checks. No Solr build, tests or formatting ran on Windows; no upstream action was taken.
