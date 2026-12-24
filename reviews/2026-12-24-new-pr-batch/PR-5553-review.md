# [PR 5553](https://github.com/apache/solr/pull/5553) · ZooKeeper test thread cleanup

Merged. Head `20887d0927b2a5b187193d7cb55fe84f8b1e378e`; base and merge base `30f11a4f158490f86ba6919b93aebf52a2909db6`.

**No actionable finding in the test-only change.** It removes a fixed three-second sleep from one teardown and gives the suite's leak detector a longer linger period for asynchronous ZooKeeper threads. This can reduce timing failures, but the class-wide timeout can also delay detection of genuine leaks; I did not reproduce the original failure or measure cleanup. Nine captured checks passed, including core cloud. No local build or tests ran and no upstream action was taken.
