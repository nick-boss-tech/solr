# Second pass: grouped search and the schema warning

2026-12-14. This reassesses the [prior follow-up and draft](https://github.com/nick-boss-tech/solr/blob/9a60f96054ad1e6d9ec4eb7122d1667d502996ee/reviews/2026-12-14-pr-5435-grouping-followup.md). PR 5435 remains open at head `51d715de123412fb70a31e01b04e58c51741f0d9` and base `5ecca7a5102752720954f623a483014a2377437c`, with no conversation comments, reviews or inline comments; no checks were reported. No upstream review was submitted.

## Reconsidered conclusion

The observed gap is real in the recorded Linux test, but the first follow-up's framing of the warning needs care. The changed warning **omits** the distributed-search warning when a non-stored unique key has docValues; it does not affirmatively say all distributed searches work. The loss of a diagnostic for requests that still fail is a useful review question, not proof that operators rely on the warning or that the omitted text violates a formal warning contract. The PR description, however, also describes support broadly without identifying this field-list limitation.

The strongest counterargument is that this PR fixes a real first-phase grouping failure, its tested default schema setting works, and fixing an unrelated existing distributed-search limitation could expand its scope substantially. Also the old message says distributed search will not work even for cases that do work, so simply retaining that message would be misleading. A conditional, qualified warning about default or wildcard field lists would preserve useful information without claiming all distributed search fails; a documented limitation and separate fix are alternatives. Which treatment belongs in this PR is the maintainer's decision. This is a narrowly scoped review question; no severity or assertion of known production reliance is warranted.

## Evidence and constraints checked again

The archived test fixture sets `id` indexed, `stored=false`, `docValues=true`, `useDocValuesAsStored=false` and uses two shards, 10 documents, and string IDs. The probe sends `fl=id`, `fl=*` and omitted `fl` to regular search, `group.field` and `group.query`. At head both grouped explicit-ID requests pass and all four grouped wildcard/omitted requests throw an NPE. On the base, grouped `fl=id`, `group.query` with wildcard/omitted, and `group.field` with omitted `fl` fail earlier during ID serialization. The base `group.field` wildcard case reports a connection refusal, not a product NPE. Regular distributed wildcard/omitted search NPEs on both heads. The contributor test at head passes 3/3 with `useDocValuesAsStored` default true. The patch improves some behavior and does not introduce these failures.

The reference guide documents that `useDocValuesAsStored=false` excludes non-stored docValues fields from glob selection, while an explicit field request can include them; the query guide says `fl=*` is the default. The recorded shard-local controls show the ID absent from wildcard results, and the captured GET_FIELDS requests for wildcard/omitted cases do not explicitly name it. Source review supports the chain from `SolrReturnFields.returnsField` to the missing explicit ID in `StoredFieldsShardRequestFactory`, followed by the dereference in `StoredFieldsShardResponseProcessor`. The failed distributed requests do not demonstrate the content of a successful final distributed response, nor prove whether an untested fix would leak the ID; a fix must preserve that client field-list behavior.

This covers one supported configuration, one Linux aarch64 host, one seed and one string ID type. No actual user, production usage frequency, additional field types or successful fixed wildcard response was established. Jira remained unavailable in the prior follow-up. No new tests were run in this pass.

## Revised inline comment — unpublished

Anchor: changed [`IndexSchema.java` line 617](https://github.com/apache/solr/blob/51d715de123412fb70a31e01b04e58c51741f0d9/solr/core/src/java/org/apache/solr/schema/IndexSchema.java#L617).

> 🤖 *AI text below* 🤖
>
> I tried a two-shard schema with an indexed unique key using `stored=false`, `docValues=true`, and `useDocValuesAsStored=false`. With this patch, `group.field` and `group.query` work with `fl=id`, but both still hit a null pointer with `fl=*` or an omitted `fl` (the default). Plain distributed search also fails for those field lists on the base, so this gap predates the PR. The new test uses the default `useDocValuesAsStored=true`. [Test details](https://github.com/nick-boss-tech/solr/blob/9a60f96054ad1e6d9ec4eb7122d1667d502996ee/reviews/2026-12-14-pr-5435-grouping-followup.md).
>
> Since this removes the distributed-search warning for that schema too, would it make sense to retain a qualified warning for this case until the default field list works, whether that is addressed here or separately? The existing blanket warning overstates the limitation as well: the explicit-ID case works with this patch.

This changes the draft from suggesting the warning's removal implies a guarantee to describing the specific diagnostic being removed. It distinguishes the PR's improvement from the pre-existing failure, avoids demanding a broader fix, and acknowledges the old warning's inaccuracy.
