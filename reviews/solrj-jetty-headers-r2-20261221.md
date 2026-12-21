# SolrJ saw input shutdown at headers only on requests already marked unsent

21 December 2026 · [Retry index](solrj-retry-index.md) · [Wishlist 5](solrj_retry_overhaul_assignment_wishlist_20261218.md#work-packages) · [Round 1](solrj-jetty-admission-r1-20261221.md) · AI-assisted evidence review

**Leave SolrJ’s headers callback and retry policy unchanged.** In the two sample runs, all 28 immediate-close requests that reached Jetty’s commit callback still had open input at headers. The four observable shutdowns already ended in `RequestNotSentException`. The experiment found no committed failure that an input check at this callback would have intercepted.

**Follow-up.** The [repaired reservation gate](solrj-jetty-admission-r2-20261221.md) found shutdown followed by acceptance only when the reader was paused. The two experiments sampled separate requests. Revisit the check only if a paired observation at the decision under the lock becomes necessary.

## What the callback could see

Only 40 of the 400 immediate attempts in the sample arms reached headers on the warmed connection. The other 360 never reached the headers callback, including 337 refusals. A missing observation tells us nothing about the input flag. The [probe][observe] uses the [warmed endpoint][setup] and requires [one matching begin and headers event][classify]. A commit here means the Jetty request event, without a server acknowledgement.

| Input at headers on the warm connection | No commit, unsent marker | Commit, no unsent marker | Total |
| --- | ---: | ---: | ---: |
| Shut | 4 | 0 | 4 |
| Open | 8 | 28 | 36 |
| Total | 12 | 28 | 40 |

The four shutdowns were [0][zero], [12][twelve] and [19][nineteen] in leg 04 and [0][other] in leg 05. Each stack showed the marker and a closed channel at `StreamsState.onShutdown`. The [synchronous client][marker] already supplied the signal its [load balancer][lb] recognizes for update failover. The test called a single client directly. It did not try an alternate. A second check might report an earlier failure, but this run shows no added failover opportunity.

Among the 28 committed failures, **10 were closed channels at session shutdown and 18 were broken pipes**. All had zero response starts and no document visible at the subsequent direct read. Even restricting the question to the 10 shutdown failures gives zero warnings at headers. The stack shows where Jetty created the failure. It cannot tell us when the input flag changed relative to reservation.

## Controls and timing sensitivity

| Seed | Baseline commits | Sham commits | Sample commits | Warm headers sampled | Input shut | Shut then commit |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| [AC04756118EE9E42][a] | 12 | 17 | 15 | 22 | 3 | 0 |
| [A1242805599BA03C][b] | 11 | 13 | 13 | 18 | 1 | 0 |

Each arm had 200 immediate attempts per seed. The second block reversed the order. [Compared with sham][deltas], reading the flag changed the observed commit count by −2 and 0. Sham differed from baseline by +5 and +2. Scheduling and listener overhead could affect these results. The sample captured the failure of interest in both blocks. Zero warnings in 28 committed attempts cannot exclude a rarer ordering or estimate production incidence.

All 125 uncut adds succeeded and were visible. All 300 delayed attempts were refused. In all five [commit-triggered cuts][control], the endpoint was open at headers and shut after the cut. That separate [failure sequence][cut] has no earlier close to detect.

## Original follow-up plan

[Jetty calls the listener][sender] before [submitting HTTP/2 frames to the session][frames]. The [endpoint flag][endpoint] can change before [session shutdown][shutdown] acquires the same lock as [stream reservation][reserve]. This gate did not sample that interval. No Jetty defect has been established.

1. Repair the [first gate’s failed instrumentation][first] using an isolated [external ASM dependency][asm] with the test security manager enabled. Verify the probe in an actual Linux worker first. Use a new test head and a separate Linux gate.
2. On the same warm connection, pair the headers read with the flag at reservation, the session’s acceptance decision, next stream ID and commit. Distinguish a pre-lock read from the decision under the lock. Retain matched baseline, sham, minimal and forced controls. Track pre-existing shutdown rejections separately.
3. A natural **open at headers → shut at reservation → new stream accepted → commit** would justify testing a Jetty admission guard. Require proof of no target output on rejection and check other multiplexed streams, body handling and the actual recovery path. If the signal appears only after admission or only under a barrier, the case for a passive guard remains unproven. A later disconnect or lost response still needs separate [replay safety analysis](solrj-replica-loss-recovery-20261221.md).

## Verification

The [gate][gate] and [receipt][receipt] match [source][protocol] `2c676378149109da03e734cfba9b46255cc63263` over `9f8635aa711fb8757bcf11a9311dd5cce3fe8052`. All nine commands exited zero, including seal. The [worker][worker] used an isolated Gradle 9.7.0 launcher with JDK 21 and kept the security manager enabled. No warm-up failures, skips or excluded legs. I checked all 55 [manifest entries][sums] at `45f41bf05286a6d8d44a9d1436d715cdc5f0a87e`, matched all 1,630 rows in seven XML files to the archived trials, checked the [counts][counts] and recomputed the observer deltas. No build or test ran on Windows.

[gate]: https://github.com/nick-boss-tech/solr/blob/d50351bc04d91f0661e0ea4bc1049cd6a2cbd4ca/records/gate/solrj-headers-timing-linux-r2-20261221.json
[receipt]: https://github.com/nick-boss-tech/solr/blob/d50351bc04d91f0661e0ea4bc1049cd6a2cbd4ca/records/receipt/solrj-headers-timing-linux-r2-20261221-receipt.json
[worker]: https://github.com/nick-boss-tech/solr/blob/45f41bf05286a6d8d44a9d1436d715cdc5f0a87e/solrj-headers-timing-linux-r2-20261221-outer/assessment.md
[sums]: https://github.com/nick-boss-tech/solr/blob/45f41bf05286a6d8d44a9d1436d715cdc5f0a87e/solrj-headers-timing-linux-r2-20261221/SHA256SUMS
[counts]: https://github.com/nick-boss-tech/solr/blob/45f41bf05286a6d8d44a9d1436d715cdc5f0a87e/solrj-headers-timing-linux-r2-20261221/seal/comparison.json
[deltas]: https://github.com/nick-boss-tech/solr/blob/45f41bf05286a6d8d44a9d1436d715cdc5f0a87e/solrj-headers-timing-linux-r2-20261221/seal/observer-deltas.json
[control]: https://github.com/nick-boss-tech/solr/blob/45f41bf05286a6d8d44a9d1436d715cdc5f0a87e/solrj-headers-timing-linux-r2-20261221/01-control/raw-0.xml
[a]: https://github.com/nick-boss-tech/solr/blob/45f41bf05286a6d8d44a9d1436d715cdc5f0a87e/solrj-headers-timing-linux-r2-20261221/04-sample/raw-0.xml
[b]: https://github.com/nick-boss-tech/solr/blob/45f41bf05286a6d8d44a9d1436d715cdc5f0a87e/solrj-headers-timing-linux-r2-20261221/05-sample/raw-0.xml
[zero]: https://github.com/nick-boss-tech/solr/blob/45f41bf05286a6d8d44a9d1436d715cdc5f0a87e/solrj-headers-timing-linux-r2-20261221/04-sample/raw-0.xml#L26
[twelve]: https://github.com/nick-boss-tech/solr/blob/45f41bf05286a6d8d44a9d1436d715cdc5f0a87e/solrj-headers-timing-linux-r2-20261221/04-sample/raw-0.xml#L180
[nineteen]: https://github.com/nick-boss-tech/solr/blob/45f41bf05286a6d8d44a9d1436d715cdc5f0a87e/solrj-headers-timing-linux-r2-20261221/04-sample/raw-0.xml#L259
[other]: https://github.com/nick-boss-tech/solr/blob/45f41bf05286a6d8d44a9d1436d715cdc5f0a87e/solrj-headers-timing-linux-r2-20261221/05-sample/raw-0.xml#L26
[protocol]: https://github.com/nick-boss-tech/solr/blob/2c676378149109da03e734cfba9b46255cc63263/dev-tools/jetty-headers/README.md
[observe]: https://github.com/nick-boss-tech/solr/blob/2c676378149109da03e734cfba9b46255cc63263/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/JettyHeadersTimingTest.java#L90-L110
[setup]: https://github.com/nick-boss-tech/solr/blob/2c676378149109da03e734cfba9b46255cc63263/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/JettyHeadersTimingTest.java#L213-L221
[classify]: https://github.com/nick-boss-tech/solr/blob/2c676378149109da03e734cfba9b46255cc63263/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/JettyHeadersTimingTest.java#L258-L300
[sender]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/transport/HttpSender.java#L78-L128
[lb]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L643-L683
[marker]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L503-L559
[frames]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/internal/HttpSenderOverHTTP2.java#L89-L126
[shutdown]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L2165-L2222
[reserve]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L2610-L2729
[endpoint]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-io/src/main/java/org/eclipse/jetty/io/AbstractEndPoint.java#L245-L269
[asm]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/gradle/libs.versions.toml#L432
[cut]: https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/LBJettySolrClientDroppedConnectionTest.java#L78-L125
[first]: https://github.com/nick-boss-tech/solr/blob/b91d36202ea6f9fae36c4465d0b668b93f76886b/records/receipt/solrj-admission-timing-linux-r1-20261221-receipt.json
