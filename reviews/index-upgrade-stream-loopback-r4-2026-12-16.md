# Isolated streaming-stall experiment

## Result

The packaged experimental SolrJ client can raise the queue-stall exception while one unfinished HTTP request is still delivering complete synthetic documents to its receiver. The same detector also raised a stall when the receiver deliberately stopped reading. This demonstrates the distinction a potential fix must preserve; it does not establish what happened to the particular stream in the live TEST cloud.

| Case | Result | Evidence at exception |
| --- | --- | --- |
| Progressing receiver | Observed | One unfinished stream; queue depth 4; `IOException` after 1,017 ms with a 1,000 ms threshold. During the last 979 ms the same receiver read 360,036 bytes including 10 complete XML documents; the latest read was 7 ms before the exception. |
| Receiver not reading | Observed | One unfinished stream; queue depth 4; `IOException` after 1,001 ms. The receiver read zero bytes. Bytes may still have been buffered elsewhere. |

Both scenario commands exited 0 and the standalone probe compiled successfully. Each used a separate JVM. The progress and blocked producers returned local acceptance for 159 and 157 updates respectively before the rejected submission; **those are not server acknowledgements**. Each measurement recorded zero asynchronous errors before the verdict. The receiver connection was then deliberately closed during teardown, generating asynchronous close exceptions in the shutdown log. No fixture JVM remained running after cleanup.

## Scope and limitations

The probe runs the actual `ConcurrentUpdateJettySolrClient` with synthetic 32 KiB documents, one sender thread, queue size four, and a deliberately shortened 1,000 ms stall threshold. It binds a synthetic HTTP receiver to loopback, not a Solr server. The receiver's complete XML document markers demonstrate delivery over that request; they do not establish indexing or replication. This is one run per condition, not a reliability or performance study. The probe uses HTTP/1.1 to match the JDK receiver; it does not exercise HTTP/2 or the live test's two-minute threshold. HTTP/2 is the client's default, but the protocol used by the particular live stream was not verified. It does not exercise `UpgradeCoreIndex`, the update processor chain, replica recovery, concurrent writes, or a batching implementation.

Java 21.0.13 on isolated Linux; packaged fork source `72990bfdeb4c84cb75ec1fded7f2f7ee39aa5d1b`. The relevant client sources were compared to public PR 5406's `6b4d64d4cb93035130b844fc519af2c1bd13a07c`, but the binaries were not separately built from that PR. Probe source was code-review commit `e7dbec7fed174d08dedd8c38c1c7545d6537a7bc`. SHA-256: Java source `296c125b13d651d6958676d86411d9c73b4cef1153b30221710275905f7e12a0`, runner `d5cb08cf5c29a562efff72f12a8621cc7b6f061b79c179f0944c2ea39b73c7c8`, and [141-jar checksum manifest](fixtures/stream-stall-loopback/libraries-r4.sha256) `e41cc85a6854cd58d5fde338b035ad930183ac7ba3155c065f8d0180f7ebfd54`. No cloud data, service, or collection was accessed.

The first three attempts were inconclusive fixture setup failures and are recorded in the corresponding r1, r2, and r3 notes. No Solr code or batching feature was changed.

Correction: The initial revision of this note and the r4 board report described HTTP/2 as the live stream's transport. That was an inference from the default, not an observation of that stream. The actual live protocol remains unverified.

## Second pass on batching

Finishing and recreating an update processor after a fixed number of documents may shorten individual streams, but it cannot bound their elapsed time or memory usage: document sizes, processing speed and receiver behavior vary. It also changes processor lifecycle and can invoke distributed completion, error handling, shard-term updates, and replica recovery more often or earlier. Custom processors may carry per-request state. Those semantics and possible races need their own tests before proposing such a change.

Conversely, changing stall detection to treat bytes written by the sender as progress may conceal a blocked downstream receiver because bytes can remain buffered. The blocked case here is a control for that tradeoff. More information should come from an HTTP/2 same-stream receiver test, representative thresholds, and a focused SolrCloud test that correlates one upgrade stream with replica recovery. Only then compare candidate remedies, including batching, against both progressing and blocked cases.
