# Streaming update after collection recreation

Status: investigation in progress. This explains the archived r13 failure; it
does not establish how often it occurs or that the current candidate passes.

## What happened

The [r13 streaming output](https://github.com/nick-boss-tech/solr/blob/e529105c47235a6cee046e1bcb4d757620942617/leg18-r8-streamdecorator/outputs/OUTPUT-org.apache.solr.client.solrj.io.stream.StreamDecoratorTest.txt)
records the following sequence in one r8 class run:

1. `testParallelUpdateStream` created `parallelDestinationCollection`, including
   shard 1 core `parallelDestinationCollection_shard1_replica_n1`, and later
   unloaded that core while deleting the collection.
2. `testParallelCommitStream` recreated the same collection. Its shard 1 core
   was `parallelDestinationCollection_shard1_replica_n3`.
3. A streaming worker sent an update to the earlier shard 1 `_replica_n1` core
   and got HTTP 404. Another old shard route also got 404. The exception surfaced
   through `CloudSolrClient.directUpdate` and the stream. The collection-status
   request shown in the log came after the failed routes.

The [JUnit XML](https://github.com/nick-boss-tech/solr/blob/e529105c47235a6cee046e1bcb4d757620942617/leg18-r8-streamdecorator/xml/TEST-org.apache.solr.client.solrj.io.stream.StreamDecoratorTest.xml)
records the failing method. In the same diagnostic the exact parent passed
55 tests; r6 hit a suite timeout at a different method. These are single runs,
not an established failure rate or a controlled proof of causation. The 404 is
not the original r6 timeout.

## Why this is plausible under the candidate

The failed stream expression supplies HTTP Solr base URLs. `StreamHandler`
supplies the server's shared client cache to the stream, and `UpdateStream`
uses the supplied cache. `BaseHttpClusterStateProvider.getState` builds an
ordinary `ClusterState.CollectionRef` from an HTTP cluster-status response.
That reference's `isKnownStale()` defaults to false: it does not receive a
ZooKeeper replacement notification. The r8 cache change can therefore detect
replacement only when the particular provider supplies a stale signal; the
HTTP-backed case can still route from an older cached collection.

That source analysis is consistent with the trace, but the archived output does
not itself identify the exact client/cache instance or log the contents of its
cache before dispatch. A fresh comparison needs to check those details rather
than assume them. It must also distinguish a provider's stale snapshot from a
fresh response that the cache later refuses to adopt.

The parent treats a 404 as a reason to invalidate and retry the whole request.
The r8 guard can instead return a routed failure when multiple routes may have
been sent; it starts a refresh for future requests. That is a real safety and
availability tradeoff: a 404 from one route is not, by itself, evidence that
all other routes did no work. The archived two 404 responses do not establish
the delivery outcome of every attempted operation. Do not restore unconditional
whole-request replay on this evidence alone.

## Next experiment

The [r16 Linux gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/solrj-cloud-integrated-streaming-linux-r16-20261219.json)
compares the whole streaming class on the exact parent, r8, and the candidate
with the compilation repair, under the archived seed and environment. The full
class matters because the earlier creation and deletion can establish the stale
state used by the later test. Preserve both old and new core names, route
attempts, actual provider/cache identity when observable, and each result. If
the sequence is not reproducible or internal state is not visible, build a
deterministic HTTP-provider recreation fixture as a separate follow-up.

The compile-only candidate is
[`63fad0ff02e7ba855fefc5c3d420f10aac2ebb64`](https://github.com/nick-boss-tech/solr/commit/63fad0ff02e7ba855fefc5c3d420f10aac2ebb64).
It repairs the two invalid test constructors and does not change production
behavior. Linux compilation and behavioral results are pending.
