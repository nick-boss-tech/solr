# Solr PR 5458 review

**No actionable findings.** Runtime classpath fingerprints ignore the volatile manifest attribute. The packaged JAR still carries it.

## Reviewed revision and public state

| Item | Snapshot |
| --- | --- |
| Date | December 7, 2026 (Eastern) |
| PR | [Build: ignore Implementation-Version in runtime classpath normalization](https://github.com/apache/solr/pull/5458) |
| State | OPEN |
| Author | `dsmiley` |
| Target and base tip | `apache/solr:main` at `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Merge base | `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Reviewed head | `10bfa2055507ba9132e81846bb24bfa94f565c33` |
| Tree | `8afa2ed22960a6d71f222fcb8e4c05811bc7cd13` |
| Scope | 1 files, 10 additions, 0 deletions |
| Discussion | 0 conversation comments, 1 reviews, 0 inline comments |
| Mergeability | MERGEABLE / CLEAN |
| Evidence | [Local snapshot](evidence/PR-5458/summary.txt), [coordination board](https://github.com/nick-boss-tech/solr/tree/44eb19a2302d16c3ea3d26edcf2de8add0abf58b) |

## Code and regression assessment

`ignoreAttribute("Implementation-Version")` changes the consuming subproject’s runtime classpath fingerprint. The manifest-writing code still records the Solr revision. `SystemInfoProvider` and `CoreContainerProvider` continue to see the version when a JVM reads the packaged JAR.

## Architectural fit

The normalization uses Gradle’s built-in consumer-side API beside Solr’s manifest convention. It applies to the attribute on all JARs in those runtime classpaths. I found no repository test with an assertion on the exact implementation revision that would depend on re-executing solely for that attribute.

## Maintenance and reuse

No synthetic version file or duplicate version calculation is introduced. The author calls out the companion test-default change in PR 5459.

## Inline review findings

No actionable findings in the reviewed changes.

## Verification evidence and CI

Precommit and changelog checks passed. The author reports a fixed-seed scripting test stayed `UP-TO-DATE` after an empty commit while JARs were repacked, and reran after the same step on main. [Gradle runtime normalization](https://docs.gradle.org/current/userguide/incremental_build.html).

| Check | Observed result |
| --- | --- |
| [gradle check](https://github.com/apache/solr/actions/runs/47695239771/job/146226604761) | SUCCESS |
| [Check changelog entry](https://github.com/apache/solr/actions/runs/47695239779/job/146226604772) | SUCCESS |

Additional workflow snapshot included [Pull Request Labeler](https://github.com/apache/solr/actions/runs/47695240941) (startup_failure), [PR Triage (LLM)](https://github.com/apache/solr/actions/runs/47695239745) (startup_failure).

The pinned diff passed the whitespace check. This was a Windows source review. No local build or test was run.

## Description assessment

The body explains how the JAR and the fingerprint differ and states the current `tests.neverUpToDate` precondition for this benefit.

## Disposition

No actionable findings. Review recorded locally.
