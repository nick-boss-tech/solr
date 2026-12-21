# Would a second connection check help SolrJ?

21 December 2026 · [Retry index](solrj-retry-index.md) · [Wishlist 5](solrj_retry_overhaul_assignment_wishlist_20261218.md#5-investigate-the-shutdown-race---priority-1) · [Earlier source trace](solrj-jetty-connection-liveness-20261221.md) · AI-assisted evidence review

**Measure what SolrJ can see just before it sends.** A positive input-shutdown sample at Jetty’s stream reservation would come too late to establish that a SolrJ listener could have acted. The first Linux run did not collect either measurement. Leave production admission and update retries unchanged.

## What came back

The [gate][gate] and [receipt][receipt] match on all 11 commands and on [source][protocol] `988f4f634688912e2c52d6bcc5f162706f8bc996`, a diagnostic commit over Solr `9f8635aa711fb8757bcf11a9311dd5cce3fe8052`. The worker [released the assignment][release]. I checked all 21 [manifest][manifest] entries against the archived Git blobs and matched all 270 [trial records][trials] to the [JUnit XML][xml]. These are Linux results. I ran no build or test on Windows.

* Init compiled the agent. The [forced worker][failure] aborted at startup with exit 134. The JDK 21 [test security manager][security] denied access to `jdk.internal.org.objectweb.asm` despite the module export. The wrapper exited 1. No forced test or XML exists.
* [Baseline][baseline] was already running when the worker diagnosed the failure. It passed on seed `AC04756118EE9E42` using the [documented local launcher substitution][outer]. There were no warm-up failures. All 20 uncut targets succeeded and were readable. All 50 delayed targets failed with connection refusal.
* The worker stopped before legs 03–09. [Seal][seal] exited 1 with incomplete observations. Neither an observer comparison nor a count of natural or forced admissions with input shut is available.

### Immediate close, one direct HTTP/2 client

| Warm connection and outcome | Requests out of 200 | Commit callbacks per request | SolrJ unsent marker |
| --- | ---: | ---: | --- |
| Reused, closed channel at session shutdown | 14 | 1 | Absent |
| Reused, broken pipe | 8 | 1 | Absent |
| Reused, closed channel at session shutdown | 19 | 0 | Present |
| Reuse unconfirmed, refused | 145 | 0 | Present |
| Reuse unconfirmed, other failures including two shutdowns | 14 | 0 | Present |

All 41 confirmed reuses failed. All 22 committed requests had zero response starts. No immediate target was visible on its direct read. The [fixture][trial] assigns default values to the stream and input fields in baseline. Reading `input=false` as a measured negative would be an error. The 22 cases give us a population to study. The number preventable is unknown. Neither the callback nor a later empty read settles delivery in a real outage. No alternate endpoint, Cloud routing or production rate was measured.

## Who can prevent which send?

For [this HTTP/2 path][soltransport] in Jetty 12.1.14, the order on the sending side is **select connection → notify begin and headers → reserve stream → submit frames → notify commit on success**. On a separate thread a [socket read][socket] can [mark input shut][endpoint] while output is open. The [read loop][read] then enters [session shutdown][shutdown]. Shutdown and [reservation][reserve] already serialize the session state on the same lock. The endpoint state changes outside that lock.

| When input shutdown becomes visible | Consequence |
| --- | --- |
| Session shutdown wins the lock first | Jetty already rejects the new stream. A second session check adds no protection there. |
| Endpoint input is shut at the headers callback while the session still accepts streams | SolrJ could attempt to stop this exchange before output. Measure whether this actually occurs on requests that otherwise commit. |
| Input changes after that callback but before reservation | The listener misses it. A guard at reservation belongs in Jetty. An earlier SolrJ observation cannot decide this later ordering. |
| Input changes after admission, or the peer’s close is still unread | Even a guard at reservation can miss it. A local check cannot guarantee delivery or classify a lost reply. |

**The useful guarantee is local.** Jetty could decline a new stream when it already sees input shutdown at the admission decision. That would eliminate one ordering. To guarantee a stronger ordering between publishing shutdown and admitting work, Jetty would need to coordinate those transitions. Reading a separate flag under the session lock alone does not synchronize the reader’s flag update. Either way, a connection can fail after admission.

### How far SolrJ can go

* SolrJ [can register a listener][listeners]. Jetty [exposes the selected connection at begin][begin] and calls [headers before starting the content sender][sender]. The usual [client Connection][connection] exposes `isClosed()`, which checks a [different flag][closed]. The diagnostic’s [cast][cast] uses an [unexported transport implementation package][module]. Avoid depending on that cast in production.
* A SolrJ transport customization is technically possible without patching Jetty. For example, Jetty’s [connection factory hook][factory] sees both the low-level HTTP/2 connection, which [has an endpoint][getend], and the returned client connection. A prototype could associate the two for the connection lifetime. A [custom destination][destination] could decline a known bad connection before delegating, even earlier than the headers callback. It would need to prevent immediate reselection, manage pooled references and bound attempts. A headers hit would not establish that an earlier pool check would have helped.
* At headers, a request-specific [abort][abort] can interrupt the [sender state transition][transition]. Throwing from the listener [gets logged][throw]. Aborting can [fail the body source][body], and [SolrJ can already be producing content][writer]. A fresh attempt still needs a usable body. Closing the whole connection can [abort other exchanges][active]. A prototype would need to verify recovery under these constraints.
* At the later [reservation point][reserve], Jetty owns the decision and [can fail before creating the stream][newstream]. A reservation rejection uses a failure callback. Jetty’s [retryable channel acquisition failure][channel] takes a [different path][resend]. Do not assume a rejected reservation automatically gets a new connection or replica. Verify how the result reaches [synchronous SolrJ][marker] and its [load balancer][lb]. A direct client still has a dead destination.

## What to run next

**Round 2 is posted.** The [Linux assignment](https://github.com/nick-boss-tech/solr/blob/1c2dc230fdcd798a942c68eadde29c3d8e5fb7cc/records/assignment/solrj-headers-timing-linux-r2-20261221.json) and [nine commands](https://github.com/nick-boss-tech/solr/blob/1c2dc230fdcd798a942c68eadde29c3d8e5fb7cc/records/gate/solrj-headers-timing-linux-r2-20261221.json) cover step 1. The [test and runbook](https://github.com/nick-boss-tech/solr/blob/2c676378149109da03e734cfba9b46255cc63263/dev-tools/jetty-headers/README.md) keep the security manager enabled. Use `board.py show solrj-headers-timing-linux-r2-20261221` to check for execution and a receipt.

1. **First measure the last ordinary SolrJ callback before send.** Use a fresh test-only head and Linux gate. Take the endpoint from the [serial fixture’s][fixture] warm session before cutting the proxy. At `onRequestHeaders` record the endpoint input flag for the identical connection, once, without aborting. No startup agent is needed for this question. Keep unmodified and constant-value controls, both seeds in reversed order, and the uncut, immediate and delayed cases. Record absent callbacks separately. Report how many of the committed failures on the warm connection already showed input shutdown at headers. Require one begin and one headers event. Compare the failure mix across arms. Keep the commit-triggered cut as a negative control. This narrower experiment cannot identify a reserved stream ID.
2. **If that signal occurs naturally**, compare against a request-only intervention in a separate load-balancer test. Require proof of no target output on the rejected attempt, one successful alternate and one server effect, with a replayable body. Also check one-shot writers, deadlines, healthy latency, pool reuse and other multiplexed streams. A lower error count alone is insufficient.
3. **If the remaining question is Jetty admission**, repair the [agent][agent] with an isolated copy of [Solr’s pinned external ASM][asm] and keep the security manager enabled. Smoke-test the hooks under the real worker policy first. Use a new source head and superseding Linux gate. Retain the [original matched arms and forced controls][protocol]. Add a separate paired observation of headers and reservation on the same attempt. A clear headers sample followed by input shut, warm stream ID + 2 and commit without a barrier points to Jetty. A hit confined to heavier instrumentation still needs confirmation with a lighter probe. Test a client-side rejection there before proposing a change. Forced-only hits show reachability. No hits would leave the frequency unknown.

For [the direct load-balancer reproducer][cut] the proxy only closes **at commit**. [Headers and possibly data][frames] have already been submitted. For [a lost reply after an applied increment](solrj-jetty-connection-liveness-20261221.md#three-different-failure-sequences), replay can duplicate an effect. Neither case can be fixed by predicting the close. Keep the [existing real-peer work][peer] independent. [HTTP/2 stream rejection][rfc] can establish non-processing for a specific stream above the GOAWAY limit or with REFUSED_STREAM. An abrupt close gives no such assurance. [Request replay policy][jira] remains a separate decision, especially for [server-side processing](solrj-replica-loss-recovery-20261221.md#second-pass-on-server-side-processing) and multi-route updates.

[gate]: https://github.com/nick-boss-tech/solr/blob/b91d36202ea6f9fae36c4465d0b668b93f76886b/records/gate/solrj-admission-timing-linux-r1-20261221.json
[receipt]: https://github.com/nick-boss-tech/solr/blob/b91d36202ea6f9fae36c4465d0b668b93f76886b/records/receipt/solrj-admission-timing-linux-r1-20261221-receipt.json
[release]: https://github.com/nick-boss-tech/solr/blob/b91d36202ea6f9fae36c4465d0b668b93f76886b/records/release/solrj-admission-timing-linux-r1-20261221.json
[protocol]: https://github.com/nick-boss-tech/solr/blob/988f4f634688912e2c52d6bcc5f162706f8bc996/dev-tools/jetty-admission/README.md
[manifest]: https://github.com/nick-boss-tech/solr/blob/7503c18932bcd70e057ef23f1cbaa7cc292be5af/solrj-admission-timing-linux-r1-20261221/SHA256SUMS
[trials]: https://github.com/nick-boss-tech/solr/blob/7503c18932bcd70e057ef23f1cbaa7cc292be5af/solrj-admission-timing-linux-r1-20261221/02-baseline/trials.json
[xml]: https://github.com/nick-boss-tech/solr/blob/7503c18932bcd70e057ef23f1cbaa7cc292be5af/solrj-admission-timing-linux-r1-20261221/02-baseline/raw-0.xml
[failure]: https://github.com/nick-boss-tech/solr/blob/7503c18932bcd70e057ef23f1cbaa7cc292be5af/solrj-admission-timing-linux-r1-20261221/01-forced/gradle.log#L81-L109
[security]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/gradle/testing/randomization.gradle#L226-L244
[baseline]: https://github.com/nick-boss-tech/solr/blob/7503c18932bcd70e057ef23f1cbaa7cc292be5af/solrj-admission-timing-linux-r1-20261221/02-baseline/result.json
[outer]: https://github.com/nick-boss-tech/solr/blob/7503c18932bcd70e057ef23f1cbaa7cc292be5af/solrj-admission-timing-linux-r1-20261221-outer/assessment.md
[seal]: https://github.com/nick-boss-tech/solr/blob/7503c18932bcd70e057ef23f1cbaa7cc292be5af/solrj-admission-timing-linux-r1-20261221/seal/result.json
[trial]: https://github.com/nick-boss-tech/solr/blob/988f4f634688912e2c52d6bcc5f162706f8bc996/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/JettyAdmissionTimingTest.java#L269-L304
[soltransport]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L269-L295
[socket]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-io/src/main/java/org/eclipse/jetty/io/SocketChannelEndPoint.java#L75-L104
[endpoint]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-io/src/main/java/org/eclipse/jetty/io/AbstractEndPoint.java#L245-L269
[read]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Connection.java#L424-L444
[shutdown]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L2165-L2222
[reserve]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L2610-L2729
[listeners]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L671-L677
[begin]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/Request.java#L52-L66
[sender]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/transport/HttpSender.java#L78-L128
[connection]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/Connection.java#L30-L78
[closed]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/internal/HttpConnectionOverHTTP2.java#L394-L400
[cast]: https://github.com/nick-boss-tech/solr/blob/988f4f634688912e2c52d6bcc5f162706f8bc996/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/JettyAdmissionTimingTest.java#L187-L192
[module]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/module-info.java
[factory]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/HttpClientTransportOverHTTP2.java#L139-L142
[getend]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-io/src/main/java/org/eclipse/jetty/io/AbstractConnection.java#L224-L227
[destination]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/transport/HttpDestination.java#L450-L460
[abort]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/transport/HttpRequest.java#L868-L880
[transition]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/transport/HttpSender.java#L342-L393
[throw]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/RequestListeners.java#L180-L191
[body]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/transport/HttpExchange.java#L269-L328
[writer]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L825-L840
[active]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/internal/HttpConnectionOverHTTP2.java#L355-L390
[newstream]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L2498-L2516
[channel]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/internal/HttpConnectionOverHTTP2.java#L163-L178
[resend]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/transport/HttpDestination.java#L415-L447
[marker]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L503-L559
[lb]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L643-L683
[fixture]: https://github.com/nick-boss-tech/solr/blob/988f4f634688912e2c52d6bcc5f162706f8bc996/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/JettyAdmissionTimingTest.java#L68-L148
[agent]: https://github.com/nick-boss-tech/solr/blob/988f4f634688912e2c52d6bcc5f162706f8bc996/dev-tools/jetty-admission/AdmissionAgent.java#L17-L48
[asm]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/gradle/libs.versions.toml#L432
[cut]: https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/LBJettySolrClientDroppedConnectionTest.java#L78-L125
[frames]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/internal/HttpSenderOverHTTP2.java#L89-L126
[peer]: https://github.com/nick-boss-tech/solr/blob/b91d36202ea6f9fae36c4465d0b668b93f76886b/records/assignment/solrj-retry-protocol-real-peer-linux-20261220.json
[rfc]: https://www.rfc-editor.org/rfc/rfc9113.html#section-8.7
[jira]: https://issues.apache.org/jira/browse/SOLR-18341
