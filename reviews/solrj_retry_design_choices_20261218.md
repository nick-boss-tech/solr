# SolrJ retries during replica failure

**Design for discussion · 18 December 2026 · AI-assisted draft**

[Cloud PR draft][pr] · [Request and writer matrix][matrix] · [Open work and Linux checks][index]

## Proposed direction

**Recover the write when SolrJ can establish that it is safe. Never resend a completed shard just because a different shard refused its request.** Keep ordinary randomized replica selection in the test suite so a loss of recovery remains visible.

Two failure sequences set the acceptance criteria. Both start with an update that can change a stored counter.

| What happens | What the caller should see | What would disprove the design |
| --- | --- | --- |
| A connection fails before the first send. Another eligible replica can accept the same body. | Bounded automatic recovery and one increment | A visible error despite an eligible safe next attempt, or a successful response without the intended increment |
| Solr applies the increment but the response is lost. | Preserve the exception and the uncertainty. The counter stays at one until the caller acts. | SolrJ silently sends the increment twice, or tells the caller the first attempt could not have applied |

The [Cloud candidate][candidate] addresses a related third case. A split update can finish on A before B fails. The candidate prevents a second write to A. It does not repair the HTTP/2 connection race or introduce a request policy. Keep those claims separate in review.

## What the reviewers asked for

| Public record | Design consequence |
| --- | --- |
| [Sanjay’s experiment][why] isolated the replica recovery test. [David supported that proposal in October][agree]. After [the test change][merge] merged, he flagged a [client regression][feedback] and the loss of [randomized coverage][random]. | A test that reaches replica recovery reliably is valuable. It still leaves a coverage gap if no test exercises the ordinary client talking to a disappearing replica. Keep both responsibilities visible. |
| David [opposed treating every closed channel as retryable][decline] and [challenged the safety of matching lower-level HTTP/2 errors][plan]. He suggested discussing the design first. | Do not add a broad exception or message match. Demonstrate the effect on the server, including an applied write with a lost reply. Discuss the plan on the development list before expanding policy. |
| He [supported broader 503 recovery][ok503] and [implemented a pre-send signal][marker]. | A solution that suppresses every retry can pass a duplicate-write test and still make SolrJ less useful. Require positive recovery controls and quantify any new errors. |
| He [welcomed Saric’s reproducer][requestRepro] and [asked for SolrCloud expertise][expert]. | Coordinate with the reproducer’s author before proposing another upstream test. Request review of replica selection, state refresh and the upgrade impact before merge. |

These are my conclusions from the discussion. David did not endorse this candidate or the suggested default for writes.

## The failure PR 5098 exposed

The original test closed a follower’s proxy. A client allowed to use that replica could try a stale pooled connection. [The merged change][merge] creates a new client after the cut and sets **both** leader flags. That changes connection reuse as well as routing. A green run cannot isolate their contributions.

In [Saric’s experiment][repro], 33 of 200 immediate writes failed with a closed channel and no unsent marker. A direct read found no document in those cases. With a one-millisecond delay all 200 attempts produced connection refusals. Those observations motivate a recovery test. They cannot establish that a closed channel always precedes processing. The request commit callback records a client event. It is not a server acknowledgement.

Keep the [safe-leader chaos proposal][other] in draft during this review. Its helper [sets the leader-routing flag][helper] without explicitly setting the [separate limit on direct-update endpoints][directflag]. Check actual endpoint selection before describing it as leader-only. Other tests with a higher failure tolerance do not give the same assurance as a randomized zero-failure test. If a test must pin a leader to isolate recovery, explain the narrower guarantee and pair it with real any-replica coverage. Do not suppress errors, retry in the harness or mark an update as a query to obtain a pass.

### How to close the coverage gap

1. Keep an ordinary randomized path. Record which endpoint actually received each attempt and whether the failed node was selected. A run that missed the fault is inconclusive for the fault path.
2. Pair it with controlled cut and uncut cases using a fresh or previously warmed client. The [existing proxy tests][proxies] prefer the follower or force the leader. They verify the destination but allow an error on the follower cut. A passing result alone does not establish recovery or actual connection reuse.
3. Pair a fresh refusal with [an increment applied before losing the response][sctrl]. Use a real alternate endpoint. Verify the same logical body, actual receiver counts and the caller’s result **before** any manual replay. The [bounded shutdown sampler][shsource] repeats only setup requests. Keep failed targets and uncertain observations.
4. For [HTTP/2 rejection][rfc], require an unambiguous signal tied to this stream. A GOAWAY that excludes the stream and a valid REFUSED_STREAM can establish non-processing even after bytes were written. An in-range stream can finish. Do not stretch [the no-bytes marker][unsent] to cover all three. The [nine-test summary][protocol] cannot show automatic failover to a second peer. The [alternate control][protocoltest] exercises that peer separately.

