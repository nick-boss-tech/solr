# SolrJ over a controlled HTTP/2 connection

This test asks which failures reach the SolrJ caller, whether an alternate endpoint receives an update and whether the update can be serialized again. It makes no change to production code.

[HttpJettyRealPeerTest](../../solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/HttpJettyRealPeerTest.java) adapts the [earlier h2c fixture](https://github.com/nick-boss-tech/solr/blob/2048998511118efe150b2f139ebcd1acd4c193e5/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/HttpJettyProtocolOutcomeTest.java). Jetty connects to two loopback peers using cleartext HTTP/2 prior knowledge. The peer verifies the preface, handles SETTINGS and PING, and controls the exact stream and response frames. A warm query verifies HTTP/2 and the primary POST must use the next stream on the same connection. A separate TCP refusal case holds a bound port without listening and checks the refusal directly.

Each case starts with a unique document and a zero counter in a live, single-node Solr core. Each receiving peer compares the full XML DATA body with an independently serialized atomic increment. The peer waits for Jetty's commit callback before injecting a stream fault. On the application path it sends the captured ASCII XML to Solr's update handler over an independent client and reads the counter by ID **before** replying or closing. Both peers target the same core so replay can be detected. Another real-time read follows the caller's outcome.

## Case matrix

Each seed runs the following eight cases through direct sync, direct async, ordered LB sync and ordered LB async calls. Each row below describes the fixture and the expected control. The Linux results determine the observed exception chains.

| Mode | Peer action | Evidence to compare |
| --- | --- | --- |
| ACCEPT | Apply and respond | One increment and a successful response |
| EXCLUDED_GOAWAY | Send GOAWAY with the warm ID as last stream | Target above the limit, full body received, zero applications, typed rejection |
| IN_RANGE_GOAWAY | Apply, send GOAWAY including the target, then respond | In-range success is possible |
| IN_RANGE_EOF | Apply, send GOAWAY including the target, then close | In-range failure with a verified effect |
| REFUSED_STREAM | Send RST_STREAM with REFUSED_STREAM | Body received at the framing layer, zero applications |
| CONNECT_REFUSED | No listening primary | Check the connect failure, actual alternate attempt and selected server. Sync LB must recover. Record whether async LB recovers or a body write fails first. |
| UNAPPLIED_EOF | Close after receiving the complete body, before forwarding | Caller failure, zero increments |
| APPLIED_EOF | Close after observing the increment | Caller failure, one increment |

Four more cases send one-shot document iterators through each LB path for excluded GOAWAY and REFUSED_STREAM. The second serialization is local and never sent. It must match for materialized bodies and be empty for the consumed XML iterator. The 36 cases are independent and run with two fixed seeds. The assertions characterize this client version. Review failed assertions alongside the wire evidence before assigning a cause.

## Interpretation

* `PEER_EVENT` records an ordered case timeline with port, connection and stream identifiers, callbacks, frame controls, writer activity, cause chains and real-time reads. `PEER_RESULT` records the caller outcome, body sizes, Jetty retryable type, SolrJ unsent marker, attempts, applications and final counter. `marker` and `typed` describe the caller's cause chain. A successful LB call can have a failed first attempt, visible under `complete`.
* [RFC 9113 section 8.7](https://www.rfc-editor.org/rfc/rfc9113.html#section-8.7) distinguishes explicit evidence of non-processing from an ambiguous disconnect. A peer may reject a stream after receiving bytes. A commit callback does not establish server application. A caller cannot use this fixture's private counter as a production delivery signal.
* The peer implements a small subset of framing for these requests. It emits the controlled response, while a separate real Solr node handles the update. This does not test TLS, concurrent multiplexing, a production intermediary, replication or the frequency of natural failures. The two endpoints are controlled routes into one store. No automatic replay policy is proposed.

## Linux gate

Use a clean, isolated checkout of the assigned commit and an exclusive host lock. Set `JAVA_HOME` to JDK 21 and `PEER_EVIDENCE` to a fresh absolute directory outside the checkout. The default launcher is `./gradlew`. A worker with a local Gradle 9.7.0 launcher can set `PEER_GRADLE` to its executable path before initialization and record that choice. Use the five literal commands in the gate, one at a time from the checkout root.

[run.py](run.py) checks the source head and launcher, runs the two seeded class filters with one test JVM, checks module Java formatting and seals the evidence. Each test leg requires fresh JUnit XML, 36 successful test cases, complete and unique result rows and matching timelines. The runner saves the command arguments, exit, combined log, fresh XML, available test output, rows and timelines. A failed leg retains available evidence. Run the seal even after a test failure to record gaps and generate `SHA256SUMS`. Preserve the outer command logs separately and verify the manifest after publication.
