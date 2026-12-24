# Linux observations and Cloud MLT round 2 handoff

December 24, 2026 · [Earlier drafts and assumptions](premise-check-drafts.md) · [Board at publication](https://github.com/nick-boss-tech/solr/tree/d123e39fdc490374951786ed676191f367f8f2d3)

## [PR 5512](https://github.com/apache/solr/pull/5512) · Hold the HTTP regression claim

Both first runs failed the first ample-time control. The test compared a Lucene field's diagnostic representation with the string `17`. Neither run reached a delayed request. The [base receipt](https://github.com/nick-boss-tech/solr/blob/d123e39fdc490374951786ed676191f367f8f2d3/records/receipt/cloud-mlt-deadline-base-linux-r1-20261224-receipt.json) and [head receipt](https://github.com/nick-boss-tech/solr/blob/d123e39fdc490374951786ed676191f367f8f2d3/records/receipt/cloud-mlt-deadline-head-linux-r1-20261224-receipt.json) each show command exits 0, 0, 1, 0. The [corrected probe](https://github.com/nick-boss-tech/solr/blob/7dd288d4d46dd7d05bb703dfa63bb4f153817458/reviews/2026-12-24-query-schema-readiness/linux-probes/CloudMltDeadlineProbeTest.java) reads the external ID through `IndexSchema.printableUniqueKey`. Both source revisions are unchanged.

Both round 2 jobs were open and unclaimed at `d123e39fdc490374951786ed676191f367f8f2d3`. Check current claims before starting. Use the two round 2 gates together. Their test blob is `623ae9b967f6e058bc20510a44a717fecb108c88`. Match JDK 21 and seed `4D4C542026122401`. Check the [six HTTP cases](linux-probes/README.md) including the genuine miss and both ample-time successes. Compare each delayed response with its peer, including the separate `partialResults=false` case. Only an outer HTTP change supports the proposed regression. A controlled delay cannot establish how often this happens.

### Base

[Assignment](https://github.com/nick-boss-tech/solr/blob/d123e39fdc490374951786ed676191f367f8f2d3/records/assignment/cloud-mlt-deadline-base-linux-r2-20261224.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/d123e39fdc490374951786ed676191f367f8f2d3/records/gate/cloud-mlt-deadline-base-linux-r2-20261224.json)

```text
Gate handoff: cloud-mlt-deadline-base-linux-r2-20261224
  assignment: records/assignment/cloud-mlt-deadline-base-linux-r2-20261224.json
  gate record: records/gate/cloud-mlt-deadline-base-linux-r2-20261224.json
  claim path: records/claim/cloud-mlt-deadline-base-linux-r2-20261224.json
  source: nick-boss-tech/solr branch observe-cloud-mlt-deadline-base-r1
  head: 6ed5127fea4e89e26bfe9739c031607fe0587379
  base: 6ed5127fea4e89e26bfe9739c031607fe0587379
  receipt path: records/receipt/cloud-mlt-deadline-base-linux-r2-20261224-receipt.json
```

### PR head

[Assignment](https://github.com/nick-boss-tech/solr/blob/d123e39fdc490374951786ed676191f367f8f2d3/records/assignment/cloud-mlt-deadline-head-linux-r2-20261224.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/d123e39fdc490374951786ed676191f367f8f2d3/records/gate/cloud-mlt-deadline-head-linux-r2-20261224.json)

```text
Gate handoff: cloud-mlt-deadline-head-linux-r2-20261224
  assignment: records/assignment/cloud-mlt-deadline-head-linux-r2-20261224.json
  gate record: records/gate/cloud-mlt-deadline-head-linux-r2-20261224.json
  claim path: records/claim/cloud-mlt-deadline-head-linux-r2-20261224.json
  source: nick-boss-tech/solr branch observe-cloud-mlt-deadline-head-r1
  head: 39c4b97293ef378a1fce7a4678e4724b4d65aed1
  base: 6ed5127fea4e89e26bfe9739c031607fe0587379
  receipt path: records/receipt/cloud-mlt-deadline-head-linux-r2-20261224-receipt.json
```

**Unposted question if raised before results** · [SearchHandler.java, right line 831](https://github.com/apache/solr/blob/39c4b97293ef378a1fce7a4678e4724b4d65aed1/solr/core/src/java/org/apache/solr/handler/component/SearchHandler.java#L831)

> If the outer deadline expires just before Cloud MLT's local `/get`, could this check leave `doc` unset and cause `CloudMLTQParser` to return 400 for an existing ID?

## [PR 5556](https://github.com/apache/solr/pull/5556) · Reproduced, nonblocking

Compared [base HTTP rows](https://github.com/nick-boss-tech/solr/blob/578a9afc859669a8eb05aa9185a6c1ba93f6ebc5/evidence/markers.txt) at `5a100263a18ad28d825403f3a898b37b928d1469` with [head HTTP rows](https://github.com/nick-boss-tech/solr/blob/3ae020d131afcea37bf61f0f8d591511e035b7d8/evidence/markers.txt) at `f818000d01314a8cbcce194ecc294a8f4a8f6ede`. Each ran 20 requests using the same probe and seed `5C4E4D2026122401`. The [base receipt](https://github.com/nick-boss-tech/solr/blob/d123e39fdc490374951786ed676191f367f8f2d3/records/receipt/schema-boolean-read-base-linux-r1-20261224-receipt.json) and [head receipt](https://github.com/nick-boss-tech/solr/blob/d123e39fdc490374951786ed676191f367f8f2d3/records/receipt/schema-boolean-read-head-linux-r1-20261224-receipt.json) each record four successful commands and one executed test with no failures, errors or skips.

| v2 single-field request for `x_s` | Base | Head |
| --- | --- | --- |
| `true` without `fl` | 404 | 200 |
| `true` with `fl=x_s` | 200 | 200 |
| `on` with `fl=x_s` | 200 | 404 |
| `yes` with `fl=x_s` | 200 | 404 |
| `false` or absent, with or without `fl` | 404 | 404 |

The v1 single-field and v2 list controls still resolve `x_s` through `*_s` for all three affirmative spellings. The intended fix works. The previous v2 single-field endpoint did not declare this parameter and the guide documents true and false. Reliance on the other spellings is unknown. Ask about consistency without requesting a release blocker.

**Unposted draft** · [GetSchemaField.java, right line 110](https://github.com/apache/solr/blob/f818000d01314a8cbcce194ecc294a8f4a8f6ede/solr/core/src/java/org/apache/solr/handler/admin/api/GetSchemaField.java#L110)

> 🤖 *AI text below*
>
> Should v2 single-field reads accept `includeDynamic=on` and `yes` like the list endpoint? With `fl=x_s` and a field matching `*_s`, both spellings returned 200 on the base and 404 here. The documented `true` case now works without `fl`.

## Evidence checks

Verified the SHA-256 manifest and all nine entries in each of the four original Linux archives, including JUnit XML. All recorded command strings and source heads match their gates. The workers reported a Linux Gradle launcher with JDK 21 and local Gradle settings. The comparisons use matching settings within each pair. These observations cover only the cases above. No review has been submitted as part of this work.
