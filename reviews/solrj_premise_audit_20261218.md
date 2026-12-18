# SolrJ retry work: premise audit

The duplicate-write concern is supported. The proposed fix and the evidence plan still need decisions. This audit checks the purpose of the work as well as the test results.

## What problem are we solving?

The original symptom is a SolrJ update failing during an HTTP/2 connection shutdown. In [Saric's experiment](https://github.com/apache/solr/pull/5098#issuecomment-7833242264), some failed requests left no document in real-time get, but did not carry the unsent marker. That motivates investigating safe recovery. It does not prove every similar exception means Solr did no work.

[SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341) is a broader proposal for request-level retry policy. Separately, a routed Cloud update can repeat an increment on a successful shard when another shard fails. The [baseline log](https://github.com/nick-boss-tech/solr/blob/7fe1280a5c1194b6e973504256dbc07760bc9356/gate-evidence-20261218/obs-baseline.log#L893-L905) records six writes on one shard for one increment in a controlled test. Its failed route was injected at the load-balancer boundary. The result establishes the risk in that setup, not its production frequency or the precise path of the shutdown symptom.

The Cloud guard may prevent some duplicate writes while still exposing the original shutdown error. A successful Cloud patch must not be described as resolving Saric's symptom unless a test shows that it does. Transport recovery and Cloud replay scope are related decisions.

## Are we investigating a real contract?

Yes, but the intended default remains a maintainer choice. The [SolrCloud guide](https://github.com/apache/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solr-ref-guide/modules/deployment-guide/pages/solrcloud-update-consistency.adoc#L87-L93) acknowledges that failed batches can be partly applied. It describes retries of full-document adds and deletes by ID in a last-write-wins system, while warning about non-idempotent atomic updates. [PR 5315](https://github.com/apache/solr/pull/5315) deliberately broadened 503 retries during graceful shutdown.

A retry that repeats an increment is a correctness risk. Returning an error after a partial batch is also a practical cost, including for applications that accept last-write-wins behavior. The existing test does not measure either cost in production. Maintainers can reasonably choose a conservative default, selective route retry, or a documented replay policy. Those options need consistent treatment of custom processors, intervening writes and request bodies.

## Does the proposed patch actually cover the problem?

The current [PR draft](solrj_retry_pr_body_20261218.md) proposes a Cloud boundary for routed updates. It is a design sketch, not an implementation. The broad default policy in SOLR-18341, single-route unknown outcomes, and the transport shutdown case remain open. Calling this a completed overhaul would be wrong.

The [experimental candidate](https://github.com/nick-boss-tech/solr/blob/f2aa3d0e82dfb569999ecfe010cc371f521f9a83/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L381-L397) uses the number of planned routes as a signal for possible prior work. In sequential mode this can block a retry when the first route failed before any send. The proposed correction needs to account for attempts already made inside the load balancer. The last unsent attempt alone does not establish the outcome of an earlier ambiguous one. A retry also needs a reproducible body.

Even a correct Cloud guard does not give a caller an atomic batch or make it safe for the caller to resend the entire request. An error can leave partial success. Exactly-once behavior after a lost response needs stronger end-to-end design and explicit assumptions about identity, storage and side effects.

## Are all diagnostics prerequisites?

No. I made the earlier plan too sequential. Source inspection and the controlled duplicate-write case support preparing a focused candidate now. Independent transport and body investigations can proceed alongside implementation. A candidate still needs tests that establish what it changes and the relevant Linux verification at its proposed commit.

The most useful Cloud proof is a small set with clear outcomes:

1. A succeeds and B fails. Check persisted values, attempts and the returned failure on the base and fix.
2. B fails once then recovers. Check whether the original client reports success while A increments twice, and show the fix's availability tradeoff.
3. The first sequential route is known unsent before any write. Check that a reconstructible request can still recover.
4. Exercise parallel and sequential routing, state refresh, and a failure after routed writes where they cover distinct paths.

A focused mutation can show that the test detects removal of the new guard. Its value is to strengthen the proof, not to substitute for the real behavior and negative controls. Retain only diagnostics that add distinct coverage to the production PR.

The 200-round shutdown comparison may help explain the transport behavior. Its exact rate is not necessary to prove the Cloud routing defect. The current two runs stopped in warm-up, at different counts. Recover their evidence if available, then decide whether another sampling run would answer a specific transport question.

## Are we overvaluing receipts?

A receipt that ties commands and results to the tested head matters for a production verification claim. Raw logs can still provide useful, narrower observations. A checksum verifies archived bytes, not the checkout or an individual test's semantics. Missing XML limits a claim but does not erase an assertion failure or a recorded counter value in a log.

The [recovery assignment](https://github.com/nick-boss-tech/solr/blob/5c0f35744361e2bcfe377f0001ff7a40a85cf4aa/records/assignment/solrj-batch-evidence-recovery-linux-r1-20261218.json) appropriately asks for the missing protocol evidence and per-job outcomes. I bundled six jobs and requested extensive records. That could cost more than the decision requires. Treat recovery as bounded: identify what exists, report the missing items and stop if they were overwritten. Do not make a repaired Cloud candidate wait for every historical artifact. The assignment was claimed at board snapshot [3426b5fad13ad8cccce8365df24e79c33009c9f0](https://github.com/nick-boss-tech/solr/tree/3426b5fad13ad8cccce8365df24e79c33009c9f0).

The current Cloud comparison did not reach its assertions because the diagnostic failed compilation. Its base also differs from the production baseline in 503 handling. Repair the source on a new head and compare the same test against a controlled common base. The open baseline includes the same suspect call, but has not itself been compiled in that job.

## Does the upstream sequence still make sense?

[PR 4829](https://github.com/apache/solr/pull/4829) is open and overlaps transport and Cloud classification. The [existing discussion](https://github.com/apache/solr/pull/4829#issuecomment-5920255594) says related policy work is being held until that PR lands. Respect that public coordination. It does not prevent local candidate design, tests, or evidence recovery. Recheck the eventual upstream code and coordinate scope before proposing overlapping public changes.

A focused Cloud patch is a practical first contribution, not a proven requirement to split the overall redesign. If route-only recovery is feasible and maintainers prefer the availability benefit, it may justify the extra implementation and proof. The choice belongs in the technical comparison, not in an assumption that the smallest patch must win.

