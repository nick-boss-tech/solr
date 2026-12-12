# Review: PR 5424 Aspen workflow and badge

Reviewed 2026-12-12. **The proposed 30-day job needs an actual quota check before it can be considered operational.** The action's own quota guard will reject the current workload if Apache Solr's workflow token has GitHub's standard 1,000-requests/hour allowance. The applicable allowance and a real run have not been verified. [PR](https://github.com/apache/solr/pull/5424), open, head `4c0998884ffcfc9f7aa37ee997f954348ce55fd8`; base and merge base `b7457c283fbb7f4e71baa6c0930caca45041c2af`.

## Quota versus current Solr volume

The [workflow](https://github.com/apache/solr/blob/4c0998884ffcfc9f7aa37ee997f954348ce55fd8/.github/workflows/carbon.yml) uses the default jobs source, the built-in token and a 30-day window. Aspen 1.5.0 [lists completed runs and checks quota](https://github.com/DigitalPebble/aspen/blob/97802426c1d7d84f673d25ad63fc8af912b44c2a/src/main.rs#L627-L686), then needs at least one jobs API request per run. When remaining quota is smaller than the number of runs, it exits without a report; it does not wait for another hourly window.

A read-only GitHub API query at review time reported **1,176 completed Solr workflow runs from December 5 through December 12**, already more than the standard hourly allowance, within the proposed 30-day period. [GitHub documents](https://docs.github.com/en/rest/using-the-rest-api/rate-limits-for-the-rest-api) a 1,000-request per-hour per-repository workflow-token limit, with a higher 15,000 allowance for applicable Enterprise Cloud resources. The count and quota are not a matched workflow-token measurement; I do not know which allowance applies to Apache Solr. Under the standard allowance the job cannot generate the badge at this observed volume; under the higher allowance this particular objection may not apply.

Before merging, confirm the actual workflow-token `/rate_limit` and execute the proposed estimator in an authorized test environment. If the standard limit applies, choose an approach that produces a complete 30-day report within the quota, such as incremental aggregation or an appropriately authorized higher-quota identity; reducing `days` changes the badge's meaning. Avoid introducing a privileged personal token without maintainer/ASF approval. No live dispatch was performed.

## Supply chain and purpose

The new workflow grants `contents: write` to publish the badge, and uses floating `actions/checkout@v7` and `actions/upload-artifact@v7`. Other existing workflows at this head pin both actions to full commit SHAs. Pinning these two consistently would reduce mutable-code exposure in a job that has repository write permission; the separate Aspen action itself is SHA-pinned. The pinned Aspen installer derives a version, downloads its release asset, verifies checksum and the release-workflow attestation; its release binary remains a dependency beyond the action source. I have not independently audited the binary or ASF's branch protection and permissions.

The author and maintainers already discuss whether CO2 estimates are useful compared with CI minutes and whether Jenkins dominates Solr's total. That is a maintainer prioritization choice, not a code defect. The badge estimates GitHub Actions usage; it is not a measurement of all Solr infrastructure.

## Verification

The author reports actionlint; I did not run it or dispatch the workflow. CI lists Gradle check and changelog validation as successful; neither exercises this scheduled workflow. No tests, compilation or formatting were run for this review. No upstream review or comment was posted.
