# PR 5495 review: secure example tooling

Reviewed 2026-12-12; [PR](https://github.com/apache/solr/pull/5495). Head `050c2f59d2a0000e160ead60179e32cdc4eaca2d`, base and merge base `b0bfef80742599c60c92037535873ca545bfa8b3`. Standalone source review; no public action.

This follow-up is consistent with the [prior review](PR-5495-review.md).

## Assessment

- Correctness: no actionable defect found in the reviewed scope. Traced secure example entry, loopback binding, certificate SAN and trust setup, HTTP authentication and status handling, restart/readiness, and failure cleanup against the base implementation. Readiness is now checked before the success flag, so a final wait failure also triggers cleanup.
- Architectural fit: using Java HTTP and certificate generation removes the stated external executables. BouncyCastle becomes a distribution runtime dependency; the author explicitly calls out the roughly 9 MB tradeoff. The example's private TLS helper is narrowly scoped. The rest of the server is another consumer of the runtime distribution but does not need the helper, and the class is loaded by the secure-example path. Whether the dependency cost is acceptable is a maintainer choice, not a defect established by this review.
- Maintenance and reuse: existing CATS secure-example test remains and no longer skips for missing OpenSSL. The generated certificate/trust store and HTTP requests are checked by that flow; the current assertions do not independently prove operation when executables are absent from PATH. No new fixture was added.
- Verification: author reports `SecureExampleTest` with nightly enabled, `TestSolrCLIRunExample` and non-test checks passing. The current GitHub checks include successful Gradle check, both CATS jobs and both Docker builds, but [core search failed](https://github.com/apache/solr/actions/runs/49013635250/job/150758519952). Its log reports `TestTaskManagement` suite cleanup with one unreleased `HttpJettySolrClient`; 2,143 tests completed, one failed, 67 skipped. The causal relationship to this patch remains unestablished; do not call it a known flake or a patch regression without more evidence. CATS success alone does not establish the author's nightly test was included. No Gradle, compilation or tests run on this Windows review host.
- Current discussion at collection: no reviews or inline comments; only the automated Sonar comment. Security review was limited to trust configuration and generated credential handling; this is not a comprehensive security audit.
- Disposition: no public comment proposed from this pass; CI failure remains unresolved and merge readiness is not established.
