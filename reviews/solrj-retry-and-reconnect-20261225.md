# When can SolrJ safely repeat an update?

25 December 2026 · AI-assisted discussion note

[The recovery test](https://github.com/apache/solr/pull/5098/files) now sends adds only to leaders after cutting a replica's connection. That lets the test reach its recovery checks, but it loses [the chance to exercise a client that picks the disconnected replica](https://github.com/apache/solr/pull/5098#issuecomment-7776975230). I'd keep that randomized coverage alongside [the proposed test that drops a connection at the load balancer](https://github.com/apache/solr/pull/5543). A closed channel alone cannot tell the caller whether a write took effect.

## The first decision for a SIP

Suppose one update increments a counter on each of two shards, both starting at zero. A applies its increment. A test double prevents B's first attempt from leaving the client. The caller wants both counters to end at one.

| Client action | A | B | What the caller sees |
| --- | ---: | ---: | --- |
| Retry the whole batch | 2 | 1 | Success, with a duplicate increment |
| Stop after the first failure | 1 | 0 | An error, with one operation left undone |
| Retry only B | 1 | 1 | Desired result if the client can still identify and reconstruct B's operation |

The first two rows come from [controlled runs on earlier revisions](https://github.com/nick-boss-tech/solr/blob/e20d55787b692956a29613e5bf7b44708d87ebb7/reviews/solrj-update-survey-20261222.md). The third is a design option. The experiment isolates partial delivery. The original connection race and its frequency remain separate questions.

**Should SolrJ report partial failure here, or should it recover just B when it can prove B is still safe to send?** Refreshing stale routing information can tell the client where to send the next request. It leaves the outcome of earlier sends unresolved.

A [Solr Improvement Proposal](https://cwiki.apache.org/confluence/spaces/SOLR/pages/135862979/Solr+Improvement+Proposals) would let users and maintainers agree on which updates SolrJ may repeat automatically, what callers learn about an uncertain result, and which useful recovery cases a more conservative default would lose. As [David suggested](https://github.com/apache/solr/pull/4714#pullrequestreview-4875014616), discuss the design on the developer list first. Keep the [existing transport work](https://github.com/apache/solr/pull/4829#issuecomment-5920255594) separate.

## Two independent lines of work

- **SolrJ document delivery.** Compare a fresh iterator request with one given a new iterator after `clear()`. Check what reaches the server on the first attempt. Address a confirmed omission separately. For retries, vary the failure timing and body consumption independently, then compare whole-batch replay, partial failure and recovery of an unsent operation.
- **Writable `UPGRADEINDEX`.** Submit once, lose the reply and check the same command from another node. Verify each replica's progress and cleanup before and after refactoring the coordinator. Compare raw HTTP and generated SolrJ results so operators can tell what started, what finished and what remains unknown. Looking up an existing command is different from submitting it again.

Either effort can finish independently. Automatic coordinator takeover and durable suppression of duplicate writes need separate design work.

## 22 related Jira issues

This selection excludes the [original test ticket](https://issues.apache.org/jira/browse/SOLR-18530). It groups distinct tickets by the decision they inform. Jira listed nine as open, two as resolved and eleven as closed on 25 December 2026. The list includes proposals and historical fixes.

| Question | Open | Resolved or closed |
| --- | --- | --- |
| What does a connection failure tell the client? | [SOLR-18402](https://issues.apache.org/jira/browse/SOLR-18402) consistent transport signals | [SOLR-17764](https://issues.apache.org/jira/browse/SOLR-17764) Jetty shutdown in a replica test<br>[SOLR-18401](https://issues.apache.org/jira/browse/SOLR-18401) detecting unsent requests<br>[SOLR-17897](https://issues.apache.org/jira/browse/SOLR-17897) unknown host failures |
| Can the client repeat this request and its body? | [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341) request retry policy<br>[SOLR-10712](https://issues.apache.org/jira/browse/SOLR-10712) iterator buffering<br>[SOLR-18613](https://issues.apache.org/jira/browse/SOLR-18613) attempt limits | [SOLR-18343](https://issues.apache.org/jira/browse/SOLR-18343) explicit HTTP methods for admin operations |
| Does a new destination make a retry safe? | [SOLR-9464](https://issues.apache.org/jira/browse/SOLR-9464) leader-only routing<br>[SOLR-18741](https://issues.apache.org/jira/browse/SOLR-18741) routing when refresh fails | [SOLR-18086](https://issues.apache.org/jira/browse/SOLR-18086) endpoint order after failure<br>[SOLR-11685](https://issues.apache.org/jira/browse/SOLR-11685) stale leader information<br>[SOLR-12649](https://issues.apache.org/jira/browse/SOLR-12649) whole-request retries after a route exception |
| What can the leader retry when forwarding? | None in this selection | [SOLR-11881](https://issues.apache.org/jira/browse/SOLR-11881) leader-to-replica retries<br>[SOLR-18346](https://issues.apache.org/jira/browse/SOLR-18346) nested exceptions in forwarding<br>[SOLR-12766](https://issues.apache.org/jira/browse/SOLR-12766) batch backoff |
| What if a command was accepted before the reply was lost? | [SOLR-18190](https://issues.apache.org/jira/browse/SOLR-18190) collection index upgrade<br>[SOLR-18436](https://issues.apache.org/jira/browse/SOLR-18436) V2 node selection and fallback | [SOLR-9445](https://issues.apache.org/jira/browse/SOLR-9445) admin commands retried on failure |
| What can a later status check establish? | [SOLR-16666](https://issues.apache.org/jira/browse/SOLR-16666) completed core task results | [SOLR-17709](https://issues.apache.org/jira/browse/SOLR-17709) status lookup race<br>[SOLR-18670](https://issues.apache.org/jira/browse/SOLR-18670) failed child requests |
