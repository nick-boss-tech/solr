# [PR 5542](https://github.com/apache/solr/pull/5542) · SocketProxy.close() releases pumps parked by pause()

**Close · Low severity test portability issue**

Releasing the parked pumps after closing the sockets addresses the leak. The new test can time out on hosts where Java selects IPv6 loopback.

[SocketProxyTest.java L37](https://github.com/apache/solr/blob/d57c9ea781dbe757f5f35a082617e430e8d6f841/solr/test-framework/src/test/org/apache/solr/util/SocketProxyTest.java#L37) · [SOLR-18772](https://issues.apache.org/jira/browse/SOLR-18772) · [Diff](evidence/PR-5542/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 2 files |
| Head | [`d57c9ea781dbe757f5f35a082617e430e8d6f841`](https://github.com/apache/solr/commit/d57c9ea781dbe757f5f35a082617e430e8d6f841) |
| GitHub base and verified merge base | `9f8635aa711fb8757bcf11a9311dd5cce3fe8052` |
| Upstream main inspected | `b72611dff06fa3de2b1b6b38016ff3fc511626ac` |

## Code assessment

In the original bridge, a pump that already read a byte blocks on its [pause latch](https://github.com/apache/solr/blob/d57c9ea781dbe757f5f35a082617e430e8d6f841/solr/test-framework/src/java/org/apache/solr/util/SocketProxy.java#L400-L411). Closing the sockets cannot wake that wait. Once removed from the connection list, the bridge is also unreachable through the proxy's resume loop. [Bridge.close](https://github.com/apache/solr/blob/d57c9ea781dbe757f5f35a082617e430e8d6f841/solr/test-framework/src/java/org/apache/solr/util/SocketProxy.java#L336-L344) now counts down both pump latches after socket closure. This matches the acceptor's existing release pattern. The scope is a normal close after a single pause. It does not establish behavior after repeated pauses or exceptional socket closure.

**Low · The listener and proxy destination can use different address families.** The [fixture](https://github.com/apache/solr/blob/d57c9ea781dbe757f5f35a082617e430e8d6f841/solr/test-framework/src/test/org/apache/solr/util/SocketProxyTest.java#L34-L41) binds the target to `InetAddress.getLoopbackAddress()`, then directs the proxy to `127.0.0.1`. Java [can select ::1](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/net/InetAddress.html#getLoopbackAddress()), including on [IPv6-preferring OpenJDK hosts](https://github.com/openjdk/jdk21u/blob/master/src/java.base/share/classes/java/net/Inet6AddressImpl.java#L107-L138). The [bridge connects](https://github.com/apache/solr/blob/d57c9ea781dbe757f5f35a082617e430e8d6f841/solr/test-framework/src/java/org/apache/solr/util/SocketProxy.java#L310-L317) before starting the pump. With a target bound only to ::1, the IPv4 connection misses that listener and the test can wait for a thread that never starts. The usual IPv4 configuration works. I found no project-wide forced IPv4 setting and did not reproduce this locally.

## Architecture, maintenance and reuse

Use a single address for the listener, client and URI, either consistently IPv4 or via a URI constructor that handles IPv6. A plain loopback target avoids the weight of a Solr node. The existing HttpJettySolrClientProxyTest checks transport through a proxy. This new test needs to observe a parked pump and its termination. PR 5543 demonstrates a concrete second user of this cleanup.

## Verification, CI and description

[The wait and join](https://github.com/apache/solr/blob/d57c9ea781dbe757f5f35a082617e430e8d6f841/solr/test-framework/src/test/org/apache/solr/util/SocketProxyTest.java#L39-L55) isolate the request pump and use bounded waits. The author reports a negative run on the original code and repeated positive runs on the fix. An IPv6-preferring host would distinguish the fixture issue from the latch fix. The code and description agree on the leak.

[GitHub checks](evidence/PR-5542/checks.txt) at capture showed 10 passes. [Workflow runs](evidence/PR-5542/workflow-runs.json) · [PR and reviews](evidence/PR-5542/metadata.json) · [Inline discussion](evidence/PR-5542/inline-comments.json) · [Snapshot](evidence/PR-5542/summary.txt)

## Disposition

**Proposed inline comment at [SocketProxyTest.java L37](https://github.com/apache/solr/blob/d57c9ea781dbe757f5f35a082617e430e8d6f841/solr/test-framework/src/test/org/apache/solr/util/SocketProxyTest.java#L37) · Unposted**

> Could the target URI use the same loopback address as the ServerSocket, since Java can bind the listener to `::1` while the proxy still connects to `127.0.0.1` and never starts the pump?

Source review only. No Solr compilation, formatting or tests ran on Windows. No source changes or upstream actions were made.
