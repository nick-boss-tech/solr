# [PR 5551](https://github.com/apache/solr/pull/5551) · Deduplicate collection watches

**Finding confirmed on second pass · Restore synchronization around `ActiveReplicaWatcher`.** Distinct notification paths can still enter the same callback concurrently even if ZooKeeper deduplicates the underlying path watch. The code and interleaving below establish the risk; it has not been reproduced in a running cluster. See the [second pass](second-pass-findings-and-sql-authz.md#pr-5551--concurrent-replica-callbacks).

| Item | Snapshot |
| --- | --- |
| State | Open |
| Head | [`c3c74b60b1d5c7121b5e492763b928c35d2ba2f9`](https://github.com/apache/solr/commit/c3c74b60b1d5c7121b5e492763b928c35d2ba2f9) |
| GitHub base | `21c19ebc48efaef8e2e8f1cb11cb22846fa5bf0e` |
| Merge base | `9f8635aa711fb8757bcf11a9311dd5cce3fe8052` |
| Inspected upstream main | `99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3` |

## Correctness

The [removed monitor](https://github.com/apache/solr/blob/c3c74b60b1d5c7121b5e492763b928c35d2ba2f9/solr/core/src/java/org/apache/solr/cloud/ActiveReplicaWatcher.java#L121) protects more than duplicate ZooKeeper watch registrations. The collection-state [notification pool](https://github.com/apache/solr/blob/c3c74b60b1d5c7121b5e492763b928c35d2ba2f9/solr/solrj-zookeeper/src/java/org/apache/solr/common/cloud/ZkStateReader.java#L1916-L1952) dispatches independently, and the [wrapper](https://github.com/apache/solr/blob/c3c74b60b1d5c7121b5e492763b928c35d2ba2f9/solr/solrj-zookeeper/src/java/org/apache/solr/common/cloud/ZkStateReader.java#L2185-L2202) also calls the same delegate for live-node changes. Registration itself calls the delegate synchronously. Multiple queued collection notifications can overlap as well.

The callback checks and mutates `lastZkVersion`, ordinary `ArrayList`s, and the latch without other locking. Two overlapping invocations can both pass the version and membership checks for the same active replica before either removes it, then both decrement the latch. [AddReplicaCmd](https://github.com/apache/solr/blob/c3c74b60b1d5c7121b5e492763b928c35d2ba2f9/solr/core/src/java/org/apache/solr/cloud/api/collections/AddReplicaCmd.java#L193-L214) uses this latch for `waitForFinalState`, including multi-replica requests, so a duplicate decrement could make it return before all requested replicas are active. The [ADDREPLICA guide](https://github.com/apache/solr/blob/c3c74b60b1d5c7121b5e492763b928c35d2ba2f9/solr/solr-ref-guide/modules/deployment-guide/pages/replica-management.adoc#L191-L245) documents that opt-in guarantee and multiple replicas. [SOLR-11535](https://issues.apache.org/jira/browse/SOLR-11535) records historical overlapping callbacks, although it does not reproduce this head. This interleaving is inferred from source, not an observed production incident. A node membership event and a collection change are independent even with only one watch per path. Retaining the monitor appears compatible with the deduplication change.

The patch also removes synchronization from `UnloadCoreOnDeletedWatcher`; callbacks can overlap there too, but the code handles the non-existent-core case. I did not establish a distinct user-visible failure there.

## Architecture, maintenance and verification

Implementing equality per reader and collection addresses the stated duplicate-registration mechanism without a new long-lived watcher registry. The added test exercises repeated register/unregister and counts fired watches; its author notes its fixed sleep can miss a late callback. It does not test overlapping delegate invocations or the latch invariant. I did not verify every ZooKeeper session/reconnection race, nor run a concurrency reproduction.

At capture all nine reported GitHub checks passed, including the core cloud suite and `gradle check`. These are GitHub results, not local proof of the interleaving. No Solr build, tests or formatting ran on Windows. Captured discussion had no inline comments or reviews addressing this finding.

## Proposed inline comment · unposted

Anchor: [`ActiveReplicaWatcher.java:121`](https://github.com/apache/solr/blob/c3c74b60b1d5c7121b5e492763b928c35d2ba2f9/solr/core/src/java/org/apache/solr/cloud/ActiveReplicaWatcher.java#L121).

> 🤖 *AI text below*
>
> Could this callback keep its synchronization? Deduplicating the ZooKeeper watch does not serialize collection notifications with live-node notifications (or other queued collection notifications). Two invocations can both see the same replica in `solrCoreNames` before either removes it, then count the latch down twice; for a multi-replica `ADDREPLICA` with `waitForFinalState`, that could release the wait before every replica is active. This is from tracing the callbacks, not a reproduced failure.

No upstream comment or review has been submitted.
