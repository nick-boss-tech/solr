# HTTP/2 trace safety diagnostic

This synthetic-only loopback variant puts distinctive fake authorization and body sentinels into a request, enables only the exact Jetty `HTTP2ServerConnection` logger in a private fixture log, and confirms the receiver actually saw the sentinels. Inspect the complete bounded log for both sentinels and verify it contains the request path, session/stream identity, and repeated data-available events. A sentinel leak or missing data is a failure of the diagnostic; no live logging is authorized by that result alone. The fixture does not represent all possible live requests, trailers, authentication mechanisms, or log volume. All credentials and documents are synthetic.

Preparation and scenario commands match the HTTP/2 fixture in the adjacent directory; each mode writes a private `*-server-trace.log`. Do not publish that log without examining it. This fixture intentionally modifies no Solr source or runtime.
