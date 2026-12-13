# Solr PR 5456 review

**No actionable findings.** The incremental validators track artifacts and license inputs, then hand reference lists to the dangling-file check.

## Reviewed revision and public state

| Item | Snapshot |
| --- | --- |
| Date | December 7, 2026 (Eastern) |
| PR | [Build: make jar license/checksum validation incremental](https://github.com/apache/solr/pull/5456) |
| State | OPEN |
| Author | `dsmiley` |
| Target and base tip | `apache/solr:main` at `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Merge base | `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Reviewed head | `8151e49a11971b8a63396c77da19ed501a954dcd` |
| Tree | `44a2536b9dfa0329688d3ce36a8a321446ebb600` |
| Scope | 1 files, 60 additions, 20 deletions |
| Discussion | 0 conversation comments, 0 reviews, 0 inline comments |
| Mergeability | MERGEABLE / CLEAN |
| Evidence | [Local snapshot](evidence/PR-5456/summary.txt), [coordination board](https://github.com/nick-boss-tech/solr/tree/44eb19a2302d16c3ea3d26edcf2de8add0abf58b) |

## Code and regression assessment

The checksum task tracks JARs, SHA files, and the Lucene development version. The license task tracks the shipped artifact identities and LICENSE/NOTICE files. The dangling task depends on the project `licenses` tasks and reads their outputs along with the license directory. The standard full validation path retains the existing checksum, missing-license, and dangling-file failure decisions.

## Architectural fit

Reference list files let the dangling check consume output from validators Gradle skips as up to date. `collectJarInfos` still supplies the pre-existing resolved dependency inventory and runs before the validators. `updateLicenses` retains its separate ordering constraint.

## Maintenance and reuse

The implementation leaves dependency collection and the license-type rules in place. It adds three Gradle outputs and replaces per-dependency file-tree scans with one scan and in-memory matching. I traced normal full and update ordering from source. I did not exercise custom `-x` task combinations.

## Inline review findings

No actionable findings in the reviewed changes.

## Verification evidence and CI

Precommit and changelog checks passed. The author reports two `licenses` runs and separate invalidation checks for a corrupt SHA, missing license, and extra license file. The published PR does not link the incremental test logs.

| Check | Observed result |
| --- | --- |
| [gradle check](https://github.com/apache/solr/actions/runs/47679627451/job/146177394543) | SUCCESS |
| [Check changelog entry](https://github.com/apache/solr/actions/runs/47679627443/job/146177394470) | SUCCESS |

Additional workflow snapshot included [PR Triage (LLM)](https://github.com/apache/solr/actions/runs/47679628775) (startup_failure), [Pull Request Labeler](https://github.com/apache/solr/actions/runs/47679627310) (startup_failure).

The pinned diff passed the whitespace check. This was a Windows source review. No local build or test was run.

## Description assessment

The body distinguishes validator reuse from the still-running dependency inventory and explains what changes invalidate the tasks.

## Disposition

No actionable findings. Review recorded locally.
