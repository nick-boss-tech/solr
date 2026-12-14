# PR 5501 review

[Upstream PR](https://github.com/apache/solr/pull/5501)

Reviewed head: `5b8f0681658052cffcddd09973a1f31c146ac213`

Base at capture: `f199ff122ffc85ea292bd3a334036e25cb7828fa`

State: OPEN; draft: False

## Disposition

No actionable finding in the release-selection path examined.

## Correctness, architecture, maintenance and reuse

The official buildAndPushRelease.py supplies `-Dversion.release`, which switches the UI resource task to a source build; a user property cannot override it. Removing the old assembleDist guard restores development distribution builds. Release versions formed via version.suffix or by editing baseVersion are not detected, as the author expressly notes; I did not establish that those are supported official release routes. The s390x restriction is also disclosed. Did not independently execute a signed release or inspect the complete binary/source artifact relationship.

## Verification and limits

Captured Gradle and packaging CI passed. The author reports dry-run and source-release checks; I did not rerun or inspect their outputs.

This is a source review, not proof of runtime behavior. No tests, compilation or formatting were run on Windows. Security and design aspects beyond the specific observations above have not been exhaustively assessed. The evidence snapshot includes the PR body, diff, discussion, CI, and metadata. No upstream action was taken.

## Captured state

```text
PR #5501: Fix: Always build the Admin UI from source for release versions
State: OPEN (draft: False)
Author: malliaridis
Captured at: 2026-12-14T18:36:53.6019869Z
Base: main at f199ff122ffc85ea292bd3a334036e25cb7828fa
Head: release-build-ui-from-source at 5b8f0681658052cffcddd09973a1f31c146ac213
PR updated at: 12/14/2026 01:07:38
Files: 5, additions 22, deletions 23, commits 2
Mergeable: UNKNOWN / UNKNOWN
Maintainer edits allowed: True
Conversation comments: 1; reviews: 0; inline comments: 0
Coordination ref: coordination-v3
Checks:
  - Build and test Docker image (full): SUCCESS
  - gradle check: SUCCESS
  - CATS (bash): SUCCESS
  - Check changelog entry: SUCCESS
  - Build and test Docker image (slim): SUCCESS
  - CATS (cmd.exe): SUCCESS
  - SonarCloud: SUCCESS
  - SonarCloud Code Analysis: SUCCESS
Body: 2133 raw characters, 2047 visible (link URLs not counted)
Fork receipt: skipped: no ticket (pass -Ticket)
Diff size: 5710 characters
```
