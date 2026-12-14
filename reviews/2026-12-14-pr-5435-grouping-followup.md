# Distributed grouping with a docValues-only unique key: follow-up

Reviewed 2026-12-14 for [PR 5435](https://github.com/apache/solr/pull/5435), head `51d715de123412fb70a31e01b04e58c51741f0d9`, base `5ecca7a5102752720954f623a483014a2377437c`. The PR was open with no conversation comments, reviews, or inline comments when checked. No checks were reported. This is a review, not an upstream comment or implementation.

## Assessment

The patch is useful: the matched Linux probe shows `group.field` and `group.query` with `fl=id` failing on the base and passing at the head. It does not support every documented combination of a non-stored, docValues unique key and field list. With `id` indexed, `stored=false`, `docValues=true`, and `useDocValuesAsStored=false`, both grouped modes at the head fail with a null pointer for `fl=*` and an omitted `fl`. Ordinary distributed search also fails for those field lists on both base and head. These are existing failures, not a regression introduced by the patch. One base `group.field` / `fl=*` probe encountered a transport connection refusal, so that particular base case does not establish a product NPE.

The new [IndexSchema warning](https://github.com/apache/solr/blob/51d715de123412fb70a31e01b04e58c51741f0d9/solr/core/src/java/org/apache/solr/schema/IndexSchema.java#L617) stops warning about distributed search whenever the non-stored unique key has docValues, including the tested configuration that still fails for the default field list. This is the attributable change worth raising. The old warning was broad too: `fl=id` now works and the patch improves behavior. An accurate conditional warning about remaining limitations is preferable to an unqualified statement that distributed search never works. Whether to broaden this PR to cover the remaining case or handle it separately is the maintainer's scope decision.

The [reference guide](https://github.com/apache/solr/blob/51d715de123412fb70a31e01b04e58c51741f0d9/solr/solr-ref-guide/modules/indexing-guide/pages/docvalues.adoc#L116-L120) says non-stored docValues fields with `useDocValuesAsStored=false` can be explicitly requested but do not match `*`. The [query guide](https://github.com/apache/solr/blob/51d715de123412fb70a31e01b04e58c51741f0d9/solr/solr-ref-guide/modules/query-guide/pages/common-query-parameters.adoc#L209-L227) identifies `*` as the default. In the grouped fetch phase, `StoredFieldsShardRequestFactory` treats the wildcard as returning the ID and does not add it explicitly; `StoredFieldsShardResponseProcessor` then dereferences the absent ID. Captured shard requests and single-shard control responses match that explanation. Any implementation must preserve the external field-list contract: adding an internal ID should not cause it to leak into the returned wildcard document.

The contributor's own tests pass, including `fl=*`, but their schema uses schema version 1.7 and leaves `useDocValuesAsStored` at its default true. That is a normal and valuable case, and this evidence does not establish how common the false setting is in production. The two-shard probe uses a string unique key, one Linux aarch64 host and one seed; it does not establish all field types or general flake resistance. Jira issue text could not be checked because the Jira server returned an error; the PR description and code supplied the scope used here.

## Evidence

- [Original review](https://github.com/nick-boss-tech/solr/blob/f7498a884d1d9ad152244546bc41142a7f1d9cba/reviews/2026-12-12-pr-batch/PR-5435-review.md); [probe receipt](https://github.com/nick-boss-tech/solr/blob/0b9c503b14f6c26b8124c66f3c162182d56aca82/records/receipt/review-grouping-docvalues-wildcard-linux-r1-receipt.json); [probe report](https://github.com/nick-boss-tech/solr/blob/0b9c503b14f6c26b8124c66f3c162182d56aca82/records/report/review-grouping-docvalues-wildcard-linux-r1.json).
- [Evidence archive](https://github.com/nick-boss-tech/solr/blob/c9dc62e75749f0be75eab58ad9cf5c4dd15f81e1/records/evidence/review-grouping-docvalues-wildcard-linux-r1-evidence.tar.gz), independently SHA-256 verified as `a27bed8ed2f99ef5175af3fa847f148c3a65a30ee81fe3311547bd22c8a63296`. It contains the probe, schema, original XML, output and request logs. Probe source SHA-256 `facb70cd685b07d2dfb28c5e7041645927ae11ae09c3a7068936259d98547d9a`; schema SHA-256 `bf580a36669a9cc7633d3ea62391a1fbf1a4241ddcc8d298d6740aaafbd7197d`.
- Contributor test: 3 tests, zero failures or skips at head, seed `5435DEC12`. Matched probe: base and head, seed `5435DEC13`, 10 documents, two shards; both probe legs exit 1 on recorded cases. Earlier compile and test security-policy setup failures are separate from the recorded probe runs. No tests were run on Windows during this follow-up.

## Proposed inline comment — unpublished

Anchor: `solr/core/src/java/org/apache/solr/schema/IndexSchema.java`, new line 617, on the warning that mentions only MoreLikeThis. Submit as a review comment only after Nick authorizes it.

> 🤖 *AI text below* 🤖
>
> I tried a two-shard schema with an indexed unique key using `stored=false`, `docValues=true`, and `useDocValuesAsStored=false`. With this patch, both `group.field` and `group.query` work when `fl=id`, but still throw a null pointer for `fl=*` or an omitted `fl` (the default). Plain distributed search also fails for those field lists on the base, so this is an existing gap rather than a regression in the grouping change. The new test uses the default `useDocValuesAsStored=true`. [Test details and output](https://github.com/nick-boss-tech/solr/blob/c9dc62e75749f0be75eab58ad9cf5c4dd15f81e1/records/evidence/review-grouping-docvalues-wildcard-linux-r1-evidence.tar.gz).
>
> Could the warning retain a qualified distributed-search warning for `useDocValuesAsStored=false`, unless support for the default field list is addressed here? The explicit-ID fix is useful on its own; the remaining support could also be handled separately.

This wording leaves the scope decision to the maintainer and does not assert that every request or every docValues schema fails. It also avoids proposing an internal `fl` edit without verifying that the ID stays hidden from the client.
