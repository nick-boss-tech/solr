# Linux comparisons for Cloud MLT and single-field schema reads

The four source refs below preserve the exact GitHub revisions. The shared Java probes are test-only additions to isolated Linux checkouts. Each job has a separate assignment, claim, gate and receipt. Use the commands in the gate record. Resolve the pair by comparing observations, even if the test passed on both sides.

| Review | Job | Fork branch in nick-boss-tech/solr | Source commit |
| --- | --- | --- | --- |
| [5512](../PR-5512-review.md) base | [cloud-mlt-deadline-base-linux-r2-20261224](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/cloud-mlt-deadline-base-linux-r2-20261224.json) | [observe-cloud-mlt-deadline-base-r1](https://github.com/nick-boss-tech/solr/tree/observe-cloud-mlt-deadline-base-r1) | [`6ed5127fea4e89e26bfe9739c031607fe0587379`](https://github.com/nick-boss-tech/solr/commit/6ed5127fea4e89e26bfe9739c031607fe0587379) |
| [5512](../PR-5512-review.md) head | [cloud-mlt-deadline-head-linux-r2-20261224](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/cloud-mlt-deadline-head-linux-r2-20261224.json) | [observe-cloud-mlt-deadline-head-r1](https://github.com/nick-boss-tech/solr/tree/observe-cloud-mlt-deadline-head-r1) | [`39c4b97293ef378a1fce7a4678e4724b4d65aed1`](https://github.com/nick-boss-tech/solr/commit/39c4b97293ef378a1fce7a4678e4724b4d65aed1) |
| [5556](../PR-5556-review.md) base | [schema-boolean-read-base-linux-r1-20261224](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/schema-boolean-read-base-linux-r1-20261224.json) | [observe-schema-boolean-read-base-r1](https://github.com/nick-boss-tech/solr/tree/observe-schema-boolean-read-base-r1) | [`5a100263a18ad28d825403f3a898b37b928d1469`](https://github.com/nick-boss-tech/solr/commit/5a100263a18ad28d825403f3a898b37b928d1469) |
| [5556](../PR-5556-review.md) head | [schema-boolean-read-head-linux-r1-20261224](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/schema-boolean-read-head-linux-r1-20261224.json) | [observe-schema-boolean-read-head-r1](https://github.com/nick-boss-tech/solr/tree/observe-schema-boolean-read-head-r1) | [`f818000d01314a8cbcce194ecc294a8f4a8f6ede`](https://github.com/nick-boss-tech/solr/commit/f818000d01314a8cbcce194ecc294a8f4a8f6ede) |

## Cloud MLT deadline

The first MLT [base run](https://github.com/nick-boss-tech/solr/blob/7cfd96607cfae49f3d9e02e9a19a11f7c53838f2/records/receipt/cloud-mlt-deadline-base-linux-r1-20261224-receipt.json) stopped on its ample-time control. It compared a Lucene field's diagnostic string with the expected ID. Round 2 reads the external ID via [IndexSchema.printableUniqueKey](https://github.com/apache/solr/blob/39c4b97293ef378a1fce7a4678e4724b4d65aed1/solr/core/src/java/org/apache/solr/schema/IndexSchema.java#L369-L379). It keeps all assertions, all six requests, the source SHAs and the seed unchanged. Compare only the two round 2 MLT jobs. The [original handoff](https://github.com/nick-boss-tech/solr/blob/f7fe5fd937884e6cd364281c035ca8e12a8d4dae/reviews/2026-12-24-query-schema-readiness/linux-probes/handoff.md) remains the source for the unchanged schema jobs.

[CloudMltDeadlineProbeTest](CloudMltDeadlineProbeTest.java) uses a one-node, one-shard test collection with a single replica. A test subclass of the regular RealTime Get handler observes the ID-only nested request, its local routing and the uncommitted full ADD. For delayed requests only, it waits inside the nested handler until the real outer time budget has elapsed. Reading elapsed time leaves the timeout decision to Solr. The same setup on both sides avoids a global timeout injection that would also fire on the base. This creates the timing window and cannot measure its frequency.

Read all six `PROBE_MLT` lines, the corresponding `PROBE_INNER` lines and the HTTP responses. Entry must precede the deadline. Only the three delayed dispatches must exceed it. Require local RTG and correct full-add state. A successful `id=17` before and after the delays, plus a genuine `id=999` miss (400 with a present null `doc`), are controls.

* For the repeated delayed `partialResults=true` case, look for a real document on the base and no `doc` key with an empty inner response on the head. Check the outer HTTP status and error message independently. A head-only missing-ID 400 for the existing document with a base 200 partial response supports the proposed user impact.
* Also record the delayed `partialResults=false` response and whether it reports `omitted`. This path can unwind by exception. Distinguish an inner difference from an HTTP regression. If both versions return the same error, do not attribute it to this change alone.

## Schema Boolean conversion

[SchemaBooleanProbeTest](SchemaBooleanProbeTest.java) sends 20 raw HTTP GETs to one Jetty with a techproducts collection. For `true`, `on`, `yes`, `false` and an absent flag, compare v1 single, v2 single with and without `fl=x_s`, and v2 list with `fl=id,x_s`. Check `name=x_s` and `dynamicBase=*_s` on matches. Keep each `PROBE_SCHEMA` and `PROBE_HTTP` line and the status and body of any exception.

| Selector | Base expectation | Head expectation |
| --- | --- | --- |
| v2 single, true with matching field list | 200 | 200 |
| v2 single, true without field list | 404 | 200 |
| v2 single, on or yes with matching field list | 200 | 404 if the suspected conversion occurs |
| v2 single, false or absent | 404 | 404 |
| v1 single and v2 list | Include the dynamic match for true, on and yes | Same |

The alias comparison with the same field list isolates a possible loss of compatibility. A 404 on the old endpoint without that list is insufficient. Record each spelling separately. Reproduction alone cannot establish reliance or the intended API contract.

## Evidence and decisions

Use fresh checkouts, matching JDK 21 and the fixed seed for each pair. The Linux receipt must record the original source SHA, the archive SHA and probe blob, the actual command and exit for each leg, fresh XML with an executed test, stdout/stderr and test output, and the final source status. Keep output outside the checkout and publish sanitized evidence with hashes to a dedicated fork evidence branch. Do not post to Apache.

The tests assert setup and controls and deliberately permit different experimental outcomes. A clean test exit establishes execution only. Classify each comparison as reproduced, not observed, mixed, or inconclusive, with the rows that support it. A failed setup, missing observation, skip or mismatched input cannot count as a negative or positive reproduction. If a probe changes, reissue both jobs in its pair.
