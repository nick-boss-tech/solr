# Synthetic HTTP/2 trace: first attempt

The initial trace-safety probe used an isolated HTTP/2 client and server with the exact Jetty `HTTP2ServerConnection` logger at DEBUG. Both progressing and non-reading receiver cases reproduced the expected stall exception, and the receiver confirmed the fake authorization header in both cases and the fake body in the progressing case. Neither sentinel appeared in the private progressing trace. The trace checker nevertheless exited 1: the selected logger recorded the request stream but did not produce the required same-stream data-available events during that run. Therefore this logging selection cannot yet support the requested cloud correlation.

| Leg | Exit | Result |
| --- | --- | --- |
| Prepare | 0 | Packaged SolrJ checks and standalone compilation succeeded. |
| Progress | 0 | HTTP/2, receiver read 14 complete documents in the last 992 ms before a 1,126 ms stall; synthetic header and body observed. |
| Blocked | 0 | HTTP/2, zero application bytes read at 1,100 ms stall; synthetic header observed. |
| Trace inspection | 1 | A unique request stream was identified, but no matching `data available` events were logged. |

The log inspection was bounded and reported only counts. Absence of fake sentinels is a synthetic observation, not proof that all authentication mechanisms, trailers, request URIs or log paths are safe. The fixture is pinned at code-review commit `0ee4c9f093b8de990cec4013643686d69e8f0099`; package source snapshot is `72990bfdeb4c84cb75ec1fded7f2f7ee39aa5d1b`. Its dependency manifest matched the earlier HTTP/2 fixture's 142-jar manifest. No live cloud logging was enabled and no live cloud data was used.

Jetty's `HTTP2Stream` class has separate per-stream data-reading diagnostics. A successor synthetic experiment can evaluate that exact logger, but must repeat sentinel and volume checks before considering any cloud use.
