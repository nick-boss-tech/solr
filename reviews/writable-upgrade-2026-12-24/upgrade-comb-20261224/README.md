# First integrated candidate

[Source](https://github.com/nick-boss-tech/solr/commit/3c565eb4baca0c1637a223d6d6d41a029cfde112) · [Linux command and digest manifest](checksums.json) · [Topology repair](../upgrade-planfix-20261224/README.md)

Root validation failed. The isolated positive test runs recorded 59 passes with no skips. Counts include repeated methods. No package was built at this revision.

* The checksum-pinned 9.11.0 slim producer wrote three documents in two commits, deleted one and stopped. The consumer loaded two segments with Lucene version and minimum version 9.12.3, with two live documents and one deletion. The rewrite replaced both IDs with one new Lucene 10.6.1 segment holding two live documents. The fixture asserts the payloads, deleted ID absence and a second call returning NO_UPGRADE_NEEDED. This was a standalone core.
* Seed DEC24031 ran this conversion and four focused methods with Overseer enabled, then the same four focused methods with it disabled. Logs independently show the Overseer collection message handler and distributed command runner respectively. Seed DEC24032 passed 47 executions over six classes.
* Seed DEC24041 passed three overlap methods. The deliberately paused rewrite allowed a complete acknowledged write. In the unpaused case the batch lasted 3,363,561 ns and the write interval was 2,556,699 to 11,224,677 ns relative to batch start. The result was NOT_PROVEN. These tests use simulated segment eligibility.
* Core Java formatting, tidy and clean checks passed. Root check excluding tests stopped at validateSourcePatterns on missing assumeWorkingMockito in UpgradeCollectionIndexPlanTest and a static class logger in RealOldIndexUpgradeTest. Repair both on a new head.
* The separate negative checkout injected one duplicate after the lost acknowledgement. The mutation requires an HTTP 400 and then failed at UpgradeReplyProbe.assertTraffic with one POST expected and two observed. This is the expected negative control. The positive checkout stayed clean.

A counted HTTP attempt and log dispatch do not establish exactly-once execution. No deployed cluster, failover, expired result, automatic retry or large workload was exercised.
