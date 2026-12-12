# Review: PR 5436 — package signature verification

Reviewed head `74965e8398567bf960d8ff371f16b49667c644c6`, base snapshot `5ecca7a5102752720954f623a483014a2377437c`. [Pull request](https://github.com/apache/solr/pull/5436).

## Assessment

No new actionable defect established beyond the existing public review discussion. The default now rejects SHA1 and sub-2048-bit RSA independently, and the opt-in accepts either with warnings. The new stream verifier feeds all key/algorithm candidates the same bytes, fixing the prior first-key consumption problem within one verification call. Review and tests should still cover real upgrade and failure paths before relying on this security-sensitive change.

The current upgrade instructions explicitly keep the compatibility flag on during the rolling upgrade, then install newly signed versions, redeploy, remove old versions and finally remove the flag. This recognizes that old nodes cannot verify SHA512 and existing filestore metadata is not changed merely by re-signing repository artifacts. Retaining old keys under separate names addresses the previously raised key-replacement concern. I did not reproduce the full migration.

Existing public comments identify a separate pre-existing issue: FileStoreUtils may reuse a consumed input stream across signatures or its key-refresh retry. Its documentation says one signature should suffice, while the current loop fails on the first unmatched signature; check the actual entry type and workflow before claiming a particular migration fails. Another existing comment covers the inherited ByteBuffer position/direct-buffer limitations. Avoid duplicating these observations; deciding whether to repair them in this PR is a maintainer choice.

At capture GitHub reported merge conflicts; Gradle and listed core suites passed, while SonarCloud checks failed. I did not inspect the SonarCloud failure or run tests, and the author's targeted test claims are not independent proof. Head was verified current. No public review was posted.
