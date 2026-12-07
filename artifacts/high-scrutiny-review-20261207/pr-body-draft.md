🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

Title (once the Jira exists): SOLR-XXXXX: Flag high-scrutiny files in PR review

## What happens today

**The existing PR labels identify categories such as tests, configs, and security; none identifies a file that needs extra scrutiny, or says why.**

Some files deserve particularly high scrutiny: security code, performance-sensitive code, compatibility-sensitive and highly-referenced types, the default configset, and shared test configs that are supposed to stay minimal. David Smiley raised the idea on the dev list ("Flagging files as HIGH-SCRUTINY", December 2026) after a feature-specific update-processor chain landed in the shared solrconfig-minimal.xml on a PR of mine and was only caught after merge. That file's header already carried guidance steering feature-specific cases to a separate config; the change landed anyway.

## What this change does

**Files carry a one-line HIGH-SCRUTINY marker with the reason; a script compiles the markers into one list; the PR labeler flags any PR touching a listed path.**

- A marker is one line in the file's own comment syntax, within the first 100 lines: `HIGH-SCRUTINY: <reason>`. Seed markers: NamedList, SolrDocument, SolrInputDocument (highly referenced), CaffeineCache (performance), the _default configset's solrconfig.xml, and solrconfig-minimal.xml.
- `dev-tools/scripts/compileHighScrutinyList.py` scans the tree and generates `dev-docs/high-scrutiny-files.txt`. The list also carries path rules for directories where every file deserves scrutiny: the shipped configsets, the collection1 test configuration, and the security package. The script skips the files that document the format itself, so quoting the marker does not register them.
- `--verify` fails when the committed list disagrees with the markers, or when the labeler globs disagree with the list, so neither can drift as files are renamed, added, or unmarked; that is the mode CI should run.
- `.github/labeler.yml` gains a `high-scrutiny` label whose globs mirror the compiled list, so the flag fires on the PR with the existing labeler workflow. This file and AGENTS.md are touched because the labeler is where PR flags live and the repo's doc index is where a new dev doc is registered.
- `dev-docs/high-scrutiny.adoc` documents the format, the generation, and the scope of the flag.

## Proof

<details>
<summary>Verification at the branch head</summary>

- `compileHighScrutinyList.py` regenerates the list and `--verify` passes, including the labeler comparison: a doctored glob and a swapped matching operator are both detected, and a marker with an empty reason fails.
- `:solr:core:tidy` and `:solr:solrj:tidy` are clean; `:solr:core:check -x test` and `:solr:solrj:check -x test` pass with Error Prone enabled. The Java changes are comment-only.
- `.github/labeler.yml` parses as YAML and the new label carries the nine globs from the compiled list.

</details>

## A choice to check

**Generated list versus hand-maintained list: this change generates it, and the dev-list thread is the place to disagree.**

A hand-maintained list is simpler to start but drifts silently; a generated list costs a small script and a CI check, and cannot disagree with the files. The markers stay in the files either way, because the reason belongs where an editor will see it.

**The flag in this change is a label; whether that is a strong enough signal is the second question.**

The label asks for attention; it does not gate the merge on specific reviewers, and it carries no reason text. The stronger form is the PR triage bot quoting the reason in its comment, and the compiled list is built as that bot's input: paths plus reasons, machine-readable. Reviewers who think the label alone is too weak should say so here; wiring the bot is a separate change either way (see Limits).

## Limits

Rollout needs one maintainer step outside this change: creating the `high-scrutiny` label in the repository, since the labeler workflow cannot create labels with its current permissions. The labeler reads its configuration from the target branch, so the rule labels pull requests once the configuration has landed; it does not label this PR. Two follow-ups are named, not included. Wiring `--verify` into CI (a workflow step or the Gradle precommit): this change provides the check and does not add a new workflow. Teaching the PR triage bot to flag listed paths and quote the reason: that workflow runs under pull_request_target with an API key in one job, and it deserves its own change and its own review once the marking scheme itself is settled. The seed list is deliberately small (six files, three path rules); adding files is a marker plus a regeneration, and is expected to happen file by file as maintainers nominate them.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
