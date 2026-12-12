# Review: PR 5485 managed-resource metric labels

Reviewed 2026-12-12. **No actionable defect found in the scoped source review.** [PR](https://github.com/apache/solr/pull/5485) is open, draft; head `4c9a80531e93d5e01f2a91be537d7ad23e99180b`, base `ae4c507fa7f7538baeee0eb6c1ca68fe6870f305`, merge base `59b8570c3c312de0ce55dc622813aacd4f0559de`.

## Correctness and fit

The [schema handler](https://github.com/apache/solr/blob/4c9a80531e93d5e01f2a91be537d7ad23e99180b/solr/core/src/java/org/apache/solr/handler/SchemaHandler.java) now initializes the managed-resource sub-handler with its parent attributes. The sub-handler remains a sibling metrics context and receives its own QUERY category through `RequestHandlerBase`; the core attributes distinguish its series between cores. The helper handles both initialization orders: before and after `inform` creates the sub-handler.

On rename and swap, [the core metrics manager](https://github.com/apache/solr/blob/4c9a80531e93d5e01f2a91be537d7ad23e99180b/solr/core/src/java/org/apache/solr/metrics/SolrCoreMetricManager.java) closes old contexts and reinitializes registered producers using current core attributes. `CoreContainer` rename and `SolrCores` swap both invoke that path. The helper reinitializes and registers the sub-handler for cleanup in the new context. I found no defect in this lifecycle trace. The approach reuses existing handler and metrics machinery.

The added test creates three cores, renames one before the requests, sends managed-resource requests, and checks unfiltered and name-filtered Prometheus snapshots for all three core labels. This exercises the reported multi-core and post-rename scenarios. It does not itself test a swap or inspect traffic already recorded before rename; those claims are supported by the shared lifecycle trace, not a separately executed test here. It asserts core-label presence rather than exact counter values. The author reports the test fails on main; the fail-before log was not inspected.

## Verification and limits

At capture, Gradle check, the listed core test jobs, changelog validation and SonarCloud reported success. Individual test logs and the author's manual scrape were not independently inspected. No tests, compilation or formatting were run for this review on Windows. No upstream review or comment was posted.
