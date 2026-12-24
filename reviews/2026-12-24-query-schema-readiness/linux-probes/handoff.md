# Linux handoff for the query and schema comparisons

[Board snapshot `51df66267cff08b3c3ca3eb716baf2c8159bf639`](https://github.com/nick-boss-tech/solr/tree/51df66267cff08b3c3ca3eb716baf2c8159bf639) · [Probe instructions and expected observations](https://github.com/nick-boss-tech/solr/blob/a982a852c56124dc09bfaad331299790eb19eec4/reviews/2026-12-24-query-schema-readiness/linux-probes/README.md)

All four jobs were open and unclaimed at this snapshot. The assignments and gates were read back and matched. The census also reported two unrelated historical PeerSync claims without assignments. Neither belongs to this work. Use the live board to check the current claim state before execution.

The source heads are the upstream commits themselves, preserved on separate fork branches. The gate commands add only the specified test in a disposable checkout. Both pairs use the same pinned [test archive](https://github.com/nick-boss-tech/solr/tree/a982a852c56124dc09bfaad331299790eb19eec4/reviews/2026-12-24-query-schema-readiness/linux-probes) at `a982a852c56124dc09bfaad331299790eb19eec4`. Keep the seed, JDK and probe blob identical within a pair. Each job needs its own claim and exact-head receipt. Please compare the actual response rows once both receipts exist. A passing process exit alone does not settle either finding.

## PR 5512 · Base

[Assignment](https://github.com/nick-boss-tech/solr/blob/51df66267cff08b3c3ca3eb716baf2c8159bf639/records/assignment/cloud-mlt-deadline-base-linux-r1-20261224.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/51df66267cff08b3c3ca3eb716baf2c8159bf639/records/gate/cloud-mlt-deadline-base-linux-r1-20261224.json) · [Source](https://github.com/nick-boss-tech/solr/tree/6ed5127fea4e89e26bfe9739c031607fe0587379) · [Test](https://github.com/nick-boss-tech/solr/blob/a982a852c56124dc09bfaad331299790eb19eec4/reviews/2026-12-24-query-schema-readiness/linux-probes/CloudMltDeadlineProbeTest.java)

```text
Gate handoff: cloud-mlt-deadline-base-linux-r1-20261224
  assignment: records/assignment/cloud-mlt-deadline-base-linux-r1-20261224.json
  gate record: records/gate/cloud-mlt-deadline-base-linux-r1-20261224.json
  claim path: records/claim/cloud-mlt-deadline-base-linux-r1-20261224.json
  source: nick-boss-tech/solr branch observe-cloud-mlt-deadline-base-r1
  head: 6ed5127fea4e89e26bfe9739c031607fe0587379
  base: 6ed5127fea4e89e26bfe9739c031607fe0587379
  receipt path: records/receipt/cloud-mlt-deadline-base-linux-r1-20261224-receipt.json
```

## PR 5512 · PR head

[Assignment](https://github.com/nick-boss-tech/solr/blob/51df66267cff08b3c3ca3eb716baf2c8159bf639/records/assignment/cloud-mlt-deadline-head-linux-r1-20261224.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/51df66267cff08b3c3ca3eb716baf2c8159bf639/records/gate/cloud-mlt-deadline-head-linux-r1-20261224.json) · [Source](https://github.com/nick-boss-tech/solr/tree/39c4b97293ef378a1fce7a4678e4724b4d65aed1) · [Test](https://github.com/nick-boss-tech/solr/blob/a982a852c56124dc09bfaad331299790eb19eec4/reviews/2026-12-24-query-schema-readiness/linux-probes/CloudMltDeadlineProbeTest.java)

```text
Gate handoff: cloud-mlt-deadline-head-linux-r1-20261224
  assignment: records/assignment/cloud-mlt-deadline-head-linux-r1-20261224.json
  gate record: records/gate/cloud-mlt-deadline-head-linux-r1-20261224.json
  claim path: records/claim/cloud-mlt-deadline-head-linux-r1-20261224.json
  source: nick-boss-tech/solr branch observe-cloud-mlt-deadline-head-r1
  head: 39c4b97293ef378a1fce7a4678e4724b4d65aed1
  base: 6ed5127fea4e89e26bfe9739c031607fe0587379
  receipt path: records/receipt/cloud-mlt-deadline-head-linux-r1-20261224-receipt.json
```

## PR 5556 · Base

[Assignment](https://github.com/nick-boss-tech/solr/blob/51df66267cff08b3c3ca3eb716baf2c8159bf639/records/assignment/schema-boolean-read-base-linux-r1-20261224.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/51df66267cff08b3c3ca3eb716baf2c8159bf639/records/gate/schema-boolean-read-base-linux-r1-20261224.json) · [Source](https://github.com/nick-boss-tech/solr/tree/5a100263a18ad28d825403f3a898b37b928d1469) · [Test](https://github.com/nick-boss-tech/solr/blob/a982a852c56124dc09bfaad331299790eb19eec4/reviews/2026-12-24-query-schema-readiness/linux-probes/SchemaBooleanProbeTest.java)

```text
Gate handoff: schema-boolean-read-base-linux-r1-20261224
  assignment: records/assignment/schema-boolean-read-base-linux-r1-20261224.json
  gate record: records/gate/schema-boolean-read-base-linux-r1-20261224.json
  claim path: records/claim/schema-boolean-read-base-linux-r1-20261224.json
  source: nick-boss-tech/solr branch observe-schema-boolean-read-base-r1
  head: 5a100263a18ad28d825403f3a898b37b928d1469
  base: 5a100263a18ad28d825403f3a898b37b928d1469
  receipt path: records/receipt/schema-boolean-read-base-linux-r1-20261224-receipt.json
```

## PR 5556 · PR head

[Assignment](https://github.com/nick-boss-tech/solr/blob/51df66267cff08b3c3ca3eb716baf2c8159bf639/records/assignment/schema-boolean-read-head-linux-r1-20261224.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/51df66267cff08b3c3ca3eb716baf2c8159bf639/records/gate/schema-boolean-read-head-linux-r1-20261224.json) · [Source](https://github.com/nick-boss-tech/solr/tree/f818000d01314a8cbcce194ecc294a8f4a8f6ede) · [Test](https://github.com/nick-boss-tech/solr/blob/a982a852c56124dc09bfaad331299790eb19eec4/reviews/2026-12-24-query-schema-readiness/linux-probes/SchemaBooleanProbeTest.java)

```text
Gate handoff: schema-boolean-read-head-linux-r1-20261224
  assignment: records/assignment/schema-boolean-read-head-linux-r1-20261224.json
  gate record: records/gate/schema-boolean-read-head-linux-r1-20261224.json
  claim path: records/claim/schema-boolean-read-head-linux-r1-20261224.json
  source: nick-boss-tech/solr branch observe-schema-boolean-read-head-r1
  head: f818000d01314a8cbcce194ecc294a8f4a8f6ede
  base: 5a100263a18ad28d825403f3a898b37b928d1469
  receipt path: records/receipt/schema-boolean-read-head-linux-r1-20261224-receipt.json
```
