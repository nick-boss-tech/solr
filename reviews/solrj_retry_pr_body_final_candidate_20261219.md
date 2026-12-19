# Cloud split-update PR draft

Draft for candidate [93ae9643f4f062adf2bb50558c0016d252f44f38](https://github.com/nick-boss-tech/solr/commit/93ae9643f4f062adf2bb50558c0016d252f44f38). A paired test exposed a stale-route availability regression. Revise or explicitly resolve that behavior before submission. Human review remains open. I recommend a release note for the change in retry behavior. [Solr leaves that choice to contributors](https://github.com/apache/solr/blob/9bc9b0b167a336a5090169ea623ef63502762c6c/dev-docs/changelog.adoc#L124-L130).

---

🤖 **AI-assisted draft. The complete check failed and the candidate needs review.**

## Description

A split update can return success after applying an increment twice to one shard. In the [sequential](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L3086-L3097) and [parallel](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L1001-L1012) baseline runs, shard A finished at 2 and shard B at 1, with no caller error.

The fixture applies A's update and injects a failure for B at the load balancer. It isolates whole-batch replay with one endpoint per route. It does not measure the frequency of the problem in production.

## Change

[The guard](https://github.com/nick-boss-tech/solr/blob/93ae9643f4f062adf2bb50558c0016d252f44f38/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java) stops a split update from being replayed when a shard may have applied work. A first route can still follow the existing retry path when its sole eligible endpoint is known not to have received the request. Parallel retry requires all submitted routes to be known unsent. A later commit or delete-by-query failure does not replay completed routed writes.

**This trades availability for protection against a silent duplicate.** A split update can fail on its first HTTP 503, before any shard is known to have succeeded. A caller that receives an error must reconcile possible partial work before resubmitting. Single-route failover remains available. This change does not implement retry of only the failed shard, a general transport retry policy, or exactly-once updates.

## Related work

[PR 4829](https://github.com/apache/solr/pull/4829) by Chan Chan separates transport communication errors from evidence that an individual request was unsent. Our [earlier review comment](https://github.com/apache/solr/pull/4829#issuecomment-5920255221) raised the multi-shard replay concern in that context. The present candidate tracks outcomes at the Cloud batch boundary; it does not implement PR 4829's transport classification.

We previously deferred wider retry-policy work while PR 4829 progressed. The PR remains a draft, last updated on 30 September 2026. We propose this focused Cloud change independently. The implementations have not been compared with the same tests on the same base.

## Evidence and limits

- [Final-head core tests](https://github.com/nick-boss-tech/solr/blob/a1683db3991d3e6579314e2b74a2dd4bcdd3dcc6/records/receipt/solrj-cloud-pr-core-tests-linux-r6-20261219-receipt.json) passed 21 cases with no skips. Both [transient split-update traces](https://github.com/nick-boss-tech/solr/blob/0c7c09a1bb47068cccf2c15be05be1b2d40a3532/traces/ROUTE_OBSERVATION.txt) show A=1, B=0 and a caller error.
- An earlier [mutation](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/mutation.log#L549-L560) produced A=2 again. The [exact-parent mutation](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solrj-cloud-pr-mutation-linux-r6-20261219.json) is pending.
- [Recovered routing XML](https://github.com/nick-boss-tech/solr/blob/29bf1b2e86034c208a9a468d450bc60a937d932a/recovery-r5/TEST-org.apache.solr.cloud.RecoveryRoutingObservationTest.xml) shows two single-shard writes recovering through an alternate after a deliberately selected follower refused connection. This does not prove randomized routing or final-head behavior.
- A separate [real Jetty shutdown fixture](https://github.com/nick-boss-tech/solr/blob/03673d931876d22def75f211ef96316b0cea52c4/recovery-20261218/shutdown503r5.xml#L4-L21), using HTTP/1.1 and ordered endpoints, observed single-route recovery and a split-request 503 with both counters at zero. Its [baseline trace](https://github.com/nick-boss-tech/solr/blob/6f971fb185bab603921b390f26687ac38b1223db/recovery-20261218/shutdown503r5base.xml#L16-L25) recorded recovery, but that run timed out during teardown. These observations do not prove HTTP/2 or randomized-routing behavior.
- The final-head [SolrJ suites](https://github.com/nick-boss-tech/solr/blob/2de597c757cd71328f595a42005f1e473f200c1d/records/receipt/solrj-cloud-pr-solrj-tests-linux-r6-20261219-receipt.json) passed 55 tests. The [non-test check](https://github.com/nick-boss-tech/solr/blob/2de597c757cd71328f595a42005f1e473f200c1d/records/receipt/solrj-cloud-pr-root-check-linux-r6-20261219-receipt.json) passed, including Antora and UI verification. Error Prone was disabled by the non-CI default.
- The [complete check](https://github.com/nick-boss-tech/solr/blob/2de597c757cd71328f595a42005f1e473f200c1d/records/receipt/solrj-cloud-pr-complete-check-linux-r6-20261219-receipt.json) failed with 15 reported failures. In a [paired test](https://github.com/nick-boss-tech/solr/blob/acf6a10799cfbb735b82eef4e9e0c7c40abb2bf2/records/receipt/solrj-taskmgmt-404-paired-linux-r7-20261219-receipt.json), five of nine cases failed on the candidate with stale-route 404s; the exact parent passed all nine. This single-class run forced TLS. The other full-check failures remain unclassified.

## Questions for maintainers

Can we recover an entirely rejected stale batch without repeating a shard that may have applied? Is the first-route 503 availability cost acceptable? How should this work be coordinated with [PR 4829](https://github.com/apache/solr/pull/4829) and [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341)?

- [ ] A human has reviewed and understands all changes in this PR.

*AI-assisted draft prepared under Nick Shanin's direction.*
