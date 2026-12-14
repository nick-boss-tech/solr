# Second pass: schema metadata round-trip comment

PR: https://github.com/apache/solr/pull/5494

Current head inspected: `38f7d37429b5ff32c61f03f809084e2f0e8dd9c1`; base: `b0bfef80742599c60c92037535873ca545bfa8b3`. Inline anchor: `solr/solrj/src/java/org/apache/solr/client/solrj/response/schema/SchemaResponse.java:48`, the changed Javadoc suggesting a replace.

## Published comment

On 2026-12-14 at 15:35:59 UTC, Nick authorized submission of the text below. GitHub stored it in [review 6333803722](https://github.com/apache/solr/pull/5494#pullrequestreview-6333803722), state `COMMENTED`, as [inline comment 4915547601](https://github.com/apache/solr/pull/5494#discussion_r4915547601) on line 48 at head `38f7d37429b5ff32c61f03f809084e2f0e8dd9c1`. The review and comment were independently read back; body, author, path, line and review association matched the submission.

🤖 *AI text below* 🤖

Thanks for calling out the server's null-handling limitation in the PR description. In a [Linux test of the earlier PR head](https://github.com/nick-boss-tech/solr/blob/b971b5345d59/records/receipt/solr-18681-null-roundtrip-linux-gate-20261212-receipt.json), replacing a field with its complete returned attributes dropped a null-valued metadata entry; omitting `meta` preserved it. The same server behavior occurred on the base, and I haven't run the test on the current head. Could the Javadoc mention this limitation and the omission workaround for callers who are changing only the field's other attributes?

## Premise and decision

- The matched receipt covers prior PR head `d4e3946e9d924ec500ef56016a6bb741e5bc07a6` and base `b0bfef80742599c60c92037535873ca545bfa8b3`, not current head `38f7d37429b5ff32c61f03f809084e2f0e8dd9c1`. On the earlier head a real managed-schema StrField fixture retained a null metadata key on read; submitting the entire returned attributes changed `stored` but removed that key from read-back and persisted schema. Fresh-fixture omission and non-null controls preserved metadata. Base reproduction used raw response metadata because the new SolrJ accessor did not exist there. Initial failed/incomplete attempts are separately disclosed in the receipt.
- Source comparison shows the current head changes metadata type guarding and Javadoc, while `extractFieldAttributeMap`, `toPlainValue`, `ReplaceField`, and the relevant server replacement and mapper files are unchanged between the tested and current heads. This supports the continued concern but is not a new-head test. Existing null metadata read from a schema file is supported; frequency of this workflow in practice remains unknown.
- The author already identifies the pre-existing null-write limitation in the PR description. The distinct request is to surface the risk next to the new client Javadoc that recommends a replace. Omitting `meta` preserves it only if the caller does not intend to change metadata; it cannot preserve null entries while simultaneously changing other metadata. A server-side fix would address that broader limitation, but need not be mandated in this SolrJ PR.
- Another reviewer has commented on numeric type changes, request parameters, non-map `meta` attributes and other matters, and the author has replied. Those comments do not address the null round trip. No claim is made that the other review's findings are closed or that the full current PR has been re-reviewed.
- This pass independently read the exact-head gate, its receipt, the head-to-head source diff and live inline discussion; it ran no tests. Only Sonar checks were visible in the current PR rollup. Refresh head and discussion before any authorized posting.
