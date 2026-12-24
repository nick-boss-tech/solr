# Follow-up review of five open Solr changes · December 24, 2026

**Prioritize the Cloud MoreLikeThis timeout case in PR 5512.** It is the one new code finding I would try to reproduce first. There is also a schema compatibility question and a proposed correction to the readiness report. Drafts are in the records below. Nothing was posted or staged upstream.

| Review | What changed on this pass | Recommended action |
| --- | --- | --- |
| [5512 · Query limits](PR-5512-review.md) · draft | A local `/get` inside a Cloud MLT query shares the outer request info. If that budget expires at the wrong moment, an existing document can appear to be missing and produce a 400. | Compare base and head with an existing ID and a controlled outer timeout on one active shard. Preserve the timeout and genuine-miss distinction. |
| [5556 · Single-field schema API](PR-5556-review.md) | The normal `true` case is fixed. For raw clients already supplying `fl`, Jersey Boolean binding can change how `on` and `yes` are interpreted. | Ask which input spellings v2 supports. Run the small Jetty matrix before claiming a user regression. |
| [5558 · Readiness report](PR-5558-review.md) · draft | Reviewed all 46 items. Counts agree. The recommendation to create a proposal template misses Solr's existing SIP template for major changes. | Cite the existing process and qualify the repository-only gap. Retain the score unless the scope changes. |
| [5552 · Schema metadata](PR-5552-review.md) | No new blocker. A pattern without a representable inverse can omit a copy source even when a concrete name maps correctly. | Optional guide clarification for metadata consumers. |
| [5555 · Combined queries](PR-5555-review.md) | No new blocker. Skipping partial shard data makes an exact hit count unjustified. Custom merge behavior is already disclosed. | A mixed complete and partial two-shard test would add confidence. No duplicate comment. |

## Scope and evidence

I selected five changes in the 5512–5559 batch with one previous archived pass, focusing on nested requests, schema read/write behavior, distributed sort values and the previously sampled document. I excluded merged changes and the four PRs covered by the [earlier second pass](https://github.com/nick-boss-tech/solr/blob/9e6072b1c754880018e3c0b9ecb36632be13b030/reviews/2026-12-24-new-pr-batch/second-pass-findings-and-sql-authz.md). The conclusions apply only to the five changes listed here.

[Snapshot and check links](snapshot.json) record the exact PR heads, reported bases, computed merge bases, discussion and GitHub checks. All five remained open. The freshly collected patch text matches the linked first-pass diffs after line-ending normalization. No new inline discussion appeared when I refreshed the heads and conversations. Each record links to the prior verdict and to the source used for the new assessment.

These are source and documentation assessments. No Windows build, test, formatter, benchmark, HTTP reproduction or live cluster check ran. The suggested tests describe ways to distinguish competing explanations. GitHub checks and author-reported experiments are identified separately from independent verification.
