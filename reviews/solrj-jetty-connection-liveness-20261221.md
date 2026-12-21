# Can Jetty detect a dying connection before sending an update?

[Retry index](solrj-retry-index.md) · [Wishlist](solrj_retry_overhaul_assignment_wishlist_20261218.md) · 21 December 2026 · AI-assisted investigation

**Sometimes. Jetty already checks for a locally observed close.** If the peer has gone away but the read side has yet to see EOF, a write can still succeed locally. No check of current state can predict a future close. An extra check can help only if it finds evidence the current checks miss **before the first write**.

## Three different failure sequences

| Scenario | What the client could learn before sending | What a change would accomplish |
| --- | --- | --- |
| [Original PR 5098 test][older] and [Saric’s initial probe][probe] | Warm the connection, [close the proxy][socket], then add. The old Cloud test could pick the cut follower. The probe called one HTTP client directly. Jetty might have processed the close by then. | Earlier detection could turn some ambiguous failures into safe connection failures. Cloud may have an alternate. A single direct client still has a dead destination. The [merged test][merged] changes routing and creates a new client. |
| [PR 5543 deterministic reproducer][fixture] | Warm one path, pause the proxy, then close it **from the request commit callback**. The [proxy pump waits before forwarding][pause]. Both endpoints reach the same node. | A passive close check has no close to see yet. The test calls the load balancer directly and wants the direct endpoint to answer. A Cloud-only change cannot help. A preflight that times out on the pause would bypass the intended cut. |
| [Lost response after application][held] | The connection really works. The leader already shows the increment before the reply is dropped. | Even a successful preflight leaves this failure possible. A blind replay risks a second increment. See the [recorded test][xml]. |

