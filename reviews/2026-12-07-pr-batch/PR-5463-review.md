# Solr PR 5463 review

**Needs work on the marker update instructions.** The initial rules match. The documented add/remove steps can leave the active GitHub label rules stale.

## Reviewed revision and public state

| Item | Snapshot |
| --- | --- |
| Date | December 7, 2026 (Eastern) |
| PR | [SOLR-18730: Flag high-scrutiny files in PR review](https://github.com/apache/solr/pull/5463) |
| State | OPEN |
| Author | `nick-boss-tech` |
| Target and base tip | `apache/solr:main` at `adaed2fe3cbb73e988c14b3f81da5f0b1cb7680c` |
| Merge base | `83c12a291439ba7edfabe45b51eed9099f96806a` |
| Reviewed head | `b8d0132a4ad53386bc50fad50dd03ce7a160eb54` |
| Tree | `06eaf3a50ee6ddd715083b95dea4ad56f3a830b1` |
| Scope | 11 files, 313 additions, 0 deletions |
| Discussion | 0 conversation comments, 0 reviews, 0 inline comments |
| Mergeability | MERGEABLE / UNSTABLE |
| Evidence | [Local snapshot](evidence/PR-5463/summary.txt), [coordination board](https://github.com/nick-boss-tech/solr/tree/44eb19a2302d16c3ea3d26edcf2de8add0abf58b) |

## Code and regression assessment

The six seeded markers and three directory rules match the visible nine globs. Compared with the earlier board review, the utility now checks the expected matching operator and rejects empty reasons. The current marker edit procedure still only updates the text list, while GitHub consumes the YAML. The `_default` explanation and rollout wording from the prior review are corrected.

## Architectural fit

The existing labeler is an appropriate immediate consumer. The generated text is an input for possible future tooling. The prior review traced the target-branch configuration and token permissions. CI enforcement and triage integration remain open follow-ups described in the body.

## Maintenance and reuse

The one-off scanner is small but looks for a substring and parses a narrow shape of labeler YAML. Current seeds fit that shape. The practical maintenance gap is that the contributor procedure omits updating the second artifact. The two exact XML rules overlap their directory rules by design.

## Inline review findings

### [P2] Document the YAML step when nominations change

A contributor who follows these steps changes the generated text list only. GitHub continues using `.github/labeler.yml`, so a nomination outside the directory rules will still miss the label, and CI currently does not call `--verify`. Can the instructions also say to update the YAML, run `--verify`, and commit both files, or have regeneration update both artifacts? [Diff line 40](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5463&path=dev-docs%2Fhigh-scrutiny.adoc&line=40&side=right)

## Verification evidence and CI

The body reports Linux generator verification, deliberate failure cases, idempotence, and module checks at this head. I found no matching board receipt for this head. GitHub workflows await approval. The Pull Request Labeler run ended in `startup_failure` with no jobs, so the run does not establish whether the new rule labels a PR. [Labeler run](https://github.com/apache/solr/actions/runs/47880014589), [earlier board review](https://github.com/nick-boss-tech/solr/blob/44eb19a2302d16c3ea3d26edcf2de8add0abf58b/records/report/high-scrutiny-review-20261207-report.json).

Additional workflow snapshot included [Pull Request Labeler](https://github.com/apache/solr/actions/runs/47880014589) (startup_failure), [Validate Changelog](https://github.com/apache/solr/actions/runs/47880011161) (action_required), [Solr Core Tests](https://github.com/apache/solr/actions/runs/47880011603) (action_required), [Gradle Precommit](https://github.com/apache/solr/actions/runs/47880011078) (action_required), [SolrJ Tests](https://github.com/apache/solr/actions/runs/47880011395) (action_required).

The pinned diff passed the whitespace check. This was a Windows source review. No local build or test was run.

## Description assessment

The PR body properly calls out label creation and deferred CI work. The guide should give the complete edit sequence available today. It also should distinguish the future machine-readable list consumer from the present YAML-based labeler. [SOLR-18730](https://issues.apache.org/jira/browse/SOLR-18730).

## Disposition

Needs work on the marker update instructions. Review recorded locally.
