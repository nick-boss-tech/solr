# Solr PR 5455 review

**No actionable findings.** The pinned Spotless release supports the built-in wildcard lint and the change removes the unstable custom formatter step.

## Reviewed revision and public state

| Item | Snapshot |
| --- | --- |
| Date | December 7, 2026 (Eastern) |
| PR | [Build: make spotlessJava up-to-date checks work](https://github.com/apache/solr/pull/5455) |
| State | OPEN |
| Author | `dsmiley` |
| Target and base tip | `apache/solr:main` at `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Merge base | `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Reviewed head | `7feaf006ba070a6cd3e4699f6f5bacbf0e6fc869` |
| Tree | `80bc9e38e28d78b039275664659aa31b037e5140` |
| Scope | 1 files, 1 additions, 9 deletions |
| Discussion | 1 conversation comments, 0 reviews, 0 inline comments |
| Mergeability | MERGEABLE / CLEAN |
| Evidence | [Local snapshot](evidence/PR-5455/summary.txt), [coordination board](https://github.com/nick-boss-tech/solr/tree/44eb19a2302d16c3ea3d26edcf2de8add0abf58b) |

## Code and regression assessment

Solr pins Spotless 8.12.0. That version includes `forbidWildcardImports()` and excludes comment and text-block lookalikes. The Java lint remains in the existing Java formatter configuration.

## Architectural fit

The built-in lint is the existing plugin’s extension point and avoids turning a Gradle closure into part of Spotless’s serialized step identity.

## Maintenance and reuse

A single plugin call replaces the bespoke matcher and diagnostic. No new fixture or tool dependency is needed.

## Inline review findings

No actionable findings in the reviewed changes.

## Verification evidence and CI

Precommit and changelog checks passed. The author reports a second run was `UP-TO-DATE` and a real wildcard import still failed `spotlessCheck`. [Spotless 8.12.0 release notes](https://gitlab.com/diffplug/spotless/-/tags/gradle%2F8.12.0).

| Check | Observed result |
| --- | --- |
| [gradle check](https://github.com/apache/solr/actions/runs/47676822664/job/146168435895) | SUCCESS |
| [Check changelog entry](https://github.com/apache/solr/actions/runs/47676822750/job/146168436258) | SUCCESS |

Additional workflow snapshot included [PR Triage (LLM)](https://github.com/apache/solr/actions/runs/47676824207) (startup_failure), [Pull Request Labeler](https://github.com/apache/solr/actions/runs/47676822545) (startup_failure).

The pinned diff passed the whitespace check. This was a Windows source review. No local build or test was run.

## Description assessment

The body gives the old Gradle input that was invalidated, the replacement lint, and the before-and-after observations.

## Disposition

No actionable findings. Review recorded locally.
