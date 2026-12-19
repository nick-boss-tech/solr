# Cloud split-update PR draft

Draft for candidate [93ae9643f4f062adf2bb50558c0016d252f44f38](https://github.com/nick-boss-tech/solr/commit/93ae9643f4f062adf2bb50558c0016d252f44f38). Linux gates and human review are pending. The upstream changelog uses YAML; no changelog fragment is included under this project's Markdown-only documentation rule. Resolve release-note requirements before submission.

---

🤖 **AI-assisted draft. Human review and final-head Linux verification are pending.**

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

- The [earlier candidate](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/boundary.log#L81-L105) passed 25 core tests. The assertions allow either a visible partial failure or successful recovery of B alone; the aggregate result does not establish which occurred in each case.
- Removing the sequential guard [produced A=2 again](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/mutation.log#L549-L560); one of three selected cases failed. Earlier [SolrJ](https://github.com/nick-boss-tech/solr/blob/3682170a3062bf84d4b69c0a803f39a08989ad69/records/report/solrj-cloud-solrj-suites-linux-r3-20261218.json) and [replica failover](https://github.com/nick-boss-tech/solr/blob/3682170a3062bf84d4b69c0a803f39a08989ad69/records/report/solrj-replica-failover-linux-r3-20261218.json) runs reported success on earlier heads.
- [Recovered routing XML](https://github.com/nick-boss-tech/solr/blob/29bf1b2e86034c208a9a468d450bc60a937d932a/recovery-r5/TEST-org.apache.solr.cloud.RecoveryRoutingObservationTest.xml) shows two single-shard writes recovering through an alternate after a deliberately selected follower refused connection. This does not prove randomized routing or final-head behavior.
- A separate [real Jetty shutdown fixture](https://github.com/nick-boss-tech/solr/blob/03673d931876d22def75f211ef96316b0cea52c4/recovery-20261218/shutdown503r5.xml#L4-L21), using HTTP/1.1 and ordered endpoints, observed single-route recovery and a split-request 503 with both counters at zero. Its [baseline trace](https://github.com/nick-boss-tech/solr/blob/6f971fb185bab603921b390f26687ac38b1223db/recovery-20261218/shutdown503r5base.xml#L16-L25) recorded recovery, but that run timed out during teardown. These observations do not prove HTTP/2 or randomized-routing behavior.
- On this commit, the [non-test repository check](https://github.com/nick-boss-tech/solr/blob/3682170a3062bf84d4b69c0a803f39a08989ad69/records/assignment/solrj-cloud-pr-root-check-linux-r6-20261219.json), [Cloud core tests](https://github.com/nick-boss-tech/solr/blob/3682170a3062bf84d4b69c0a803f39a08989ad69/records/assignment/solrj-cloud-pr-core-tests-linux-r6-20261219.json), [SolrJ suites](https://github.com/nick-boss-tech/solr/blob/3682170a3062bf84d4b69c0a803f39a08989ad69/records/assignment/solrj-cloud-pr-solrj-tests-linux-r6-20261219.json), and [complete repository check including tests](https://github.com/nick-boss-tech/solr/blob/e0b63386975b385cb4ae36d866d1128b09d075ce/records/assignment/solrj-cloud-pr-complete-check-linux-r6-20261219.json) are assigned and pending.

## Questions for maintainers

Is the first-route 503 availability cost acceptable, or should the first patch have a narrower boundary? Could a future design retry only the failed shard safely across state changes? How should this work be coordinated with the overlapping [PR 4829](https://github.com/apache/solr/pull/4829) and the wider [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341) policy discussion?

- [ ] A human has reviewed and understands all changes in this PR.

*AI-assisted draft prepared under Nick Shanin's direction.*