## The decision for the Cloud PR

**Reproduce the risk with a write whose repetition is observable.** A real shard A increments. The [fixture][fixture] makes B fail once at the load-balancer boundary. B would accept the next try. Both [sequential][sequential] and [parallel][parallel] baseline traces show A=2, B=1 and caller success. The [candidate core run][core] reports success for 25 tests. Removing one [sequential guard][mutation] brings [the duplicate][mutdup] back. These results support a guard on batch replay. They do not measure production frequency.

| Option | A has applied, B refused once | First route returns 503 with no earlier success | Tradeoff |
| --- | --- | --- | --- |
| Current whole-request recovery | A can reach 2 while the caller sees success | Can refresh and try again | Preserves recovery and can hide duplicate effects |
| Block only after known success | Return the failure with A=1 and B=0 | Keep existing recovery | An earlier lost response can conceal a completed route |
| [Candidate][candidateguard] requiring evidence for all attempts in a split update | Return the failure with A=1 and B=0 | Refresh as appropriate and return an error | Covers uncertain outcomes but can reject a safe retry, especially with multiple endpoints |
| Retry B alone | Aim for A=1, B=1 and success | Still needs evidence about processing | Requires stable work identity and routing across retries |

The last three rows describe intended behavior. The [regression accepts two safe outcomes][assertions]. Obtain the actual candidate counters and caller result before claiming which one occurred.

**Recommendation for review.** Keep the protection after possible partial execution. Treat the first-route 503 as a separate policy decision in the same review. A node can reject work during shutdown. A generic status alone cannot tell us that it did. Prefer the conservative behavior for ambiguous split writes until we have a reliable narrower signal. If a rejection provably precedes processing, preserve recovery. Compare against the [deliberate expansion of 503 retries][widen] with the same request and replica configuration. Do not silently remove that benefit.

The [current check][routecheck] requires a single eligible endpoint and qualifying failure evidence. It assumes the last failure describes that endpoint’s whole attempt history. It excludes multi-endpoint routes even if all attempts failed before send. One endpoint also cannot rule out a hidden retry in a custom client. A longer-term fix should let the load balancer return evidence covering all prior attempts instead of relying on endpoint count. In parallel mode, include every submitted route, preserve interruption and allow for work that can finish after the caller stops waiting. [State refresh][guardRefresh] must consider each error independently of the primary cause.

A route-only retry is worth pursuing when SolrJ can prove B was unprocessed and reconstruct just B after a leader change. Preserve the original operation order and version conditions. Never repeat earlier writes to recover a later commit or delete by query. If routing changed in a way that makes the remaining work uncertain, stop and report partial completion. A caller that retries the original batch can still duplicate A.

## Wider policy and coordination

Give each layer one job. The [HTTP transport][scope] supplies delivery evidence. The request describes whether repeating its effects is acceptable. The writer establishes that another equivalent body is available. The load balancer records previous endpoints. Cloud determines which work is still eligible. Share one decision across synchronous and asynchronous paths and [simplify the exception handling][simplify].

[SOLR-18341][ticket] proposes a content-based answer. The [matrix][matrix] compares that option with explicit permission and current behavior. Our preference for explicit permission on uncertain writes is a proposal. It sacrifices some transparent recovery to protect callers against intervening writes and hidden processor effects. A non-update can also have side effects, as [the admin discussion][nonupdate] illustrates. Test the contract before choosing a public API. Neither the public method nor a new exception is needed to review the narrow Cloud guard.

[PR 4829][overlap] overlaps [SOLR-18402][transport]. Follow the [existing coordination agreement][hold]. Recheck the resulting upstream behavior and rerun the smallest regression against it. If the overlap already fixes the defect, keep the missing regression or remaining change only.

## Suggested development-list discussion

> 🤖 Draft for discussion, pending human review.
>
> A two-shard increment can return success after one shard applies it twice. We can reproduce that with a controlled refusal on the other shard. We also want a healthy replica to receive an update automatically when the first connection failed before send.
>
> I propose keeping randomized replica selection, adding a paired refusal and lost-response regression, and stopping Cloud from replaying completed work. The current candidate also stops a split update on a first-route 503. That can reduce recovery during graceful shutdown. Is there a signal we can rely on to distinguish rejection before processing from an ambiguous 503, or should the narrower partial-write fix land separately?
>
> I would appreciate a SolrCloud review of the replica and state-refresh paths before we settle the scope. Request-level replay policy can follow the transport work.

