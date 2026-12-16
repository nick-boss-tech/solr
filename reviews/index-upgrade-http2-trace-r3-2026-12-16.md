# Synthetic HTTP/2 flow-control trace

An isolated fixture tested the exact Jetty `AbstractFlowControlStrategy` DEBUG category using synthetic HTTP/2 requests with fake authorization and body sentinels. The receiver saw the fake header in both cases and the fake body in the progressing case; neither sentinel appeared in either bounded private log. All four commands exited 0.

The progressing receiver had 169 same-stream transport receive events, and the non-reading receiver had 112. The application-level blocked receiver read zero bytes. Consequently, these flow-control events **do not establish that the receiving application consumed the data**: the transport can receive and buffer bytes while the application remains blocked. The associated traces were 250,765 and 165,031 bytes respectively. Both clients reported the expected stall under a one-second threshold.

The test used fixture commit `8042480412558274f75c71fc7b20fc6dd5c76242`, the packaged fork snapshot `72990bfdeb4c84cb75ec1fded7f2f7ee39aa5d1b`, and the same 142-jar manifest as the HTTP/2 diagnostic. This is one synthetic run per condition; neither sentinel check establishes safety for all possible request metadata, credentials, trailers, errors, or traffic volumes. Request URLs can contain sensitive values. No live cloud logging was enabled.

The earlier synthetic `HTTP2Stream` logger observed application stream reads, but produced more output and still requires a carefully bounded and automatically reverted live procedure. Neither logging method alone links a Solr update to successful indexing or proves the cause of the earlier recovery.
