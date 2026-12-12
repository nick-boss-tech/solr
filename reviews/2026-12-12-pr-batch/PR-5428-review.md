# Review: PR 5428 shared Lucene match-all/no-docs queries

Reviewed 2026-12-12. **No actionable defect found in the reviewed substitutions.** [PR](https://github.com/apache/solr/pull/5428) is open, head `4c146506b7f0e7451b2e7a9c0f899b90f7560dc6`; base and merge base `5ee9d861cb954fb4f9464fa42898eeb46d0d1030`. Forty files change, principally constructor substitutions plus removal of three local cached constants.

## Assessment

The head selects Lucene 10.4.0. Its [MatchAllDocsQuery](https://github.com/apache/lucene/blob/releases/lucene/10.4.0/lucene/core/src/java/org/apache/lucene/search/MatchAllDocsQuery.java) singleton is an instance of the same stateless final query class. Its [MatchNoDocsQuery](https://github.com/apache/lucene/blob/releases/lucene/10.4.0/lucene/core/src/java/org/apache/lucene/search/MatchNoDocsQuery.java) singleton is constructed with the same empty reason as the deprecated no-argument constructor; its weight and explanation behavior match that constructor. Instances with explicit reasons are retained. The diff substitutes those no-argument instances in production and tests, with mechanical formatting and removal of redundant shared constants; the changed equality test still compares the enclosing constructed BooleanQuery.

This deliberately changes object identity from fresh instances to shared ones. I found no identity-dependent consumer in the reviewed changed paths. That is a source assessment, not proof about third-party extensions. Reusing Lucene's provided constants is consistent with their API and avoids maintaining duplicate cache fields.

The existing review discussion records that an earlier missing substitution and outdated description were corrected, followed by approval. I checked the current head independently rather than relying on that earlier verdict.

## Verification and limits

At capture the Gradle check, search modules, listed Solr core jobs and changelog check reported success. I did not inspect per-suite logs or run tests, compilation or formatting on Windows. No upstream comment or approval was posted.
