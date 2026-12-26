# Solr work artifact publication

- Before starting work, identify the assigned fork branch and any approved
  destinations for supporting artifacts. Keep source and task documentation on
  the assigned work branch. Use the designated evidence branch or review
  archive when the outbound patch excludes supporting material.
- Commit and push durable work during the same session. Include code, tests,
  reviews, reports, drafts, handoff notes, and shareable test evidence that
  another agent needs. Push usable progress before pausing or handing off.
- Use private `nick-boss-tech/solr-coordination` / `main` for new board records
  after verifying its activation marker. Public `coordination-v3` is an archive;
  do not post new records there. Link the exact source or evidence commit in
  each private-board record and preserve its record and lease rules.
- Review staged files and outgoing commits before pushing. Keep unrelated
  changes, credentials, local settings, caches, and transient output out of
  Git. Use approved private storage for restricted evidence.
- Push only the approved branch without force. Read the remote branch and
  artifact paths back. Give the next agent the remote branch, full commit SHA,
  and artifact links. If publication is blocked, say what remains unpublished
  and keep the work open.
- Branch publication does not authorize changes to upstream branches or posts,
  edits, or submissions to PRs, issues, or other external channels.

A task is complete once all durable work artifacts have been pushed and the
remote paths verified. For standalone PR reviews and scans without an assigned
artifact branch, use the fork's [`code-review` archive](https://github.com/nick-boss-tech/solr/tree/code-review/reviews).


## Review premises and maintainer decisions

For each code review, challenge the premise of the change and each candidate
finding. Trace the real entry point, configuration, defaults, caller, contract,
base and head, tests, history, and existing discussion as relevant. Distinguish
observed behavior, inference, and unknown usage. A reproduced difference alone
does not establish user harm or that old behavior should be preserved. Rare
security, data-loss, or recovery failures may still be material without a known
affected user; state the impact and uncertainty without inventing frequency.

Make the strongest reasonable case against the finding. When meaning or the
contract is genuinely ambiguous, identify the maintainer's decision, practical
options, tradeoffs, and unknowns. Give a recommendation only as strongly as the
evidence supports, and ask a focused question where maintainers own the choice.
Do not turn minor style or speculative possibilities into required changes.

After showing Nick a review or comment draft, or staging a pending review, offer
an optional second pass on assumptions, realistic use, ambiguity, and maintainer
choices. Perform it when requested and report any changes or remaining limits.
If it was already requested, do not ask again. A direct instruction to submit an
approved comment remains authorization to proceed; an existing hold still
applies. If a review is already public, say so and offer reassessment. Public
clarifications still follow existing authorization rules.

Example: a matched probe on PR 5483 showed a child original score changing, but
the old value was the parent's score. Client reliance and the intended contract
were not established, so compatibility and misleading semantics deserved an
explicit maintainer decision. The author changed the PR after the initial
comment; the reviewer later clarified the uncertainty. This historical case is
not evidence about the current head. Details: https://github.com/nick-boss-tech/solr/blob/code-review/reviews/premise-checks.md
