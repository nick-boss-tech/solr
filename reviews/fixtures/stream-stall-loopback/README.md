# Streaming stall loopback probe

This diagnostic uses the packaged experimental SolrJ client and synthetic documents. It runs one HTTP receiver bound only to `127.0.0.1` and does not contact a Solr server or access collection data. The `progress` receiver slowly reads one request, counting complete XML documents; the `blocked` receiver accepts a request without reading its body. The queue is deliberately small and the stall threshold is shortened to one second. Each mode runs in a separate, bounded JVM. The fixture selects HTTP/1.1 for compatibility with the receiver; it does not exercise HTTP/2 transport.

The progress result is affirmative only if the same unfinished HTTP request receives complete documents during the last second before the specific stall exception, with a nonempty client queue. The blocked result requires the same exception while a receiver that never reads remains open. An unexpected outcome is inconclusive, not a pass. The probe tests socket-level delivery, not server indexing, recovery, the index-upgrade API, or batching. It deliberately does not modify Solr or test a proposed fix.

On an isolated Linux host with Java 21 and the experimental distribution's `server/solr-webapp/webapp/WEB-INF/lib` available read-only:

```sh
bash run-fixture.sh prepare /tmp/solr-stream-probe-unique /path/to/packaged/webapp/lib /path/to/packaged/server/lib/ext
bash run-fixture.sh progress /tmp/solr-stream-probe-unique
bash run-fixture.sh blocked /tmp/solr-stream-probe-unique
```

The prepare step requires a new private working directory, copies the webapp and matching server extension jars, checks the two SolrJ jar hashes, records checksums for all jars, and compiles only this standalone diagnostic. A duplicate filename must have identical contents. Results and logs remain in the private working directory. A 45-second watchdog limits each run; the output includes the exit code, and a timeout or missing verdict is not a successful test. The packaged client binaries are from fork snapshot `72990bfdeb4c84cb75ec1fded7f2f7ee39aa5d1b`; the relevant source was compared with the PR head, but this is not a separately built upstream PR binary.
