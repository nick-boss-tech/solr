# Conditional inline comments for ZooKeeper status and auxiliary joins

These are proposed comments for Nick to review after the Linux results arrive. The past tense inside each draft assumes the observations listed below it. At [this board snapshot](https://github.com/nick-boss-tech/solr/tree/941d7483536204f59805275d026866181bf17566/records), all three diagnostic jobs lacked receipts. No staging or publication is authorized.

## [PR 5560](https://github.com/apache/solr/pull/5560) · ZooKeeper status on separate ports

Inline on [`solr/solrj-zookeeper/src/java/org/apache/solr/common/cloud/SolrZkClient.java` line 185](https://github.com/apache/solr/blob/d8f4c4318218516d622ff420f2ca758d0146ae83/solr/solrj-zookeeper/src/java/org/apache/solr/common/cloud/SolrZkClient.java#L185), RIGHT. [Review](PR-5560-review.md).

**Conditional draft. The results below are assumed.**

```markdown
🤖 *AI text below*

Disabling tracking here also changes where `ZookeeperStatus` sends `ruok`. In a test with separate plaintext and TLS ports, the base got `imok` on the advertised plaintext port. With this change, `SolrZkClient.getConfig()` was empty, so the handler sent plaintext `ruok` to the TLS port in `zkHost`. Both v1 and v2 reported red even though a TLS client could still read `/`.

Could we keep the reconnect fix and have status report the probe as unavailable when it can’t speak TLS to that port?
```

### Required comparison

- [zk-dual-port-base-linux-r1-20261226](https://github.com/nick-boss-tech/solr/blob/941d7483536204f59805275d026866181bf17566/records/gate/zk-dual-port-base-linux-r1-20261226.json) on `observe-zk-dual-port-base-r1` at `004522363321349776d0082f0573027d718d536b` requires `records/receipt/zk-dual-port-base-linux-r1-20261226-receipt.json`.
- [zk-dual-port-head-linux-r1-20261226](https://github.com/nick-boss-tech/solr/blob/941d7483536204f59805275d026866181bf17566/records/gate/zk-dual-port-head-linux-r1-20261226.json) on `observe-zk-dual-port-head-r1` at `d8f4c4318218516d622ff420f2ca758d0146ae83` requires `records/receipt/zk-dual-port-head-linux-r1-20261226-receipt.json`.

Use the same [dual-port fixture](https://github.com/nick-boss-tech/solr/tree/41040f2484bd5f09d4da577c967e997f65315230/reviews/2026-12-26-pr-batch/linux-probes) on both revisions. Require separate ports, the advertised plaintext address, a healthy plaintext leader, a live secure connection and a successful independent TLS read after the status calls on each side. Match the actual probe targets by port role. On base, require a populated cache and a successful plaintext status probe (`ok=true`), even if the port mismatch produces a warning. On head, require an empty cache, plaintext `ruok` targeting the TLS port, and `ok=false` with red returned by both handlers. An escaping I/O exception needs different wording. Keep the forced reset observations separate. This test exercises handlers directly and establishes neither a real outage nor a browser result.

## [PR 5562](https://github.com/apache/solr/pull/5562) · Segment layout in the convergence test

Inline on [`solr/core/src/test/org/apache/solr/search/join/auxindexjoin/TestAuxIndexJoin.java` line 515](https://github.com/apache/solr/blob/61b61cede24bcd9692d71a032554139d7f4ed375/solr/core/src/test/org/apache/solr/search/join/auxindexjoin/TestAuxIndexJoin.java#L515), RIGHT. [Review](PR-5562-review.md).

**Conditional draft. The results below are assumed.**

```markdown
🤖 *AI text below*

Could we set `.setMaxBufferedDocs(10)` on both writer configs here? `newIndexWriterConfig` can pick a small enough buffer to split either index, and the first `docIDRunEnd()` assertion assumes one segment on each side.

With merges disabled, splitting just the parents into 3 + 3 documents gave an initial run end of `1`. Splitting just the children into 2 + 1 gave `4`. Both failed the assertion expecting `6` before the first `matches()` call. With one segment per side the test passed, with run ends of `6` and then `4`.
```

### Required comparison

- [aux-join-segments-linux-r1-20261226](https://github.com/nick-boss-tech/solr/blob/941d7483536204f59805275d026866181bf17566/records/gate/aux-join-segments-linux-r1-20261226.json) on `observe-aux-join-segments-r1` at `61b61cede24bcd9692d71a032554139d7f4ed375` requires `records/receipt/aux-join-segments-linux-r1-20261226-receipt.json`.

Keep the original method’s result separate from the [controlled layouts](https://github.com/nick-boss-tech/solr/blob/41040f2484bd5f09d4da577c967e997f65315230/reviews/2026-12-26-pr-batch/linux-probes/join-layout.patch). Check leaf sizes, observed run ends and the failing assertion in each XML and log. Require parents [3, 3] with children [3] to give 1 and parents [6] with children [2, 1] to give 4 at the first assertion expecting 6. The control with parents [6] and children [3] must pass through exhaustion with ends 6 then 4. The two specific failures are evidence for the setup concern. They establish neither a naturally failing random seed nor incorrect production hits.

## Decision for each draft

Check each receipt against its commands, claim, exact commit, archived evidence and exclusions. If the observations differ, narrow the wording to supported facts or withdraw the draft. Treat incomplete controls, setup failures, stale evidence and unrelated errors as inconclusive. Recheck the live PR, discussion, pending reviews and changed lines. Skip resolved or duplicate findings and reassess any changed head. Return each decision and the evidence to Nick. Preserve the draft hold throughout.
