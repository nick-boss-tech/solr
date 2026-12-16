# Index upgrade: streaming stall investigation

Status: investigation and proposed reproduction, not a confirmed root cause or a reviewed patch. This note contains only source-level observations and a sanitized account of private testing; restricted runtime evidence stays in the owner's private environment.

## Scope

The public draft [PR 5406](https://github.com/apache/solr/pull/5406) was at `6b4d64d4cb93035130b844fc519af2c1bd13a07c` when checked. It introduces write-open distributed re-adds into CoreAdmin index upgrade; its collection coordinator is described by the author as unfinished. The experimental Solr 10 fork tested privately was at `72990bfdeb4c84cb75ec1fded7f2f7ee39aa5d1b`. Its core upgrade implementation and CoreAdmin adapter matched the reviewed public head, as did `StallDetection` and `ConcurrentUpdateJettySolrClient`. The fork coordinator differs, and its `StreamingSolrClients.blockUntilFinished()` handles an IOException differently. Results from that build are not an end-to-end run of the contributor's PR.

## Observation and source trace

Private two-replica testing produced `StallDetection.stallCheck` IOExceptions from an upgrade's `processSegment` → distributed update → `ConcurrentUpdateBaseSolrClient.request` path with a full update queue. The leader logged downstream delivery errors and the follower recovered. A control upgrade without the test's external writer completed without that observed exception, and a subsequent bounded concurrent-writer run reproduced it. These runs are not controlled enough to establish that external writes caused the stall. Core-level add counters increased substantially across a detector interval, including by more than the test writer submitted; they do not identify the individual HTTP stream and cannot establish whether that stream was making progress.

The current Jetty streaming client can drain multiple update requests into one HTTP stream. `recordStreamedUpdate` retains the requests for later per-stream outcome reporting. `StallDetection` checks a nonempty queue against a processed count, while `ConcurrentUpdateBaseSolrClient` increments that count after the stream finishes and receives its response. Therefore a continuously busy stream is a plausible false-positive scenario: the queue can remain nonempty while individual updates are consumed, with no completed-stream count change. A genuinely stuck network or server is an alternative explanation for the private observation. The queued update/request tracking and in-stream list also motivate a separate retained-memory investigation; the logs alone do not establish a leak or its size.

The SolrCloud distributed processor collects errors, and on leader-to-replica forwarding errors it can request replica recovery at finish. Recovery and a later successful task result do not imply the errors were harmless, nor do they prove data loss. Do not attribute the exact fork coordinator's outcome or recovery timing to the public draft.

## Candidate changes and tradeoffs

One local mitigation would bound re-adds per processor lifecycle, closing and finishing each batch before starting another. This could bound request retention and shorten streams, but changes update-processor request boundaries and adds overhead. It needs explicit tests for version conflicts, delete/overwrite preservation, recovery, custom update chains and failures during finish or close. A document count bound is not a strict byte bound.

A lower-level alternative is to improve the client's progress accounting or bound its stream size. Counting a local enqueue or buffer write as remote progress could suppress a real transport stall, and a generic change has a broader effect than the upgrade API. Do not ship either option as a fix without demonstrating which condition actually occurs and ensuring a truly unresponsive receiver is still detected.

## Next evidence

Build a deterministic isolated two-replica or controlled streaming fixture at the exact contributor head. Keep a stream open longer than a shortened configured stall threshold while proving progress for that particular stream, and include a receiver that stops reading as a negative control. Capture queue depth, stream completion, per-stream delivery, client result, and replica recovery. Compare the unmodified head with a narrowly scoped candidate and include a bounded-heap run to check retained request memory. Run relevant Linux tests and formatting on the exact candidate head; private-system logs and data must not be uploaded to a public evidence branch.
