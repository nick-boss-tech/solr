---
name: apache-solr-pr-review
description: Review Apache Solr pull requests and turn local findings into accurate, well-anchored GitHub review comments. Use when examining a Solr PR diff or preparing or submitting its review.
---

# Apache Solr PR Review

Use this skill when a user provides review notes, asks for a Solr PR review, or asks to prepare comments from a local review file.

## Review the current change

- Read the supplied review file and the workspace's current instructions. In the Solr Issues workspace, `coordination-v3` is the live coordination board; read the applicable PR comment formula before drafting comments.
- Refresh the live PR head, diff, checks, reviews, and inline comments. Treat the supplied file as notes, not proof that its head or anchors remain current.
- Verify each finding against the changed code and its surrounding control flow. Check whether the target line is part of the current diff and whether an existing thread already covers the same issue.
- Challenge the premise of both the PR and each candidate finding before assigning severity or proposing a fix. Trace a concrete supported or plausibly real workflow, who needs the behavior, the actual contract and defaults, the base behavior, and the PR's causal change. Separate a reproduced difference from a demonstrated user harm or supported guarantee. Check the strongest maintainer objection and whether the proposed fix would preserve an accidental or misleading behavior.
- Record evidence and uncertainty about reachability, usage, impact and alternatives. A rare but material failure can still matter; do not invent frequency or dismiss it merely for being uncommon. If the evidence establishes a change but the desired contract is unclear, frame it as a compatibility or design question instead of insisting on a fix. If material new evidence weakens a posted finding, tell the user and follow public-write authorization before correcting the thread. The workspace's [premise check guide](https://github.com/nick-boss-tech/solr/blob/code-review/reviews/premise-checks.md) gives a concrete example and decision process.
- Help maintainers make the decision: identify the concrete ambiguity, explain the meaningful choices and their consequences, distinguish observations from assumptions, and give a justified recommendation when evidence supports one. Ask a focused question when the choice belongs to maintainers. Do not turn speculative scenarios or style preferences into required changes; do not hold a clear defect hostage to an artificial design debate.
- After showing Nick a review or comment draft in chat, or staging a pending review for him, offer one optional second pass focused on the premises, realistic use, ambiguity, and maintainer decisions before submission. If he requests that pass, do it and report what changed or remained uncertain. If he has already requested that pass, perform it without asking again. A direct instruction to submit an approved comment remains authorization to proceed; do not impose a fresh approval or automatic hold. If a comment has already been published, identify it as published and offer the second pass as a check of the existing review, not as a pre-publication step.
- Keep distinct findings in separate inline comments on changed lines. Use a top-level comment only for a summary or a concern that has no useful source anchor.
- State the observed behavior and impact, then ask a focused question or suggest the needed behavior. Keep claims, test status, and uncertainty accurate. Do not add or run tests unless the user asks.

## Comment wording

- Follow the live PR comment formula and the user's requested review type. Use its required AI disclosure where applicable.
- Do not add a parenthetical reviewer attribution such as `(reviewed by Nick Shanin)`.
- Do not repeat a finding already covered by an existing inline thread. Do not edit existing comments unless the user asks.
- Preserve exact paths, lines, identifiers, and links from the current diff. Recheck line anchors after any head change.

## Public review actions

- Authorization is specific to the PR and action. Do not carry permission to post from one PR to another. If the user has asked only for review or preparation, show the proposed comments and wait before submitting them.
- If the user asks for a pending review draft, stage it and stop before submitting. If the available method would publish immediately, do not use it as a substitute for a draft.
- For inline review comments, use the GitHub browser UI. Enter the first comment and choose `Start a review`; GitHub creates a pending review and shows that the comment is pending. This does not publish it. Add later inline comments with `Add review comment` so they join the same pending review. The `Review (N)` control opens the finish panel, where the staged comments can be checked together. Use this flow for a single inline comment too. Top-level conversation comments use their separate composer.
- Before submission, refresh the PR head and discussion, confirm each anchor and comment, and check for duplicate findings. In the finish panel, explicitly select `Comment` and confirm that all intended comments are listed before choosing `Submit review`. This submits the staged comments together as one review event. Submit as `Comment` by default. Use `Request changes` only when the user explicitly asks for that event; a document's recommendation or approval of comment text does not select the review event. Do not infer approval, thread resolution, or merge authorization.
- After submission, read back the review and each inline comment. Confirm that the review state is `COMMENTED`, all comments are attached to that review, and each stored body, file path, and line matches the submitted draft. Report the review URL and the individual thread URLs.
- After an authorized submission, read the review and comments back from GitHub. Report the stored review URL, event, PR head, and any material check failures or missing proof.

When working in the Solr Issues workspace, use its GitHub wrapper and local workflow instructions for PR state. Never expose credentials. Do not change PR code, the PR body, or existing comments as part of a comment-only review.
