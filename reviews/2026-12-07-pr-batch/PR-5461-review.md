# Solr PR 5461 review

**Needs work.** Metrics can return OpenMetrics bytes under a Prometheus content type when the two formats have unequal preferences.

## Reviewed revision and public state

| Item | Snapshot |
| --- | --- |
| Date | December 7, 2026 (Eastern) |
| PR | [SOLR-18483: Negotiate v2 response formats via 'Accept', deprecate 'wt'](https://github.com/apache/solr/pull/5461) |
| State | OPEN |
| Author | `epugh` |
| Target and base tip | `apache/solr:main` at `adaed2fe3cbb73e988c14b3f81da5f0b1cb7680c` |
| Merge base | `adaed2fe3cbb73e988c14b3f81da5f0b1cb7680c` |
| Reviewed head | `96cc9ef20356459ea4ccb7332ff0fa4150672e22` |
| Tree | `c43e2aa1066e4ba50b4a54d11b927ef25b9b6ef8` |
| Scope | 16 files, 251 additions, 94 deletions |
| Discussion | 1 conversation comments, 4 reviews, 4 inline comments |
| Mergeability | MERGEABLE / CLEAN |
| Evidence | [Local snapshot](evidence/PR-5461/summary.txt), [coordination board](https://github.com/nick-boss-tech/solr/tree/44eb19a2302d16c3ea3d26edcf2de8add0abf58b) |

## Code and regression assessment

Jersey now picks a response media type for the metrics endpoint. `PrometheusResponseWriter` independently checks whether the raw request header contains `application/openmetrics-text` and `version=1.0.0`. These two decisions can disagree. The newly added weighted test favors OpenMetrics and checks the media type only. The already-posted metrics findings cover unsupported-format status and the fan-out proxy, which are distinct from the direct-node body mismatch.

## Architectural fit

Regular v2 resources keep the legacy writer override and add `Accept` for the transition to PR 4946. The raw file and metrics APIs are separate consumers of the new `@Produces` path. The metrics writer should receive the selected representation, especially now that clients can send preferences as a list.

## Maintenance and reuse

`GetMetricsTest` already covers weighted headers and both content types. Assert the actual body for the opposite preference in that suite. SolrJ’s empty content type set for streaming parsers avoids imposing a parser-derived restriction on existing raw-download calls. The file-store test covers the no-header path.

## Inline review findings

### [P2] Serialize metrics in the negotiated format

If the client prefers Prometheus `text/plain` and also lists OpenMetrics 1.0.0 with a lower quality, Jersey can select `text/plain` while `PrometheusResponseWriter` still emits OpenMetrics because it finds the OpenMetrics tokens in the raw header. A scraper then gets a body in a different format from the advertised one. Could the writer use Jersey’s selected media type and the weighted test assert both the header and body for each preference? [Diff line 44](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5461&path=solr%2Fapi%2Fsrc%2Fjava%2Forg%2Fapache%2Fsolr%2Fclient%2Fapi%2Fendpoint%2FMetricsApi.java&line=44&side=right) [Supporting source 1](https://github.com/apache/solr/blob/96cc9ef20356459ea4ccb7332ff0fa4150672e22/solr/core/src/java/org/apache/solr/response/PrometheusResponseWriter.java#L72-L106) [Supporting source 2](https://github.com/apache/solr/blob/96cc9ef20356459ea4ccb7332ff0fa4150672e22/solr/core/src/test/org/apache/solr/handler/admin/api/GetMetricsTest.java#L200-L216)

## Verification evidence and CI

Core, SolrJ, UI, precommit, and changelog checks passed. An existing reviewer also reports 127 tests passing after merging current main locally. Neither that review nor its inline metrics notes report opposing preference with a body assertion. [Prior metrics discussion](https://github.com/apache/solr/pull/5461#discussion_r4828826088).

| Check | Observed result |
| --- | --- |
| [Run Admin UI browser tests](https://github.com/apache/solr/actions/runs/47891286250/job/146881931570) | SUCCESS |
| [gradle check](https://github.com/apache/solr/actions/runs/47891286109/job/146881931105) | SUCCESS |
| [Run Solr Core Tests (cloud)](https://github.com/apache/solr/actions/runs/47891285880/job/146881931160) | SUCCESS |
| [Run New UI tests](https://github.com/apache/solr/actions/runs/47891285959/job/146881929593) | SUCCESS |
| [Run SolrJ Tests](https://github.com/apache/solr/actions/runs/47891286162/job/146881931546) | SUCCESS |
| [Check changelog entry](https://github.com/apache/solr/actions/runs/47891286021/job/146881930121) | SUCCESS |
| [Run Solr Core Tests (search)](https://github.com/apache/solr/actions/runs/47891285880/job/146881931234) | SUCCESS |
| [Run Solr Core Tests (handler)](https://github.com/apache/solr/actions/runs/47891285880/job/146881930632) | SUCCESS |
| [Run Solr Core Tests (other)](https://github.com/apache/solr/actions/runs/47891285880/job/146881931307) | SUCCESS |

Additional workflow snapshot included [Pull Request Labeler](https://github.com/apache/solr/actions/runs/47891285267) (startup_failure).

The pinned diff passed the whitespace check. This was a Windows source review. No local build or test was run.

## Description assessment

`SOLR-18483` calls for a compatible backport before PR 4946 removes `wt` on main. The metrics body mismatch is relevant to that backport. [SOLR-18483](https://issues.apache.org/jira/browse/SOLR-18483), [PR 4946](https://github.com/apache/solr/pull/4946).

## Disposition

Needs work. Review recorded locally.
