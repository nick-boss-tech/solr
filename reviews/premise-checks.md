# Premise checks for Solr reviews

Use this guide when judging a patch, a review finding, or the need for a test. A review should help a maintainer decide what the change should do and whether its benefit justifies the cost. Challenge your own finding as carefully as the contribution.

## Start with a real path

Write down the user or operator action, configuration, deployment, inputs and sequence that reach the behavior. Trace the actual public or internal entry point to the result. Identify defaults and guards; check that all conditions can coexist. Distinguish a standard request, an unusual but supported request, an artificial probe and a path that is unreachable. Give a plausible caller when known and say when usage is unknown. Uncommon paths can still matter, especially for security, data loss and recovery. Do not assume a usage rate or require evidence of an incident before investigating a high-impact failure.

## Establish the contract and the change

Read the issue, design discussion, reference guide, API documentation, existing tests, code history and adjacent call sites as relevant. Separate documented guarantees, explicit maintainer intent, established compatibility behavior, implementation accidents and unspecified behavior. Search for real consumers or examples where useful; a failed search does not prove no one relies on the behavior. Identify the exact base and proposed head, the before and after observable result, and what the PR introduces, widens, leaves unchanged or intentionally changes. Check for an existing fix or duplicate thread.

A test showing a difference is evidence of a difference. It does not by itself prove that the old behavior was correct, that the new one is harmful, or that the chosen fix is the best contract. Conversely, undocumented behavior can still be a compatibility concern. State the source and strength of each claim.

## Make the strongest case against your conclusion

Ask what a maintainer could reasonably object to: Is the old behavior misleading? Is the output useful to its supposed consumer? Does the fix entrench an accident, change another contract, or complicate a hot path? Is this already handled by a caller or guard? Is the proposed abstraction, test or dependency worth maintaining? Would a smaller change, a documented limit, an explicit breaking change, or no action be preferable? Compare observable impact and implementation cost, not just theoretical possibility. Do not invent a user or silently reinterpret a feature to make the finding actionable.

For performance and resource findings, include a realistic workload, scaling variable, defaults, concurrency and resource limits. Compare a matched base and head, include useful controls and the benefit of the PR, and separate calculations from measurements. Label synthetic stress cases, process-wide measurements, incomplete sampling and unmeasured thresholds. No speed regression does not disprove a separate memory or availability risk; an allocation formula does not establish a measured OOM or its frequency.

## Decide what to report

- **Actionable defect:** the path, changed behavior and material impact or violated guarantee are supported. State evidence and limits; recommend a remedy only as strongly as its rationale supports.
- **Compatibility or design question:** a change is demonstrated, but the meaning, user reliance, intended contract or best remedy remains open. Describe the before and after and ask the maintainer for the decision; do not rank it as a confirmed user-impacting defect without further support.
- **Needs evidence:** a key premise such as reachability, user-visible impact or the base comparison remains unverified. Record the smallest discriminating check and hold a strong claim; use the appropriate Linux gate where required.
- **Not actionable, duplicate or pre-existing:** preserve the reasoning and evidence internally. Do not ask a contributor to fix a speculative or irrelevant issue. A pre-existing defect newly made reachable can still be actionable if the PR's contribution is clear.

Choose severity based on demonstrated or well-supported impact, not the existence of a failing test alone. Do not manufacture a frequency estimate. When a serious risk is plausible but its frequency is unknown, say so rather than hiding it. Keep substantive findings distinct from optional style preferences. Explain the uncertainty and the maintainer's actual choice without requiring them to reproduce the entire research trail.

## Help maintainers make the decision

When the evidence exposes a real ambiguity, name the decision and the people or behavior it affects. State what was observed, what is inferred, and what remains unknown. Give the alternatives that are genuinely available and their concrete tradeoffs, including compatibility, user meaning, performance, maintenance and scope where relevant. Recommend an option when the evidence supports it, with the reason. If the contract or tradeoff belongs to maintainers, end with a focused question that leaves room for them to choose or propose another approach.

