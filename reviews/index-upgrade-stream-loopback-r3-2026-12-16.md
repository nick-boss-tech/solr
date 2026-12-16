# Loopback streaming fixture: protocol mismatch

The third isolated Linux attempt exposed the first asynchronous client error. Both modes accepted six updates locally, then recorded six asynchronous failures and zero receiver streams. The first error was `frame_size_error/invalid_frame_length` from the Jetty HTTP/2 parser: the client attempted HTTP/2 against the fixture's JDK HTTP/1.1 receiver. This explains why the earlier attempt did not reach the test, without establishing anything about stall behavior.

Both mode processes exited 1, inconclusive. Preparation succeeded with the two SolrJ jar checks and checksums for copied dependencies. A successor can configure the client for HTTP/1.1, which tests the shared streaming queue and detector but does not reproduce HTTP/2 wire behavior. Source: code-review commit `c948b6e90570520032d759b16629018108669d54`; packaged source snapshot `72990bfdeb4c84cb75ec1fded7f2f7ee39aa5d1b`. No Solr server or live collection was contacted.
