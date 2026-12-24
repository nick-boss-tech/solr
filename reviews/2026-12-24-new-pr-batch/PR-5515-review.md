# [PR 5515](https://github.com/apache/solr/pull/5515) · Avoid repeated alias lookups

Merged. Head `958b595087c3ce06b7db4b732ee3f334c9316c2b`; base and merge base `39519c29cb10ac3b064c4530d012e69e4c528b92`.

**No actionable finding in the traced alias path.** [The provider](https://github.com/apache/solr/blob/958b595087c3ce06b7db4b732ee3f334c9316c2b/solr/solrj/src/java/org/apache/solr/client/solrj/impl/BaseHttpClusterStateProvider.java#L103-L109) returns no collection state for a known alias, allowing CloudSolrClient to resolve it through the existing alias path. That path still uses the existing timed alias cache. The added integration tests count administrative and search requests for collection and alias queries; they do not exhaust alias deletion, replacement or outage timing. A stale cached alias is a compatibility consideration within the existing cache policy, not evidence here of a new permanent stale result.

Captured SolrJ and core tests passed. The captured `gradle check` failed on a UI download timeout and an Antora build failure; that check is not a pass and no causal link to this change was established. No local Solr build or tests ran on Windows. No upstream action was taken.
