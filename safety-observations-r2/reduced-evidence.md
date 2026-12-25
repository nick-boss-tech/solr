# Writable upgrade: corrected before-repair observations

The diagnostic run tested `8d177129d7e63112f28c38d485f7928db77ad464`, a test-only fixture correction on `fc7d8227cf7bdc09c052b3f01a8aa255a313bc9e`. It adds the indexed root field used by ordinary updates and corrects the title-array XPath from the [preceding run](../safety-observations-r1/reduced-evidence.md). It executed the five methods in the [gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/writable-upgrade-r6a-safety-observations-linux-r2-20261225.json) with JDK 21.0.13, seed `DEC25101`, one test JVM, two workers, normal security manager, an isolated clean checkout, and the host lock. The run started at 05:24:45 UTC and ended at 05:26:07 UTC on 2026-12-25. The command exited 1; fresh XML recorded five tests, four failures, zero errors, and zero skips. The tracked checkout was clean before and after.

| Probe | Observation |
| --- | --- |
| Exact-version control | Passed. The replacement was visible before and after upgrade with the recorded version. |
| NoOp chain | The replacement was visible before upgrade resumed. Afterward, one document with title `original` was visible, so the replacement was lost in this synthetic interleaving. |
| Version 0 | The replacement was visible before upgrade resumed. Afterward, one document with title `original` and a newly assigned positive version was visible. |
| Version 1 | The replacement was visible before upgrade resumed. Afterward, one document with title `original` and a newly assigned positive version was visible. |
| Version -1 | The document was absent immediately after deletion and before upgrade resumed. Afterward, one document with title `original` and a newly assigned positive version was visible. |

The special values were injected directly into a synthetic index; this run establishes behavior under the stated test conditions, not the prevalence or provenance of such values in real deployments. The NoOp chain is a supported alternative distribution processor, but this observation does not establish how often it is used with upgrades. These are before-repair results, not an acceptance gate.

Raw log, JUnit XML, and runner remain in restricted execution-host scratch. Their SHA-256 hashes are `206f28f925f7b83070eddfb154aaa2f6a2259139734cb80c65124b5de1181002`, `979f7cc4a0326d4f675ddfd3e560186379da8723420f3ccb54915e1c4df90a75`, and `d05984cb5bc8b2f0e5dc317b79cbe9f8d40c1ff9233cfbaa4bc975be50033b58`, respectively. No shared TEST, production, deployment, or upstream operation was performed.
