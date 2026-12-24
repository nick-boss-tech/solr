# From a finding to GitHub feedback

## Identify the authorized outcome

| Nick's direction | Action and stopping point |
| --- | --- |
| Review this, draft a comment, show me first, or this should be raised | Prepare and show local text with its anchor. No GitHub write. An explicit draft-review hold lasts until Nick releases it or approves posting. |
| Stage a pending review | Follow [inline reviews with gh api](inline-reviews.md). Verify the complete pending set and stop. A tool that publishes immediately cannot substitute for staging. |
| Submit this approved comment | Refresh the PR, verify scope and submit the specified text once. An explicit posting instruction supplies authorization. Do not ask for it again. |
| Request changes | Use that event only when explicitly instructed to submit it. A local severity or verdict does not select a review event. |
| Check a reply or revisit a posted finding | Read the stored text and current thread. Report what changed. Public corrections, edits, resolution, approval and merge are distinct actions. |

Authorization is specific to the PR, text and action. Keep holds through handoffs and fresh test results. A material change in the claim or requested action needs reconciliation. Do not infer permission for another PR, a body edit, a Jira post, a branch update, approval or merge. Follow the current workspace restrictions on self-review.

## Write for the person changing the code

Before drafting or posting, read the current workspace **Maintainer Interaction / Review Phase**, `env/agents.md` **Maintainer-Facing Voice**, and the applicable [comment formula](https://github.com/nick-boss-tech/solr/blob/coordination-ui/comment-formula.md). That last link is the historical wording reference. Check the current workspace for a successor. It is never a board writer or a grant of posting authority.

For GitHub PR reviews, the skill disclosure rule takes precedence over the historical reviewer attribution. Start a multi-sentence comment with this line and a blank line.

```markdown
🤖 *AI text below*
```

A one-sentence comment needs no disclosure line under the current formula. Omit the historical parenthetical reviewer attribution. Never claim Nick personally reviewed a change from an AI pass. The human-review checkbox belongs to opening a PR, not an inline comment. Jira uses its own markup and disclosure rules if separately authorized.

- Give the trigger and the user-visible consequence. Make one specific request or ask the one decision maintainers own. A short example can replace a paragraph of mechanics. Keep deep traces in the archive.
- Use plain contributor language. Avoid em dashes, corporate phrasing, implied joint authorship, private process words, and references to internal hosts, board records or credentials. State what was checked accurately. Don't report a predicted run as an experiment.
- Put each distinct finding on a relevant changed line. A deletion can have a left-side anchor. Use the current patch path, side and line. Reserve top-level text for concerns that genuinely span the change. Keep exact identifiers and links.
- If an author or reviewer already covered the point, avoid a duplicate. Reply once when there is material new evidence and the reply is authorized. For a fix, give the commit, the result and any remaining limitation. Do not edit existing comments without direction.

## Preflight and readback

1. Refresh the head, diff, checks, conversation, reviews and inline threads. Revalidate each anchor after any push. Check for an equivalent published comment and for pending comments that would be submitted together. If an unrelated pending comment would be submitted too, preserve it and explain the conflict to Nick. Get direction before deleting, editing or including that draft. The approved comments retain their authorization. If the finding is already fixed or covered, tell Nick and omit stale text.
2. Prefer [gh api for inline reviews](inline-reviews.md). Stage all approved comments on one pending review pinned to the current head, even for one finding. Verify every comment and stop here for staging. Use the browser if requested or explain the specific API limitation that requires it.
3. For an authorized submission, submit that exact review with `COMMENT` by default. Use `REQUEST_CHANGES` only on explicit direction. Verify contents and event first. Top-level conversation comments have a separate endpoint and no review event.
4. Read back the stored review and every associated comment. For **Comment** expect `COMMENTED`. For **Request changes** expect `CHANGES_REQUESTED`. For a staged review verify pending state only. For a top-level comment verify its own stored text and URL. Check body, path, side, line, submitted commit and current head. If a write timed out or the state differs, check what landed before any retry.
5. Report the actual state, review and thread URLs where available, head, material missing proof and remaining actions. Record the outcome in the review. If a public finding weakens, tell Nick promptly and prepare a correction in the existing thread. Follow current authorization rules for publishing it.

When reconciling threads, follow the workspace's resolution authority. Resolve only Nick's own fully addressed findings when authorized. Leave partial fixes open, state what remains and report permission blockers. Never resolve someone else's thread. Closing a thread cannot establish overall readiness.

## Narrow standing exception for an offered fix

Consult root **PR review follow-ups after a clean gate** before relying on the exception. It covers a factual offer of already reviewed fixes. It never covers an initial finding merely because a reproduction succeeded.

Use it only after reading the actual [Linux receipt and evidence](evidence-and-linux-gates.md) for the exact offered fork head, reconciling the live PR and ancestry, and checking all required tests, formatting, build and negative proof. Resolve any scope concern, unexplained failure or reviewer objection first. A specific hold overrides the exception. If all conditions hold, use the existing authorization without another approval round.

Follow the root procedure for the pinned diff, safe pull-in commands, relevant proof and limitations, local draft, top-level post and readback. Skip obsolete offers where the fix is already incorporated. Archive the public link, time, heads and evidence and add the board report. [The recorded offer on PR 5232](https://github.com/apache/solr/pull/5232#issuecomment-6423638209) illustrates the scope. Never copy its proof counts to another change.
