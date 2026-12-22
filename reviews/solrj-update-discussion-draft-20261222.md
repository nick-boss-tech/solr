# Developer list draft for review

Unsent · Proposed for dev@solr.apache.org · 22 December 2026

**Subject**  [DISCUSS] When should SolrJ retry part of a failed update?

Hi all,

While looking into SolrJ retries I ran into a case where the client knows one shard request was never sent, but another shard has already applied its update.

In a controlled test, a batch increments two counters, one on each shard. A applies its increment. A test double at the load balancer reports B’s first attempt as unsent. Retrying the batch returned success with A at 2 and B at 1. An experimental guard stopped the duplicate but returned an error with B still at 0.

Would it be acceptable for SolrJ to report partial failure in this case, or should it be able to retry just B before we change the default? I'd especially like to hear about cases where stopping would break useful recovery.

The [last-known-state fallback in SOLR-18741](https://github.com/apache/solr/pull/5484) helps the client keep routing when a state refresh fails. Knowing where to send a request still leaves the question of which operations we can safely repeat.

I put together a [short survey of the update path](https://github.com/nick-boss-tech/solr/blob/f33c3873dd90671083f4ab9c2067c070987394b1/reviews/solrj-update-survey-20261222.md). It covers request construction, serialization, Cloud routing, endpoint failover, whole-request retries and response handling. It also sketches what durable duplicate suppression would require on the server.

I'd like to check the map with people who know these paths, particularly around [SOLR-18402](https://issues.apache.org/jira/browse/SOLR-18402) and [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341). Corrections and examples are welcome.

Thanks,

Nick

I used AI assistance for the investigation, test code and this draft.
