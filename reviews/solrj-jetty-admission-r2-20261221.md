# Jetty admitted a stream after visible input shutdown only in the forced test

21 December 2026 · [Retry index](solrj-retry-index.md) · [Wishlist 5](solrj_retry_overhaul_assignment_wishlist_20261218.md#work-packages) · [SolrJ headers experiment](solrj-jetty-headers-r2-20261221.md) · AI-assisted evidence review

**Keep the headers callback, Jetty admission and update retry policy unchanged.** The repaired [Linux gate][gate] passed all 11 commands. In the unforced immediate-close runs, Jetty rejected every reservation where the probe saw input shutdown. Pausing the reader let a new stream through in all five trials. That establishes a possible ordering. The runs give us no observed failure that another check at either sampled point would have prevented.

## What the receipt means

The [receipt][receipt] reports zero natural hits. A hit requires both shutdown and **acceptance** on the same warm session. The probe did see shutdown 16 times. Each time, [reservation returned zero][classify], there was no commit and SolrJ supplied `RequestNotSentException`. The [synchronous client][marker] and [load balancer][lb] already have a signal for that case. This test used one direct client and did not exercise failover.

| Immediate closes | Attempts | Warm reservations sampled | Shut, rejected | Shut, accepted | Open, accepted | Reached commit |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Minimal, legs 04 and 07 | 400 | 53 | 9 | 0 | 44 | 36 |
| Detailed, legs 05 and 06 | 400 | 45 | 7 | 0 | 38 | 29 |

All 65 committed failures in those two modes had open input at the probe, no unsent marker and no response start. The traces show 34 closed channels at session shutdown and 31 broken pipes. The subsequent direct reads found no document. That observation and a local Jetty commit callback cannot establish whether an arbitrary peer processed an update.

Only 98 immediate attempts supplied a usable reservation sample. The full 1,600 include baseline and sham runs with no input measurement. Commit counts per 200 attempts in baseline, sham, minimal and detailed order were **8, 13, 14, 11** for seed `AC04756118EE9E42` and **11, 17, 22, 18** for `A1242805599BA03C`, run in reverse order. The [differences][deltas] leave room for observer effects and scheduling variation. Two of 400 delayed attempts also reached commit, one in baseline and [one with open input][delayed]. A fixed wait offers no guarantee.

## Where another check could help

[Jetty invokes request headers][sender] before [submitting the stream][frames]. In the separate [headers gate](solrj-jetty-headers-r2-20261221.md), all 28 sampled committed failures had open input at headers. The four visible shutdowns already carried the unsent marker. A SolrJ listener can see a shutdown that has happened by then. It cannot see a future change or serialize its decision with Jetty's reservation.

The [new probe][agent] read input before the reservation lock. The [test][fixture] did not pair this with a headers reading on the same request. The [endpoint flag][endpoint] can change independently of the lock shared by [session shutdown][shutdown] and [stream reservation][reserve]. A check inside Jetty could reject a stream if the flag changed by the decision. Even that check leaves the connection free to fail afterwards.

* In the [forced test][forced] the reader paused after input shutdown and before the session handled it. Each time, [stream 1 advanced to 3][trial] and the request reached commit without a response. Letting EOF processing finish first yielded five refusals with no commits. Cutting at commit yielded five commits with input still open at reservation.
* Of 29 detailed immediate commits, 27 had a session shutdown timestamp. All 27 followed the reservation decision. Of those, 25 followed commit too. In leg 05, [trial 55][one] and [trial 115][two] entered session shutdown 4,336 ns and 1,623 ns before commit, respectively. Two broken pipes had no shutdown timestamp.
* [The timestamps][clock] mark entry to session shutdown (`Read`) and the return path after the reservation decision (`Exit`). They do not date the endpoint flag transition. The flusher timestamps can include other frames and cannot identify the first byte of this request.

## Next work

Prioritize the [real-peer investigation][peer]. Reconcile its earlier owners and results first. Compare `REFUSED_STREAM` and streams above GOAWAY's last stream ID with in-range streams, abrupt loss and a reply dropped after verified application. [HTTP/2 defines specific evidence of non-processing][rfc]. Track stream IDs, prior attempts, replayable bodies, actual alternate sends and peer effects. A disconnect alone cannot authorize replay of a write. The assignment is for investigation. Once a test head exists, a gate-only worker needs a separate Linux gate with that head and executable commands.

If the remaining timing question matters, pair headers with a minimal input read **inside** Jetty's reservation lock at the open-session decision on the same attempt. Preserve the controls. Reopen a guard proposal if an unforced request shows open input at headers, shutdown at the decision, acceptance of the next stream and commit. A candidate would still need to prove rejection before output, safety for concurrent streams and actual recovery through SolrJ.

## Verification

The [receipt][receipt] covers `solrj-jetty-admission-timing-r2` at `07c55b591fc206af1a1d9d20c4163ddfd81647cc`. Switching to external ASM repaired the [round 1 startup failure](solrj-jetty-admission-r1-20261221.md). The Linux worker used JDK 21 and an isolated Gradle 9.7.0 launcher. I matched all 11 commands and exits, 71 archived files against the receipt, and all 57 [manifest entries][sums] at `ebde0c883e680e4ef4d57254efe0b212765a0bfd`. I checked 2,180 trial rows against nine JUnit XML files and recomputed the [counts][counts] and observer deltas. All 165 uncut requests succeeded. No skips or warm-up failures. No Windows build or test ran.

[receipt]: https://github.com/nick-boss-tech/solr/blob/ac2075903fb9d753c143d8958a82833b0f818a41/records/receipt/solrj-admission-timing-linux-r2-20261221-receipt.json
[gate]: https://github.com/nick-boss-tech/solr/blob/ac2075903fb9d753c143d8958a82833b0f818a41/records/gate/solrj-admission-timing-linux-r2-20261221.json
[peer]: https://github.com/nick-boss-tech/solr/blob/ac2075903fb9d753c143d8958a82833b0f818a41/records/assignment/solrj-retry-protocol-real-peer-linux-20261220.json
[agent]: https://github.com/nick-boss-tech/solr/blob/07c55b591fc206af1a1d9d20c4163ddfd81647cc/dev-tools/jetty-admission/AdmissionAgent.java#L170-L185
[clock]: https://github.com/nick-boss-tech/solr/blob/07c55b591fc206af1a1d9d20c4163ddfd81647cc/dev-tools/jetty-admission/AdmissionAgent.java#L156-L205
[fixture]: https://github.com/nick-boss-tech/solr/blob/07c55b591fc206af1a1d9d20c4163ddfd81647cc/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/JettyAdmissionTimingTest.java#L79-L104
[forced]: https://github.com/nick-boss-tech/solr/blob/07c55b591fc206af1a1d9d20c4163ddfd81647cc/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/JettyAdmissionTimingTest.java#L212-L251
[classify]: https://github.com/nick-boss-tech/solr/blob/07c55b591fc206af1a1d9d20c4163ddfd81647cc/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/JettyAdmissionTimingTest.java#L269-L304
[trial]: https://github.com/nick-boss-tech/solr/blob/ebde0c883e680e4ef4d57254efe0b212765a0bfd/solrj-admission-timing-linux-r2-20261221/01-forced/raw-0.xml#L16
[one]: https://github.com/nick-boss-tech/solr/blob/ebde0c883e680e4ef4d57254efe0b212765a0bfd/solrj-admission-timing-linux-r2-20261221/05-detail/raw-0.xml#L384
[two]: https://github.com/nick-boss-tech/solr/blob/ebde0c883e680e4ef4d57254efe0b212765a0bfd/solrj-admission-timing-linux-r2-20261221/05-detail/raw-0.xml#L886
[delayed]: https://github.com/nick-boss-tech/solr/blob/ebde0c883e680e4ef4d57254efe0b212765a0bfd/solrj-admission-timing-linux-r2-20261221/07-sample/raw-0.xml#L2188
[counts]: https://github.com/nick-boss-tech/solr/blob/ebde0c883e680e4ef4d57254efe0b212765a0bfd/solrj-admission-timing-linux-r2-20261221/seal/comparison.json
[deltas]: https://github.com/nick-boss-tech/solr/blob/ebde0c883e680e4ef4d57254efe0b212765a0bfd/solrj-admission-timing-linux-r2-20261221/seal/observer-deltas.json
[sums]: https://github.com/nick-boss-tech/solr/blob/ebde0c883e680e4ef4d57254efe0b212765a0bfd/solrj-admission-timing-linux-r2-20261221/SHA256SUMS
[reserve]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L2610-L2729
[shutdown]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L2165-L2222
[frames]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-client-transport/src/main/java/org/eclipse/jetty/http2/client/transport/internal/HttpSenderOverHTTP2.java#L89-L126
[endpoint]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-io/src/main/java/org/eclipse/jetty/io/AbstractEndPoint.java#L245-L269
[rfc]: https://www.rfc-editor.org/rfc/rfc9113.html#section-8.7
[sender]: https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-client/src/main/java/org/eclipse/jetty/client/transport/HttpSender.java#L78-L128
[marker]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L503-L559
[lb]: https://github.com/apache/solr/blob/9f8635aa711fb8757bcf11a9311dd5cce3fe8052/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L643-L683
