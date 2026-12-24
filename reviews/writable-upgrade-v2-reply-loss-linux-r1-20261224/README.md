# Response loss on two SolrCloud nodes

**Root validation failed after all 47 test executions passed.** [Source b0a2eee444fdd32212614b3f904b85d91bb86617](https://github.com/nick-boss-tech/solr/commit/b0a2eee444fdd32212614b3f904b85d91bb86617) · [Input commands, results and SHA-256 manifest](checksums.json)

Isolated Linux checkout with Java 21.0.13, two Gradle workers, one test JVM, no source fixes. Initial ref, parent, clean status and task graph passed. Test XML manifest entries give suite, executed count, skipped, failures, errors and file checksum. Full logs and fresh XML stayed private. Results include repeat executions of the same methods.

| Leg | Observed |
| --- | --- |
| Overseer, DEC24031 | Both upgrade reply tests and permission test passed. Logs showed Overseer enabled and the Overseer collection message handler. |
| Distributed, DEC24031 | Same three tests passed. Logs showed Overseer disabled and distributed command runner. |
| Regression, DEC24032 | All 41 passed across core action (10), cloud (20), cluster command (4), collection API (3), and permission (4). Logs showed Overseer enabled. No skipped tests in any of the three legs. |
| Core Java formatting and tidy | Passed, no resulting diff. |
| Root check excluding tests | Exit 1 at core validateSourcePatterns. The test helper UpgradeReplyProbe.java declares a parser with both var and a diamond operator. Use an explicit type and run the checks on the repaired head. |
| Remaining steps | Stopped at leg 8 as required. No negative mutation proof or final leg. |

The positive tests distinguish delivered success, withheld matching acceptance, a pre-dispatch disconnect, rejected duplicate, retained and explicitly deleted status, failed upgrade and a separate denial control. They check node ingress and dispatch logging, writer requests and application effects. These observations cannot establish all network attempts or literal executor starts. Two non-null results do not prove identical payloads. The data uses simulated older segment metadata. No genuine 9.x, large-load, failover, retention-expiry or replay-safety proof.