[pr]: solrj_retry_pr_body_20261218.md
[matrix]: solrj-replay-policy-decision-r2.md
[index]: solrj_retry_round3_20261218.md
[candidate]: https://github.com/nick-boss-tech/solr/compare/4ddf60e1cf75c8c5b655dd2683ffbaaec546a619...5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3
[why]: https://issues.apache.org/jira/browse/SOLR-18188?focusedCommentId=18131411&page=com.atlassian.jira.plugin.system.issuetabpanels:comment-tabpanel#comment-18131411
[agree]: https://issues.apache.org/jira/browse/SOLR-18188?focusedCommentId=18131896&page=com.atlassian.jira.plugin.system.issuetabpanels:comment-tabpanel#comment-18131896
[merge]: https://github.com/apache/solr/blob/51b91352abd20528c7b7c5e667949abeb7e5fe30/solr/core/src/test/org/apache/solr/cloud/RecoveryAfterSoftCommitTest.java#L95-L132
[feedback]: https://github.com/apache/solr/pull/5098#issuecomment-7775863224
[random]: https://github.com/apache/solr/pull/5098#issuecomment-7776975230
[decline]: https://github.com/apache/solr/pull/4643#issuecomment-5308328263
[plan]: https://github.com/apache/solr/pull/4714#pullrequestreview-4875014616
[ok503]: https://issues.apache.org/jira/browse/SOLR-17764?focusedCommentId=18137774&page=com.atlassian.jira.plugin.system.issuetabpanels:comment-tabpanel#comment-18137774
[marker]: https://github.com/apache/solr/pull/4805
[requestRepro]: https://github.com/apache/solr/pull/5098#issuecomment-7843127261
[expert]: https://github.com/apache/solr/pull/5098#issuecomment-7777234927
[repro]: https://github.com/apache/solr/pull/5098#issuecomment-7833242264
[other]: https://github.com/apache/solr/pull/5208#issuecomment-7855959210
[helper]: https://github.com/apache/solr/blob/f2873bb7783d43d636cc4343ac8b7e84d528c493/solr/test-framework/src/java/org/apache/solr/cloud/AbstractFullDistribZkTestBase.java#L2431-L2449
[directflag]: https://github.com/apache/solr/blob/f2873bb7783d43d636cc4343ac8b7e84d528c493/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1440-L1468
[proxies]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/core/src/test/org/apache/solr/cloud/RecoveryRoutingObservationTest.java#L86-L191
[sctrl]: https://github.com/nick-boss-tech/solr/blob/0f67bb3416dfe00478931d7a5022bd61dfe8390d/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/HttpJettyDeliveryObservationTest.java#L101-L215
[shsource]: https://github.com/nick-boss-tech/solr/commit/0f67bb3416dfe00478931d7a5022bd61dfe8390d
[rfc]: https://www.rfc-editor.org/rfc/rfc9113.html#section-8.7
[unsent]: https://github.com/nick-boss-tech/solr/blob/106879d20323d38d9f74262fbd372d82169a72b2/solr/solrj/src/java/org/apache/solr/client/solrj/RequestNotSentException.java#L22-L32
[protocol]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/protocol3.log#L76-L91
[protocoltest]: https://github.com/nick-boss-tech/solr/blob/2048998511118efe150b2f139ebcd1acd4c193e5/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/HttpJettyProtocolOutcomeTest.java#L72-L210
[fixture]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L468-L535
[sequential]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L3086-L3097
[parallel]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L1001-L1012
[core]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/boundary.log#L81-L105
[mutation]: https://github.com/nick-boss-tech/solr/commit/f6e13864cad76186380565715a997c35d7b5d497
[mutdup]: https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/mutation.log#L549-L560
[candidateguard]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L413-L455
[assertions]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L216-L278
[widen]: https://github.com/apache/solr/pull/5315
[routecheck]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L256-L279
[guardRefresh]: https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L281-L313
[scope]: https://github.com/apache/solr/pull/4829#discussion_r3916552116
[simplify]: https://github.com/apache/solr/pull/4829#discussion_r3916631299
[ticket]: https://issues.apache.org/jira/browse/SOLR-18341
[nonupdate]: https://github.com/apache/solr/pull/4829#discussion_r3964736900
[overlap]: https://github.com/apache/solr/pull/4829
[transport]: https://issues.apache.org/jira/browse/SOLR-18402
[hold]: https://github.com/apache/solr/pull/4829#issuecomment-5920255594
