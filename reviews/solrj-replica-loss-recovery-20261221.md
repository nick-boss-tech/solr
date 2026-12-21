# Can SolrJ recover an add when a replica disappears?

21 December 2026 · AI-assisted feasibility review · Apache main `9f8635aa711fb8757bcf11a9311dd5cce3fe8052`

**Yes for applications that explicitly accept replay. I would keep ambiguous adds ineligible for automatic retry by default.** A plain document can become an increment on the server. This changes my [initial assessment][first]. The shared place to handle bounded failover is still `LBSolrClient.request(Req)`. Neither current fork candidate fixes the original failure.

## What needs to recover

[David's coverage concern][ask] was that a randomized client should still encounter a disappearing replica. He [objected to inferring non-delivery from a closed channel][safety] and [asked for a design discussion][plan]. I found no requirement that every write succeed through such a failure. The [merged recovery test][test] creates a fresh client and sets both leader flags after the cut. That isolates replica recovery but also changes connection reuse. Preserve that purpose and restore an independent randomized client guard.

* **PR 5098.** The original post-cut call was an ordinary [single-document add][add]. The [test builder randomizes routing][random]. With any-replica routing, Cloud [skips direct shard splitting][route] and [passes the request and eligible endpoints to the load balancer][send]. The [production builder defaults][defaults] prefer leaders, allow direct-update alternatives and enable parallel updates. A follower can be selected first in the supported any-replica configuration. The experiment does not measure typical production exposure.
* **PR 5543.** The [test at the current head][fixture] uses a plain ID-only add. It calls the same synchronous load-balancer method directly with two paths to **one node**. It pauses a warmed proxy and closes it at request commit. It asserts which endpoint returned a response. It does not test an independent replica, count effects or enter Cloud. [The author withdrew the initial rate estimate](https://github.com/apache/solr/pull/5543).
* **Where it stops.** [Jetty][jetty] can report committed I/O failure without the unsent marker. [The load balancer][lb] treats updates as non-retryable and [rejects this failure][check] absent connect or unsent evidence. A bare closed channel also misses [Cloud's communication-error test][outer]. A change only in Cloud cannot make the standalone test pass.

## What the archived runs actually show

The [transport][g6] and [delivery][g7] receipts name control `365fca4e8fc44ab5b336468fb3660e98bc21368e` and diagnostic candidate `931815fca8ab17bd3c7325aeee406b22dca3ed22`. The dropped-connection test file matches the PR head. These are earlier diagnostic builds, separate from both current proposals.

| Experiment | Observation | Interpretation |
| --- | --- | --- |
| Enable the normally skipped add in PR 5543 | [Control][before] and [candidate][after] each failed 20/20. Query runs succeeded on both. | Reproducible at the load balancer. No candidate-specific regression demonstrated. |
| Force a Cloud follower cut on commit | In both [control][ctrl] and [candidate][cand] routing XML, `CLOUD_COMMIT_CUT` recorded one target attempt, an exception and no document on the direct leader read. | The green [observation test][testcheck] permits failed calls. It checks the document only on success. |
| Leave Cloud selection unforced | In `CLOUD_RANDOM_CUT`, the control selected a healthy endpoint. The candidate selected the cut follower, made one attempt and failed with `ClosedChannelException` at HTTP/2 shutdown. Leader lookup returned null. | The original symptom appears in a randomized run. Different endpoint choices preclude attributing the difference to the patch. |
| Refuse a connection, then separately cut a reply after application | [Control][counter1] and [candidate][counter2] recorded refusal with alternate → counter 1, no alternate allowed → 0. In [the held-response test][counter], the leader was already at 1 **before** the cut. The client saw a closed channel and made no second attempt. | Existing recovery is useful. The same exception family is compatible with an applied write. A missing document at one instant cannot certify a safe resend. |

I checked the selected logs and XML against the archive manifests, matched test names to the requested legs and inspected the recorded events. The [provenance follow-up][provenance] could not certify contemporaneous checkout state or XML freshness. Treat these as diagnostic observations. No new builds or tests ran in this review.

## Second pass on server-side processing

**The guide assumes the server performs a replacement.** My [first pass][first] relied on that assumption for plain adds. The [consistency guide][guide] makes a good case for resending a genuine replacement if the caller accepts last-write-wins. SolrJ can inspect the supplied fields and parameters. A known writer may be able to regenerate the same body. It cannot establish the operation the server will perform from those facts.

Consider a normal [SolrJ add][add] to [`/update`][fromapp] with a stable unique key and an ordinary numeric field. The logical document is `{"id":"A","count_i":1}`. The counter starts at 10. Assume a stored, single-valued, indexed integer field, an update log, a schema suitable for atomic updates and no other writer.

| Server configuration | After the first application | After a second identical application |
| --- | --- | --- |
| Ordinary replacement with overwrite enabled | 1 | 1 |
| Update handler defaults include `processor=atomic` and `atomic.count_i=inc` | 11 | 12 |

These are predicted values from source. The second configuration uses a [documented handler default][docdefaults] and [built-in conversion][docatomic]. It requires no custom Java or visible atomic syntax. The [shipped default chain][stock] does not enable this conversion. I found no evidence of this configuration in either original reproducer. Its prevalence is unknown.

1. The handler [applies configured parameters][handler] before processing the body. [Defaults, appends, invariants and paramsets][configured] contribute to the [effective parameters][parammerge], even for a non-search handler.
2. The [update handler][serverchain] asks [SolrCore][selectchain] to [insert the processor before distribution][insert]. Ordinary [JavaBin input][javabin] passes the decoded document to this chain. A fresh client request runs [pre-processors again][processororder], even if it reaches a different forwarding node.
3. The [atomic processor][atomic] reads the effective parameters, converts the scalar to an increment and looks up a version for this invocation. If the first request has completed and the second sees its new version, both can pass optimistic concurrency checks. [The increment adds to the stored value][mergeinc]. No race or stale replica is needed. Two paths to the same node suffice.
4. [Solr's existing test][atest] supplies the processor parameters explicitly and checks that a scalar 20 takes a stored 20 to 40. It does not test hidden defaults, loss of the reply or SolrJ retry. The [old fork classifier][prev] would allow the plain scalar input. Fixing its version shortcut alone leaves this problem intact.

Even an ID-only request can acquire a [server timestamp][timestamp] based on [request start time][time] when no fixed time is supplied. That can be acceptable in a given application. It illustrates why counting one document is insufficient evidence of identical effects.

**Can SolrJ discover the chain?** [Cluster state][state] provides routing information. A [Config API lookup][inspect] can help diagnose a handler's parameter sets. It supplies a snapshot, and [the parameters can change without reloading the core][change]. A [processor factory][factory] can produce request-dependent code and offers no general replay-safety declaration. A response header cannot help if the entire reply is lost. A future server guarantee would have to be available before replay and apply to the original operation and all eligible destinations across configuration changes.

**Revised decision.** For the failure in [PR 5543][fixture], require explicit authorization from an application that knows the handler semantics before resending an update whose outcome is unknown. An opt-in also requires reproducible content and acceptance of intervening writes and processor effects. Otherwise preserve the original error and make the uncertain outcome clear. This leaves the unchanged ambiguous add failing. The availability cost is real. [HTTP retry guidance][http] permits a stronger decision when semantics or non-processing are known.

This recommendation concerns adding new failover behavior. [Cloud's outer loop][loose] and [another load-balancer overload][otherlb] can already replay some I/O failures. One local change cannot promise at-most-once execution across those paths.

**Question for maintainers.** Should SolrJ expose caller permission for ambiguous replay, or keep recovery limited to known-unprocessed attempts until there is a server guarantee?

| Existing approach | Would unchanged ordinary adds recover? | What to reuse |
| --- | --- | --- |
| [SOLR-18341][jira] and the old [content classifier][prev] | Plausibly yes. It accepts the two simple documents and the [LB decision][prevlb] permits [I/O failover][prevmay]. Source prediction only. | Keep its separation of request policy and transport evidence. A positive decision based on field values is unsafe. Discard the broad positive-version exemption. [Version 1 means existence][version], so even an increment can pass twice. |
| [Explicit opt-in prototype][opt] | No. The [alternate path][optlb] needs a declaration that existing calls omit. | Use as a comparison for applications with known replay semantics. Its [earlier run][optgate] stopped on a fixture error. |
| [Response preservation][pr1] and [integrated Cloud guard][pr2] | No. The former needs a response. The latter [still excludes updates at the LB][pr2lb]. | Keep the [post-response decision](solrj-postack-premise-second-pass-20261221.md) independent. Retain the [split increment regression](solrj_retry_engineering_field_guide_20261219.md). The [integrated gate][red] also failed the existing stale-state test and formatting. |

## Smallest useful experiment

1. **Try to disprove the rule on Linux.** Compare two otherwise identical handlers with and without the hidden conversion above. Reuse the [held-response fixture][counter]. Let the first write take the counter to 11 before cutting the reply. Without permission, require an uncertain failure, one send and final 11. In an isolated control deliberately repeat the same input and require 12. Keep this separate from the ordinary replacement case.
2. **Measure what an opt-in buys.** Keep the unchanged PR 5543 add as the ambiguous control. Add a separate authorized case with known replacement semantics and a repeatable writer. Require the alternate response and correct leader state. Count sends, versions and processor calls. Exercise an intervening writer. Record any overwritten value explicitly.
3. **Preserve useful recovery.** Test a refused connection with an available alternate and a repeatable increment. Require recovery and a single effect. Do not infer non-processing from a generic closed channel. A verified [excluded GOAWAY stream or REFUSED_STREAM][h2] would be independent evidence. Neither was established for the abrupt cut.
4. **Bound the scope.** Preserve the original deadline, attempt limit, interruption and failure cause. Simply changing the update classification can also enable [status retries][codes] and timeouts. Evaluate scope before [Cloud creates subrequests][newroute]. Do not restart completed shards. Check the general and direct paths, exhausted endpoints, consumed inputs and the outer retry loop. Keep forced and randomized replica coverage and record which endpoint was used.

[PR 4829][overlap] separates failure classification from retry permission but retains the update restriction. Reconcile [Nick's public coordination note][hold] with its author before proposing overlapping work. The [real-peer][protocol] and [multi-replica][multi] investigations were open at board snapshot `33fac0912ebc63ed4f4024de26ec54adb1370041`. They cover different questions. Neither proves the replacement policy. No source changes, new job claims or upstream actions were made.

[ask]: https://github.com/apache/solr/pull/5098#issuecomment-7776975230
[safety]: https://github.com/apache/solr/pull/4643#issuecomment-5308328263
[plan]: https://github.com/apache/solr/pull/4714#pullrequestreview-4875014616
[test]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/test/org/apache/solr/cloud/RecoveryAfterSoftCommitTest.java#L96-L119
[random]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/test-framework/src/java/org/apache/solr/SolrTestCaseJ4.java#L2515-L2519
[defaults]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1304-L1306
[add]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/SolrClient.java#L145-L165
[route]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L901-L930
[send]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1000-L1056
[fixture]: https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/LBJettySolrClientDroppedConnectionTest.java#L78-L125
[jetty]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L503-L559
[lb]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L571-L591
[check]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L643-L683
[outer]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L207-L215
[guide]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solr-ref-guide/modules/deployment-guide/pages/solrcloud-update-consistency.adoc#L86-L93
[codes]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L131-L133
[newroute]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/request/UpdateRequest.java#L250-L278
[before]: https://github.com/nick-boss-tech/solr/blob/b73e5c9350f911ccaa83d83a07f796143da5fcbe/eight2-20261220/eight2/solrj-06-transport-linux-r20b-20261220/03-control/console.log
[after]: https://github.com/nick-boss-tech/solr/blob/b73e5c9350f911ccaa83d83a07f796143da5fcbe/eight2-20261220/eight2/solrj-06-transport-linux-r20b-20261220/04-candidate/console.log
[ctrl]: https://github.com/nick-boss-tech/solr/blob/b73e5c9350f911ccaa83d83a07f796143da5fcbe/eight2-20261220/eight2/solrj-07-delivery-linux-r20c-20261220/03-control/TEST-org.apache.solr.cloud.RecoveryRoutingObservationTest.xml.gz
[cand]: https://github.com/nick-boss-tech/solr/blob/b73e5c9350f911ccaa83d83a07f796143da5fcbe/eight2-20261220/eight2/solrj-07-delivery-linux-r20c-20261220/04-candidate/TEST-org.apache.solr.cloud.RecoveryRoutingObservationTest.xml.gz
[testcheck]: https://github.com/nick-boss-tech/solr/blob/931815fca8ab17bd3c7325aeee406b22dca3ed22/solr/core/src/test/org/apache/solr/cloud/RecoveryRoutingObservationTest.java#L90-L181
[counter]: https://github.com/nick-boss-tech/solr/blob/931815fca8ab17bd3c7325aeee406b22dca3ed22/solr/core/src/test/org/apache/solr/cloud/ReplicaFailoverSafetyTest.java#L169-L229
[counter1]: https://github.com/nick-boss-tech/solr/blob/b73e5c9350f911ccaa83d83a07f796143da5fcbe/eight2-20261220/eight2/solrj-07-delivery-linux-r20c-20261220/01-control/TEST-org.apache.solr.cloud.ReplicaFailoverSafetyTest.xml
[counter2]: https://github.com/nick-boss-tech/solr/blob/b73e5c9350f911ccaa83d83a07f796143da5fcbe/eight2-20261220/eight2/solrj-07-delivery-linux-r20c-20261220/02-candidate/TEST-org.apache.solr.cloud.ReplicaFailoverSafetyTest.xml
[g6]: https://github.com/nick-boss-tech/solr/blob/33fac0912ebc63ed4f4024de26ec54adb1370041/records/receipt/solrj-06-transport-linux-r20b-20261220-receipt.json
[g7]: https://github.com/nick-boss-tech/solr/blob/33fac0912ebc63ed4f4024de26ec54adb1370041/records/receipt/solrj-07-delivery-linux-r20c-20261220-receipt.json
[provenance]: https://github.com/nick-boss-tech/solr/blob/33fac0912ebc63ed4f4024de26ec54adb1370041/records/report/solrj-eight-gate-provenance-recovery-20261220.json
[prev]: https://github.com/nick-boss-tech/solr/blob/458b098719d7ac988c47942eee05dbc2a83e7707/solr/solrj/src/java/org/apache/solr/client/solrj/request/UpdateRequest.java#L412-L455
[prevlb]: https://github.com/nick-boss-tech/solr/blob/458b098719d7ac988c47942eee05dbc2a83e7707/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L568-L575
[prevmay]: https://github.com/nick-boss-tech/solr/blob/458b098719d7ac988c47942eee05dbc2a83e7707/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L672-L679
[version]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/update/processor/DistributedUpdateProcessor.java#L409-L423
[opt]: https://github.com/nick-boss-tech/solr/blob/f2aa3d0e82dfb569999ecfe010cc371f521f9a83/solr/solrj/src/java/org/apache/solr/client/solrj/request/UpdateRequest.java#L357-L371
[optlb]: https://github.com/nick-boss-tech/solr/blob/f2aa3d0e82dfb569999ecfe010cc371f521f9a83/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L673-L685
[optgate]: https://github.com/nick-boss-tech/solr/blob/33fac0912ebc63ed4f4024de26ec54adb1370041/records/report/solrj-integrated-retry-policy-linux-r2-20261218.json
[jira]: https://issues.apache.org/jira/browse/SOLR-18341
[pr1]: https://github.com/nick-boss-tech/solr/blob/93c1cb86de7c2eafa4ec3d9681b1e5fcd50554d9/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L699-L720
[pr2]: https://github.com/nick-boss-tech/solr/blob/437ee932228dc995f15226a6b6849baed4221eef/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L730-L768
[pr2lb]: https://github.com/nick-boss-tech/solr/blob/437ee932228dc995f15226a6b6849baed4221eef/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L567-L579
[red]: https://github.com/nick-boss-tech/solr/blob/33fac0912ebc63ed4f4024de26ec54adb1370041/records/receipt/solrj-retry-integration-linux-r2-20261220-receipt.json
[overlap]: https://github.com/apache/solr/blob/84ebe75e482516bfda9ef4a39fa09340e79086fe/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L567-L579
[hold]: https://github.com/apache/solr/pull/4829#issuecomment-5920255594
[protocol]: https://github.com/nick-boss-tech/solr/blob/33fac0912ebc63ed4f4024de26ec54adb1370041/records/assignment/solrj-retry-protocol-real-peer-linux-20261220.json
[multi]: https://github.com/nick-boss-tech/solr/blob/33fac0912ebc63ed4f4024de26ec54adb1370041/records/assignment/solrj-retry-default-replica-linux-20261220.json
[http]: https://www.rfc-editor.org/rfc/rfc9110.html#section-9.2.2
[h2]: https://www.rfc-editor.org/rfc/rfc9113.html#section-8.7
[first]: https://github.com/nick-boss-tech/solr/blob/2fb1c332c12a258b00876dc94a43ae87a28a6027/reviews/solrj-replica-loss-recovery-20261221.md
[handler]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/handler/RequestHandlerBase.java#L240-L249
[configured]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/handler/RequestHandlerBase.java#L295-L304
[parammerge]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/request/json/RequestUtil.java#L134-L187
[serverchain]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/handler/ContentStreamHandlerBase.java#L81-L99
[selectchain]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/core/SolrCore.java#L1674-L1680
[insert]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/update/processor/UpdateRequestProcessorChain.java#L255-L264
[javabin]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/handler/loader/JavabinLoader.java#L91-L123
[atomic]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/update/processor/AtomicUpdateProcessorFactory.java#L107-L149
[mergeinc]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/update/processor/AtomicUpdateDocumentMerger.java#L573-L610
[atest]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/test/org/apache/solr/update/processor/AtomicUpdateProcessorFactoryTest.java#L115-L164
[docdefaults]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solr-ref-guide/modules/configuration-guide/pages/update-request-processors.adoc#L276-L291
[docatomic]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solr-ref-guide/modules/configuration-guide/pages/update-request-processors.adoc#L468-L493
[stock]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/server/solr/configsets/_default/conf/solrconfig.xml#L890-L896
[timestamp]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/update/processor/TimestampUpdateProcessorFactory.java#L43-L54
[time]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/request/SolrRequestInfo.java#L177-L190
[inspect]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solr-ref-guide/modules/configuration-guide/pages/request-parameters-api.adoc#L152-L159
[change]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solr-ref-guide/modules/configuration-guide/pages/config-api.adoc#L939-L946
[factory]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/java/org/apache/solr/update/processor/UpdateRequestProcessorFactory.java#L25-L44
[state]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/ClusterStateProvider.java#L58-L129
[otherlb]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L833-L884
[loose]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L732-L781
[processororder]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solr-ref-guide/modules/configuration-guide/pages/update-request-processors.adoc#L161-L166
[fromapp]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/request/UpdateRequest.java#L62-L68
