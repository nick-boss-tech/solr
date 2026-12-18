🤖 **Draft for SolrCloud design review.** Human review and Linux verification are incomplete.

[SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341) covers the wider request policy. This draft addresses one failure in `CloudSolrClient`. It overlaps [PR 4829][overlap]. Recheck the regression against that work before proposing a separate change.

# Description

**One update can return success after incrementing the same counter twice.**

An application asks SolrJ to increment a counter on each of two shards. Both counters start at zero. Shard A applies its increment. The first attempt on B fails before send. The next attempt on B would succeed.

On the [baseline][r2base], SolrJ sends the entire update again. The [sequential][sequential] and [parallel][parallel] runs both ended with A at **2**, B at **1** and no exception. The application has no reason to check A.

The test [injects B’s failure at the load balancer][fixture] after a real update to A. The [test uses one endpoint per route][flags] to isolate the decision to resend the batch. It does not establish how often this happens during shutdown.

# Solution

**Keep retry decisions about one destination separate from decisions to repeat a batch.** A refusal from B tells us nothing about what A already did.

- [Sequential dispatch][candidateguard] stops replay after a successful route or an uncertain failure. The first route can still enter the existing retry loop on a connection refusal, unknown host or typed unsent failure when it has a single eligible endpoint and no Solr error in the cause chain.
- Parallel dispatch requires evidence that every submitted route failed before send. Interruption stops the wait. Outstanding writes can still finish.
- If a [later commit or delete by query fails][later], return the failure without repeating the routed writes. [Refresh stale state][guardRefresh] when indicated, even when replay stops.

For the example above, the [candidate][candidate] is designed to report B’s failure with A at **1** and B at **0**. The caller must reconcile partial work before resubmitting. Repeating the same batch in application code can still duplicate A.

**The availability cost needs review.** The candidate can also stop a split update on its *first* HTTP 503. It [declines to infer that every attempt was unsent][routecheck] when a route has multiple eligible endpoints and only the last failure is available. This can expose errors during [graceful shutdown][widen] even when no shard applied anything. Existing single-route handling and endpoint failover remain in place.

This change leaves the HTTP client, request API and existing randomized tests unchanged. It adds no general body reconstruction check or new rule for `ClosedChannelException`. The [shutdown race][repro] needs separate transport coverage.

# Tests

The three Linux runs used seed `AC04756118EE9E42` and the same core test sources. The controls require recovery when the first route fails before any write and when a single shard can retry. The [proxy cases][proxies] separately check endpoint selection. A cut connection can still produce a visible error in those tests.

| Run | Result |
| --- | --- |
| [Baseline][basecount] | 12 failures in 25 tests, including both silent duplicates above |
| [Candidate][core] | 25 core tests reported successful. The [assertions][assertions] allow either a visible partial failure or successful recovery of B alone. The summary does not identify which occurred. |
| [Sequential protection removed][mutation] | [A reached 2 again][mutdup] with caller success. Only [one of three cases failed][mutcount]. |

[Formatting passed][spots] for core and SolrJ. The [SolrJ regression suites][cfixed] and [repository check][bs] remain unverified. We also need the candidate’s actual per-route counts and caller error. The [503 and interruption controls][cache] are in the source awaiting execution.

**Question for SolrCloud reviewers.** Should the first patch also stop recovery on a first-route 503 with no earlier success, or should we limit it to preventing replay after partial execution and address ambiguous first attempts separately? Retrying B alone would preserve availability if we can isolate B’s work across a leader change. This patch does not implement that recovery.

# Checklist

- [ ] A human has reviewed and understands all changes in this PR.

*AI-generated draft. Nick Shanin directed the work and takes responsibility for the contribution.*

[overlap]: https://github.com/apache/solr/pull/4829
[r2base]: https://github.com/nick-boss-tech/solr/tree/4ddf60e1cf75c8c5b655dd2683ffbaaec546a619
[sequential]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L3086-L3097
[parallel]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L1001-L1012
[fixture]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L468-L535
[flags]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L378-L394
[candidateguard]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L413-L455
[later]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L471-L492
[guardRefresh]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L281-L313
[candidate]: https://github.com/nick-boss-tech/solr/compare/4ddf60e1cf75c8c5b655dd2683ffbaaec546a619...5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3
[routecheck]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L256-L279
[widen]: https://github.com/apache/solr/pull/5315
[repro]: https://github.com/apache/solr/pull/5098#issuecomment-7833242264
[proxies]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/core/src/test/org/apache/solr/cloud/RecoveryRoutingObservationTest.java#L86-L191
[basecount]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L3314-L3318
[core]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/boundary.log#L81-L105
[assertions]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L216-L278
[mutation]: https://github.com/nick-boss-tech/solr/commit/f6e13864cad76186380565715a997c35d7b5d497
[mutdup]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/mutation.log#L549-L560
[mutcount]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/mutation.log#L673-L677
[spots]: https://github.com/nick-boss-tech/solr/blob/da7fda94630cc7c847feff72f2c28d6ef08836f1/recovery-20261218/build-spotless.log#L7-L13
[cfixed]: https://github.com/nick-boss-tech/solr/blob/49161987ab573ad771847c700ca770ebc04645a3/records/report/solrj-cloud-boundary-linux-r2-20261218.json
[bs]: https://github.com/nick-boss-tech/solr/blob/b2c5b514a7a589412dccd7c9db69bad5efd5730d/records/report/solrj-cloud-boundary-build-linux-r2-20261218.json
[cache]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/solrj/src/test/org/apache/solr/client/solrj/impl/CloudSolrClientCacheTest.java#L145-L272
