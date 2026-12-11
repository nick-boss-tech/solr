# Solr work artifact publication

- Before starting work, identify the assigned fork branch and any approved
  destinations for supporting artifacts. Keep source and task documentation on
  the assigned work branch. Use the designated evidence branch or review
  archive when the outbound patch excludes supporting material.
- Commit and push durable work during the same session. Include code, tests,
  reviews, reports, drafts, handoff notes, and shareable test evidence that
  another agent needs. Push usable progress before pausing or handing off.
- Use the coordination-v3 writer for board records. Link the exact source or
  evidence commit in the corresponding record. Keep the source branch scoped
  to the work and preserve the board's record and lease rules.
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
