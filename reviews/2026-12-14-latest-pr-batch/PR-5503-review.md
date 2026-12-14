# PR 5503 review

[Upstream PR](https://github.com/apache/solr/pull/5503)

Reviewed head: `8e2bd66636cad53dacf26174e8bc2d25f9d936a7`

Base at capture: `037ed5bec10c4937c58821115f4b1bfb2df102fd`

State: OPEN; draft: True

## Disposition

Design/contract issue: the preserved LTR timeout error conflicts with the documented partialResults=false response.

## Correctness, architecture, maintenance and reuse

[ReRankCollector.java:224-226](https://github.com/apache/solr/blob/8e2bd66636cad53dacf26174e8bc2d25f9d936a7/solr/core/src/java/org/apache/solr/search/ReRankCollector.java#L224-L226) intentionally wraps QueryLimitsExceededException into BAD_REQUEST. LTRRescorer calls maybeExitWithPartialResults while reranking; the existing LTR test expects an error when partialResults=false. Yet the [reference guide](https://github.com/apache/solr/blob/8e2bd66636cad53dacf26174e8bc2d25f9d936a7/solr/solr-ref-guide/modules/query-guide/pages/common-query-parameters.adoc#L346-L350) promises HTTP 200 and partialResults=omitted, and SearchHandler.shortCircuitedResults sets that header when the exception escapes. The PR fixes the generic ExitingReaderException path but explicitly preserves this pre-existing different outcome. Maintainers should decide whether this draft should also align the LTR case and update its test, or leave that compatibility change for a follow-up. Existing clients and intent behind the older test are unknown; do not present this as a newly introduced regression. The proposed change must be verified through the real handler and response writer, including distributed behavior.

## Verification and limits

Captured core suites and Gradle check passed. The author reports LTR tests; the new test only asserts the generic partial-results=true case. No test was run in this review.

This is a source review, not proof of runtime behavior. No tests, compilation or formatting were run on Windows. Security and design aspects beyond the specific observations above have not been exhaustively assessed. The evidence snapshot includes the PR body, diff, discussion, CI, and metadata. No upstream action was taken.

## Captured state

```text
PR #5503: ReRankCollector: partial results, not a 400, when a query limit trips while reranking
State: OPEN (draft: True)
Author: sijuv
Captured at: 2026-12-14T18:36:55.5536851Z
Base: main at 037ed5bec10c4937c58821115f4b1bfb2df102fd
Head: rerank-exiting-reader-partial-results at 8e2bd66636cad53dacf26174e8bc2d25f9d936a7
PR updated at: 12/14/2026 03:26:57
Files: 3, additions 61, deletions 0, commits 2
Mergeable: UNKNOWN / UNKNOWN
Maintainer edits allowed: True
Conversation comments: 1; reviews: 0; inline comments: 0
Coordination ref: coordination-v3
Checks:
  - gradle check: SUCCESS
  - Run Solr Core Tests (cloud): SUCCESS
  - Check changelog entry: SUCCESS
  - Run Solr Core Tests (search): SUCCESS
  - Run Solr Core Tests (handler): SUCCESS
  - Run Solr Core Tests (other): SUCCESS
  - SonarCloud: SUCCESS
  - SonarCloud Code Analysis: SUCCESS
Body: 2792 raw characters, 2701 visible (link URLs not counted)
Fork receipt: skipped: no ticket (pass -Ticket)
Diff size: 4617 characters
```
