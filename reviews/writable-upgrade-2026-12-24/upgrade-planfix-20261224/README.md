# Distinguish elected leaders from replica identities

Direct Linux run of [upgrade-topology-identity](https://github.com/nick-boss-tech/solr/commit/7e94bb5de4c1517c59fa75c847179f771ac1d603) on Java 21. This follows the [original failed run](https://github.com/nick-boss-tech/solr/blob/53b6d8da32befcbb7bc196c990e4cb4fc9762fbd/reviews/writable-upgrade-shard-plan-linux-r1-20261224/README.md). The precise original [map construction](https://github.com/nick-boss-tech/solr/blob/7503464ced6a8c92d0c876f5aab6889be2c6a60a/solr/core/src/java/org/apache/solr/cloud/api/collections/UpgradeCollectionIndexCmd.java#L337-L349) corrects the earlier source locator.

Seed `5406DEC1` previously exposed a collision when a test replica was literally named `leader`. Namespace the two keys separately and retain that case alongside a check with ordinary generated-style names. This is a real ambiguity in the map. We have no evidence that routine cluster creation assigns that name.

All 36 tests passed with zero skips, failures or errors. Five covered the shard plan, 18 the Cloud upgrade, ten the core action and three the collection API. The task graph, core Java formatting and final clean checkout checks passed. See [commands, UTC windows, return codes and SHA-256 hashes](checksums.json). XML tuples contain suite, tests, skipped, failures, errors and digest.

This proves the focused regression on this source head. It does not demonstrate a real old index conversion, workload overlap, or safe resubmission.
