# Review: PR 5445 TLOG settings after core reload

Reviewed 2026-12-12. **No actionable defect found in the inspected constructor and reload paths.** [PR](https://github.com/apache/solr/pull/5445) is open at head `9eb45ad5d97b7aeedbefe16b3978069a260f1041`; base and merge base `51bb3a6ed782fba09c1430992296cb6014943f7f`.

## Premise and code

The [default update handler](https://github.com/apache/solr/blob/9eb45ad5d97b7aeedbefe16b3978069a260f1041/solr/core/src/java/org/apache/solr/update/DirectUpdateHandler2.java) used to force hard commitWithin and an open searcher for TLOG replicas in the new-core constructor, but the constructor accepting the previous update handler lacked that adjustment. [SolrCore](https://github.com/apache/solr/blob/9eb45ad5d97b7aeedbefe16b3978069a260f1041/solr/core/src/java/org/apache/solr/core/SolrCore.java#L1240-L1254) selects the latter form when reusing a previous handler. Extracting the existing TLOG check into a helper called by both constructors restores the same settings after reload, while non-TLOG cores continue to use configuration.

The [test](https://github.com/apache/solr/blob/9eb45ad5d97b7aeedbefe16b3978069a260f1041/solr/core/src/test/org/apache/solr/cloud/TestTlogReplica.java) uses the existing create/reload loop to assert settings for every TLOG replica on both passes. The author reports a fail-before for the commitWithin assertion; I did not independently inspect that log. As the PR acknowledges, its config makes the open-searcher assertion pass even without the second override. It checks settings rather than demonstrating a follower observing documents after a timed commit, so that end-to-end behavior remains a verification limit. A new public getter is marked internal and is used by this cross-package test, matching the existing test-only setter's role.

## Verification and limits

At capture the listed core test jobs, Gradle check and changelog check reported success. The author also reports a nightly PULL-replica failure reproduced without the patch; I did not inspect the paired results and do not treat that statement as independently verified. No tests, compilation or formatting were run on Windows. No upstream review or comment was posted.
