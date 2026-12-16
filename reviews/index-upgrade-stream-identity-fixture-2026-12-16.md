# Synthetic HTTP/2 stream identity experiment

On isolated Linux, a synthetic HTTP/2 receiver observed the same opaque request token assigned by the Jetty sender in both an actively reading stream and a deliberately blocked stream. Both scenarios reached the expected queue-stall exception; the fixture exited successfully and an independent process check found no remaining fixture JVM. This tests a possible correlation mechanism, not the TEST cloud or a proposed fix.

The [fixture](https://github.com/nick-boss-tech/solr/tree/99d9368ea3877f538f1eabf36c53e710d37f2346/reviews/fixtures/stream-identity-http2) assigns a random token in a Jetty queued-request listener, adds it to one synthetic request header, and checks the receiver's header against it. The verdict additionally requires exactly one still-open request and no completed response. The sender used the existing packaged fork libraries with a verified 142-jar manifest, one-second detector threshold, queue capacity four, synthetic documents and a loopback-only server. Both the source and libraries were checksum verified. The [sanitized result](fixtures/stream-identity-http2/result-r1.json) records the exact counts and hashes.

| Case | Observation |
| --- | --- |
| Progressing receiver | Token matched; HTTP/2; same open stream; queue depth four. The detector reported 1,092 ms while the receiver read 467,547 bytes and 14 complete synthetic documents in the most recent 991 ms; its last read was 8 ms before the error. |
| Blocked receiver | Token matched; HTTP/2; same open stream; queue depth four. The detector reported 1,100 ms; the receiver read zero bytes. |

This is one trial per case and the receiver is not Solr. The test shows the header can travel from sender to this receiver and that both scenarios still produced their expected observed stall. It does not prove that Solr's real forwarding path preserves the token, correlate the TEST cloud's past failure, measure the effect of tracing on timing, prove indexing or durability, or validate a nonblocking bounded event collector. The test listener is global to its synthetic client and is not a live-deployment implementation. A cloud diagnostic still needs request-scoped sender, detector and receiver hooks, bounded collection, explicit drop accounting and validation against both progressing and blocked real or representative paths.

The TEST cloud was separately [reset and restored](index-upgrade-test-reset-2026-12-16.md); this fixture did not issue a cloud request or start another upgrade.
