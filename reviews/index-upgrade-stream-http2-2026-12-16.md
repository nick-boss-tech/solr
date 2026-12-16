# HTTP/2 streaming-stall loopback experiment

The packaged experimental SolrJ streaming client raised the queue-stall exception under both an actively receiving HTTP/2 request and an intentionally non-reading receiver. The first case directly reproduces a stall report while the same unfinished stream delivered complete synthetic XML documents. The second confirms that the existing detector also reports the deliberately blocked condition.

| Case | Result at exception |
| --- | --- |
| Progressing receiver | HTTP/2.0, one unfinished request, queue depth 4, `IOException` after 1,090 ms with a 1,000 ms threshold. In the last 989 ms the same receiver read 460,017 bytes including 14 complete documents; the last read was 9 ms before the exception. |
| Blocked receiver | HTTP/2.0, one unfinished request, queue depth 4, `IOException` after 1,101 ms; the receiver read zero bytes. Bytes may have been buffered below the application. |

The preparation and both scenario commands exited 0. Before the verdict there were no asynchronous client errors; local queue acceptance was 28 and 20 updates respectively and is not a server acknowledgement. Closing the client and fixture server after the measurement produced expected asynchronous close exceptions. Each mode ran in its own JVM and the receiver bound only to 127.0.0.1.

The client binaries are from the packaged fork snapshot `72990bfdeb4c84cb75ec1fded7f2f7ee39aa5d1b`; they were not separately built from the public contributor head. Fixture source was pinned to code-review commit `d977c941cfa46ba0b30af14038e70df51b83914b`. Java 21.0.13 on isolated Linux; synthetic 32 KiB documents, one sender, queue size four and intentionally reduced one-second stall threshold. SHA-256: source `852bada9eb625cc46b2403b44e394eda4d1c110a6867f96ab5c4ae422e29f104`, runner `98418766e8e30d1a8de2ff156c2c34b226c038f5fa66106d7ea0ee355ff2805c`, [142-jar manifest](fixtures/stream-stall-http2/libraries.sha256) `17438dd12781c40db2fb1d0edd639d3f06aee77e765cab7fef4467f988258e60`.

One trial per condition is not a performance or flake study. The embedded receiver is not Solr; receipt of bytes or complete documents does not prove indexing, replication or durable writes. The run does not exercise the upgrade API, update processor lifecycle, replica recovery, real production timeout, TLS, or any candidate fix. The transport actually used by the previous live TEST stream is not verified. No live cloud or organization data was accessed by this fixture.

The result supports the narrow observation that the detector can report a stall during continuing same-stream delivery, now over both HTTP/1.1 and HTTP/2. It does not show why the prior TEST-cloud stream stalled or whether batching is an appropriate repair. A cloud test needs a defensible stream-to-recovery correlation; aggregate update counters alone do not provide one.
