🤖 *AI text below* 🤖

Draft for design review. The production patch, Linux verification and human review are pending.

[SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341)

## What happens today

**SolrJ can repeat an increment on shard A when only shard B failed.**

An application sends one `UpdateRequest` with an atomic `inc` of 1 on each shard.
A succeeds. The last request to B fails before SolrJ sends any bytes.
The [load balancer runs out of endpoints](https://github.com/apache/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L411-L439) for B.

[`CloudSolrClient`](https://github.com/apache/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L320-L376) collects the route results.
Its [retry loop](https://github.com/apache/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L732-L781) can resend the original batch.
A receives another increment even though B's `RequestNotSentException` says nothing about A.

## Proposed change

**Stop automatic replay of the whole batch after possible partial success.**

When a direct multi-shard update fails, check every route that started.
If any route succeeded or its outcome is unknown, return the failure with its cause and available route errors.
Apply the same rule when a [subsequent commit or delete by query](https://github.com/apache/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L378-L410) fails.

Keep [endpoint failover](https://github.com/apache/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L670-L683) and cluster state refresh.
A [stale state error](https://github.com/apache/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L795-L809) on B can justify a refresh even when A has already finished.
If all attempts failed before send and SolrJ can rebuild the body, allow retries within the existing limit.
This includes a failure on the first sequential route before any other route starts.

## Evidence

**An injected failure reproduced the duplicate write on a real shard.**

<details>
<summary>Earlier Linux baseline 14abad327c and proposed verification</summary>

The [test client](https://github.com/nick-boss-tech/solr/blob/14abad327ca489e571be808cda74cee8b1e0fb7f/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L228-L243) used leader-only routing.
It [waited for A, then simulated B's failure](https://github.com/nick-boss-tech/solr/blob/14abad327ca489e571be808cda74cee8b1e0fb7f/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L295-L316) at the load balancer.
The [parallel run](https://github.com/nick-boss-tech/solr/blob/7fe1280a5c1194b6e973504256dbc07760bc9356/gate-evidence-20261218/obs-baseline.log#L893-L905) recorded six attempts per route, A at 6 and B at 0.
[The test expected 1 on A](https://github.com/nick-boss-tech/solr/blob/7fe1280a5c1194b6e973504256dbc07760bc9356/gate-evidence-20261218/obs-baseline.log#L964-L971).
This isolates Cloud's retry decision. It does not show how often a real disconnect reaches this path.

On Linux, run the same regression on the base, the fix and the fix with the guard disabled.
Only the fix should leave A at 1 after one send, B at 0 and B's failure visible.
Also let B fail once, then recover. Check for duplicate increments even when the caller sees success.
The [first-route control](https://github.com/nick-boss-tech/solr/blob/5922875c51906e964ef14fd1b4234292ce5a2489/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L110-L124) should finish with both counters at 1.

Check sequential and parallel dispatch, each error as the primary cause, HTTP 503, stale state and failures after the writes.
After a leader change, check where the next update goes. Run the affected suites, formatting and build checks on the proposed commit.

</details>

## Choice for maintainers

**If A succeeds and SolrJ knows B never processed its write, should it return B's failure or retry B alone?**

I recommend returning the failure until SolrJ can isolate B's work across a leader change. The tradeoff is less automatic recovery during [graceful shutdowns](https://github.com/apache/solr/pull/5315).
Even a batch of [full replacements](https://github.com/apache/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solr-ref-guide/modules/deployment-guide/pages/solrcloud-update-consistency.adoc#L87-L93) could now fail where a retry previously succeeded.

A retry of B alone could finish the batch if SolrJ can recreate its request.
A lost response leaves B's outcome unknown. In that case a retry could duplicate B's increment too.

## Limits

**An error can leave some writes in place.** An application that resends the whole batch can still duplicate an increment.

[PR 4829](https://github.com/apache/solr/pull/4829) also changes Cloud retries. Its transport checks concern individual requests.
The ticket's proposed `isRetriable()` can express a policy. It cannot tell which shards completed their writes.

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
