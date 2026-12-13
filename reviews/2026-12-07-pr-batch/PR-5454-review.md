# Solr PR 5454 review

**Needs work.** The monitor closes the reported race for one stable package snapshot. Concurrent publication can still mark an unloaded revision as applied.

## Reviewed revision and public state

| Item | Snapshot |
| --- | --- |
| Date | December 7, 2026 (Eastern) |
| PR | [Package API: wait for in-progress package refresh when syncing nodes](https://github.com/apache/solr/pull/5454) |
| State | OPEN |
| Author | `dsmiley` |
| Target and base tip | `apache/solr:main` at `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Merge base | `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Reviewed head | `3cfa1eefb1e0527c77a8d3d65cfe2587f59e897f` |
| Tree | `89d52435894822ab34ba32215a302360c5ba04f1` |
| Scope | 2 files, 15 additions, 5 deletions |
| Discussion | 0 conversation comments, 1 reviews, 0 inline comments |
| Mergeability | MERGEABLE / UNSTABLE |
| Evidence | [Local snapshot](evidence/PR-5454/summary.txt), [coordination board](https://github.com/nick-boss-tech/solr/tree/44eb19a2302d16c3ea3d26edcf2de8add0abf58b) |

## Code and regression assessment

The watcher publishes `pkgs` before calling the synchronized loader. The new unconditional call correctly waits for an active load, or performs it if the watcher has yet to enter. The loader still reads `pkgs` twice, which leaves a separate publication race. The existing retry loop can also return after exhausting its polls, so the changelog’s cluster-wide guarantee is stronger than the API’s current behavior.

## Architectural fit

Reusing the existing loader monitor keeps loading and listener notification on the same path as add, delete, and ZooKeeper refresh. The loaded state should represent the specific snapshot that completed both operations.

## Maintenance and reuse

`PackageToolTest.testPackageTool` already exercises install and verification. Existing package fixtures are a better home for a controlled publication-during-refresh regression than a new cluster fixture or a sleep.

## Inline review findings

### [P2] Refresh and record the same package snapshot

This call waits for the loader monitor, but the loader diffs one read of `packageStore.pkgs` and saves a second read as `myCopy` after notifying listeners. `PackageStore.refreshPackages()` can publish a newer snapshot between the reads. The waiting refresh then sees that newer snapshot as already applied and skips loading it. Can the loader capture one snapshot and use it for both the diff and `myCopy`? [Diff line 381](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5454&path=solr%2Fcore%2Fsrc%2Fjava%2Forg%2Fapache%2Fsolr%2Fpkg%2FPackageStore.java&line=381&side=right) [Supporting source 1](https://github.com/apache/solr/blob/3cfa1eefb1e0527c77a8d3d65cfe2587f59e897f/solr/core/src/java/org/apache/solr/pkg/SolrPackageLoader.java#L83-L110) [Supporting source 2](https://github.com/apache/solr/blob/3cfa1eefb1e0527c77a8d3d65cfe2587f59e897f/solr/core/src/java/org/apache/solr/pkg/PackageStore.java#L108-L114)

## Verification evidence and CI

The cloud, search, and other Core groups passed. The handler group reported two failures and named `TestSchemaDesigner.testBasicUserWorkflow` in its failed-test summary. That run does not establish a package regression. The author reports `check -x test` passed and added no focused regression for the timing window. [Handler job](https://github.com/apache/solr/actions/runs/47674545767/job/146161198164).

| Check | Observed result |
| --- | --- |
| [gradle check](https://github.com/apache/solr/actions/runs/47674545837/job/146161193325) | SUCCESS |
| [Run Solr Core Tests (cloud)](https://github.com/apache/solr/actions/runs/47674545767/job/146161197968) | SUCCESS |
| [Check changelog entry](https://github.com/apache/solr/actions/runs/47674545870/job/146161176915) | SUCCESS |
| [Run Solr Core Tests (search)](https://github.com/apache/solr/actions/runs/47674545767/job/146161198280) | SUCCESS |
| [Run Solr Core Tests (handler)](https://github.com/apache/solr/actions/runs/47674545767/job/146161198164) | FAILURE |
| [Run Solr Core Tests (other)](https://github.com/apache/solr/actions/runs/47674545767/job/146161198248) | SUCCESS |

Additional workflow snapshot included [Pull Request Labeler](https://github.com/apache/solr/actions/runs/47674543384) (startup_failure).

The pinned diff passed the whitespace check. This was a Windows source review. No local build or test was run.

## Description assessment

The body accurately describes the original race. Qualify the claim that every node has loaded it until the concurrent publication and poll-exhaustion cases are covered.

## Disposition

Needs work. Review recorded locally.
