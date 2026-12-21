# Can SolrJ recover an add when a replica disappears?

21 December 2026 · AI-assisted feasibility review · Apache main `9f8635aa711fb8757bcf11a9311dd5cce3fe8052`

**Yes, for ordinary document replacements if Solr accepts last-write-wins replay for them.** Test one bounded failover to the next eligible endpoint in `LBSolrClient.request(Req)`. That is the smallest change I found that could help both the original Cloud caller and the standalone reproducer. Neither current fork candidate supplies it. The deciding question is whether this behavior should be the default for a narrowly defined add or require a caller declaration. An opt-in alone leaves both original callers failing.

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

## The policy choice

The [SolrCloud consistency guide][guide] supports retrying full replacements under last-write-wins semantics. If A writes a document and loses the reply, B writes a newer value and A retries, A can overwrite B. Even with no B, a second version or a second processor side effect is possible. The guide gives a reason to consider automatic recovery, without promising exactly-once execution or authorizing arbitrary processor chains. [HTTP retry semantics][http] also distinguish repeatable effects from evidence of non-processing.

**Question for the Solr development list.** Should SolrJ automatically try one other eligible endpoint for a repeatable single-document replacement after ambiguous connection loss, accepting last-write-wins, or should the application explicitly authorize that replay?

| Existing approach | Would unchanged ordinary adds recover? | What to reuse |
| --- | --- | --- |
| [SOLR-18341][jira] and the old [content classifier][prev] | Plausibly yes. It accepts the two simple documents and the [LB decision][prevlb] permits [I/O failover][prevmay]. Source prediction only. | Prototype just the narrow replacement case. Discard the broad positive-version exemption. [Version 1 means existence][version], so even an increment can pass twice. |
| [Explicit opt-in prototype][opt] | No. The [alternate path][optlb] needs a declaration that existing calls omit. | Use as a comparison for applications with known replay semantics. Its [earlier run][optgate] stopped on a fixture error. |
| [Response preservation][pr1] and [integrated Cloud guard][pr2] | No. The former needs a response. The latter [still excludes updates at the LB][pr2lb]. | Keep the [post-response decision](solrj-postack-premise-second-pass-20261221.md) independent. Retain the [split increment regression](solrj_retry_engineering_field_guide_20261219.md). The [integrated gate][red] also failed the existing stale-state test and formatting. |

## Smallest useful experiment

1. **Compare on fresh Linux heads.** Use current main plus the unchanged PR 5543 test as control. Compare a narrow automatic rule and explicit permission with the same fixture. Preserve both ordinary callers unchanged in the automatic case. Under opt-in, also run the declared case and record the unchanged failure. Require the alternate response **and** direct leader state. Instrument attempts, payload equivalence, versions and processor invocations. A single final document can conceal two writes.
2. **Keep scope local.** Initially admit only one stable, materialized replacement for a known unique key with effective overwrite enabled, a repeatable built-in writer and standard update semantics. Exclude atomic or nested changes, mixed operations, version conditions, iterators and unverified writers. A request shape alone cannot prove the server's schema or processor behavior. If Solr cannot make those assumptions part of a supported default, require explicit permission. Evaluate the original input before [Cloud creates subrequests][newroute] so a fragment of a batch cannot qualify on its own.
3. **Change only the intended transport decision.** Keep the update classification. Simply flipping the existing boolean also opens [HTTP status retries][codes] and timeouts. Keep the original deadline and attempt limit, allow at most one additional eligible endpoint for this failure and prevent an outer Cloud loop from restarting exhausted work. Preserve interruption and the cause. Use refusal, exhausted alternatives and an applied increment with a lost reply as mandatory controls. Exercise an intervening full write and an observable processor side effect before choosing the default.
4. **Make the Cloud result decisive.** Reuse the forced and random fixtures above. Require recovery for the eligible replacement on the forced cut. Retain random routing and track whether the cut endpoint was actually selected. Keep the controlled two-shard increment at A=1 after B fails, with no second send to A. Test the general and direct paths separately. A protocol rejection such as a verified [excluded GOAWAY stream or REFUSED_STREAM][h2] is a useful independent signal, absent from the abrupt-close evidence.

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
