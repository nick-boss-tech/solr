# [PR 5547](https://github.com/apache/solr/pull/5547) · Cluster status during a ZooKeeper outage

**Finding · The new connectivity flag can miss a collection-state fallback during a transient outage.** The request can return a cached lazy collection and `zkConnected=true`; the interleaving is inferred from source and has not been reproduced.

| Item | Snapshot |
| --- | --- |
| State | Open draft |
| Head | [`e0f0759aed4087609ac4eb31e39f2d56726f882d`](https://github.com/apache/solr/commit/e0f0759aed4087609ac4eb31e39f2d56726f882d) |
| GitHub base | `1d8b54bdc338adc54a6f6dd8e67bd8da745c49a3` |
| Merge base with inspected main | `fde6afc9fcb0cc788d90491d6eed9bbbbe5c942e` |
| Inspected main | `99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3` |

## Correctness

The change can help a newly started HTTP-based client when a node already cached the needed collection and ZooKeeper is unavailable. It cannot reconstruct a never-loaded lazy collection; the PR states that limitation. The outage test warms that cache, waits until both nodes report disconnected, and checks the v1 and v2 responses and a new client query.

The PR says the flag lets clients distinguish cached from live answers. [ClusterStatus](https://github.com/apache/solr/blob/e0f0759aed4087609ac4eb31e39f2d56726f882d/solr/core/src/java/org/apache/solr/handler/admin/ClusterStatus.java#L175-L193) records a failed live-node read, but after collecting the other state it only samples `isConnected()`. The [lazy collection ref](https://github.com/apache/solr/blob/e0f0759aed4087609ac4eb31e39f2d56726f882d/solr/solrj-zookeeper/src/java/org/apache/solr/common/cloud/ZkStateReader.java#L760-L797) can independently return old collection state after a connection-related read failure, with no indication to ClusterStatus. If the live-node read succeeded and the client reconnects by the final sample, the response can report true even though the collection came from the fallback. The HTTP provider then also omits the new warning. The stable outage test does not exercise this reconnect window.

The flag name could instead be defined narrowly as connectivity at the final check, but that would not provide the cached-versus-live distinction claimed in the PR. A per-request indication that any collection fell back, or a narrower documented contract, would make that decision explicit. Cached watched states and reconnect timing have other consistency limits; this review does not establish an atomic snapshot or a specific misrouted request.

The lazy-ref fallback also applies outside CLUSTERSTATUS, including callers of `getCollectionOrNull` and ZooKeeper-backed SolrJ. That wider availability versus freshness tradeoff is intentional in the implementation but deserves attention because `CollectionRef.get()` documents a fresh fetch for lazy refs. I did not establish a separate concrete failure from that change.

## Maintenance and verification

The shared status path avoids duplicating response logic for v1 and v2. Tests cover the stable outage and the author reports focused suites; they do not establish transient connection and reconnect behavior. Captured GitHub checks show 12 passes, including core and SolrJ. No Solr build, tests or formatting ran on Windows. The captured discussion contains no inline thread or review on this concern.

## Proposed inline comment · unposted

Anchor: [`ClusterStatus.java:190`](https://github.com/apache/solr/blob/e0f0759aed4087609ac4eb31e39f2d56726f882d/solr/core/src/java/org/apache/solr/handler/admin/ClusterStatus.java#L190).

> 🤖 *AI text below*
>
> Could the flag also reflect a lazy collection read that fell back to cached state? If the live-node read succeeds, a collection read then loses its connection, and ZooKeeper reconnects before this final check, `LazyCollectionRef` can return its cached value while this response still reports `zkConnected=true`. That would make the flag miss the cached answer described in the PR; this is a source-level interleaving rather than a reproduced failure.

No upstream comment or review has been submitted.
