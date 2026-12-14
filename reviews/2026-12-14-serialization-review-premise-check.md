# Second premise pass: serialization review question

- PR: https://github.com/apache/solr/pull/5470
- Reviewed head: 10f34727f416546e478cfd4dbb6091b3f1dc7f59
- Date: 2026-12-14
- Prior draft: https://github.com/nick-boss-tech/solr/blob/ecd7b3ef023f1bc7a5dbb4af073e1a574c0af92c/reviews/2026-12-14-serialization-review-comment-draft.md

## Result

The proposed question remains reasonable, with a narrower rationale than a general test-suite regression: it concerns a nondefault setting and a missing check of the actual fallback. Practical use of assertions-disabled full suites is unknown. No test was run, and no public review was posted.

## Premise and evidence

- The new test unconditionally expects AssertionError from JavaBin and JSON when serializing private values. Its first call uses getBytes, which uses a JavaBinCodec and marshals the NamedList.
- For an unknown value, JavaBinCodec and TextWriter invoke Utils.getReflectWriter; lookup.accessClass fails on the private fixture. The catch logs, executes assert false, and, with assertions disabled for Utils, falls through to the existing class-name-plus-toString fallback. Thus if the test reaches its expectThrows without assertions enabled for Utils, the new catch will not provide the expected AssertionError. This is source-level reasoning, not a reproduced test result.
- The reviewed Gradle configuration defines tests.asserts with a default of true and explicitly disables assertions for test tasks when false. The 10.4.0 Lucene test-framework bytecode, matching the head's dependency version, checks the expected assertion property against the runtime status rather than unconditionally requiring assertions. A Solr test (TestUnInvertedFieldException) explicitly branches on assertsAreEnabled; an older performance-test comment mentions the disabled mode. These are evidence that the setting exists and can be meaningful, not that the entire suite is guaranteed to pass in that mode or that this particular class has been run in it.
- The default assertion-enabled test checks that errors are thrown, not that the new disabled-assertion string is successfully serialized. Testing the fallback only when the whole suite is run with tests.asserts=false would not by itself exercise it in default CI. A separate isolated assertion-disabled execution could provide regular coverage, but would add complexity; maintainers can decide whether it is worthwhile.
- The issue is test behavior and coverage, not an established user-facing regression. The PR intentionally asserts in assertion-enabled environments and enables a fallback otherwise. The previously reported concrete facet trigger has a separate merged fix. No usage frequency is established.
- PR remains open and draft at the same head; no human reviews or inline comments appeared in the refreshed discussion.

## Recommendation

Keep the short draft as an optional question. Its conditional language and explicit untested qualifier reflect the evidence, and it does not assert that the full nondefault suite has been observed failing. It is also reasonable for the author to decide that the rare test mode or the complexity of continuously exercising both modes does not justify additional machinery. The practical upside of checking the intended production-path output is a stronger reason for the question than the severity of the test-mode incompatibility alone.
