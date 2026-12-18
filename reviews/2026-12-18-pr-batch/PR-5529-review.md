# [PR 5529](https://github.com/apache/solr/pull/5529) · Remove unused name attribute from directoryFactory in configs

**No source finding · CI unresolved**

Checked the fetched diff and paginated GitHub file list across 183 files. The metadata list alone stopped at 100. Removing the `DirectoryFactory` name and normalizing whitespace accounts for the changed text in each file. The class values and configuration arguments are preserved.

[index-location-format.adoc, line 47](https://github.com/apache/solr/blob/7c3dd2e986b6ca4056cc30e31ff0459eb734ec82/solr/solr-ref-guide/modules/configuration-guide/pages/index-location-format.adoc#L47) · [Captured diff](evidence/PR-5529/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 183 changed files |
| Head | `7c3dd2e986b6ca4056cc30e31ff0459eb734ec82` |
| Base reported by GitHub | `5ba0785b606f02e552604c069c76b8de327e175a` |
| Merge base | `39519c29cb10ac3b064c4530d012e69e4c528b92` |

## Architecture

`SolrConfig` requires a class for the singleton `directoryFactory`. `DirectoryFactory` gets the plugin by class name. It does not use this XML name to select an implementation.

## Maintenance and reuse

Examples now reflect the same convention as the supplied configurations. No new test helper is needed. I did not establish how third-party config processors treat this attribute.

## Verification and description

[Ops modules](https://github.com/apache/solr/actions/runs/50325230928/job/155238265173) failed in `ZkConfigIntegrationTest.testConfigFromZkPickedUp`. [Windows CATS](https://github.com/apache/solr/actions/runs/50325231155/job/155238284228) includes existing keystore aliases. I did not establish causation or a passing baseline for either.

[GitHub checks](evidence/PR-5529/checks.txt) at capture showed 2 failed, 1 skipped, 16 successful. [Snapshot](evidence/PR-5529/summary.txt) · [Conversation and reviews](evidence/PR-5529/metadata.json) · [Inline discussion](evidence/PR-5529/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.
