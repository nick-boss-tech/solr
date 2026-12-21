# Why the old SolrJ client survived a closed replica

21 December 2026 · AI-assisted historical investigation · [David Smiley’s concern on PR 5098][david]

**The old Cloud client replayed the add after an ambiguous failure.** Apache HttpClient could reuse a dead connection and report no response even after flushing the update. SolrJ accepted that as grounds to send the whole request again. The old stack also avoided some failures through routing and stale connection checks. The strongest measured effect in the immediate-cut experiment came from replay.

## The experiment that separates avoidance from replay

Sanjay Dutt [published the variant definitions and results][table] for instrumented copies of `RecoveryAfterSoftCommitTest` in Linux containers. Each variant enabled any-replica routing. That permits a hit on the follower without forcing every add to go there.

| Client and condition | Failures at the cut per 100 runs | What the report recorded |
| --- | ---: | --- |
| Apache on branch_9x, usual Cloud retry | 0 | 99 retries for `NoHttpResponseException` and two for resets |
| Apache on branch_9x, missing-response retry removed | 84 | One additional failure during setup, 85 total |
| Jetty on October main, usual Cloud retry | 16 | 13 closed channels and three broken pipes |
| Jetty on October main, Cloud also retries closed channels and EOF | 0 | 17 retries across the runs |

Retries count **events**, failures count **runs**. The within-branch change to the retry rule is the useful comparison. A wider retry also made Jetty pass without improving its ability to detect a dead socket. Neither result measures duplicate effects. These are the author’s [reported experiments][method], with no independent rerun or raw per-attempt logs reviewed here. The report gives a main revision and no exact 9.x revision. I checked the [9.x override][nine] and [retry loop][ninecloud] at a contemporaneous snapshot, then checked the exact main parent of [the June test migration][switch]. The relevant behavior agrees across both. The counts cannot be assigned to every historical CI run.

## Follow one update through the old stack

The [original test][test] used the same client before and after the soft commit. It closed the follower’s proxy **before starting the next add**. The proxy [closed existing bridges and the listener][cut], including [both sockets of each bridge][bridge]. A new add sent through an already closed bridge has no path to the server. The client can nevertheless write into its local socket before learning of the closure. The test fixture supplies the evidence for non-delivery on that path. There is no evidence of a duplicate application in these runs.

1. With any-replica routing, [Cloud skips the direct leader path][route] and [hands the update and candidate endpoints to the load balancer][endpoints]. The [legacy client shares its HTTP client][legacy]. [HttpSolrClient constructs a POST][writer] and [preserves the I/O cause][wrap].
2. [Solr’s installed Apache retry handler][installed] [permits eligible GETs only][handler]. Apache [propagates the missing response][rethrow]. The [load balancer classifies the add as an update][lb] and [allows connection failures such as refusal][err]. A missing response falls outside that exception.
3. [CloudLegacySolrClient.wasCommError][override] explicitly accepts `NoHttpResponseException`. The [outer stale-state retry loop][recurse] can refresh collection state and call itself with the **same request**, up to [five retries by default][max]. Rerouting can reach the leader. It has no proof of non-delivery and no check of update processor effects.

### What Apache actually knew

Both [the pre-migration test client][v] and [9.x][v9] used HttpClient 4.5.14 with HttpCore 4.4.16. The ordinary path [sends the entity and flushes][send], then [waits for a reply][recv]. The [response parser][parser] raises `NoHttpResponseException` on EOF before reading a first response line. The exception describes the response stream. It cannot distinguish a stale connection from a server applying the update and closing before any response reaches the client. This narrows the premise in [SOLR-18401][api]. Even a complete local write is no acknowledgement from Solr.

### Which failures could the old client avoid?

* **Pool validation.** Solr [configured][pool] a [three-second inactivity threshold][ms] for [checking a pooled connection][validate] for [staleness][stale]. The [published measurements][idle] put the age of the pooled connections at 14–123 ms in the test. With [3.5 seconds of idle time][bars], the old load balancer recovered in five of five trials after a fresh connection was refused. This is a genuine avoidance path with little explanatory power for the rapid cut.
* **Routing.** Before migration, the [helper’s random choice][roll] could force leaders. Its [other branch][oldbuilder] called a [no-op][noop], preserving the [builder’s separate random choice][random]. Two false draws enabled any-replica routing, about 25% of clients. After migration [one draw][newroll] [explicitly selected either mode][newbuilder], about 50% any-replica. These percentages measure how often the test allowed any replica. The actual target still depended on routing. The [production builder][defaults] prefers leaders by default.

