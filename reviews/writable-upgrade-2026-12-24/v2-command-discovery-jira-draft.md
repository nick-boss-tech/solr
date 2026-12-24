# Discovering how to check an asynchronous V2 command

**Draft for [SOLR-15781](https://issues.apache.org/jira/browse/SOLR-15781) · 24 December 2026 · Unposted**

## Proposed Jira comment

```text
I checked the V2 status APIs while looking at the proposed collection {{UPGRADEINDEX}} in SOLR-18190 and SolrJ retries in SOLR-18341. For a collection command with ID {{upgrade-1}}, the cluster lookup is {{GET /api/cluster/commands/upgrade-1}}. [CoreAdmin status|https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/api/src/java/org/apache/solr/client/api/endpoint/GetNodeCommandStatusApi.java#L27-L49] is local to the accepting node and disappears on restart.

Suppose Solr accepts the upgrade but the reply never reaches SolrJ. Even when SolrJ should stop retrying, a second client could still check the original ID. A missing record leaves the outcome uncertain.

I'd start by describing the async ID parameter and where to look up status in the JAX-RS/OpenAPI definition. Generated SolrJ requests could then share a lookup helper. The upgrade coordinator would still own replica progress and cleanup. The first test would drop the reply after acceptance and check status from a second client without submitting the upgrade again.

Jason, would you be open to extending the V2 conventions with a small subtask for this, leaving runtime capability discovery during rolling upgrades for a separate discussion?

🤖 _AI text above_ 🤖 _(prepared on behalf of Nick Shanin)_
```

## Context for Nick

The [November dev-list proposal](https://lists.apache.org/thread/krj5cw1g1tc9yjbjkqpkjtg7fnlkc5g2) and [field discovery prototype](https://github.com/nick-boss-tech/solr/blob/f42d0a7c60b1660e66016b88d3254244e889ce16/dev-docs/discovery-fields-prototype.md) concern discovering data. The prototype explicitly limits results to the selected core. That distinction in scope is useful here. Neither establishes agreement on an administrative discovery endpoint.

The [upgrade author](https://github.com/apache/solr/pull/5406#issuecomment-7781108550) prioritizes replica correctness and allows for separate V2 work. The proposal leaves [upgrade execution](https://issues.apache.org/jira/browse/SOLR-18190) and [request replay](https://issues.apache.org/jira/browse/SOLR-18341) independently reviewable. A status lookup cannot establish safe replay of an ordinary update.

The existing [cluster](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/api/src/java/org/apache/solr/client/api/endpoint/ClusterCommandsApi.java#L30-L49) and [node](https://github.com/apache/solr/blob/99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3/solr/api/src/java/org/apache/solr/client/api/endpoint/GetNodeCommandStatusApi.java#L27-L49) lookups supply the starting point. If the accepting node is unknown or the ID cannot be matched to the original operation, preserve uncertainty. A generated client knows its build-time contract. Runtime discovery would need a concrete case where the server's actual support differs.

[Wishlist items 02, 07 and 08](https://github.com/nick-boss-tech/solr/blob/77b9f6462260804aab440879a12f993379cc0958/reviews/writable-upgrade-2026-12-24/wishlist.md) · [Proposed lost-reply test](https://github.com/nick-boss-tech/solr/blob/5f406c9ed682c013790e489e243e2220724e6a73/records/assignment/writable-upgrade-v2-reply-loss-dev-20261224.json)
