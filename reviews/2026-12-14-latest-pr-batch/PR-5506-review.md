# PR 5506 review

[Upstream PR](https://github.com/apache/solr/pull/5506)

Reviewed head: `7c539b8041bdcc4b660a1c7d3da120afb7738098`

Base at capture: `14e6d952a4ad4e3c531c2559ef31d8a048296fbd`

State: OPEN; draft: False

## Disposition

No established correctness finding in the version-selection change; recovery correctness needs stronger evidence.

## Correctness, architecture, maintenance and reuse

The existing absolute-value ordering is descending and the loop scans from the oldest version: breaking at an old threshold skips all newer candidates; the new continue advances toward them. The tests cover ranges and a small-gap recovery. The cloud test checks that PeerSync started, no sync error counter appears, and the index directory did not change. It does not assert the missed document IDs and content on the recovered replica, so it cannot by itself establish data convergence. Fingerprint checking defaults on in PeerSync and supplies an additional consistency guard, but the reviewed test did not directly assert recovered documents. I did not establish a concrete corruption scenario from the new loop; do not turn the coverage limit into a proven data-loss finding.

## Verification and limits

Only Sonar checks appeared in the captured snapshot; no exact-head runtime receipt was found.

This is a source review, not proof of runtime behavior. No tests, compilation or formatting were run on Windows. Security and design aspects beyond the specific observations above have not been exhaustively assessed. The evidence snapshot includes the PR body, diff, discussion, CI, and metadata. No upstream action was taken.

## Captured state

```text
PR #5506: SOLR-18756: PeerSync skips small gaps and performs full index copy
State: OPEN (draft: False)
Author: martenk-bc
Captured at: 2026-12-14T18:36:55.6198044Z
Base: main at 14e6d952a4ad4e3c531c2559ef31d8a048296fbd
Head: SOLR-18756-peersync-small-gap at 7c539b8041bdcc4b660a1c7d3da120afb7738098
PR updated at: 12/14/2026 15:37:29
Files: 4, additions 181, deletions 10, commits 2
Mergeable: MERGEABLE / UNSTABLE
Maintainer edits allowed: True
Conversation comments: 1; reviews: 0; inline comments: 0
Coordination ref: coordination-v3
Checks:
  - SonarCloud: SUCCESS
  - SonarCloud Code Analysis: SUCCESS
Body: 2144 raw characters, 2098 visible (link URLs not counted)
Fork receipt: skipped: no ticket (pass -Ticket)
Diff size: 10401 characters
```
