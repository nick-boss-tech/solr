# Jetty admission timing on Linux

AI-assisted diagnostic for [wishlist package 5](https://github.com/nick-boss-tech/solr/blob/a67ebd6fd823dbffaeed360eda81d479ab4a9393/reviews/solrj-jetty-connection-liveness-20261221.md). The question is whether a client endpoint can already report input shutdown **before** Jetty admits a new HTTP/2 stream. This branch changes no product code or retry policy.

## What counts as an observation

The [fixture](../../solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/JettyAdmissionTimingTest.java) sends one add through a warmed proxy, closes that proxy and sends a different add through the same client. It reads the second ID independently from the node. One sender uses the connection and only one request is outstanding. No load balancer or Cloud retry runs. A failed warm-up gets at most two further setup attempts, only on refusal with no commit. No measured target is resubmitted.

The [test JVM agent](AdmissionAgent.java) adds session-local fields at class load. It reads `EndPoint.isInputShutdown()` just before [the max-stream lookup and admission lock](https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L2610-L2644), and publishes the [returned stream ID](https://github.com/jetty/jetty.project/blob/15cecbd757a2f6b0fdc6a8944f4c6d0020b17da0/jetty-core/jetty-http2/jetty-http2-common/src/main/java/org/eclipse/jetty/http2/HTTP2Session.java#L2712-L2729) after the decision. The read samples the **local input flag**. It cannot see an unread TCP FIN. A negative sample can miss a transition during lock acquisition.

For a natural positive, require an immediate target in **sample** with one begin, warm connection identity, a positive sequential stream ID exactly two above the warm ID, and `input=true`. Report separately which of those reached commit. The strongest finding adds a commit, a closed channel at session shutdown, no unsent marker and no response headers. Inspect the full XML for each such target. An accepted stream alone does not prove a write. A commit proves neither delivery nor non-delivery. An empty real-time get is a point observation.

`stream=-1` means no publication observed on this session. Zero means a rejected reservation. A missing begin or different connection precludes positive attribution. Ignore the input field without a sample and ignore the constant value in sham. Compare IDs within a leg only. An arm with no committed failures may have missed the original race entirely.

## Measuring observer effects

| Arm | Difference from the prior arm | Use |
| --- | --- | --- |
| baseline | No agent. Same fixture, callbacks, JVM options and outer observations throughout. | Reference outcome mix for this fixture. |
| sham | Same added session fields and reservation stores as sample, constant false in place of the flag read. | Detect changes associated with layout, transformation and bookkeeping. |
| sample | One endpoint flag read, before the lock. No additional clock, barrier, logging or read-side hook. | Primary natural observation. |
| detail | Also timestamp shutdown entry, sample, reservation exit, session writes and request callbacks. | Explain ordering and quantify additional disturbance. |
| forced | Also install bounded hooks on the warmed session. | Demonstrate ordering and verify attribution. Never pool with natural data. |

Each natural leg runs 20 uncut, 200 immediate and 50 deliberately delayed targets. The delay is one millisecond. Run all four arms once in order and once reversed with a second seed. Compare per-seed immediate counts for reuse, refusal, commit, marker and unmarked shutdown. Report both denominators, all targets and those with actually observed reservations. The runner saves successive differences as counts per 200, without a significance or equivalence claim. Show warm failures and unusual load separately. The two seeds are not independent replications of every scheduling condition.

Even minimal instrumentation can affect scheduling, cache lines and JIT decisions. All arms retain the same outer listeners. This comparison cannot establish zero perturbation. A hit confined to detail or forced is insufficient evidence for a natural guard. A null sample does not exclude a rare opportunity. If the arm differences swamp the signal, record an inconclusive measurement and propose a lighter follow-up before changing admission.

Detail clock values are local `System.nanoTime()` readings. Zero means absent at collection. `Read` is entry to session shutdown after the endpoint read, `Check` follows the flag sample and `Exit` precedes return of the reservation ID. `Write` and `Written` are the latest flusher submission and completion timestamps on the session after reset. They may include control frames. Do not treat them as the first byte of a particular stream. The ID and flag carry the primary result.

## Controlled orders

Five runs each. Failure of a control invalidates the corresponding inference.

- **uncut** checks a real new stream on the warmed connection, HTTP/2, a successful add and direct retrieval.
- **eofFirst** waits until Jetty has returned from session shutdown before submitting. The old session must not admit the target and the request must not commit.
- **gap** pauses the reader after endpoint input shutdown and before session shutdown takes its lock. Verify that the input flag is set and the session still open. Require an observed reservation. Release at commit or when the call returns, with a bounded fallback. Report a timeout or missed control as such. Only this arm deliberately widens the interval.
- **commitCut** pauses forwarding and closes the proxy from the commit listener. Assert the cut fired and the earlier sample was clear. This isolates the timing in [the load-balancer reproducer](https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/LBJettySolrClientDroppedConnectionTest.java#L78-L125). The gate exercises the HTTP client directly and makes no claim of endpoint failover.

Keep [the existing randomized routing and applied-response-loss results](https://github.com/nick-boss-tech/solr/blob/a67ebd6fd823dbffaeed360eda81d479ab4a9393/reviews/solrj-jetty-connection-liveness-20261221.md#what-the-linux-traces-add) separate. No conclusion about replay safety, processor semantics, general Cloud availability or unrelated streams follows from this serial experiment.

## Execution and evidence

Use the exact commands and order in the [Linux gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/solrj-admission-timing-linux-r1-20261221.json). This is a fork-only diagnostic, excluded from release verification. Use a dedicated clean checkout, JDK 21, the pinned Gradle 9.7.0 and Python 3.9 or newer. Set `JAVA_HOME` to that JDK. Choose an absolute, absent `ADMISSION_EVIDENCE` directory outside the checkout with no whitespace. Default launcher is `./gradlew`. If necessary set `ADMISSION_GRADLE` to the full installed Gradle 9.7.0 executable before init and record the substitution.

[run.py](run.py) compiles the probe against isolated external org.ow2.asm 9.11.1 supplied by ADMISSION_ASM_JAR and bundles its classes into the test-only agent. It supplies a [startup agent](https://docs.oracle.com/en/java/javase/21/docs/api/java.instrument/java/lang/instrument/package-summary.html) to isolated test workers in instrumented legs with the test security manager enabled and no policy change. No runtime attachment, shared settings change or modified Jetty jar is needed. A different Jetty binary or missing hook invalidates the run. Use the exact recorded launcher and arguments throughout.

The runner checks the clean source head at both ends of every leg, preserves literal commands, logs and fresh test XML even on Gradle failure when present, checks IDs and denominators and seals results with SHA-256. Use one new evidence directory per run. Leave the sibling directory with suffix `-runtime` available for the local agent and compiled classes. Archive only the evidence directory including failed legs. Preserve the original commands, seed, JVM, CPU allocation, host load and per-leg exit codes. Report an incomplete gate for missing artifacts, setup failures or skips. A complete diagnostic run may still be scientifically inconclusive.
