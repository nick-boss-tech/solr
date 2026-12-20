# Late r16 receipt: streaming availability

The formerly missing [r16 canonical receipt][receipt] and [report][report] appeared at board snapshot `ce28f2dab21c2eb3cd2cb992f734dec7e0af8713`. The evidence branch resolves to `08b742136b0f6a74675c5b1273470fb5c3710890`. I fetched that commit and independently checked all 212 entries in its `SHA256SUMS`: all matched, and the manifest excludes itself. The older evidence-recovery assignment should first read this receipt; do not repeat recovery of artifacts already published. This is a receipt and source review; no new tests ran on Windows.

## What the original run observed

The r16 gate ran on candidate `63fad0ff02e7ba855fefc5c3d420f10aac2ebb64` and compared streaming on Apache `9bc9b0b167a336a5090169ea623ef63502762c6c` and the older r8 diagnostic `032badad9caf8446bcbbe0101ace0372bc626275`. The candidate is an older head than today's `54714b9e3914bf52c880d418086fab3059fa14e3`.

I parsed the archived streaming XML, rather than relying only on the summary:

| Head and leg | Suite result | Scoped observation |
| --- | --- | --- |
| Apache parent, [leg 13][parentxml] | 55 tests, 0 failures, 0 errors, 0 skips | The [recorded trace][analysis] shows old-core 404s followed by stale-state refresh, new-core updates and a successful suite. |
| r8, [leg 15][r8xml] | 55 tests, 1 failure, 0 errors, 0 skips | `testParallelCommitStream` failed with a 404 from an old core. |
| r16 candidate, [leg 17][candidatexml] | 55 tests, 1 failure, 0 errors, 0 skips | The same test failed with a 404 from an old core. The [trace analysis][analysis] records two destination update requests in that failing window, both 404, with no observed successful destination update before the error. |

The report's code-path explanation is plausible: old Cloud handling retries after stale-state 404, while the guarded heads can refresh and return the split-update failure. The logs do not directly identify the cached client/provider or all reference and refresh transitions, and a 404 or absence of a successful destination response is not a per-shard proof that no effect occurred. There is one run per head under the specified seed and environment; these counts are not a failure rate or proof of a production incident.

The r16 core test legs 7–9 did **not** execute tests: compilation failed on an unused try-with-resources warning treated as an error. The receipt explicitly excludes a stale XML snapshot from leg 11. Its six candidate SolrJ suites and provider/formatting legs are separately reported; they do not turn the failed core legs green. The later r17b run used a repaired test head.

## The newer candidate is not the same experiment

The newer candidate has additional Cloud cache and post-response changes relative to r16, including changed same-version refresh handling. Its [r17b streaming console][r17stream] reports `StreamDecoratorTest` successful with 55 tests using the same seed, locale and timezone. That supports a passing invocation on that head, but the r17b archive lacks the per-test XML and successful-test output needed to compare actual route and cache events. Different heads and runs cannot tell us whether the r16 failure is fixed, avoided by timing, or simply not exercised in r17b. The r17b worker also reported an alternate wrapper; verify the wrapper and recover detailed artifacts before treating it as a complete gate.

The [P1 Linux streaming investigation][followup] depends on that artifact recovery first. If the event history is still unresolved, it calls for a deterministic matched base/current-candidate fixture that records cached HTTP client and provider identity, collection incarnation, old/new routes, refresh and retry decisions, actual destinations and direct effects, with controls for unchanged topology and an applied-before-error case. It coordinates with the existing outage, default-replica and four-gate evidence jobs. The current evidence does not justify a speculative production patch on Windows.

[receipt]: https://github.com/nick-boss-tech/solr/blob/ce28f2dab21c2eb3cd2cb992f734dec7e0af8713/records/receipt/solrj-cloud-integrated-streaming-linux-r16-20261219-receipt.json
[report]: https://github.com/nick-boss-tech/solr/blob/ce28f2dab21c2eb3cd2cb992f734dec7e0af8713/records/report/solrj-cloud-integrated-streaming-linux-r16-20261219.json
[parentxml]: https://github.com/nick-boss-tech/solr/blob/08b742136b0f6a74675c5b1273470fb5c3710890/leg13-parent-streamdecorator/xml/TEST-org.apache.solr.client.solrj.io.stream.StreamDecoratorTest.xml
[r8xml]: https://github.com/nick-boss-tech/solr/blob/08b742136b0f6a74675c5b1273470fb5c3710890/leg15-r8-streamdecorator/xml/TEST-org.apache.solr.client.solrj.io.stream.StreamDecoratorTest.xml
[candidatexml]: https://github.com/nick-boss-tech/solr/blob/08b742136b0f6a74675c5b1273470fb5c3710890/leg17-candidate-streamdecorator/xml/TEST-org.apache.solr.client.solrj.io.stream.StreamDecoratorTest.xml
[analysis]: https://github.com/nick-boss-tech/solr/blob/08b742136b0f6a74675c5b1273470fb5c3710890/analysis.txt
[r17stream]: https://github.com/nick-boss-tech/solr/blob/982611fa0ed35831f06efcb81f9e3c89baeff32f/four-20261219/solrj-cloud-recovery-linux-r17b-20261219/leg12.log
[followup]: https://github.com/nick-boss-tech/solr/blob/de8675e3d4532f2cff0dd975a8d01719d94bf788/records/assignment/solrj-streaming-404-linux-20261220.json
