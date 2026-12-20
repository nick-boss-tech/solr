# SolrJ read recovery and follow-up gates

20 December 2026. The [r18c worker report](https://github.com/nick-boss-tech/solr/blob/c0353aab6c40346a0f2d55c96768edea35352e9a/records/report/solrj-cloud-reads-proof-linux-r18c-20261220.json) arrived after the prior status check. I checked the [archive](https://github.com/nick-boss-tech/solr/tree/ea19c789c126c082c8b9d894c73802db0481cf0d/r18c) at `ea19c789c126c082c8b9d894c73802db0481cf0d`. All 71 non-self SHA-256 entries matched the Git blobs. The archive contains 14 logs, 56 XML copies and a summary. Several XML files are repeated across legs.

## What the read diagnostics show

The [fixture](https://github.com/nick-boss-tech/solr/blob/ff0b9d32d2d9d7681e6bc727aeed413f4dd2d143/solr/core/src/test/org/apache/solr/cloud/CloudReadRecoveryTest.java#L125-L181) sends an increment to Solr after warming the cache. It injects a higher state version hint and a state lookup failure. It allows the intervening read to succeed or to raise that specific 503. It checks the counter directly on the leader and requires recovery. It sets `sendToLeaders(false)`. Queue events are client observations.

| Side | First seed | Second seed | Leader counter | Intervening read | Read queue events | Recovery |
| --- | --- | --- | --- | --- | --- | --- |
| Apache diagnostic | [XML 5](https://github.com/nick-boss-tech/solr/blob/ea19c789c126c082c8b9d894c73802db0481cf0d/r18c/leg05-gate-18b-ctrl-TEST-org.apache.solr.cloud.CloudReadRecoveryTest.xml#L132-L136) | [XML 7](https://github.com/nick-boss-tech/solr/blob/ea19c789c126c082c8b9d894c73802db0481cf0d/r18c/leg07-gate-18b-ctrl-TEST-org.apache.solr.cloud.CloudReadRecoveryTest.xml#L135-L138) | 2 | Succeeded | 1 | Yes |
| Candidate diagnostic | [XML 6](https://github.com/nick-boss-tech/solr/blob/ea19c789c126c082c8b9d894c73802db0481cf0d/r18c/leg06-gate-18b-cand-TEST-org.apache.solr.cloud.CloudReadRecoveryTest.xml#L26-L30) | [XML 8](https://github.com/nick-boss-tech/solr/blob/ea19c789c126c082c8b9d894c73802db0481cf0d/r18c/leg08-gate-18b-cand-TEST-org.apache.solr.cloud.CloudReadRecoveryTest.xml#L29-L32) | 1 | Injected 503 | 0 | Yes |

Both HTTP and ZooKeeper show these values at seeds `AC04756118EE9E42` and `5EEDC0DE11111111`. Each side ran ten methods per seed. The two control failures per seed were the acknowledged-increment cases. The candidate passed all ten each time. The observed tradeoff matters because stale routing can itself be unsafe after a collection is replaced. A natural outage with unchanged and replaced collections remains unmeasured. These observations cannot settle a production fallback policy.

## Evidence limits

[Leg 9](https://github.com/nick-boss-tech/solr/blob/ea19c789c126c082c8b9d894c73802db0481cf0d/r18c/leg09.log#L51) and [leg 10](https://github.com/nick-boss-tech/solr/blob/ea19c789c126c082c8b9d894c73802db0481cf0d/r18c/leg10.log#L51) report the test tasks UP-TO-DATE. Their five-method XML files are byte-identical to the preflight copies. The two core alias suites did run. [Leg 13](https://github.com/nick-boss-tech/solr/blob/ea19c789c126c082c8b9d894c73802db0481cf0d/r18c/leg13.log#L9) also shows UP-TO-DATE for Spotless. The worker disclosed using solr-gradle.sh in place of the specified wrapper. The four read XML timestamps fall before the recorded claim time, so board and host timing need reconciliation. The [board snapshot](https://github.com/nick-boss-tech/solr/tree/c0353aab6c40346a0f2d55c96768edea35352e9a/records/receipt) has no canonical r18c receipt. This evidence supports scoped observations only. The [four-gate evidence review](solrj_four_gate_recovered_evidence_review_20261220.md) explains which older outputs survived.

## Execution plan

The following independent assignments use the existing diagnostic trees. Linux executes the gated commands. Interpretation, investigation design and any repairs stay separate. The assignment notes contain the worker reminders. New runs retain their own identities and receipts. None backfill older results or select a final submission head.

| Order | Scope | Board links |
| --- | --- | --- |
| 1 | Read recovery and fresh alias controls | [Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-01-reads-linux-r18d-20261220.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-01-reads-linux-r18d-20261220.json) |
| 2 | Cache and refresh assertions | [Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-02-cache-linux-r17c-20261220.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-02-cache-linux-r17c-20261220.json) |
| 3 | HTTP recreation, held writes and route changes | [Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-03-routes-linux-r17d-20261220.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-03-routes-linux-r17d-20261220.json) |
| 4 | Paired streaming suite at the prior failure seed | [Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-04-stream-linux-r17e-20261220.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-04-stream-linux-r17e-20261220.json) |
| 5 | Task management, ZooKeeper and formatting | [Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-05-compat-linux-r17f-20261220.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-05-compat-linux-r17f-20261220.json) |
| 6 | Jetty disconnect retries and delivery controls | [Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-06-transport-linux-r20b-20261220.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-06-transport-linux-r20b-20261220.json) |
| 7 | Replica, Cloud routing and idle delivery evidence | [Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-07-delivery-linux-r20c-20261220.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-07-delivery-linux-r20c-20261220.json) |
| 8 | One workload pair with automatic shutdown thread dumps | [Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-08-teardown-linux-r19b-20261220.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-08-teardown-linux-r19b-20261220.json) |

The [capture helper](solrj_gate_capture_20261220.py) records the executable, per-command exit, times and separate logs. It compares the selected module's outputs before and after each invocation, preserves fresh XML and OUTPUT files, and lists stale files and unmatched filters. A capture summary alone cannot confirm a pass. For the shutdown pair the helper attempts bounded thread dumps from its own Gradle test workers. The [selector trace](solrj_selector_stall_source_review_20261220.md) explains the diagnostic question. Sampling can perturb timings.

The follow-ups leave real provider outage ordering, default multi-replica exhaustion, single-shard and socket failures, iterator replay and real-peer protocol coverage open where fixtures are still needed. The existing draft-only head is unverified. No Linux execution or final proof is implied by this plan.

## Verified gate handoffs

All eight assignments were open and unclaimed at [board snapshot `9d9c891ae58eb0871cb9bb37f7f38f15c444d066`](https://github.com/nick-boss-tech/solr/tree/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records). The following blocks come from `board.py handoff`. Claim and receipt paths identify future records. The [capture file](https://github.com/nick-boss-tech/solr/blob/47122940fbd2f46ad1fa7bf679832f347c59a61f/reviews/solrj_gate_capture_20261220.py) is pinned in every assignment. The gate commands and source filters were checked against the fork. Linux execution and the first end-to-end use of the capture file remain pending.

### 1. Read recovery and fresh alias controls

[Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-01-reads-linux-r18d-20261220.json) · [Gate record](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-01-reads-linux-r18d-20261220.json)

```text
Gate handoff: solrj-01-reads-linux-r18d-20261220
  assignment: records/assignment/solrj-01-reads-linux-r18d-20261220.json
  gate record: records/gate/solrj-01-reads-linux-r18d-20261220.json
  claim path: records/claim/solrj-01-reads-linux-r18d-20261220.json
  source: nick-boss-tech/solr branch solrj-cloud-reads-candidate-cleanup
  head: ff0b9d32d2d9d7681e6bc727aeed413f4dd2d143
  base: 0afc1af2f9f6771cdd0c04c8e907b1b59558ed67
  receipt path: records/receipt/solrj-01-reads-linux-r18d-20261220-receipt.json
```

### 2. Cache and refresh assertions

[Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-02-cache-linux-r17c-20261220.json) · [Gate record](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-02-cache-linux-r17c-20261220.json)

```text
Gate handoff: solrj-02-cache-linux-r17c-20261220
  assignment: records/assignment/solrj-02-cache-linux-r17c-20261220.json
  gate record: records/gate/solrj-02-cache-linux-r17c-20261220.json
  claim path: records/claim/solrj-02-cache-linux-r17c-20261220.json
  source: nick-boss-tech/solr branch solrj-cloud-recovery-candidate-cleanup
  head: 54714b9e3914bf52c880d418086fab3059fa14e3
  base: b5a9fe15c13ec5cd8ac896da0c1b875d6be93251
  receipt path: records/receipt/solrj-02-cache-linux-r17c-20261220-receipt.json
```

### 3. HTTP recreation, held writes and route changes

[Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-03-routes-linux-r17d-20261220.json) · [Gate record](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-03-routes-linux-r17d-20261220.json)

```text
Gate handoff: solrj-03-routes-linux-r17d-20261220
  assignment: records/assignment/solrj-03-routes-linux-r17d-20261220.json
  gate record: records/gate/solrj-03-routes-linux-r17d-20261220.json
  claim path: records/claim/solrj-03-routes-linux-r17d-20261220.json
  source: nick-boss-tech/solr branch solrj-cloud-recovery-candidate-cleanup
  head: 54714b9e3914bf52c880d418086fab3059fa14e3
  base: b5a9fe15c13ec5cd8ac896da0c1b875d6be93251
  receipt path: records/receipt/solrj-03-routes-linux-r17d-20261220-receipt.json
```

### 4. Paired streaming suite at the prior failure seed

[Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-04-stream-linux-r17e-20261220.json) · [Gate record](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-04-stream-linux-r17e-20261220.json)

```text
Gate handoff: solrj-04-stream-linux-r17e-20261220
  assignment: records/assignment/solrj-04-stream-linux-r17e-20261220.json
  gate record: records/gate/solrj-04-stream-linux-r17e-20261220.json
  claim path: records/claim/solrj-04-stream-linux-r17e-20261220.json
  source: nick-boss-tech/solr branch solrj-cloud-recovery-candidate-cleanup
  head: 54714b9e3914bf52c880d418086fab3059fa14e3
  base: b5a9fe15c13ec5cd8ac896da0c1b875d6be93251
  receipt path: records/receipt/solrj-04-stream-linux-r17e-20261220-receipt.json
```

### 5. Task management, ZooKeeper and formatting

[Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-05-compat-linux-r17f-20261220.json) · [Gate record](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-05-compat-linux-r17f-20261220.json)

```text
Gate handoff: solrj-05-compat-linux-r17f-20261220
  assignment: records/assignment/solrj-05-compat-linux-r17f-20261220.json
  gate record: records/gate/solrj-05-compat-linux-r17f-20261220.json
  claim path: records/claim/solrj-05-compat-linux-r17f-20261220.json
  source: nick-boss-tech/solr branch solrj-cloud-recovery-candidate-cleanup
  head: 54714b9e3914bf52c880d418086fab3059fa14e3
  base: b5a9fe15c13ec5cd8ac896da0c1b875d6be93251
  receipt path: records/receipt/solrj-05-compat-linux-r17f-20261220-receipt.json
```

### 6. Jetty disconnect retries and delivery controls

[Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-06-transport-linux-r20b-20261220.json) · [Gate record](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-06-transport-linux-r20b-20261220.json)

```text
Gate handoff: solrj-06-transport-linux-r20b-20261220
  assignment: records/assignment/solrj-06-transport-linux-r20b-20261220.json
  gate record: records/gate/solrj-06-transport-linux-r20b-20261220.json
  claim path: records/claim/solrj-06-transport-linux-r20b-20261220.json
  source: nick-boss-tech/solr branch solrj-cloud-disconnect-candidate
  head: 931815fca8ab17bd3c7325aeee406b22dca3ed22
  base: 365fca4e8fc44ab5b336468fb3660e98bc21368e
  receipt path: records/receipt/solrj-06-transport-linux-r20b-20261220-receipt.json
```

### 7. Replica, Cloud routing and idle delivery evidence

[Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-07-delivery-linux-r20c-20261220.json) · [Gate record](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-07-delivery-linux-r20c-20261220.json)

```text
Gate handoff: solrj-07-delivery-linux-r20c-20261220
  assignment: records/assignment/solrj-07-delivery-linux-r20c-20261220.json
  gate record: records/gate/solrj-07-delivery-linux-r20c-20261220.json
  claim path: records/claim/solrj-07-delivery-linux-r20c-20261220.json
  source: nick-boss-tech/solr branch solrj-cloud-disconnect-candidate
  head: 931815fca8ab17bd3c7325aeee406b22dca3ed22
  base: 365fca4e8fc44ab5b336468fb3660e98bc21368e
  receipt path: records/receipt/solrj-07-delivery-linux-r20c-20261220-receipt.json
```

### 8. One workload pair with automatic shutdown thread dumps

[Assignment](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/assignment/solrj-08-teardown-linux-r19b-20261220.json) · [Gate record](https://github.com/nick-boss-tech/solr/blob/9d9c891ae58eb0871cb9bb37f7f38f15c444d066/records/gate/solrj-08-teardown-linux-r19b-20261220.json)

```text
Gate handoff: solrj-08-teardown-linux-r19b-20261220
  assignment: records/assignment/solrj-08-teardown-linux-r19b-20261220.json
  gate record: records/gate/solrj-08-teardown-linux-r19b-20261220.json
  claim path: records/claim/solrj-08-teardown-linux-r19b-20261220.json
  source: nick-boss-tech/solr branch solrj-cloud-performance-candidate
  head: 74219d05cb1baa943ea8245ace4c604a343068cb
  base: 19397f0dcb9f32bc575ec0f2cf1494a606a13fc7
  receipt path: records/receipt/solrj-08-teardown-linux-r19b-20261220-receipt.json
```
