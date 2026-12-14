# Draft inline review question

- PR: https://github.com/apache/solr/pull/5470
- Reviewed head: 10f34727f416546e478cfd4dbb6091b3f1dc7f59
- Suggested anchor: https://github.com/apache/solr/blob/10f34727f416546e478cfd4dbb6091b3f1dc7f59/solr/solrj/src/test/org/apache/solr/common/util/TestJavaBinCodec.java#L426
- Status: draft for Nick; not submitted or staged on GitHub.

> Would it make sense to handle `tests.asserts=false` here and check the JavaBin and JSON fallback strings in that mode, since `expectThrows(AssertionError.class, ...)` appears to fail when assertions are disabled (I haven't run this configuration)?

The relevant test option is described in gradle/testing/randomization.gradle. This is a static inference about a nondefault configuration, not a reproduced test failure. The one-sentence question avoids an unverified human-review attribution and follows the disclosure exception in the archived comment formula; the applicable Solr review skill also prohibits adding parenthetical reviewer attribution. Refresh the live PR head, diff, and discussion before any submission.
