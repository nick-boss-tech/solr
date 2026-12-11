# PR 5461 review

SOLR-18483: Negotiate v2 response formats via 'Accept', deprecate 'wt'. [Apache Solr PR](https://github.com/apache/solr/pull/5461)

This review updates the findings from the December 7 batch. [Earlier premise audit](https://github.com/nick-boss-tech/solr/blob/dbb5fcde401f41c454187f1e5c6b6b47d271f4aa/records/report/solr-review-premise-audit-comments-20261207-report.json)

| Reviewed revision | Value |
| --- | --- |
| Author | `epugh` |
| State | MERGED |
| Head | [`8ed1d05e0db5a161193aa06b3c451b94c85f7a71`](https://github.com/apache/solr/commit/8ed1d05e0db5a161193aa06b3c451b94c85f7a71) |
| Base snapshot | `main` at `adaed2fe3cbb73e988c14b3f81da5f0b1cb7680c` |
| Merge base | `adaed2fe3cbb73e988c14b3f81da5f0b1cb7680c` |
| Scope | 19 files, 359 additions, 97 deletions |

## Code assessment

- **Correctness.** The prior weighted Accept mismatch is addressed by choosing the metrics encoding through Jersey negotiation and passing the chosen format to the writer. The merged test checks headers and bodies for both preference orders.
- **Architecture.** The v2 endpoint handles negotiation while the existing legacy writer entry point remains available.
- **Maintenance and reuse.** The writer reuses the format-selection overload for the actual serialization. The independent proxy problem has a JIRA follow-up.

## Verification evidence and CI

All nine reported checks passed. The author reported the new test failed in the Prometheus-preferred case before the fix. [Source](https://github.com/apache/solr/pull/5461#discussion_r4832009432) The review ran no builds or tests.

- Run Admin UI browser tests reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48055426364/job/147439723457)
- gradle check reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48055426629/job/147439565615)
- Run Solr Core Tests (cloud) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48055426606/job/147439729483)
- Run New UI tests reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48055427105/job/147439568266)
- Run SolrJ Tests reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48055426383/job/147439714942)
- Check changelog entry reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48055426802/job/147439566306)
- Run Solr Core Tests (search) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48055426606/job/147439729307)
- Run Solr Core Tests (handler) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48055426606/job/147439729407)
- Run Solr Core Tests (other) reported `SUCCESS`. [GitHub check](https://github.com/apache/solr/actions/runs/48055426606/job/147439728781)
- Pull Request Labeler reported `startup_failure`. [GitHub check](https://github.com/apache/solr/actions/runs/48055421405)

[Captured GitHub metadata](evidence/PR-5461/metadata.json) · [Diff](evidence/PR-5461/diff.patch) · [Inline discussion](evidence/PR-5461/inline-comments.json) · [Workflow runs](evidence/PR-5461/workflow-runs.json)

## Description and disposition

The merged revision addresses the previous findings. No additional actionable findings in the reviewed delta.
