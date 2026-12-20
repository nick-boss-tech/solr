# Cloud write recovery and compatibility checks

19 December 2026, Eastern time · AI-assisted engineering handoff

**Keep the Cloud change under verification.** The [repaired candidate](https://github.com/nick-boss-tech/solr/commit/54714b9e3914bf52c880d418086fab3059fa14e3) preserves r17 production code. The [route test](https://github.com/nick-boss-tech/solr/blob/54714b9e3914bf52c880d418086fab3059fa14e3/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java#L338-L361) now uses the scoped collection's name. This keeps try-with-resources cleanup, including suppression of a cleanup failure after a test failure. No compiler diagnostics were disabled. All changes are on the fork. No upstream proposal was changed.

## Evidence behind the repair

The [r17 core log](https://github.com/nick-boss-tech/solr/blob/589e919da280739e432e56591302d1d56cc97044/r17r18-20261219/r17/leg4-cand-core.log#L34-L37) and [r18 candidate log](https://github.com/nick-boss-tech/solr/blob/589e919da280739e432e56591302d1d56cc97044/r17r18-20261219/r18/leg2-cand-read.log#L52) report the same warning about an unused resource in CloudRoutedUpdateRetryTest. The build treats warnings as errors. Both r17 trees and the r18 candidate received the same replacement blob `1208d32d3b789c7374af0f6485b6df150186d2c9`. The repaired r17 pair differs only in CloudSolrClient.java. The repaired r18 candidate adds only the original read test to the repaired r17 tree. The r18 Apache control needed no change.

The control recorded **two sends, two stored increments, a successful intervening query with one send, and recovery** for both HTTP and ZooKeeper at [seed one](https://github.com/nick-boss-tech/solr/blob/589e919da280739e432e56591302d1d56cc97044/r17r18-20261219/r18/leg1-ctrl-read.log#L1070-L1266) and [seed two](https://github.com/nick-boss-tech/solr/blob/589e919da280739e432e56591302d1d56cc97044/r17r18-20261219/r18/leg3-ctrl-read2.log#L1108-L1236). The client used a real increment with a synthetic state hint and a failed lookup. The candidate's mixed read result is unknown. Its [corrected five-method search and alias rerun](https://github.com/nick-boss-tech/solr/blob/13c5b3fd440213b4a984d9f258ca0890e470fad3/r18-rerun/TEST-org.apache.solr.client.solrj.impl.CloudHttp2SolrClientTest.xml#L2-L8) passed all five on the old read head.

The [original records](https://github.com/nick-boss-tech/solr/tree/03bf9d0063c1f4013aa71161e85a1f6d9130e9e7/records/report) describe a different wrapper and have no canonical receipts at the snapshot below. All 20 payload entries in the [archive manifest](https://github.com/nick-boss-tech/solr/blob/589e919da280739e432e56591302d1d56cc97044/r17r18-20261219/manifest.txt) verified by SHA-256. Its own empty-file digest was excluded. The [r16 worker](https://github.com/nick-boss-tech/solr/blob/4b3d539556661f292c4a5bd1fdcbc8b79224d6fd/records/heartbeat/solrj-cloud-integrated-streaming-linux-r16-20261219.json) signalled completion, with [a nonzero streaming exit](https://github.com/nick-boss-tech/solr/blob/03bf9d0063c1f4013aa71161e85a1f6d9130e9e7/records/heartbeat/solrj-cloud-integrated-streaming-linux-r16-20261219.json). Check the eventual logs before attributing that failure. The r17 stream command exited zero in the [summary](https://github.com/nick-boss-tech/solr/blob/589e919da280739e432e56591302d1d56cc97044/r17r18-20261219/summary2.txt).

## Integration choices

I simulated each merge separately against `54714b9e3914bf52c880d418086fab3059fa14e3` with `git merge-tree --write-tree`. A clean textual merge does not establish runtime compatibility. The following upstream heads were open when checked.

| Upstream and head | Result and action |
| --- | --- |
| [PR 4829](https://github.com/apache/solr/pull/4829), Chan Chan, draft [84ebe75e48](https://github.com/apache/solr/commit/84ebe75e482516bfda9ef4a39fa09340e79086fe) | Conflicts in CloudSolrClient and CloudSolrClientCacheTest. Respect [earlier coordination](https://github.com/apache/solr/pull/4829#issuecomment-5920255594). Keep transport classification with the HTTP client. Keep the Cloud guard around the whole batch. |
| [PR 5484](https://github.com/apache/solr/pull/5484), [6885e7142f](https://github.com/apache/solr/commit/6885e7142f4d086bbae1fe12ba16a55024e5e72f) | Conflicts in the same two files. Separate a time-expired route from a known replacement or a newer server hint. Decide fallback after the mixed and recreation traces are available. |
| [PR 5519](https://github.com/apache/solr/pull/5519), [3cbd5781f6](https://github.com/apache/solr/commit/3cbd5781f6806f961a9ae212b2c9b65621ec702c) | Clean. Leave the upstream count tolerance with its author. A count of cache fetches does not measure write effects or throughput. |
| [PR 5542](https://github.com/apache/solr/pull/5542), [d57c9ea781](https://github.com/apache/solr/commit/d57c9ea781dbe757f5f35a082617e430e8d6f841) | Clean. Until the proxy shutdown fix lands, the diagnostic explicitly releases paused pumps. No test-framework patch was imported. |
| [PR 5543](https://github.com/apache/solr/pull/5543), isaric, [0128545ee4](https://github.com/apache/solr/commit/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab) | Clean. Both r20 branches preserve the contributor's commit and [original test](https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/LBJettySolrClientDroppedConnectionTest.java) unchanged. They include the same intervening [schema-only upstream change](https://github.com/apache/solr/compare/9bc9b0b167a336a5090169ea623ef63502762c6c...9f8635aa711fb8757bcf11a9311dd5cce3fe8052). The r20 branches are for comparison only. |

### What a future combined change must preserve

- **Classification and replay.** In the [transport proposal](https://github.com/apache/solr/blob/84ebe75e482516bfda9ef4a39fa09340e79086fe/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L710-L752), a request classified as unsent can be retried. A nested failure can describe just one endpoint. Keep [all-route accounting](https://github.com/nick-boss-tech/solr/blob/54714b9e3914bf52c880d418086fab3059fa14e3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L253-L319) ahead of the generic retry decision, and [isolate refresh after success](https://github.com/nick-boss-tech/solr/blob/54714b9e3914bf52c880d418086fab3059fa14e3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L785-L811). Even outside Git's conflict markers the combined source would call a removed `wasCommError(error)` helper. Route that check through the actual transport and retain negative and positive controls for refused connections, applied increments, failed later routes and rejected refresh tasks. Repeat the same tests against the integrated code before pruning any overlap.
- **Shared state.** The [fallback proposal](https://github.com/apache/solr/blob/6885e7142f4d086bbae1fe12ba16a55024e5e72f/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1132-L1162) can return the old snapshot after a failed lookup. Its construction of a replacement entry also uses the former constructor. Preserve the source reference, replacement detection, expiry deadline and retry backoff in the [new cache](https://github.com/nick-boss-tech/solr/blob/54714b9e3914bf52c880d418086fab3059fa14e3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1320-L1358). A failed conditional replace can signal concurrent invalidation. Recheck current state before returning a captured snapshot. Any read fallback should separately exercise unchanged, removed and recreated collections during a real outage. It must never authorize replaying an acknowledged update.
- **Delivery ambiguity.** [PR 5098](https://github.com/apache/solr/pull/5098#issuecomment-7776975230) left a randomized-routing coverage gap. The [follow-up](https://github.com/apache/solr/pull/5543) reports different rates under different loads. A client commit callback does not prove server application. The forced drop tests reach the decision deterministically. The plain add can show presence by real-time get, while a direct increment counter detects repeated effects. Keep the original recovery test, the query control and the known failing add separate.

## Linux run order and acceptance

[Board snapshot](https://github.com/nick-boss-tech/solr/tree/4b3d539556661f292c4a5bd1fdcbc8b79224d6fd/records) `4b3d539556661f292c4a5bd1fdcbc8b79224d6fd`. All four were open without claims at this snapshot. Recheck the live board before claiming. Use the exact commands and evidence requirements in the linked gate files. Serialize runs on each host.

| Round | Assignment and commands | Control branch and head | Candidate branch and head |
| --- | --- | --- | --- |
| r17b | [Assignment](https://github.com/nick-boss-tech/solr/blob/4b3d539556661f292c4a5bd1fdcbc8b79224d6fd/records/assignment/solrj-cloud-recovery-linux-r17b-20261219.json) · [14 commands](https://github.com/nick-boss-tech/solr/blob/4b3d539556661f292c4a5bd1fdcbc8b79224d6fd/records/gate/solrj-cloud-recovery-linux-r17b-20261219.json) | [solrj-cloud-recovery-control-cleanup](https://github.com/nick-boss-tech/solr/commit/b5a9fe15c13ec5cd8ac896da0c1b875d6be93251) `b5a9fe15c13ec5cd8ac896da0c1b875d6be93251` | [solrj-cloud-recovery-candidate-cleanup](https://github.com/nick-boss-tech/solr/commit/54714b9e3914bf52c880d418086fab3059fa14e3) `54714b9e3914bf52c880d418086fab3059fa14e3` |
| r18b | [Assignment](https://github.com/nick-boss-tech/solr/blob/4b3d539556661f292c4a5bd1fdcbc8b79224d6fd/records/assignment/solrj-cloud-reads-linux-r18b-20261219.json) · [14 commands](https://github.com/nick-boss-tech/solr/blob/4b3d539556661f292c4a5bd1fdcbc8b79224d6fd/records/gate/solrj-cloud-reads-linux-r18b-20261219.json) | [solrj-cloud-reads-control-r18](https://github.com/nick-boss-tech/solr/commit/0afc1af2f9f6771cdd0c04c8e907b1b59558ed67) `0afc1af2f9f6771cdd0c04c8e907b1b59558ed67` | [solrj-cloud-reads-candidate-cleanup](https://github.com/nick-boss-tech/solr/commit/ff0b9d32d2d9d7681e6bc727aeed413f4dd2d143) `ff0b9d32d2d9d7681e6bc727aeed413f4dd2d143` |
| r19 | [Assignment](https://github.com/nick-boss-tech/solr/blob/4b3d539556661f292c4a5bd1fdcbc8b79224d6fd/records/assignment/solrj-cloud-performance-linux-r19-20261219.json) · [11 commands](https://github.com/nick-boss-tech/solr/blob/4b3d539556661f292c4a5bd1fdcbc8b79224d6fd/records/gate/solrj-cloud-performance-linux-r19-20261219.json) | [solrj-cloud-performance-control](https://github.com/nick-boss-tech/solr/commit/19397f0dcb9f32bc575ec0f2cf1494a606a13fc7) `19397f0dcb9f32bc575ec0f2cf1494a606a13fc7` | [solrj-cloud-performance-candidate](https://github.com/nick-boss-tech/solr/commit/74219d05cb1baa943ea8245ace4c604a343068cb) `74219d05cb1baa943ea8245ace4c604a343068cb` |
| r20 | [Assignment](https://github.com/nick-boss-tech/solr/blob/4b3d539556661f292c4a5bd1fdcbc8b79224d6fd/records/assignment/solrj-cloud-disconnect-linux-r20-20261219.json) · [26 commands](https://github.com/nick-boss-tech/solr/blob/4b3d539556661f292c4a5bd1fdcbc8b79224d6fd/records/gate/solrj-cloud-disconnect-linux-r20-20261219.json) | [solrj-cloud-disconnect-control](https://github.com/nick-boss-tech/solr/commit/365fca4e8fc44ab5b336468fb3660e98bc21368e) `365fca4e8fc44ab5b336468fb3660e98bc21368e` | [solrj-cloud-disconnect-candidate](https://github.com/nick-boss-tech/solr/commit/931815fca8ab17bd3c7325aeee406b22dca3ed22) `931815fca8ab17bd3c7325aeee406b22dca3ed22` |

1. **r17b** repeats r17 on repaired test sources. Require actual core execution, named control failures, both seeds, HTTP destinations, interruption effects, forced TLS, ZooKeeper, streaming and formatting. Keep streaming evidence separate from the retry verdict.
2. **r18b** repeats the paired read gate. Compare the [mixed traces](https://github.com/nick-boss-tech/solr/blob/ff0b9d32d2d9d7681e6bc727aeed413f4dd2d143/solr/core/src/test/org/apache/solr/cloud/CloudReadRecoveryTest.java#L136-L182) for each seed and provider. The test deliberately allows an injected 503 before any query dispatch. Report lost read availability even if every candidate test passes.
3. **r19** runs [the same workload](https://github.com/nick-boss-tech/solr/blob/74219d05cb1baa943ea8245ace4c604a343068cb/solr/core/src/test/org/apache/solr/cloud/CloudClientWorkloadTest.java) in three pairs in alternating order. Both providers use 1, 8, 32 and 64 callers. Each worker has a distinct counter per shard. Check stored effects outside the timed windows. Separate steady reads, single-shard writes, sequential and parallel two-shard writes and mixed traffic from expiry, injected lookup failures, restoration and recreation. Report the paired ratios and spread. A repeatable drop above 5% in throughput or increase above 10% in p99 is a provisional investigation threshold. The short closed-loop windows, embedded nodes and process-wide resource counters limit generalization. Excess client sends are a diagnostic signal. They cannot determine the number of retries by themselves.
4. **r20** runs the original query and opt-in add independently. Inspect [forced and randomized Cloud cuts](https://github.com/nick-boss-tech/solr/blob/931815fca8ab17bd3c7325aeee406b22dca3ed22/solr/core/src/test/org/apache/solr/cloud/RecoveryRoutingObservationTest.java) with direct leader reads, [replica controls](https://github.com/nick-boss-tech/solr/blob/931815fca8ab17bd3c7325aeee406b22dca3ed22/solr/core/src/test/org/apache/solr/cloud/ReplicaFailoverSafetyTest.java#L90-L235) and [idle and loaded sampling](https://github.com/nick-boss-tech/solr/blob/931815fca8ab17bd3c7325aeee406b22dca3ed22/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/HttpJettyDeliveryObservationTest.java). Each condition calls for 200 immediate, 200 delayed and 30 uncut targets on each tree. Keep setup refusals separate. The loaded case uses four background readers. A skipped add, an unexercised random endpoint or a target never started supplies no proof for that outcome.

The local checks covered source and merge inspection, Java formatting of the new and edited tests, diff whitespace, matching blobs, fork refs and board readback. Linux must compile and execute these trees. Keep repository verification, guard-removal mutation and independent human review on the eventual final head. No diagnostic head is proposed for upstream submission.

## Board handoffs

```text
Gate handoff: solrj-cloud-recovery-linux-r17b-20261219
  assignment: records/assignment/solrj-cloud-recovery-linux-r17b-20261219.json
  gate record: records/gate/solrj-cloud-recovery-linux-r17b-20261219.json
  claim path: records/claim/solrj-cloud-recovery-linux-r17b-20261219.json
  source: nick-boss-tech/solr branch solrj-cloud-recovery-candidate-cleanup
  head: 54714b9e3914bf52c880d418086fab3059fa14e3
  base: b5a9fe15c13ec5cd8ac896da0c1b875d6be93251
  receipt path: records/receipt/solrj-cloud-recovery-linux-r17b-20261219-receipt.json
```

```text
Gate handoff: solrj-cloud-reads-linux-r18b-20261219
  assignment: records/assignment/solrj-cloud-reads-linux-r18b-20261219.json
  gate record: records/gate/solrj-cloud-reads-linux-r18b-20261219.json
  claim path: records/claim/solrj-cloud-reads-linux-r18b-20261219.json
  source: nick-boss-tech/solr branch solrj-cloud-reads-candidate-cleanup
  head: ff0b9d32d2d9d7681e6bc727aeed413f4dd2d143
  base: 0afc1af2f9f6771cdd0c04c8e907b1b59558ed67
  receipt path: records/receipt/solrj-cloud-reads-linux-r18b-20261219-receipt.json
```

```text
Gate handoff: solrj-cloud-performance-linux-r19-20261219
  assignment: records/assignment/solrj-cloud-performance-linux-r19-20261219.json
  gate record: records/gate/solrj-cloud-performance-linux-r19-20261219.json
  claim path: records/claim/solrj-cloud-performance-linux-r19-20261219.json
  source: nick-boss-tech/solr branch solrj-cloud-performance-candidate
  head: 74219d05cb1baa943ea8245ace4c604a343068cb
  base: 19397f0dcb9f32bc575ec0f2cf1494a606a13fc7
  receipt path: records/receipt/solrj-cloud-performance-linux-r19-20261219-receipt.json
```

```text
Gate handoff: solrj-cloud-disconnect-linux-r20-20261219
  assignment: records/assignment/solrj-cloud-disconnect-linux-r20-20261219.json
  gate record: records/gate/solrj-cloud-disconnect-linux-r20-20261219.json
  claim path: records/claim/solrj-cloud-disconnect-linux-r20-20261219.json
  source: nick-boss-tech/solr branch solrj-cloud-disconnect-candidate
  head: 931815fca8ab17bd3c7325aeee406b22dca3ed22
  base: 365fca4e8fc44ab5b336468fb3660e98bc21368e
  receipt path: records/receipt/solrj-cloud-disconnect-linux-r20-20261219-receipt.json
```
