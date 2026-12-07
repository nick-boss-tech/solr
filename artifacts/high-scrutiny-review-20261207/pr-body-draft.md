Title: SOLR-18730: Flag high-scrutiny files in PR review

🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

https://issues.apache.org/jira/browse/SOLR-18730

## What happens today

**The PR labels name categories (tests, configs, security); no label marks a file that needs extra scrutiny, and nothing gives the reason.**

solrconfig-minimal.xml shows the gap: its header steers feature-specific cases to a separate config, a feature-specific chain still landed there on SOLR-16655, and it was caught only after merge. Guidance inside a file reaches the editor, not the reviewer or the committer who merges.

## What this change does

**A file carries a one-line HIGH-SCRUTINY marker with its reason; a script compiles the markers into one list; the labeler flags PRs that touch a listed path.**

- Marker: one line in the file's own comment syntax, in the first 100 lines: `HIGH-SCRUTINY: <reason>`. Seeds: NamedList, SolrDocument, SolrInputDocument, CaffeineCache, the _default solrconfig.xml, solrconfig-minimal.xml.
- [compileHighScrutinyList.py](https://github.com/nick-boss-tech/solr/blob/b8d0132a4ad53386bc50fad50dd03ce7a160eb54/dev-tools/scripts/compileHighScrutinyList.py) generates the compiled list (dev-docs/high-scrutiny-files.txt), which adds path rules for the shipped configsets, the collection1 test config, and the security package. `--verify` fails when the list disagrees with the markers, or the labeler rule disagrees with the list. The design note (dev-docs/high-scrutiny.adoc) documents the format; AGENTS.md gains one index line for it.
- .github/labeler.yml gains a `high-scrutiny` label with the list's nine globs.

## Proof

The Java and XML changes are comment-only, so no test fails before and passes after; the proof is the generator's own checks and the module builds.

<details>
<summary>Linux verification at b8d0132a4ad53386bc50fad50dd03ce7a160eb54</summary>

- `--verify` passes. A doctored glob fails it; a swapped matching operator fails it; a marker with an empty reason fails the scan. Regeneration is idempotent.
- Tidy clean on `:solr:core` and `:solr:solrj`; `check -x test` passes on both with Error Prone enabled.

</details>

## A choice to check

**Generated list, not a hand-maintained one. Was that the right call?**

The markers hold the reason in the file, where an editor sees it. A hand-maintained list is simpler today. It also drifts: a renamed or unmarked file leaves the list wrong, and nothing notices. In order: should the reason live in the file, or only in a central list? If in the file, can the list be trusted to match it without a generator and a check? Yes to the first and no to the second land on the generated list. Recommendation: generate it, as implemented; the cost is one small script and a check CI should run. If the project prefers a central list only, the markers and script can come out and the labeler rule stays.

## Limits

Rollout needs a maintainer step: create the `high-scrutiny` label in this repository; the labeler cannot create labels with its current permissions, and it reads its config from the target branch, so the rule takes effect on later PRs, not this one. Two follow-ups are named, not included: wiring `--verify` into CI, and teaching the PR triage bot to flag listed paths and quote the reason (the list is its input); that workflow holds an API key under pull_request_target, so it deserves its own change. No changelog fragment: this is contributor tooling, and the project's criteria tie entries to changes users or operators notice; one can be generated with writeChangelogPr if reviewers want it.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
