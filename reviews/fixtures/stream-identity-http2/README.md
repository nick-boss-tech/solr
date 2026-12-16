# Synthetic HTTP/2 request identity probe

This loopback-only experiment extends the neighboring streaming-stall fixture. A Jetty client request listener generates an opaque random header for each outgoing request; the synthetic receiver reads the same header. The verdict additionally requires equality for the sole open stream when the stall is reported. Run the progressing and blocked cases in separate JVMs. No Solr server, cloud, organization data, request bodies or credentials are used.

This tests a possible propagation mechanism in a synthetic Jetty receiver. It does not test a real Solr forwarding path, link a production detector to a specific request, establish receiver indexing or durability, or implement the bounded diagnostics collector needed for a live cloud test. Request listeners can affect timing; these trials do not quantify that impact. The listener here is global to the test client and is not suitable for deployment as-is.

`run-fixture.sh` requires the checksum-pinned library directory and manifest from the prior isolated HTTP/2 fixture on iebdev22. It compiles the transferred source into a fresh private directory and runs both modes with 45-second process limits. Its output contains no token values.