## What remains to fix

At migration [Jetty propagated the I/O cause][oldjet] and [the base Cloud rule][base] missed a plain `ClosedChannelException`. The [August change][marker] added a [request-commit check][jetty]. Certain earlier failures carry `RequestNotSentException`, which [the load balancer accepts][check]. After the commit callback, a plain closed channel lacks that marker and [also misses Cloud’s rule][outer]. Other causes such as `SocketException` can still trigger Cloud retries. The callback measures client progress. It says nothing conclusive about server application.

[Saric’s immediate-close probe][probe] showed the cost of that uncertainty. The [later deterministic reproducer][fixture] closes a paused proxy at commit and calls the load balancer directly, using two paths to one node. [The author explains the timing sensitivity][saric]. Restoring only the historical Cloud override would never reach this caller. Conversely, a [separate Jetty experiment][applied] observed an increment on the leader before dropping the reply and seeing a closed channel. The [archived result][xml] has [provenance limits][limits]. This shows why a general resend risks double application. It does not establish that an old Apache run applied a write twice.

Keep [randomized coverage][coverage] with the original caller and no opt-in. Pair the immediate cut with a held reply after application. Require any proposed transport signal to distinguish the two, record the endpoint and number of attempts, and verify effects on the leader. A signal that only reduces stale connection reuse can improve availability while leaving some ambiguous failures. If those remain indistinguishable, transparent replay needs a stronger guarantee such as server-side deduplication. [Even a scalar add can become an increment][previous]. Opt-in separately expresses application consent and leaves the unchanged failure exposed.

No source or test changes were made. This review used source history and existing results. No builds or tests ran on Windows.

