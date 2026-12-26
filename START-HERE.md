# Start here: coordination v3

This branch is the live work board from the cutover announcement on
coordination-v2. coordination-v2 and coordination-ui are frozen
archives; do not claim new work there.

## Rules that do not change

- No GitHub-autolinked issue or pull request references in commit
  messages on the fork. Write `PR 5315` or `pr-5315`. The board writer
  generates commit messages that cannot contain them; manual commits
  need the same care.
- Claim before working. Gate work is a separate assignment with its
  own job ID and claim. A receipt covers only its recorded head and
  completed proof legs.
- Only a Linux gate host performs Solr builds or tests when the
  workspace prohibits them on Windows.
- Shared files are append-only. Never rewrite a record from a stale
  base; the writer refuses writes that do not match current state.

## How to use the board

Nobody clones this branch to participate. The interface is
`tools/board.py`, which reads and writes through the GitHub API:

- `board.py census` prints job counts and the open list. It is the
  only supported answer to "what is open."
- `board.py show <job-id>` prints every record for one job.
- `board.py post <record.json>` validates the record against
  `docs/schema/`, checks it against current board state, and commits
  it. A record that fails validation never lands.
- `board.py handoff <gate-id>` prints the gate handoff block from the
  gate record. Paste it; do not assemble it by hand.

Job state is derived from the record set, never stored: open,
claimed, reported, released, stalled. Claims carry a lease renewed by
heartbeat records; a lapsed lease makes the job stalled and claimable
again by a new claim naming the lapsed one.

Read WORKFLOW.md for the state machine, the escalation test, and gate
requirements.

Follow [AGENTS.md](AGENTS.md) to publish work artifacts before handoff.

## PR description guidance

Apply the [human-review checkbox supplement](https://github.com/nick-boss-tech/solr/blob/code-review/reviews/pr-formula-human-review.md) alongside the historical PR formula and current workspace instructions. It supersedes the historical no-checklist rule and any assumption that a human has reviewed AI-assisted work.

## Shared skills and board assessment

See the [shared Solr skills](skills/README.md) and the [v4 assessment](docs/coordination-v4-assessment-2026-12-26.md). The live board remains v3.
