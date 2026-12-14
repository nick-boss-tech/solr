# PR 5505 review

[Upstream PR](https://github.com/apache/solr/pull/5505)

Reviewed head: `0052485573979da47d9aac96bc78cf2b60781816`

Base at capture: `9ed28a0de3fd0b18375a642979524a33da8378bd`

State: OPEN; draft: False

## Disposition

No actionable finding for the documented unique-key SimpleOrderedMap contract.

## Correctness, architecture, maintenance and reuse

NamedList.remove uses a subList clear to remove the pair with one shift, and put returns setVal's old value. The equals shortcut applies when both SimpleOrderedMaps have identical backing pairs; otherwise existing AbstractMap comparison remains. Identical duplicate-key backing lists may now compare differently, but the existing [maintainer discussion](https://github.com/apache/solr/pull/5505#discussion_r4914365012) identifies duplicate SOM keys as invalid, and the author removed duplicate-key tests. I did not establish supported callers that depend on that invalid state; no duplicate finding is warranted. No new behavioral test accompanies these optimizations.

## Verification and limits

Only Sonar checks were shown in the captured snapshot; runtime SolrJ results were not observed.

This is a source review, not proof of runtime behavior. No tests, compilation or formatting were run on Windows. Security and design aspects beyond the specific observations above have not been exhaustively assessed. The evidence snapshot includes the PR body, diff, discussion, CI, and metadata. No upstream action was taken.

## Captured state

```text
PR #5505: small improvements to NamedList and SOM
State: OPEN (draft: False)
Author: renatoh
Captured at: 2026-12-14T18:36:55.0175985Z
Base: main at 9ed28a0de3fd0b18375a642979524a33da8378bd
Head: namedlist_and_SOM_improvments at 0052485573979da47d9aac96bc78cf2b60781816
PR updated at: 12/14/2026 16:51:59
Files: 2, additions 16, deletions 8, commits 2
Mergeable: UNKNOWN / UNKNOWN
Maintainer edits allowed: True
Conversation comments: 1; reviews: 2; inline comments: 4
Coordination ref: coordination-v3
Checks:
  - SonarCloud: SUCCESS
  - SonarCloud Code Analysis: SUCCESS
Body: 354 raw characters, 354 visible (link URLs not counted)
Fork receipt: skipped: no ticket (pass -Ticket)
Diff size: 2021 characters
```
