# Reconnect fixture: focused verification

The [focused gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/writable-upgrade-r6b-reconnect-focus-linux-r4-20261225.json) tested `ba76ea17645f1dbcf1dc14e8ba44454cca889233`, including the fully gated safety base `a090058c8f6e682e59923a0265acf518fef1d8ef`. JDK 21.0.13, the normal security manager, an isolated checkout and host lock were used. All times are UTC on 2026-12-25, every leg exited 0, and tracked status remained clean.

| Leg | Time | Result |
| --- | --- | --- |
| Core formatting | 16:23:42–16:24:37 | Passed |
| Stage stopped synthetic Cloud fixture | 16:24:49 | Passed digest and provenance checks |
| Historical reconnect test, Overseer mode | 16:25:07–16:27:18 | Two tests, zero failures, errors or skips |

Fresh XML records passes for `testDeferredCleanupWhileChildIsRunning` and `testRealCloudOverlap`. The former observes the running child, deferred cleanup, unknown child state and retained policies, and waits for child completion after release. The latter exercises control, paused, unpaused, lost-reply and lost-reply-with-restore-failure arms. Its unpaused arm recorded one joint overlap witness; the lost and lost-restore-failure arms recorded three and seven, respectively. Overseer thread markers were present and distributed-runner markers absent.

The formatting, staging and test logs have SHA-256 hashes `451346915505fdf9b225b65137f31f144bf4dfdd657450927c54bb094532150b`, `5cf8cdb62f1ff4dde1c913d29d64f72a627582527b76169d2bb99f6b6d5d211e`, and `f9b72f82e2b0971f6791326f45a21ec3c19730e83559c2cf954696d130ca5406`. Fresh JUnit XML has SHA-256 `2e62d27a7928ddcaff90fea5142de2deba8892d3ec4300c8f79f69d1b4bb73f5`. Raw artifacts remain in restricted execution-host scratch. This is not the full 6B gate: the second command mode, broader regressions, tidy and root check remain. No shared TEST, production, deployment or upstream operation was performed.
