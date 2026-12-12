# Proposed title: SOLR-16398: Migrate core recovery and update APIs to JAX-RS

**Draft for Nick.** Base: `apache/solr:main`. Head: `nick-boss-tech:solr-16398-core-commands-prep` at `e4fb358a4a29647a96b1e25ce20eafdcdf3dacd0`. Linux proof is pending. Refresh all links, heads, proof and discussion before proposing a public PR.

---

🤖 *AI text below* 🤖

Draft status: Linux verification is pending.

https://issues.apache.org/jira/browse/SOLR-16398

## What happens today

**The core recovery, update-buffer and leader-election v2 commands still use the older annotated API framework.** They do not expose the resource-specific JAX-RS routes or generated clients used by migrated APIs.

## What this change does

**Migrate six commands to resource-specific JAX-RS endpoints.** The new routes cover preparation and request of core recovery, shard sync, update buffering and application, and leader-election rejoin. They select the matching existing core operation. The update-buffer endpoints return the operation's core and status fields.

## Proof

**Linux verification is pending.** The planned gate runs parameter mapping, HTTP route and buffer-result tests along with neighboring core-admin, recovery and SplitCore tests. It also generates clients, compiles with Error Prone, runs tidy and module checks. These migrated routes are new, so a fail-before comparison against a base without the routes is not meaningful by itself.

<details>
<summary>Linux verification requested for e4fb358a4a29647a96b1e25ce20eafdcdf3dacd0</summary>

No results are available yet. [Gate assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solr-16398-core-commands-prep-linux-gate-r1-20261212.json). Replace this block with the exact-head receipt and results before opening.

</details>

## A choice to check

**The six commands could be reviewed together or split into smaller PRs.** The ticket discussion recommends one or two APIs per PR. The current branch groups the recovery and update commands with leader-election rejoin and shares the core-operation bridge. Splitting it would reduce each review's size but require separate branches and proof. The current proposal keeps the related commands together. Would smaller PRs be easier to review?

## Limits

**The gate must finish before this draft is ready.** Review its exact counts and skips. The existing SplitCore implementation remains outside this change.

Changelog: [SOLR-16398-core-commands.yml](https://github.com/nick-boss-tech/solr/blob/e4fb358a4a29647a96b1e25ce20eafdcdf3dacd0/changelog/unreleased/SOLR-16398-core-commands.yml)

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