[david]: https://github.com/apache/solr/pull/5098#issuecomment-7775863224
[coverage]: https://github.com/apache/solr/pull/5098#issuecomment-7776975230
[table]: https://github.com/iamsanjay/solr-notes/blob/0093ad11671edcbeb219e3c101393034ef36e850/RecoveryAfterSoftCommitTest.html#L407-L450
[idle]: https://github.com/iamsanjay/solr-notes/blob/0093ad11671edcbeb219e3c101393034ef36e850/RecoveryAfterSoftCommitTest.html#L480-L541
[bars]: https://github.com/iamsanjay/solr-notes/blob/0093ad11671edcbeb219e3c101393034ef36e850/RecoveryAfterSoftCommitTest.html#L864-L870
[method]: https://github.com/iamsanjay/solr-notes/blob/0093ad11671edcbeb219e3c101393034ef36e850/RecoveryAfterSoftCommitTest.html#L647-L649
[nine]: https://github.com/apache/solr/blob/fc4429a7525440125bb72ee969672ab5d78739b8/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudLegacySolrClient.java#L141-L146
[ninecloud]: https://github.com/apache/solr/blob/fc4429a7525440125bb72ee969672ab5d78739b8/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1011-L1063
[switch]: https://github.com/apache/solr/commit/31405c513d39800c6147e4f31f7d79d57a88957f
[test]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/core/src/test/org/apache/solr/cloud/RecoveryAfterSoftCommitTest.java#L79-L120
[cut]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/test-framework/src/java/org/apache/solr/util/SocketProxy.java#L166-L179
[bridge]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/test-framework/src/java/org/apache/solr/util/SocketProxy.java#L336-L342
[roll]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/test-framework/src/java/org/apache/solr/cloud/AbstractFullDistribZkTestBase.java#L368-L371
[random]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/test-framework/src/java/org/apache/solr/SolrTestCaseJ4.java#L2525-L2563
[oldbuilder]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/test-framework/src/java/org/apache/solr/cloud/AbstractFullDistribZkTestBase.java#L2444-L2464
[noop]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/test-framework/src/java/org/apache/solr/client/solrj/apache/CloudLegacySolrClient.java#L278-L313
[newbuilder]: https://github.com/apache/solr/blob/31405c513d39800c6147e4f31f7d79d57a88957f/solr/test-framework/src/java/org/apache/solr/cloud/AbstractFullDistribZkTestBase.java#L2444-L2462
[newroll]: https://github.com/apache/solr/blob/31405c513d39800c6147e4f31f7d79d57a88957f/solr/test-framework/src/java/org/apache/solr/cloud/AbstractFullDistribZkTestBase.java#L371-L374
[defaults]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1304-L1306
[legacy]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/test-framework/src/java/org/apache/solr/client/solrj/apache/CloudLegacySolrClient.java#L69-L88
[v]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/gradle/libs.versions.toml#L37-L38
[v9]: https://github.com/apache/solr/blob/fc4429a7525440125bb72ee969672ab5d78739b8/versions.lock#L199-L200
[pool]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/test-framework/src/java/org/apache/solr/client/solrj/apache/HttpClientUtil.java#L341-L344
[ms]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/test-framework/src/java/org/apache/solr/client/solrj/apache/HttpClientUtil.java#L87-L89
[validate]: https://github.com/apache/httpcomponents-core/blob/0665b2684e4dc2b53d11f6cb02360fb54c1c1e72/httpcore/src/main/java/org/apache/http/pool/AbstractConnPool.java#L234-L248
[stale]: https://github.com/apache/httpcomponents-client/blob/1778feefd4a3a342050061524d788b0cb646d40d/httpclient/src/main/java/org/apache/http/impl/conn/CPool.java#L64-L67
[route]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1410-L1423
[endpoints]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1530-L1565
[writer]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/test-framework/src/java/org/apache/solr/client/solrj/apache/HttpSolrClient.java#L393-L415
[wrap]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/test-framework/src/java/org/apache/solr/client/solrj/apache/HttpSolrClient.java#L688-L696
[installed]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/test-framework/src/java/org/apache/solr/client/solrj/apache/HttpClientUtil.java#L424-L431
[handler]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/test-framework/src/java/org/apache/solr/client/solrj/apache/SolrHttpRequestRetryHandler.java#L112-L176
[lb]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L570-L589
[err]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L657-L693
[override]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/test-framework/src/java/org/apache/solr/client/solrj/apache/CloudLegacySolrClient.java#L147-L164
[recurse]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1211-L1290
[max]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L98-L99
[base]: https://github.com/apache/solr/blob/31405c513d39800c6147e4f31f7d79d57a88957f/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L628-L631
[oldjet]: https://github.com/apache/solr/blob/31405c513d39800c6147e4f31f7d79d57a88957f/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L498-L514
[api]: https://issues.apache.org/jira/browse/SOLR-18401
[send]: https://github.com/apache/httpcomponents-core/blob/0665b2684e4dc2b53d11f6cb02360fb54c1c1e72/httpcore/src/main/java/org/apache/http/protocol/HttpRequestExecutor.java#L190-L232
[recv]: https://github.com/apache/httpcomponents-core/blob/0665b2684e4dc2b53d11f6cb02360fb54c1c1e72/httpcore/src/main/java/org/apache/http/protocol/HttpRequestExecutor.java#L114-L118
[parser]: https://github.com/apache/httpcomponents-client/blob/1778feefd4a3a342050061524d788b0cb646d40d/httpclient/src/main/java/org/apache/http/impl/conn/DefaultHttpResponseParser.java#L125-L138
[rethrow]: https://github.com/apache/httpcomponents-client/blob/1778feefd4a3a342050061524d788b0cb646d40d/httpclient/src/main/java/org/apache/http/impl/execchain/RetryExec.java#L85-L116
[marker]: https://github.com/apache/solr/commit/a98481d92279942a19148e5bf27bd5e6d15349a5
[jetty]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L503-L559
[check]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L643-L683
[outer]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L207-L215
[fixture]: https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/LBJettySolrClientDroppedConnectionTest.java#L78-L125
[applied]: https://github.com/nick-boss-tech/solr/blob/931815fca8ab17bd3c7325aeee406b22dca3ed22/solr/core/src/test/org/apache/solr/cloud/ReplicaFailoverSafetyTest.java#L169-L229
[xml]: https://github.com/nick-boss-tech/solr/blob/b73e5c9350f911ccaa83d83a07f796143da5fcbe/eight2-20261220/eight2/solrj-07-delivery-linux-r20c-20261220/02-candidate/TEST-org.apache.solr.cloud.ReplicaFailoverSafetyTest.xml
[limits]: https://github.com/nick-boss-tech/solr/blob/33fac0912ebc63ed4f4024de26ec54adb1370041/records/report/solrj-eight-gate-provenance-recovery-20261220.json
[previous]: https://github.com/nick-boss-tech/solr/blob/4018334faa152e272e9baab7abc414b1c6c5d6b2/reviews/solrj-replica-loss-recovery-20261221.md#second-pass-on-server-side-processing
[probe]: https://github.com/apache/solr/pull/5098#issuecomment-7833242264
[saric]: https://github.com/apache/solr/pull/5543
