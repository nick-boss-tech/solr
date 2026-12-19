# Cloud update recovery review for r17

**Ready for focused Linux verification.** Four development assignments have returned. I reviewed and integrated their changes. Keep one Cloud proposal and retain the new diagnostics until the results show which tests add distinct coverage. No upstream PR has been submitted.

The [control](https://github.com/nick-boss-tech/solr/commit/647934a6e1209acbd255884501ed603b9b5696ed) adds tests and one package-level access change to r16. The [candidate](https://github.com/nick-boss-tech/solr/commit/b618305492582acf9b2e034aa04d1f615e499007) changes only CloudSolrClient relative to that control. [Compare the two](https://github.com/nick-boss-tech/solr/compare/647934a6e1209acbd255884501ed603b9b5696ed...b618305492582acf9b2e034aa04d1f615e499007). The control already includes the split-update guard. This comparison cannot prove the original guard against [the Apache base](https://github.com/apache/solr/commit/9bc9b0b167a336a5090169ea623ef63502762c6c).

## What changed during review

| Question | Decision and evidence to look for |
| --- | --- |
| Can a state refresh repeat a successful write? | [Update response processing](https://github.com/nick-boss-tech/solr/blob/b618305492582acf9b2e034aa04d1f615e499007/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L779-L809) now handles each state hint separately. [A failed lookup](https://github.com/nick-boss-tech/solr/blob/b618305492582acf9b2e034aa04d1f615e499007/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1001-L1015) retains the response and removes the entry only if the same entry is still cached. The load balancer must see one send even when two replacements trigger a local 503. The failure of an actual send and a read refresh still have their prior retry behavior. [Four cases](https://github.com/nick-boss-tech/solr/blob/b618305492582acf9b2e034aa04d1f615e499007/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L874-L991) check those distinctions and interruption. Dispatch counts measure client calls. They cannot establish server effects. |
| Can shutdown hide the more useful exception? | [Optional refresh rejection](https://github.com/nick-boss-tech/solr/blob/b618305492582acf9b2e034aa04d1f615e499007/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L302-L320) becomes a suppressed exception on the routed failure. Required lookups and route submission keep their previous behavior. [Tests](https://github.com/nick-boss-tech/solr/blob/b618305492582acf9b2e034aa04d1f615e499007/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L298-L365) inject rejection and contrast it with an accepted future that fails later. The injection does not establish how often concurrent close reaches this point or guarantee that all calls survive close. |
| What can a caller infer? | [Parallel and sequential assertions](https://github.com/nick-boss-tech/solr/blob/b618305492582acf9b2e034aa04d1f615e499007/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L698-L756) check the actual planned keys, subrequest documents, failures and cause scope. Route keys use the leader's core URL with a trailing slash. The load balancer normalizes that slash for dispatch. [Route changes](https://github.com/nick-boss-tech/solr/blob/b618305492582acf9b2e034aa04d1f615e499007/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L521-L576) now require both increments when the call returns normally in this fixture. [Interruption](https://github.com/nick-boss-tech/solr/blob/b618305492582acf9b2e034aa04d1f615e499007/solr/core/src/test/org/apache/solr/cloud/ReplicaFailoverSafetyTest.java#L420-L492) checks that a pending route can still reach HTTP after the caller returns. A nested unsent marker is insufficient evidence for retrying a batch. |
| Can a fresh provider result lose to the old cache? | [A completed lookup](https://github.com/nick-boss-tech/solr/blob/b618305492582acf9b2e034aa04d1f615e499007/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1345-L1360) uses the returned routes even at equal znode version. It preserves [the old expiry deadline and retry delay](https://github.com/nick-boss-tech/solr/blob/b618305492582acf9b2e034aa04d1f615e499007/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1916-L1940) for an equal version when the old source has no replacement signal. The [ordinary-reference test](https://github.com/nick-boss-tech/solr/blob/b618305492582acf9b2e034aa04d1f615e499007/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L614-L645) uses equal versions and unavailable creation times. The prior behavior kept old routes. This fix relies on the provider's returned snapshot, which can itself be stale. |

## HTTP availability decision

A warm cache hit still has no way to discover an unseen replacement without fetching state. I chose to avoid a new status request on every read or write. The first split update after recreation can still fail with an old-core 404. Replaying the batch automatically would require more evidence about prior application than the status supplies. The [earlier stream failure](solrj_streaming_stale_route_investigation_20261219.md) remains a separate observation.

The [HTTP diagnostic](https://github.com/nick-boss-tech/solr/blob/b618305492582acf9b2e034aa04d1f615e499007/solr/core/src/test/org/apache/solr/cloud/CloudHttpRecreationDiagnosticTest.java#L62-L188) runs a two-shard collection on one node and recreates it on another. It counts collection-specific status requests separately from background live-node polls. Check actual HTTP targets and direct leader counters.

- A stable warm read should need no additional collection lookup. A cold writer should reach both new cores.
- The stale warm writer should attempt both old routes, receive 404s and leave both new counters at zero in this fixture. A different batch on the same client should reach both new cores once each. This protects the original batch from automatic replay.
- The forced refresh keeps the old entry present during a provider lookup. Log the old, fetched and returned snapshots. A changed version can pass on both heads. Only an equal-version result distinguishes retention in that run. The synthetic test forces that condition independently.

The fixture uses parallel direct writes, one eligible endpoint per route, a long TTL and no TLS. Neither a passing fixture nor a passing streaming class rules out other races. A stale snapshot supplied by the provider, an in-flight refresh after interruption, application redelivery and a route selected before replacement can still produce ambiguous outcomes. The [caller contract](solrj_partial_failure_caller_contract_20261219.md) explains the limits on reconciliation.

## Linux handoff

[Assignment](https://github.com/nick-boss-tech/solr/blob/a06911366fe160daed0e7f0efaccb0fc4c038ec9/records/assignment/solrj-cloud-recovery-linux-r17-20261219.json) and [gate](https://github.com/nick-boss-tech/solr/blob/a06911366fe160daed0e7f0efaccb0fc4c038ec9/records/gate/solrj-cloud-recovery-linux-r17-20261219.json) verified at board snapshot [a06911366fe160daed0e7f0efaccb0fc4c038ec9](https://github.com/nick-boss-tech/solr/tree/a06911366fe160daed0e7f0efaccb0fc4c038ec9/records). The phase covers paired Cloud response handling, rejected refresh, route outcomes and HTTP recreation. The job was open at this snapshot. The independent r15 review still targets r14 and the claimed r16 gate had no receipt here. No task was retargeted.

```text
Gate handoff: solrj-cloud-recovery-linux-r17-20261219
  assignment: records/assignment/solrj-cloud-recovery-linux-r17-20261219.json
  gate record: records/gate/solrj-cloud-recovery-linux-r17-20261219.json
  claim path: records/claim/solrj-cloud-recovery-linux-r17-20261219.json
  source: nick-boss-tech/solr branch solrj-cloud-recovery-r17
  head: b618305492582acf9b2e034aa04d1f615e499007
  base: 647934a6e1209acbd255884501ed603b9b5696ed
  receipt path: records/receipt/solrj-cloud-recovery-linux-r17-20261219-receipt.json
```

The control branch is `solrj-cloud-recovery-control-r17`. The gate predicts five control failures in the cache suite. Verify the individual causes. Any unexpected failure needs investigation. A compile error provides no behavioral evidence. The gate includes two candidate seeds, the HTTP fixture, forced TLS, ZooKeeper, streaming and scoped formatting.

Local verification covered source review, Git whitespace, matching test trees, a standalone Google Java Format 1.35.0 comparison with long-string reflow disabled, remote source blobs and board readback. No Windows build or test ran. Require separate replay mutation and repository verification on the final proposed head. Human review is still outstanding.
