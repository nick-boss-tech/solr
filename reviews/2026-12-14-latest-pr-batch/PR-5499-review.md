# PR 5499 review

[Upstream PR](https://github.com/apache/solr/pull/5499)

Reviewed head: `5949437717960a971a119fa4a432a71e1aeeb25b`

Base at capture: `f199ff122ffc85ea292bd3a334036e25cb7828fa`

State: OPEN; draft: False

## Disposition

No actionable finding in the paths examined; further review is warranted for the new listener API.

## Correctness, architecture, maintenance and reuse

The new post-registration callback runs on the single searcher executor and retains the old searcher reference until it returns. The cross-core listener finds local loaded replicas, holds a core and registered-searcher reference while it dispatches each query, and releases both. QuerySenderListener's extracted executor now uses the searcher's owning core. The guide's intended consumer is a cross-core join; the cloud test exercises local and matching-shard selection. I did not establish that matching shard names imply matching hash ranges for every placement strategy, and did not independently review all join consumers or concurrency schedules. The event's first-searcher exclusion is explicit in the implementation; suitability for other plugin consumers remains unassessed.

## Verification and limits

Core cloud, search, handler and other CI suites and Gradle check were reported successful. No separate exact-head Linux receipt was found.

This is a source review, not proof of runtime behavior. No tests, compilation or formatting were run on Windows. Security and design aspects beyond the specific observations above have not been exhaustively assessed. The evidence snapshot includes the PR body, diff, discussion, CI, and metadata. No upstream action was taken.

## Captured state

```text
PR #5499: SOLR-18651: OtherCoreQuerySenderListener
State: OPEN (draft: False)
Author: mkhludnev
Captured at: 2026-12-14T18:36:52.5026039Z
Base: main at f199ff122ffc85ea292bd3a334036e25cb7828fa
Head: copilot/cross-core-query-warming at 5949437717960a971a119fa4a432a71e1aeeb25b
PR updated at: 12/14/2026 06:55:25
Files: 10, additions 506, deletions 37, commits 4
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
Body: 1267 raw characters, 1160 visible (link URLs not counted)
Fork receipt: skipped: no ticket (pass -Ticket)
Diff size: 32313 characters
```
