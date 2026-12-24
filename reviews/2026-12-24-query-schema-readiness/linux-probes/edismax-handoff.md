# Linux gate handoff for the eDisMax similarity boost

[PR 5512](https://github.com/apache/solr/pull/5512) · [Review rationale](../usage-recheck.md) · [Pinned test](https://github.com/nick-boss-tech/solr/blob/6eaa6491311308fdb7690e907900d122c525a61a/reviews/2026-12-24-query-schema-readiness/linux-probes/EdismaxMltDeadlineProbeTest.java)

Both jobs were open and unclaimed at [board snapshot `d9d86a1b765da42477932eed3a0cfe6ce2facae7`](https://github.com/nick-boss-tech/solr/tree/d9d86a1b765da42477932eed3a0cfe6ce2facae7). Check the live board and claim each separately before running. These jobs complement the [direct MLT comparison](../linux-evidence-and-handoff.md) and supersede none. Compare only the two eDisMax R1 legs. Keep JDK 21, seed `45444D2026122401` and test blob `5bdaeda358ba3091765ab976675cc8fa0035aaef` identical.

An earlier term boost consumes the budget before eDisMax parses the MLT boost. The test uses the real deadline. Compare the outer HTTP status, partial results header, error and nested doc key. Use the two no-MLT requests to distinguish an ordinary timeout from a failure specific to the lookup. Check successful retrieval of 17 before and after, and the genuine miss for 999.

A base limit response changing to a document-fetch 400 on the head for ID 17 supports the concern if controls pass. Evaluate partialResults=true and false separately. A passing test exit alone cannot settle the question. This controlled delay cannot estimate how often the problem occurs.

## Base

[Assignment](https://github.com/nick-boss-tech/solr/blob/d9d86a1b765da42477932eed3a0cfe6ce2facae7/records/assignment/edismax-mlt-deadline-base-linux-r1-20261224.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/d9d86a1b765da42477932eed3a0cfe6ce2facae7/records/gate/edismax-mlt-deadline-base-linux-r1-20261224.json)

```text
Gate handoff: edismax-mlt-deadline-base-linux-r1-20261224
  assignment: records/assignment/edismax-mlt-deadline-base-linux-r1-20261224.json
  gate record: records/gate/edismax-mlt-deadline-base-linux-r1-20261224.json
  claim path: records/claim/edismax-mlt-deadline-base-linux-r1-20261224.json
  source: nick-boss-tech/solr branch observe-cloud-mlt-deadline-base-r1
  head: 6ed5127fea4e89e26bfe9739c031607fe0587379
  base: 6ed5127fea4e89e26bfe9739c031607fe0587379
  receipt path: records/receipt/edismax-mlt-deadline-base-linux-r1-20261224-receipt.json
```

## PR head

[Assignment](https://github.com/nick-boss-tech/solr/blob/d9d86a1b765da42477932eed3a0cfe6ce2facae7/records/assignment/edismax-mlt-deadline-head-linux-r1-20261224.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/d9d86a1b765da42477932eed3a0cfe6ce2facae7/records/gate/edismax-mlt-deadline-head-linux-r1-20261224.json)

```text
Gate handoff: edismax-mlt-deadline-head-linux-r1-20261224
  assignment: records/assignment/edismax-mlt-deadline-head-linux-r1-20261224.json
  gate record: records/gate/edismax-mlt-deadline-head-linux-r1-20261224.json
  claim path: records/claim/edismax-mlt-deadline-head-linux-r1-20261224.json
  source: nick-boss-tech/solr branch observe-cloud-mlt-deadline-head-r1
  head: 39c4b97293ef378a1fce7a4678e4724b4d65aed1
  base: 6ed5127fea4e89e26bfe9739c031607fe0587379
  receipt path: records/receipt/edismax-mlt-deadline-head-linux-r1-20261224-receipt.json
```
