# Follow-up review publication for December 11, 2026

Nick authorized all three drafts in the [follow-up review](deeper-review-2026-12-11.md) if the PRs remained open and the findings still held. The PR states, exact heads, changed lines, and existing discussion were checked before posting. GitHub stored one `COMMENTED` review per PR under `nick-boss-tech`. Each inline comment was read back and matched against the approved draft, file, line, diff side, head, and parent review.

## PR 5480

Head `8612774f9f3e10a682cdeacef772b97ae52125ed`. Published `2026-12-11T17:11:39Z`. [GitHub review](https://github.com/apache/solr/pull/5480#pullrequestreview-6303043045)

- [Partial output suppresses automatic retries](https://github.com/apache/solr/pull/5480#discussion_r4891158437) · `.github/workflows/pr-merge-ready.yml:155` · RIGHT

## PR 5481

Head `b9d87f15b81ea881e2436d2e3f1ba10cd270d819`. Published `2026-12-11T17:11:49Z`. [GitHub review](https://github.com/apache/solr/pull/5481#pullrequestreview-6303045791)

- [A failed page leaves later deletes outside the dead-letter queue](https://github.com/apache/solr/pull/5481#discussion_r4891160573) · `solr/modules/cross-dc/src/java/org/apache/solr/crossdc/update/processor/MirroringUpdateProcessor.java:426` · RIGHT
- [An unreadable unique key is detected after deletion](https://github.com/apache/solr/pull/5481#discussion_r4891160584) · `solr/modules/cross-dc/src/java/org/apache/solr/crossdc/update/processor/MirroringUpdateProcessor.java:418` · RIGHT

PR 5480 still had a failing SonarCloud quality gate and a skipped approval job. The reported checks for PR 5481 passed. No new builds or tests were run.
