# Solr PR description drafts

Prepared December 13, 2026, Eastern time. Each link opens the full replacement body, in the order requested. The first four descriptions are live. The remaining six are drafts awaiting direction.

The checkbox is unchecked in each replacement. Nick approved posting the first four descriptions and directed that all existing PR statuses stay as they were. PRs 5487, 5463, and 5282 remain ready for review. PR 5491 remains a draft.

## First four

| Body | Base and live head | Main change | GitHub edit and read-back |
| --- | --- | --- | --- |
| [PR 5487](PR-5487.md) | `main` · `9f1138cefcba6338d065c033761e08574a06e958` | Split migration from rollback. Record the 30 focused passes and the pending Docker run. Ask about the explicit cutover step. | December 13, 19:04:44 UTC. Exact match. [Live PR](https://github.com/apache/solr/pull/5487) |
| [PR 5491](PR-5491.md) | `main` · `e5a3f0683958299a8688ac2d0bd2821a83816798` | Correct the failing assertion and separate the verified cleanup from the proposed timeout and synchronization decision. | December 13, 19:04:57 UTC. Exact match. [Live PR](https://github.com/apache/solr/pull/5491) |
| [PR 5463](PR-5463.md) | `main` · `7fb9fe0c203742829b63954c3d3852abbe8f2f96` | Describe the included CI workflow and distinguish the earlier generator checks from the pending run and label rollout. | December 13, 19:05:01 UTC. Exact match. [Live PR](https://github.com/apache/solr/pull/5463) |
| [PR 5282](PR-5282.md) | `main` · `739997e9c28965d45eb727d831754da939249f49` | Record the passing browser and precommit workflows. Remove the claim that the current revision adds nine tests. | December 13, 19:05:05 UTC. Exact match. [Live PR](https://github.com/apache/solr/pull/5282) |

## Remaining six

| Draft | Base and live head | Main change |
| --- | --- | --- |
| [PR 5498](PR-5498.md) | `main` · `1c40e22c55ae03d0c040dd973fbcf3885398516a` | Give per-class counts from the verified 83-test archive and state the async result decision directly. |
| [PR 5344](PR-5344.md) | `main` · `c8ec5b686a96e0ed75ffc797cc8edf2090cf66ba` | Pin pending verification and source links to the live head. Keep the default log-view choice and relate the merged prerequisites. |
| [PR 5297](PR-5297.md) | `main` · `1ae960f9b7f6ca3548c17069cb04c26e20c38051` | Use the later 54-test receipt and describe when a limit blocks another send. The receipt predates the current head. |
| [PR 5285](PR-5285.md) | `main` · `c33db90bfcaa9d96a5e0e42f3030227f1d66b0e7` | Explain the 500-to-400 change in the reader. The earlier outcomes are reported results, and the live head has no matching verification in the records checked. |
| [PR 5283](PR-5283.md) | `branch_10x` · `a17018074c9b04db7b7bae4487c9cf4cec3a6eb6` | Explain the two comparisons and mark the results as locally reported. A matching receipt was not available. |
| [PR 5270](PR-5270.md) | `main` · `253d2063002381a7fe6a8a2d864612529dc41fcd` | Keep the five-platform design question and identify the two systems used for verification at the older head. |

## Evidence limits

The drafts for PRs 5285 and 5283 keep the reported outcomes and omit numerical results that lack a matching receipt. PR 5491's December 11 report lists passing checks without a tested SHA. The December 13 investigation gives its head and the limits of the controlled experiment. No new build or test ran while preparing these drafts.

[Description audit](../2026-12-13-open-pr-description-audit.md) · [PR formula](https://github.com/nick-boss-tech/solr/blob/d8fee75891684a5e5e2a9f3d0fb610c338a03ab0/pr-formula.md) · [STE80 supplement](https://github.com/nick-boss-tech/solr/blob/dbb5fcde401f41c454187f1e5c6b6b47d271f4aa/docs/pr-formula-ste80.md) · [Human-review supplement](https://github.com/nick-boss-tech/solr/blob/0580e2c185e9296f391ae4cc3a7bcae340ff5392/reviews/pr-formula-human-review.md)

## Disposition

GitHub recorded the four body edits between 19:04:44 and 19:05:05 UTC on December 13, 2026. Each separately fetched body matched its approved draft exactly. The titles, source heads, draft states, comments, and reviews matched their pre-edit values. A second read confirmed that the other six PR bodies and statuses still matched the pre-edit snapshot. [Approved draft revision](https://github.com/nick-boss-tech/solr/blob/0d0ee34b5a57f06b3fcd7aba5586f9204f2d7521/reviews/2026-12-13-pr-description-drafts/README.md)
