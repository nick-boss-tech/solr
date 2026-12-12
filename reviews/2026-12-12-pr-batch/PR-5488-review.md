# Review: PR 5488 local refused-port fixture

Reviewed 2026-12-12. **No new actionable finding.** The port reuse race is real but has already been [raised by a reviewer](https://github.com/apache/solr/pull/5488#discussion_r4890512355); its practical frequency is unknown. [PR](https://github.com/apache/solr/pull/5488), open, not draft. Head `bb58a3fdbdf0da55c72e24f028c3a00065a24400`; base and merge base `83cce6688542a23d2a29a2d5bce0e5208108df32`.

## Correctness and tradeoffs

The [changed tests](https://github.com/apache/solr/blob/bb58a3fdbdf0da55c72e24f028c3a00065a24400/solr/core/src/test/org/apache/solr/cli/AssertToolTest.java#L121-L166) reserve an ephemeral socket, close it and invoke the tool against localhost. The expected outcomes match the production paths: a connection failure makes the started assertion fail and the not-started assertion succeed. The test subclass [inherits the tests for the picocli invocation](https://github.com/apache/solr/blob/bb58a3fdbdf0da55c72e24f028c3a00065a24400/solr/core/src/test/org/apache/solr/cli/AssertToolPicocliTest.java). This removes dependency on Google and eliminates a credible route to long waits.

Because the socket is closed before the client connects, another process can bind the port; a service there could make the outcome differ or hang. This is not guaranteed, its likelihood was not measured, and the review thread already asks about it. Holding a listening socket without serving HTTP would change the test's failure mode and can cause a timeout; any alternative should preserve predictable short response and exercise the intended assertions.

The old internet address could also exercise a reachable non-Solr HTTP server, whereas this fixture primarily exercises connection refusal. That old coverage depended on external network behavior and was not deterministic. A controlled local non-Solr server could add distinct coverage if maintainers value that contract, but its absence alone does not establish a production defect or block the change. No new production API or reusable fixture is introduced.

## Verification and disposition

At collection, the Gradle check, listed Solr core test jobs, changelog validation and SonarCloud checks reported success. Their detailed logs and per-test execution were not independently checked. This review ran no tests, compilation or formatting. The existing thread raises the race; do not duplicate it. No upstream review or comment was posted.
