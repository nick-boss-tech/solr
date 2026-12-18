# [PR 5519](https://github.com/apache/solr/pull/5519) · Test: fix flaky CloudSolrClientCacheTest.testCaching

**No actionable finding**

The mock throws three transport exceptions before returning success. The lazy reference counts initial loading and subsequent refreshes. A previous refresh can finish before the next failure. An upper bound of two incorrectly excludes that sequence.

[CloudSolrClientCacheTest.java, line 140](https://github.com/apache/solr/blob/3cbd5781f6806f961a9ae212b2c9b65621ec702c/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L140) · [Captured diff](evidence/PR-5519/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 1 changed file |
| Head | `3cbd5781f6806f961a9ae212b2c9b65621ec702c` |
| Base reported by GitHub | `5ba0785b606f02e552604c069c76b8de327e175a` |
| Merge base | `5ba0785b606f02e552604c069c76b8de327e175a` |

## Architecture

The new bound allows the initial lookup plus one refresh per communication error. It preserves a ceiling while accepting sharing of work still in flight.

## Maintenance and reuse

The mock and existing provider suffice for this timing variation. This assertion alone would also pass with no deduplication. A deterministic test of sharing would need to hold a refresh open.

## Verification and description

The description matches the modeled retry path. The count is sampled on return, so it is limited evidence for asynchronous completion and says nothing about actual network performance.

[GitHub checks](evidence/PR-5519/checks.txt) at capture showed 1 skipped, 11 successful. [Snapshot](evidence/PR-5519/summary.txt) · [Conversation and reviews](evidence/PR-5519/metadata.json) · [Inline discussion](evidence/PR-5519/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.
