# Observing a V2 index upgrade after loss of the acknowledgement

**Proposed experiment, pending Linux verification.** Compare the [candidate](https://github.com/nick-boss-tech/solr/commit/b0a2eee444fdd32212614b3f904b85d91bb86617) with the [adapter](https://github.com/nick-boss-tech/solr/commit/bd6448d4e9cd52d768c05270db124ed8cc92e5af). The [earlier design review](https://github.com/nick-boss-tech/solr/blob/1a6b03e2f2795947e8cce06bdf96ca24265c7fdf/reviews/writable-upgrade-2026-12-24/u1-proof-review.md) predates this patch.

Run [UpgradeCoreIndexCloudTest](https://github.com/nick-boss-tech/solr/blob/b0a2eee444fdd32212614b3f904b85d91bb86617/solr/core/src/test/org/apache/solr/handler/admin/UpgradeCoreIndexCloudTest.java) under both command runners. Use two live Jetty nodes in one synthetic test cluster. Save the target and a fresh async ID before making a generated request. A fresh direct client on the other node uses that ID. [UpgradeReplyProbe](https://github.com/nick-boss-tech/solr/blob/b0a2eee444fdd32212614b3f904b85d91bb86617/solr/core/src/test/org/apache/solr/handler/admin/UpgradeReplyProbe.java) checks actual ingress ports.

| Case | Expected observations |
| --- | --- |
| Delivered and lost | Same Jetty filter buffers the real HTTP 200 and verifies the successful JSON response and matching ID. Deliver the bytes or close the dedicated connection once before committing them. Require a transport error on loss. Each arm sees one incoming POST, one command dispatch and no collection V1 fallback. |
| Conflict | Send a deliberate second POST while the original is blocked. Require HTTP 400 for the duplicate ID and two arrivals with one command dispatch. |
| Missing | Check before sending, then close the connection after ingress but before dispatch. Both lookups give NOT_FOUND. The filter distinguishes zero arrivals from one. Neither case reaches command execution. |
| Failure | A read-only collection yields a lost acceptance followed by two FAILED reads and no upgrade children. Failure alone leaves effects uncertain. |
| Denial | The separate [RBAP test](https://github.com/nick-boss-tech/solr/blob/b0a2eee444fdd32212614b3f904b85d91bb86617/solr/core/src/test/org/apache/solr/security/JaxRsPredefinedPermissionTest.java) compares HTTP 403 and authorized NOT_FOUND on the same absent ID. It does not exercise authorization on an existing job. |

During the first upgrade pass, require RUNNING on either side of acknowledged increment, delete, overwrite and add operations. Require two COMPLETED observations with shard results, no implicit deletion, one explicit status deletion, then NOT_FOUND. Check both replicas directly for upgraded segments, document outcomes, matching versions and original merge policies. Removing a record does not reverse effects or authorize a repeat.

Count POSTs at servlet ingress, including rejected submissions. The dispatcher log immediately before command lookup is a proxy for top-level starts. The test separately requires a real pass and checks the shard submissions. Count one policy enable, asynchronous writer upgrade and disable per writer in leader-first order. Allow repeated validation rounds with equal positive counts. The tracking factory observes submissions before transport, not wire retries. Changes to dispatch logging or routing require rechecking the instrumentation.

Preserve separate logs, XML, seeds and execution mode for each gate leg. Treat skips, unmatched faults, missing counters and timeouts as incomplete proof. The fixture simulates old segment metadata with two NRT replicas. It makes no claim about real expiry, failover, takeover, transport attempts that never arrive, mixed versions, ordinary update deduplication or safe resubmission.