For example, when a child field formerly contained its parent's score, preserving that value may protect compatibility and also retain a misleading label. Returning null may avoid asserting an unsupported child score and also change an existing response. A reviewer can show both consequences without inventing client demand, insisting on either outcome, or claiming the child was reranked. A failing matched-pair test establishes the response difference; the maintainer decides the desired contract in light of compatibility and project context.

Make the question proportionate. Ask only when the answer can change the review decision or design. A demonstrably broken documented contract can be reported directly. A speculative use case or an unimportant style preference does not automatically deserve a public thread. If the author has already responded or changed the code, refresh the discussion and acknowledge their work; do not pose an obsolete choice or imply the change must be undone. Correct an AI-generated finding candidly when its scenario may be contrived, while keeping established behavior and uncertainty accurate.

## Offer a second pass on the draft

Once Nick has been shown a review or comment draft, including a pending review staged in GitHub, offer an optional second pass focused on the premise and ambiguity. For example: “Would you like a second pass on the assumptions, realistic use, and maintainer decisions before this is submitted?” If he accepts, reconsider the draft against the real entry point, defaults, contract, evidence, alternative explanations and strongest maintainer objection. Check whether the proposed wording presents the actual choices and accurately distinguishes observations from uncertain user needs. Report any changed finding, recommendation or remaining limit, and revise the draft if needed.

This is an additional opportunity to review, not a replacement for the initial premise check. If Nick already requested the second pass, do it without asking again. An explicit instruction to submit an approved comment remains authorization to act; do not impose another approval or hold. If a review or comment is already public, identify it as published and offer a reassessment rather than describing it as a pending draft. A later public clarification still needs the applicable authorization, and an existing draft-review hold still applies.

Before public posting, refresh the head, diff and discussion. Check that the comment adds value and matches the established claim. If new evidence weakens an existing public finding, promptly tell the user, record the reassessment, and propose a correction or clarification. Follow the workspace's public-write authorization rules; do not silently edit, resolve or post a follow-up without authorization.

## Worked example: score context in the child transformer

In [PR 5483](https://github.com/apache/solr/pull/5483), a matched Linux probe established that a reranked parent with `[child fl=...]` produced a numeric `originalScore()` field inside the child on the base and `null` on the PR head. The unchanged parent score and child `score` control helped isolate the change. The mechanism is real: the new prefetch passes a context whose default `originalScore()` is null. The [posted review](https://github.com/apache/solr/pull/5483#discussion_r4900237992) asks to carry the old value forward.

The premise needs a second question: the old child value is **the parent's** score, and the child was fetched as a descendant rather than independently reranked. The [rerank guide](https://github.com/apache/solr/blob/c9ac32f6efa98e01a6859901695b8d249ac3872d/solr/solr-ref-guide/modules/query-guide/pages/query-re-ranking.adoc#L109-L116) describes the original score of the reranked document. The [child guide](https://github.com/apache/solr/blob/c9ac32f6efa98e01a6859901695b8d249ac3872d/solr/solr-ref-guide/modules/query-guide/pages/document-transformers.adoc#L184-L194) documents the child field list and its default, but does not establish a promise that a child's original score is the parent's. The probe requested the child field explicitly. Source and docs suggest a request that relies on the default child field list may also carry the top-level field, but that specific request was not run. No actual consumer relying on the child's duplicate parent score was identified in this review.

The supported conclusion is a **reproduced, reachable response compatibility change with uncertain intended semantics and practical impact**. Restoring the parent's value could preserve a client dependency, but could also perpetuate a misleading child field. Ask whether maintainers intend to preserve that behavior; do not assert that the child has its own original score or that a fix is mandatory. The gate validates the reproduced difference at its pinned heads, not the product contract or prevalence of the use case.
