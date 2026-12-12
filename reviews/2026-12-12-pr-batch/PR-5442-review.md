# Review: PR 5442 — currency subfield docValues

Reviewed head `e9cea6a98dec7376a3d9de31f44f98e12dfa5a52`, base snapshot `e255db6233fea6c2bceb46a35162fa744f61ac2c`. [Pull request](https://github.com/apache/solr/pull/5442).

## Upgrade edge worth addressing in the notes

The version gate preserves the old indexing behavior for configsets pinned below 10.6, and the notes correctly call for a new collection and reindex when moving to the new behavior. However, the statement that existing collections with an older match version behave as before does not cover an existing config using `luceneMatchVersion=LATEST`. `SolrConfig.parseLuceneVersionString` accepts that value and resolves it to the current Lucene version, warning that upgrades may change behavior. On upgrading to a runtime at 10.6, the same unchanged configuration crosses this new gate. If its existing currency subfields have no docValues but their schema declares them, new indexing can encounter the Lucene field-type incompatibility discussed in the existing review. This is a source-traced risk, not a reproduced upgrade failure; the old configuration already carried a warning about compatibility. Explicitly warning LATEST users to pin the previous version before upgrading or reindex into a new collection would make the operational boundary clearer. Whether further protection is needed is a maintainer decision.

## Assessment

The stated schema 1.7 problem is credible: the old singular subfield creation skipped docValues, whereas range/sort/function access expects the declared storage. The plural construction respects subfield configuration. The new techproducts tests cover range, existence, sort, function and wildcard output; they do not independently exercise an old-version existing index or LATEST upgrade. The author and reviewer already discussed the version gate and tests; avoid duplicating that established thread. The merged changes for atomic updates deserve validation at the final merged head.

Captured Gradle and listed core checks passed. I reviewed the actual contributor head independently of the separate same-ticket branch and verified it remained current. I did not run tests and posted no public review.
