# Where to look in Solr-issues

Use this map for Nick's Solr contribution workspace. Resolve paths from the directory containing `AGENTS.md`, `env/agents.md`, `research/` and `source/`. The root itself is not the Solr Git checkout. Elsewhere, use the available repository instructions and disclose any missing local evidence. Do not infer a private board assignment or write permission from this map.

## Find the current authority

1. Read the workspace `AGENTS.md`, then `env/agents.md`. After a restart do this again and recover the assignment, claim and deliverable. In the root file start with **Live coordination board**, **Agents, work routing, and status** and **PR and Branch Review Bootstrap**. Use the current cutover instructions over legacy examples.
2. For current assignments use the installed `solr-coordination` skill. The live board is `coordination-v3`. Use older boards only for history.
3. For reviews, read `research/branch-reviews/REVIEW-COMMANDS.md`, `research/branch-reviews/README.md`, a recent dated batch and the review sections of `research/research-note-review-guide.md`. The [review workflow](review-workflow.md) explains where the current round belongs.
4. `research/workflow-bootstrap.md` and the root **Workstream maps** lead to prior decisions and neighboring work. Use them for context after locating current work. Consult `research/pr-adjacency/README.md` for an actual adjacency campaign.

## Windows board entry

Use `solr-coordination/references/windows-board.md` in the same skills directory for [commands and tool verification](https://github.com/nick-boss-tech/solr/blob/code-review/reviews/solr-skills/solr-coordination/references/windows-board.md). Follow [the coordination skill](https://github.com/nick-boss-tech/solr/blob/code-review/reviews/solr-skills/solr-coordination/SKILL.md) to reconcile claims, successors and results. If working without that skill, follow the root **Live coordination board** instructions and current board workflow. Reuse a current verified snapshot across review and proof.

## Match the question to the source

| Question | Source and limits |
| --- | --- |
| What is on GitHub? | `research/gh.ps1` for the PR, reviews, threads, checks, remote refs and readback. The wrapper loads credentials. Keep credentials out of URLs, commands and output. |
| What code did the author change? | `research/git-source.ps1` reads objects in `source/`. Use the verified SHA, never the ambient files of a dirty checkout. For a supported Nick-owned ticket branch use `research/review-branch.ps1` as directed. |
| What did the issue ask for? | Apache Jira integration for the issue, discussion, parent and related work. Search GitHub for overlap. A PR can exist without Jira. |
| What was already reviewed? | [Fork review archive](https://github.com/nick-boss-tech/solr/tree/code-review/reviews), dated follow-ups, batch reports and live public threads. Check local worktree state before editing `wt/code-review`. |
| What actually ran? | Use `solr-coordination` for job and receipt matching. Use the [evidence guide](evidence-and-linux-gates.md) to interpret the test results. |
| What may be posted? | Root **Maintainer Interaction / Review Phase**, the current comment formula and [communication guide](maintainer-communication.md). Keep live-cluster access separate under the SecureCRT rules if explicitly needed. |

## Archive without moving the PR

Use the assigned artifact branch or `nick-boss-tech/solr` branch `code-review` for standalone reviews, including no-finding records, drafts and shareable evidence. Keep production patches in their authorized worktrees. Use v3 for coordination records and pointers. Keep credentials, restricted evidence and internal logs out of public artifacts.

Inspect status, staged paths, full outgoing messages and the actual push destination. Follow the workspace identity and metadata rules. For another contributor's work, use descriptive branch and commit names without their issue or PR identifier, URLs or commit SHA. This includes merge messages and trailers. Put source links in the review itself. Preserve concurrent work, use a normal fork push and verify the full remote SHA and artifact paths before handoff. If publication fails, investigate and state exactly what remains local.
