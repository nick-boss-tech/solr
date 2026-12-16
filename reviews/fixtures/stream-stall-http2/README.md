# HTTP/2 streaming stall loopback probe

This is a standalone diagnostic of the packaged SolrJ streaming client. The embedded Jetty HTTP/2 cleartext receiver listens only on 127.0.0.1. No Solr server, cloud, credentials or real documents are used. It checks the observed request protocol and counts only complete synthetic XML documents received on one unfinished request. A second mode accepts a request without reading its body. Both use a one-second stall threshold and a four-element queue to create a bounded test; each runs in a separate JVM with a 45-second watchdog.

The fixture treats an unexpected exception, missing stream, protocol mismatch, lack of documented same-stream progress or asynchronous client error as inconclusive. It does not prove indexing, replication, cloud recovery, production timings, or behavior of a fix. Even a blocked application may have bytes buffered below it. See the earlier HTTP/1.1 [diagnostic report](../../index-upgrade-stream-loopback-r4-2026-12-16.md) for baseline and remaining caveats.

Use Java 21 on an isolated Linux host with the experimental distribution available read-only:

```sh
bash run-fixture.sh prepare /tmp/unique-http2-probe /path/to/webapp/lib /path/to/server/lib/ext /path/to/server/lib
bash run-fixture.sh progress /tmp/unique-http2-probe
bash run-fixture.sh blocked /tmp/unique-http2-probe
```

Preparation requires a fresh private directory; copies dependencies, checks the exact two SolrJ jar hashes, records all jar checksums and compiles the fixture only. It uses the fork's packaged snapshot, not a separately built upstream PR binary.