The original test knew which bridge it had closed. SolrJ receives no such information. The [Apache comparison](solrj-apache-jetty-replica-cut-20261221.md) explains the historical advantage from Cloud replays and less frequent any-replica routing. The [processor analysis](solrj-replica-loss-recovery-20261221.md#second-pass-on-server-side-processing) explains why a document with a fixed ID alone cannot authorize a resend.

## Where the race occurs

Source trace for synchronous HTTP/2 on [Solr main][solv] at `9f8635aa711fb8757bcf11a9311dd5cce3fe8052` with Jetty 12.1.14 at `15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0`. The [builder can select HTTP/1.1][default]. This trace follows [Solr’s HTTP/2 branch][transport].

1. **Choose a connection.** Jetty installs a [multiplexed pool][pool]. [Pool acquisition][activate] discards connections reporting [a local closed flag][closed]. If the connection closes before [channel acquisition][reserve], [the send returns a retryable failure][cfail] and [Jetty can requeue the exchange][dest]. This is an internal connection retry for the request’s destination. It does not select a different Solr replica.
2. **Observe input shutdown.** On the plain TCP path, a [socket read][tcp] can mark input shutdown while [the endpoint still reports open][half]. The [HTTP/2 read loop][fill] passes EOF to [session shutdown][shut]. On unexpected EOF the session records a closed channel and enters CLOSING under its lock. The [listener][listener] invokes [connection failure handling][kill], which [closes admission and aborts active exchanges][active]. This sequence runs independently of the next application call.
3. **Admit a stream.** Jetty exposes the connection [at request begin][begin], [before header submission][first]. When [reserving a new stream][queue], Jetty [checks the session under the same lock][stream] and [fails the reservation][reject] if shutdown won. If reservation wins, a later shutdown can affect work already in flight. A fresh call to `connection.isClosed()` cannot discover an EOF the client has yet to observe.
4. **Write and notify.** [HTTP/2 can submit headers with initial data][frames]. The [flusher writes to the endpoint][write]. The [stream promise can wait for multiple frame callbacks][counter]. The sender [advances on send success][sender] and [notifies commit listeners][commit]. [Jetty calls this in transit][commitAPI]. The body may still be in progress. The callback requires no acknowledgement from Solr. A failure before a listener runs also needs its own proof of how far output progressed.
5. **Classify the failure.** [SolrJ sends the request and streams the body][sendbody]. Its [synchronous marker logic][marker] samples a local flag on specific I/O errors. [The load balancer][lb] permits update failover for connection failures or `RequestNotSentException`. [Cloud’s outer rule][cloud] can also match other causes, including `SocketException`. A plain unmarked `ClosedChannelException` misses both.

**Listener ordering matters in PR 5543.** [Request construction][make] [applies listeners][reg] and [calls the fixture’s factory listener][register] before SolrJ attaches its own commit flag. [Jetty invokes earlier commit listeners first][order]. The proxy can therefore start closing in the same notification *before SolrJ sets its flag*. Frame submission has already happened. Moving the flag changes bookkeeping and cannot move the close ahead of transmission. The sources establish registration order. They do not establish when a concurrent exception handler read the flag.

## What the Linux traces add

I checked both compressed XML files against the [SHA-256 manifest][sums], matched `testAbruptProxyCloseSampling` to the [receipt][receipts] and grouped individual events by target ID. Both reported source heads have the same observation test blob. [The test][obstest] uses a direct client and an independent real-time get. It records [connection identity][trace], [callbacks][listenerlog] and [the exception chain and stack][stack]. The two immediate shutdown rows partition the cases with both a closed channel and a `StreamsState.onShutdown` frame. The counts measure the failure observed by a single HTTP client, before any load balancer policy.

| Observation | [05 control][control] | [06 candidate][candidate] |
| --- | ---: | ---: |
| Immediate close, target attempts | 200 | 200 |
| Closed channel at session shutdown, marker present, zero commit callbacks | 19 | 10 |
| Closed channel at session shutdown, marker absent, one commit callback | 1 | 5 |
| Other immediate failures without the marker | 4 | 4 |
| Immediate connection refusals | 167 | 174 |
| Other immediate failures with the marker | 9 | 7 |
| One millisecond delay, refusals out of 200 | 199 | 200 |
| No cut, successful calls out of 30 | 30 | 30 |

Each immediate arm also logged three failed warm-ups before reaching 200 targets. Of the 29 marked shutdown cases, 25 showed warm connection reuse and four had unknown reuse. All six unmarked shutdown cases reused the warmed HTTP/2 connection, recorded one commit and zero response starts, and found no document on the subsequent direct read. The control target suffix was 3 and the candidate suffixes were 6, 23, 126, 186 and 188.

Candidate target `delivery-sample-immediate-191ac0a4f1e90648-23` even logged **request success** before the response failed with a closed channel. Control target `delivery-sample-delay-1ms-dae9d49a63f281b-145` committed and reported a broken pipe after the delay. Counting only one exception name would miss that failure. [Saric also revised the initial frequency estimate][newprobe]. None of these traces records the instant EOF became visible relative to stream reservation. The counts support timing sensitivity, with no estimate of production rates or causal difference between builds.

In the separate commit-triggered test the enabled add failed 20 times out of 20 on the [control][before] and 20 out of 20 on the [candidate][after]. The [archive review](solrj-eight-gates-evidence-review-20261220.md) and [provenance report][limits] explain the limits on checkout identity and XML freshness. These are existing diagnostic records. No new builds, tests or source changes were made.

## Which ideas survive the evidence?

| Idea | Limit or next decision |
| --- | --- |
| Recheck the pool or session | These checks already exist. The narrow remaining hypothesis is that input shutdown is visible at the endpoint before session shutdown blocks reservation. Measure that interval first. Avoid closing a shared HTTP/2 connection underneath other streams. |
| Wait briefly or quarantine connections | The [Jetty validating pool][valid] delays reuse in a duplex pool. Solr’s HTTP/2 path uses multiplexing. A delay can change the observed failure and costs latency. It supplies no guarantee. |
| Ping before sending | A [matching PING reply][ping] proves a round trip at one instant. The [send callback][clientping] and [reply notification][recvping] are different. Waiting for a reply per write costs a round trip and requires a timeout policy for healthy slow peers. The paused proxy can withhold the reply. A fresh close after the reply remains possible. |
| Honor an explicit peer rejection | [GOAWAY can exclude a stream][go] and [Jetty can expose a typed failure][retry]. [HTTP/2 defines retryable cases][unprocessed]. An [abrupt close without GOAWAY][unknown] supplies no equivalent stream boundary. Verify through SolrJ with a real peer and a repeatable body. |

## The next discriminating measurement

**Round 1 follow-up.** The [Linux gate](https://github.com/nick-boss-tech/solr/blob/b91d36202ea6f9fae36c4465d0b668b93f76886b/records/gate/solrj-admission-timing-linux-r1-20261221.json) ended with an [agent startup failure](https://github.com/nick-boss-tech/solr/blob/b91d36202ea6f9fae36c4465d0b668b93f76886b/records/receipt/solrj-admission-timing-linux-r1-20261221-receipt.json). Only the baseline ran. [The evidence review](solrj-jetty-admission-r1-20261221.md) distinguishes an earlier opportunity for SolrJ at the headers callback from Jetty’s decision at stream reservation. The [original runbook](https://github.com/nick-boss-tech/solr/blob/988f4f634688912e2c52d6bcc5f162706f8bc996/dev-tools/jetty-admission/README.md) describes the latter measurement and its controls.

Keep [randomized Cloud coverage][cover] and the unchanged direct load-balancer case. At the Jetty layer record connection and stream IDs, endpoint input shutdown, pool selection, session transition, reservation, first write, write completion and commit on a common monotonic clock. Count actual writes and peer effects, including other streams on that connection. Compare a natural run with three controlled orders.

* Let Jetty finish handling EOF before the add. Require no write on the closed connection and trace any fresh refusal and alternate.
* Hold the read path after it records input shutdown but before session shutdown. Can a new stream still write? If so, measure whether this window actually occurs without instrumentation before proposing an admission change.
* Allow the write to win, close at commit, then separately hold the reply after applying an increment. Keep the original error and count endpoint attempts and leader effects in both cases. A new policy needs an independent reason for any replay.

If the distinguishing state appears only after output begins, stop pursuing a passive guard for that case. If a proposal avoids the commit-triggered cut, report that explicitly and keep a separate forced-cut test. The [existing real-peer assignment][board] covers protocol questions. Coordinate the additional timing work through [packages 4 and 5](solrj_retry_overhaul_assignment_wishlist_20261218.md#work-packages).

[older]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/core/src/test/org/apache/solr/cloud/RecoveryAfterSoftCommitTest.java#L79-L120
[merged]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/core/src/test/org/apache/solr/cloud/RecoveryAfterSoftCommitTest.java#L96-L119
[probe]: https://github.com/apache/solr/pull/5098#issuecomment-7833242264
[fixture]: https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/LBJettySolrClientDroppedConnectionTest.java#L78-L125
[pause]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/test-framework/src/java/org/apache/solr/util/SocketProxy.java#L396-L409
[newprobe]: https://github.com/apache/solr/pull/5543
[socket]: https://github.com/apache/solr/blob/454ef4b24fd63c037e08b374e6879139cf8b54f8/solr/test-framework/src/java/org/apache/solr/util/SocketProxy.java#L166-L179
[solv]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/gradle/libs.versions.toml#L76
[default]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/HttpSolrClient.java#L637-L658
[transport]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L269-L295
[pool]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/HttpClientTransportOverHTTP2.java#L55-L63
[activate]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/AbstractConnectionPool.java#L318-L335
[closed]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/internal/HttpConnectionOverHTTP2.java#L394-L400
[reserve]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/internal/HttpConnectionOverHTTP2.java#L279-L291
[cfail]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/internal/HttpConnectionOverHTTP2.java#L163-L178
[dest]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/transport/HttpDestination.java#L415-L446
[begin]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/Request.java#L52-L66
[first]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/transport/HttpSender.java#L78-L126
[stream]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L2620-L2645
[reject]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L2712-L2728
[queue]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L2498-L2516
[tcp]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-io/src/main/java/org/eclipse/jetty/io/SocketChannelEndPoint.java#L75-L119
[half]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-io/src/main/java/org/eclipse/jetty/io/AbstractEndPoint.java#L246-L269
[fill]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Connection.java#L424-L444
[shut]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L2165-L2222
[listener]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/internal/HTTPSessionListenerPromise.java#L139-L156
[kill]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/internal/HttpConnectionOverHTTP2.java#L332-L341
[active]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/internal/HttpConnectionOverHTTP2.java#L372-L390
[frames]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/internal/HttpSenderOverHTTP2.java#L89-L126
[write]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/internal/HTTP2Flusher.java#L323-L352
[counter]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L2580-L2598
[sender]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/transport/HttpSender.java#L570-L605
[commit]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/transport/HttpSender.java#L131-L143
[commitAPI]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/Request.java#L609-L621
[register]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L671-L677
[make]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L771-L818
[marker]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L503-L559
[lb]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L643-L683
[cloud]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L207-L215
[order]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/RequestListeners.java#L540-L553
[sendbody]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L825-L840
[reg]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L698-L707
[clientping]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/api/Session.java#L107-L115
[recvping]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L565-L580
[valid]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/ValidatingConnectionPool.java#L36-L53
[ping]: https://www.rfc-editor.org/rfc/rfc9113.html#section-6.7
[go]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L2149-L2158
[retry]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/internal/HttpChannelOverHTTP2.java#L246-L252
[unprocessed]: https://www.rfc-editor.org/rfc/rfc9113.html#section-8.7
[unknown]: https://www.rfc-editor.org/rfc/rfc9113.html#section-6.8
[obstest]: https://github.com/nick-boss-tech/solr/blob/931815fca8ab17bd3c7325aeee406b22dca3ed22/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/HttpJettyDeliveryObservationTest.java#L328-L401
[trace]: https://github.com/nick-boss-tech/solr/blob/931815fca8ab17bd3c7325aeee406b22dca3ed22/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/HttpJettyDeliveryObservationTest.java#L618-L624
[listenerlog]: https://github.com/nick-boss-tech/solr/blob/931815fca8ab17bd3c7325aeee406b22dca3ed22/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/HttpJettyDeliveryObservationTest.java#L660-L706
[stack]: https://github.com/nick-boss-tech/solr/blob/931815fca8ab17bd3c7325aeee406b22dca3ed22/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/HttpJettyDeliveryObservationTest.java#L527-L551
[control]: https://github.com/nick-boss-tech/solr/blob/b73e5c9350f911ccaa83d83a07f796143da5fcbe/eight2-20261220/eight2/solrj-07-delivery-linux-r20c-20261220/05-control/TEST-org.apache.solr.client.solrj.jetty.HttpJettyDeliveryObservationTest.xml.gz
[candidate]: https://github.com/nick-boss-tech/solr/blob/b73e5c9350f911ccaa83d83a07f796143da5fcbe/eight2-20261220/eight2/solrj-07-delivery-linux-r20c-20261220/06-candidate/TEST-org.apache.solr.client.solrj.jetty.HttpJettyDeliveryObservationTest.xml.gz
[sums]: https://github.com/nick-boss-tech/solr/blob/b73e5c9350f911ccaa83d83a07f796143da5fcbe/eight2-20261220/eight2/solrj-07-delivery-linux-r20c-20261220/SHA256SUMS
[receipts]: https://github.com/nick-boss-tech/solr/blob/33fac0912ebc63ed4f4024de26ec54adb1370041/records/receipt/solrj-07-delivery-linux-r20c-20261220-receipt.json
[limits]: https://github.com/nick-boss-tech/solr/blob/33fac0912ebc63ed4f4024de26ec54adb1370041/records/report/solrj-eight-gate-provenance-recovery-20261220.json
[before]: https://github.com/nick-boss-tech/solr/blob/b73e5c9350f911ccaa83d83a07f796143da5fcbe/eight2-20261220/eight2/solrj-06-transport-linux-r20b-20261220/03-control/console.log
[after]: https://github.com/nick-boss-tech/solr/blob/b73e5c9350f911ccaa83d83a07f796143da5fcbe/eight2-20261220/eight2/solrj-06-transport-linux-r20b-20261220/04-candidate/console.log
[held]: https://github.com/nick-boss-tech/solr/blob/931815fca8ab17bd3c7325aeee406b22dca3ed22/solr/core/src/test/org/apache/solr/cloud/ReplicaFailoverSafetyTest.java#L169-L229
[xml]: https://github.com/nick-boss-tech/solr/blob/b73e5c9350f911ccaa83d83a07f796143da5fcbe/eight2-20261220/eight2/solrj-07-delivery-linux-r20c-20261220/02-candidate/TEST-org.apache.solr.cloud.ReplicaFailoverSafetyTest.xml
[board]: https://github.com/nick-boss-tech/solr/blob/33fac0912ebc63ed4f4024de26ec54adb1370041/records/assignment/solrj-retry-protocol-real-peer-linux-20261220.json
[cover]: https://github.com/apache/solr/pull/5098#issuecomment-7776975230
