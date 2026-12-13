# Solr PR 5457 review

**No actionable findings.** The guide and SolrJ Javadocs now distinguish the cluster-state replica name from its core name.

## Reviewed revision and public state

| Item | Snapshot |
| --- | --- |
| Date | December 7, 2026 (Eastern) |
| PR | [Docs: clarify replica name (coreNodeName) vs core name](https://github.com/apache/solr/pull/5457) |
| State | OPEN |
| Author | `dsmiley` |
| Target and base tip | `apache/solr:main` at `c0efef573e7f4e1246ab581abd80baff9f373d4e` |
| Merge base | `51bb3a6ed782fba09c1430992296cb6014943f7f` |
| Reviewed head | `b54908c73bf4bd0e085900d6c4bee1ad49005fdc` |
| Tree | `ddf323e75a83dd4aa9cf04c7831d4fabf0d484cb` |
| Scope | 4 files, 23 additions, 9 deletions |
| Discussion | 0 conversation comments, 0 reviews, 0 inline comments |
| Mergeability | MERGEABLE / CLEAN |
| Evidence | [Local snapshot](evidence/PR-5457/summary.txt), [coordination board](https://github.com/nick-boss-tech/solr/tree/44eb19a2302d16c3ea3d26edcf2de8add0abf58b) |

## Code and regression assessment

`Replica.getName()` is the cluster-state identifier and `getCoreName()` names the core within its node. The Collections API examples use `core_node…` in the four edited parameter definitions. The core startup path waits for shard state with an explicit `coreNodeName` and looks up the assignment by node and core when it is absent.

## Architectural fit

The Glossary defines the two identifiers once and the task pages point to it. The API contract and runtime code are unchanged by the Javadoc and guide edits.

## Maintenance and reuse

The example names are consistent with the existing `Replica` identifiers and the new cross-references use the existing glossary anchor.

## Inline review findings

No actionable findings in the reviewed changes.

## Verification evidence and CI

Core, SolrJ, precommit, and changelog checks passed. I inspected the source and links without running an Antora site build.

| Check | Observed result |
| --- | --- |
| [gradle check](https://github.com/apache/solr/actions/runs/47693788918/job/146222026964) | SUCCESS |
| [Run Solr Core Tests (cloud)](https://github.com/apache/solr/actions/runs/47693789061/job/146222027121) | SUCCESS |
| [Run SolrJ Tests](https://github.com/apache/solr/actions/runs/47693788890/job/146222026887) | SUCCESS |
| [Check changelog entry](https://github.com/apache/solr/actions/runs/47693788999/job/146222026910) | SUCCESS |
| [Run Solr Core Tests (search)](https://github.com/apache/solr/actions/runs/47693789061/job/146222026827) | SUCCESS |
| [Run Solr Core Tests (handler)](https://github.com/apache/solr/actions/runs/47693789061/job/146222027182) | SUCCESS |
| [Run Solr Core Tests (other)](https://github.com/apache/solr/actions/runs/47693789061/job/146222027203) | SUCCESS |

Additional workflow snapshot included [PR Triage (LLM)](https://github.com/apache/solr/actions/runs/47693788786) (startup_failure), [Pull Request Labeler](https://github.com/apache/solr/actions/runs/47693790059) (startup_failure).

The pinned diff passed the whitespace check. This was a Windows source review. No local build or test was run.

## Description assessment

The scope matches the commit. The PR body contains escaped backticks around the identifiers. The guide itself uses the intended code formatting.

## Disposition

No actionable findings. Review recorded locally.
