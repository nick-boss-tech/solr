# Review: PR 5470 reflection fallback

Reviewed 2026-12-12. **Finding: the new test assumes Java assertions are enabled**, although the test build exposes a disabled-assertions mode. The actual fallback also remains unverified by the new test. [PR](https://github.com/apache/solr/pull/5470) is open, draft; head `10f34727f416546e478cfd4dbb6091b3f1dc7f59`; base and merge base `3c3a73ca5ca27682069caa66979edac76322432c`.

## Test fails in the assertions-disabled configuration

[The new test](https://github.com/apache/solr/blob/10f34727f416546e478cfd4dbb6091b3f1dc7f59/solr/solrj/src/test/org/apache/solr/common/util/TestJavaBinCodec.java#L420-L430) unconditionally expects an `AssertionError` from serialization. [The implementation](https://github.com/apache/solr/blob/10f34727f416546e478cfd4dbb6091b3f1dc7f59/solr/solrj/src/java/org/apache/solr/common/util/Utils.java#L795-L810) throws that error only through Java's `assert false`. With assertions disabled, it instead constructs the promised string fallback, so the first `expectThrows` has no matching error and the test fails. The Gradle [test configuration](https://github.com/apache/solr/blob/10f34727f416546e478cfd4dbb6091b3f1dc7f59/gradle/testing/randomization.gradle) exposes `tests.asserts=false` and disables assertions on the test task. This is a source-traced consequence, not an executed reproduction; confirm the exact focused command on Linux.

Recommend testing both modes: keep the assertion-path expectation when assertions are enabled, and exercise the serialized fallback when disabled, with appropriate test setup or a separate process. The present test checks the deliberate assertion, not the string returned in ordinary assertions-disabled production. This is a test/configuration regression and coverage gap, not a demonstrated defect in the production fallback.

## Code and tradeoffs

Previously an inaccessible value could abort a response after writing had started. On the new catch path with assertions disabled, the writer logs the class and uses the same class-name-plus-`toString()` representation already used for values with no reflection-friendly fields. Explicit `reflectWrite` remains strict. Assertions enabled in a production process still abort the response by design; the PR should not imply unconditional recovery in that configuration.

The author explicitly asks whether to rate-limit warnings. Per-occurrence logging preserves visibility, but a repeated debug request can produce repeated warnings. A per-class set reduces volume at the cost of state and potential class-loader retention; no observed request volume or operational harm was established here. This is a maintainer choice, not a separate required fix.

The stated JSON facet trigger and dependency on PR 5464 are from the author; their underlying behavior and dependency were not independently reproduced. At capture the listed SolrJ/core and Gradle checks passed; individual results and disabled-assertions mode were not independently inspected. This review ran no tests, compilation or formatting on Windows. No upstream review or comment was posted.
