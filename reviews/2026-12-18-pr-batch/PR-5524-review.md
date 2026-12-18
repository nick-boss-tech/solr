# [PR 5524](https://github.com/apache/solr/pull/5524) · Fix CATS flakes on Windows and keep failure snapshots

**Existing threads remain relevant**

A valid marker now identifies the run. The subsequent `ours(process)` still tests ports, so a sibling outside its original block can be killed if its port falls into the starting class's block. This requires an actual overlap. [An existing thread](https://github.com/apache/solr/pull/5524#discussion_r4982241161) already identifies it. The marker parser test alone cannot resolve that case.

[CatsSessionRule.java, line 351](https://github.com/apache/solr/blob/2c0c343fb3d0ab4ad9d01cba04b8cc69ef774e7d/solr/test-framework/src/java/org/apache/solr/cats/session/CatsSessionRule.java#L351) · [SOLR-18094](https://issues.apache.org/jira/browse/SOLR-18094) · [Captured diff](evidence/PR-5524/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 11 changed files |
| Head | `2c0c343fb3d0ab4ad9d01cba04b8cc69ef774e7d` |
| Base reported by GitHub | `5ba0785b606f02e552604c069c76b8de327e175a` |
| Merge base | `5ba0785b606f02e552604c069c76b8de327e175a` |

## Architecture

The platform-aware process reader supplies the marker. `PortBlocks` tracks a range for the whole run. Class ownership is a separate decision. `SolrCatsTestCase` also calls parameterless `closeClass()` before the outer class rule sees a failure, so its saved transcript can report success, [already raised inline](https://github.com/apache/solr/pull/5524#discussion_r4982241207).

## Maintenance and reuse

Cleaning a reused child directory addresses retry leftovers. Splitting the long reload test gives it an independent suite timeout and reuses the keystore helper. The closed-scope pair avoids borrowing a stale transcript when no session exists.

## Verification and description

The retry and marker tests check narrower boundaries than real Windows process ownership. No duplicate comments recommended. Results on the umbrella branch alone cannot prove this head.

[GitHub checks](evidence/PR-5524/checks.txt) at capture showed 14 successful. [Snapshot](evidence/PR-5524/summary.txt) · [Conversation and reviews](evidence/PR-5524/metadata.json) · [Inline discussion](evidence/PR-5524/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.
