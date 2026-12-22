# What can SolrJ safely retry after a partial update?

22 December 2026 · AI-assisted survey for discussion · [Call paths and source links](solrj-update-delivery-map-20261222.md) · [Compatibility and alternatives](solrj-update-design-decisions-20261222.md)

One update asks two shards to increment separate counters. A applies its increment. The first attempt on B fails before anything is sent to B. **What should the caller see if SolrJ can reach B on a second attempt?**

| Response to that failure | A | B | What the caller gets |
| --- | --- | --- | --- |
| Repeat the whole request | 2 | 1 | Success with an extra increment. Observed in [sequential][sequential] and [parallel][parallel] baseline runs. |
| Stop after the partial failure | 1 | 0 | An error and incomplete work to reconcile. Observed with an [experimental guard][guard]. |
| Send only the remaining operation | 1 | 1 | The desired outcome if B is still identifiable, untouched and reproducible. [Design option][route], unproven across changes of leader or route. |

The tests used real increments, one endpoint per route and a test double that reported B unsent on its first attempt. They demonstrate a failure mode on the [tested revisions][split]. They do not establish its production frequency or the behavior of a pending patch. Solr's [consistency guide][guide] explains why earlier operations can remain applied after a batch fails.

## Where the decisions sit

The recent [last-known-state change][cache] gives SolrJ another way to find a destination when refreshing cluster state fails. Knowing where to send the next attempt does not tell the client whether an earlier write took effect. The first six areas below trace the current client. The seventh would require a new guarantee.

| Area | What the implementation can know | Decision for the project |
| --- | --- | --- |
| 1. Request construction | A newly assigned iterator can coexist with an empty map retained by `clear()`. | Should this behave like a fresh iterator request? Test pre-existing iterators separately. |
| 2. Serialization | In the [mixed-input runs][mixed], JavaBin skipped some inputs and XML could fail after an earlier command took effect. | Which combinations should the built-in writers support or reject before dispatch? |
| 3. Cloud routing | A routed delete could omit an iterator even when both targeted the same shard. General JavaBin delivered both. | Preserve working combinations. Decide whether to bypass splitting or reject an unsupported shape before any send. |
| 4. Transport and endpoint failover | A [controlled peer][peer] showed a refused connection recovering on an alternate. The same closed-channel error occurred before and after application. | Which signals reliably describe this attempt, and can the body be written again? |
| 5. Whole-request replay | Cloud can dispatch several routes and later commands. An unsent marker on B tells us nothing about A. | Under what conditions may the outer loop repeat work that could already have run? |
| 6. Response handling | A reply can arrive before a state lookup fails. [Last-known state][cache] can help when a cache entry exists. | When should a later refresh failure affect the result the caller sees? Check absent state and interruption independently. |
| 7. Durable duplicate suppression | After a lost reply the client may have no way to identify its own effect. | Only pursue a [server protocol][dedup] if the project needs recovery beyond the client’s evidence. It would have to survive crashes, leader changes and expiry. |

The [mixed-input tests][mixed] used sequential Cloud dispatch and two shards with one replica each. They exercised initial delivery. The split-counter tests above separately exercised replay. The source map pins [Apache main][main] after the cache merge. Each experiment cites the revision it actually ran.

## How much change is justified?

Keep the existing clients, public entry points and bounded failover where they work. Current recovery can avoid turning a topology change into a caller error. An earlier broad guard [failed five of nine collection recreation setups][availability] on one TLS workload. Keeping every behavior also has a cost. A successful return with the wrong counter gives an application little reason to reconcile.

**First decision for discussion.** Would maintainers accept a partial failure when one shard may have applied a non-idempotent operation and another is known unsent, or should SolrJ recover the untouched route before changing the default? In either case, compare both incorrect effects and calls that lose useful recovery. Pair the split update with a refused connection, a lost reply, a consumed iterator, a recreated collection and a read during the same outage.

**Suggested scope.** Address input omissions and response handling through independent, reproducible cases. Start with a [fresh versus cleared request][reuse]. Keep [transport classification][transport] and [request semantics][policy] coordinated. If the project wants a common public replay contract, one proposal could cover endpoint failover and whole-request replay, including what a request can declare, which outcomes permit a retry, partial failures and migration. A narrowly agreed fix may need only an issue, test and review. A new ordered batch API or durable duplicate suppression would deserve separate design work if someone proposes implementing either.

[sequential]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L3086-L3097
[parallel]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L1001-L1012
[guard]: https://github.com/nick-boss-tech/solr/blob/0c7c09a1bb47068cccf2c15be05be1b2d40a3532/traces/ROUTE_OBSERVATION.txt
[route]: solrj_retry_route_only_design_20261220.md
[split]: solrj-replay-policy-decision-r2.md#evidence-for-the-cloud-change
[guide]: https://github.com/apache/solr/blob/6cc87d2fdef8dabaf26fdb34991a39de90af71bf/solr/solr-ref-guide/modules/deployment-guide/pages/solrcloud-update-consistency.adoc#L56-L93
[mixed]: solrj-mixed-delivery-receipt-review-20261222.md#second-pass-on-the-fixture
[peer]: solrj-update-delivery-map-20261222.md#follow-the-evidence-across-failures
[cache]: https://github.com/apache/solr/pull/5484
[dedup]: solrj_retry_durable_dedup_design_20261220.md
[main]: https://github.com/apache/solr/tree/6cc87d2fdef8dabaf26fdb34991a39de90af71bf
[availability]: solrj_retry_maintainer_brief_20261219.md#evidence-a-reviewer-can-check-in-two-minutes
[reuse]: solrj-mixed-update-contract-20261221.md#what-should-clearing-a-request-mean
[transport]: https://github.com/apache/solr/pull/4829
[policy]: https://issues.apache.org/jira/browse/SOLR-18341
