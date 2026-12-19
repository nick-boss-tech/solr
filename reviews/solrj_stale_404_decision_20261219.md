# SolrJ stale-route 404: evidence and design decision

**Working analysis · 19 December 2026 · AI-assisted**

The paired Linux run exposes an availability regression in the current Cloud candidate. In this controlled workload, the candidate failed five of nine tests during setup, while its exact parent passed all nine. Both used the same test source, seed, locale, time zone, encoding and forced TLS. This is one paired run, not a complete reproduction of every failure in the earlier full check.

Do not submit the candidate as ready. At the same time, do not restore unconditional whole-batch retry for 404: an earlier controlled case shows that it can repeat a completed shard.

## What the paired run establishes

The [receipt](https://github.com/nick-boss-tech/solr/blob/acf6a10799cfbb735b82eef4e9e0c7c40abb2bf2/records/receipt/solrj-taskmgmt-404-paired-linux-r7-20261219-receipt.json) pins candidate 93ae9643 and parent 9bc9b0b1. The [evidence archive](https://github.com/nick-boss-tech/solr/tree/e0bd60704bda606a740ebb1e78edae0f6144c618) contains both commands, exits and XML files. All 81 manifest entries were independently downloaded and matched their SHA-256 hashes.

The test deletes and recreates a two-shard collection while keeping a Cloud client. The candidate's five failures occurred during a batch update in setup. In each failure, the archived server log records a 404 for each of the two targeted old core routes. The parent run also encountered stale-route 404s, logged four state-retry warnings, and completed all nine tests.

The logged [404 path](https://github.com/nick-boss-tech/solr/blob/93ae9643f4f062adf2bb50558c0016d252f44f38/solr/core/src/java/org/apache/solr/servlet/HttpSolrCall.java#L316-L348) is the local no-handler, no-collection or no-core branch before the normal handler action. That supports a pre-handler explanation for these observed server log entries. The log alone does not establish the history of every possible lower-layer endpoint attempt or prove how other 404 responses were generated.

The paired command selected a single test class and forced TLS. The original full check randomized its broader environment. The pair is strong evidence for this behavior under the tested conditions; it does not prove the cause of every failure in that full check.

## Why retrying every 404 is unsafe

The earlier [parallel baseline](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L1134) and [sequential baseline](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L2725) each recorded A=6 and B=0 after a controlled B-route 404. A had already applied its atomic increment before B's fault was injected. The baseline repeated A while trying to recover B.

On the candidate, the matching [parallel and sequential traces](https://github.com/nick-boss-tech/solr/blob/0c7c09a1bb47068cccf2c15be05be1b2d40a3532/traces/ROUTE_OBSERVATION.txt) show A=1, B=0 and a caller error. Those failures were injected at the load-balancer boundary. They establish the batch-scope risk, not the frequency of a real 404.

| Scenario | What is known in the experiment | Why it matters |
| --- | --- | --- |
| Recreated collection | Both current shard targets logged pre-handler 404s. The parent refreshed and the test completed. | A blanket stop loses useful availability when none of these observed targets had a handler. |
| Partial batch | A applied before B's injected 404. The baseline repeated A until it reached 6. | A 404 on B does not authorize resending A. |
| Ambiguous or custom response | A generic HTTP 404 can come from a different point in the request path, including intermediaries or handler errors. | Status alone does not prove that every attempt for every route was unprocessed. |

The [client error parser](https://github.com/nick-boss-tech/solr/blob/93ae9643f4f062adf2bb50558c0016d252f44f38/solr/solrj/src/java/org/apache/solr/client/solrj/impl/HttpSolrClient.java#L232-L251) can expose an HTML 404 as a generic remote error. In the paired failure the message was null. The client has no demonstrated structured indication that this 404 came from the specific pre-handler branch.

## Candidate directions

| Direction | Benefit | Requirement and limitation |
| --- | --- | --- |
| Keep the conservative stop | Preserves the demonstrated partial-batch boundary. | Accepts the reproduced stale-collection availability regression. The current test suite remains red; do not hide it by changing the test alone. |
| Retry every 404 | Restores the parent path in the paired case. | Reintroduces the measured A=6 duplicate. Reject as a general fix. |
| Retry only when every route is proven unprocessed | Could recover the all-rejected case without replaying a successful shard. | Needs reliable proof for every attempt and endpoint, all parallel outcomes, body reconstruction, and later phases. A bare status code or the last error alone is insufficient. Older servers and unrecognized responses need a conservative fallback. |
| Improve cache freshness before dispatch | May reduce stale routing after collection recreation without replaying a failed batch. | State can change after any freshness check. The HTTP state provider may require a network call. This is a separate hypothesis, not proof of a complete fix. |
| Application-selected replay or route-only retry | Could preserve availability under an explicit contract or retry a safe failed route. | Needs a reviewed public contract, body and concurrency semantics, and a larger safety test matrix. Neither exists in the current patch. |

One possible design is a distinct server-to-client signal for a narrowly defined pre-handler rejection. It must not be called RequestNotSentException: bytes can already have been written. Before implementing it, establish its semantics across servlet filters, proxies, supported server versions and prior endpoint attempts. The current logs do not establish that such a signal already exists.

## The r8 experiment

**Implemented on a separate fork branch. Linux proof is pending.** The
[prototype](https://github.com/nick-boss-tech/solr/commit/032badad9caf8446bcbbe0101ace0372bc626275)
tries to avoid sending the batch to old cores. It leaves the r6 decision
about replay after an HTTP error in place. A generic 404 still tells the
client too little about earlier writes.

The [test](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/core/src/test/org/apache/solr/search/TestTaskManagement.java#L80-L116)
uses one client to manage the collection and another to write. The
[test cluster](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/test-framework/src/java/org/apache/solr/cloud/MiniSolrCloudCluster.java#L652-L678)
keeps the writer by collection name. Clearing the administrator's cache
would leave that writer unchanged.

The [ZooKeeper reader](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj-zookeeper/src/java/org/apache/solr/common/cloud/ZkStateReader.java#L671-L700)
keeps a lazy reference for an unwatched collection while its name remains
in the collection list. If the reader sees the name disappear, it drops
the reference. A later collection of the same name gets a new reference.
The old and new collections can have the same numeric state version.

The [new method](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/java/org/apache/solr/common/cloud/ClusterState.java#L320-L330)
lets the original reference report when the reader has already replaced
or removed it. The [ZooKeeper implementation](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj-zookeeper/src/java/org/apache/solr/common/cloud/ZkStateReader.java#L787-L798)
checks the reader's local map. Other references default to false. Cloud
keeps the source reference with each cached collection. An observed change
expires the entry. If a read finishes after its source was replaced, Cloud
looks up the source again once. It avoids retaining the old object solely
because its version matches.

This adds a public method to `ClusterState.CollectionRef` and changes shared
cache behavior for reads and writes. It keeps a reference alive with each
entry and adds a local check on cache hits. A transition to actively watched
state can also invalidate a lazy entry. Review those costs against the
benefit. The alternative of calling the provider on each hit could issue an
HTTP cluster-state request. Clearing the cache after a 404 is too late to
prevent the original stale dispatch.

The approach does not cover a missed deletion event, replacement after the
last check, repeated changes during the second read, or providers that have
no such signal. It cannot guarantee that a name still refers to the same
collection when the server accepts a write. The watcher hypothesis remains
unconfirmed for the five original failures.

### How to read the comparison

The [control](https://github.com/nick-boss-tech/solr/commit/9b39c9578e2dcda1866cd3180b3aa7c88b939a55)
contains the observation method and tests. Its `CloudSolrClient.java` is
identical to r6. Only that file differs in the
[revision](https://github.com/nick-boss-tech/solr/compare/9b39c9578e2dcda1866cd3180b3aa7c88b939a55...032badad9caf8446bcbbe0101ace0372bc626275).
Both use the same [cluster tests](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java)
and [cache tests](https://github.com/nick-boss-tech/solr/blob/032badad9caf8446bcbbe0101ace0372bc626275/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java).
The [Linux gate](https://github.com/nick-boss-tech/solr/blob/8e8b4b303b18288c33cb7939b4dd7977a3699352/records/gate/solrj-cloud-recreation-paired-linux-r8-20261219.json)
specifies the commands. These are predictions pending a receipt.

| Case | What distinguishes the two versions |
| --- | --- |
| Delete, recreate and move both shards | In the control, look for old targets, 404 and two zeros. The revision must reach each new leader once and leave both counters at 1 in both dispatch modes. A stale send followed by successful replay fails this test. |
| Removal without recreation | The control may send with cached state. The revision must report a missing collection before sending again. |
| Replacement during refresh with the same version | The control may return the old object. The revision must return and retain the replacement. |
| Both writes apply, then both responses become 404 | Both versions must surface the error and leave both counters at 1. These are injected errors after real writes. |
| Mixed failure order and interruption | Both versions must preserve both primary-cause orders and avoid a second batch. The interruption case uses a mock to allow both operations to finish after the caller exits. |
| Original TLS workload | The revision must pass all nine methods. A passing control leaves the intermittent comparison inconclusive. If the controlled cases pass but the TLS failure persists, inspect watcher timing and route selection before widening retries. |

Preserve separate XML, traces, failures and skips. Only credit a regression
test for detecting the bug when the control fails for the intended reason.
The [remaining race work](solrj_retry_overhaul_assignment_wishlist_20261218.md#15-exercise-the-remaining-windows-with-real-requests---priority-1)
includes a change after route selection and real interruption effects.

## Required proof for a revised candidate

1. Reproduce collection deletion and recreation with the same long-lived client. Compare the candidate with its exact base. Record both shard attempts, the caller result and direct server state.
2. Keep sequential and parallel partial-success 404 cases. Require A to remain 1 when B fails, with no automatic whole-batch replay of A. Re-run an appropriate guard-disabled mutation.
3. Exercise mixed outcomes and exception ordering, multiple endpoint attempts, interruption with work in flight, 503, later commit and delete-by-query failures, and single-route safe failover.
4. If a new unprocessed signal is proposed, test its exact server origin, request body repeatability, an ambiguous lost response, custom or intermediary 404, and mixed-version behavior. A generic 404 or exception-text match is not enough.
5. Pin the revised commit and rerun the focused suites and repository checks on Linux. A source change invalidates the existing final-head receipts for the new head.

The r6 PR branch is unchanged. See the [gate receipt review](solrj_r6_gate_receipt_review_20261219.md) for the other full-check failures and evidence limits.
