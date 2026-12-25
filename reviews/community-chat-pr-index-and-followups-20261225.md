# Community chat: related PRs and follow-up ideas

25 December 2026 · Research index · Dates and statuses checked against GitHub in UTC.

The supplied transcript discussed schema metadata, filtered field discovery, security reporting and reviewer recognition. It named SOLR-18674 but did not enumerate the PR numbers below. These are related PRs identified by follow-up research, not a claim that every PR was mentioned in the chat. The list is a research index, not an exhaustive inventory or a statement of deployed release availability. A merged PR may not be present in a particular deployed Solr version.

## Schema metadata and consumers

The discussion asked how people, agents and plugins could learn what a field represents, including dynamic fields and provenance. Schema metadata describes declarations; it is not evidence that a field appears in indexed documents or that its values are reconstructible.

| PR | What it adds | Opened | Merged / state on review |
| --- | --- | --- | --- |
| [Solr PR 5403](https://github.com/apache/solr/pull/5403) | Field-level schema metadata, part 1. | 2026-11-27 | Merged 2026-12-01 |
| [Solr PR 5416](https://github.com/apache/solr/pull/5416) | Metadata vocabulary and validation. | 2026-12-01 | Merged 2026-12-04 |
| [Solr PR 5430](https://github.com/apache/solr/pull/5430) | Schema API exposure of metadata. | 2026-12-03 | Merged 2026-12-09 |
| [Solr PR 5486](https://github.com/apache/solr/pull/5486) | Describes default configsets using metadata. | 2026-12-11 | Merged 2026-12-14 |
| [Solr PR 5494](https://github.com/apache/solr/pull/5494) | SolrJ support for reading and writing schema metadata. | 2026-12-12 | Merged 2026-12-15 |
| [Solr PR 5509](https://github.com/apache/solr/pull/5509) | Derived `solr:` metadata for the schema and Solr's own fields. | 2026-12-15 | Merged 2026-12-17 |
| [Solr PR 5537](https://github.com/apache/solr/pull/5537) | Admin UI support for schema metadata. | 2026-12-18 | Merged 2026-12-21 |
| [Solr PR 5539](https://github.com/apache/solr/pull/5539) | Declares metadata options for v2 field, dynamic-field and field-type APIs so generated SolrJ clients can use them. | 2026-12-18 | Merged 2026-12-19 |
| [Solr PR 5552](https://github.com/apache/solr/pull/5552) | Proposes richer sample metadata, derived `solr:copiedFrom` and provenance for fields added by schemaless mode. | 2026-12-22 | Open |
| [Solr MCP PR 314](https://github.com/apache/solr-mcp/pull/314) | Proposes passing schema metadata through MCP `get-schema`. | 2026-11-26 | Open draft |

PRs 5539 and 5552 were missing from the earlier community index. PR 5552 is especially relevant to the proposed upgrade risk inventory: check its current scope and behavior before proposing another copy-field/provenance mechanism. Its proposed derived information describes schema rules, not whether original source values survive a rewrite.

## Actual fields and filtered discovery

| Work | Relationship to the chat | Opened | Merged / state on review |
| --- | --- | --- | --- |
| [Solr MCP PR 288](https://github.com/apache/solr-mcp/pull/288) | Luke-based listing of actual field names and dynamic bases, with version and field-type limitations on counts and coverage. | 2026-11-15 | Merged 2026-11-24 |
| [Field-discovery discussion](https://lists.apache.org/thread/krj5cw1g1tc9yjbjkqpkjtg7fnlkc5g2) | Community proposal for safer, easier filtered discovery and later statistics, including discussion of overlap with Luke. | — | Discussion, not a PR |
| [Our field-discovery prototype](https://github.com/nick-boss-tech/solr/blob/f42d0a7c60b1660e66016b88d3254244e889ce16/dev-docs/discovery-fields-prototype.md) | Fork prototype for filtered field presence and optional counts. | — | Prototype; not an upstream PR |

The prototype's documented scope is one selected core, with `distrib=false` required in SolrCloud and cooperative rather than hard resource limits. Neither it nor MCP PR 288 establishes complete, safe, collection-wide filtered coverage. Missing counts, partial results and shard coverage must stay explicit.

## Adjacent upgrade work

| PR | Relationship | Opened | Merged / state on review |
| --- | --- | --- | --- |
| [Solr PR 5406](https://github.com/apache/solr/pull/5406) | An upstream contributor's collection `UPGRADEINDEX` draft. Related to our upgrade work; not a field-discovery PR. | 2026-11-30 | Open draft |

Our [two-track plan](upgrade-solrj/README.md) separates upgrade operation and observation from SolrJ document delivery. Coordinate with the author of PR 5406 before proposing overlapping upgrade preflight or orchestration. A field inventory is at most a diagnostic aid; it does not prove upgrade safety.

## Review and security topics from the chat

These are related existing contributions, not evidence the transcript referred to the specific PRs or that further work is unclaimed.

| PR | Relationship | Opened | Merged / state on review |
| --- | --- | --- | --- |
| [Solr PR 5281](https://github.com/apache/solr/pull/5281) | Existing LLM-assisted PR triage for changelog, documentation, upgrade notes and tests. It is not a reviewer-credit or reviewer-matching feature. | 2026-11-03 | Merged 2026-11-06 |
| [Solr PR 5463](https://github.com/apache/solr/pull/5463) | Nick's proposal to flag paths needing extra scrutiny. Adjacent to review support, not reviewer attribution. | 2026-12-07 | Open |
| [Solr PR 5364](https://github.com/apache/solr/pull/5364) | A proposed interim Java4Shell mitigation document, related to the security topic. | 2026-11-18 | Closed without merge |
| [Solr PR 5408](https://github.com/apache/solr/pull/5408) | Adopts Apache Magpie for a security workflow; do not infer it covers every vulnerability or deployment. | 2026-11-30 | Merged 2026-12-14 |

Security claims in the transcript are time-specific and not a current vulnerability assessment. Consult current upstream advisories and the relevant deployment before acting.

## Ideas worth exploring

1. **Provenance-aware upgrade preparation.** On a disposable fixture, combine existing schema/copy rules, PR 5552's behavior if and when available, and actual reconstruction to produce a small evidence table: observed field, matching rule, likely source, what was reconstructed and what remains unknown. Compare with schema and Luke alone. Check direct versus copied values, dynamic rules, old segments and missing fields. Drop a standalone tool if this produces no better operator decision; a test or guide may be enough. Coordinate with PR 5406's author.
2. **A version-aware discovery example for a Spark user.** Show how an operator can use existing field listing and schema metadata to understand columns before configuring a connector, preserving missing, unavailable and partial values. Explicitly check deployed Solr and connector versions, permissions and per-shard scope. Start with a small example; add no endpoint or Spark dependency until it demonstrably helps. The historical Spark–Solr compatibility work used SolrJ underneath; the separate Python HTTP reindex pipeline is not that connector. Field names and matching counts do not prove data or update safety.
3. **Human-controlled reviewer assistance.** The chat proposed recognizing review and suggesting relevant people. First compare existing PR 5281 triage and PR 5463 scrutiny labels, and ask whether a short guide or manually run suggestion is useful. If a prototype is justified, show why a person was suggested and allow correction; avoid automatic mentions, review-quality scoring or treating AI work as human review. Consult maintainers and check existing work before proposing a new workflow. The bounded search in this pass cannot establish that nobody else is working on it.
4. **One upgrade status example, inside existing 6D.** Use a lost-reply walkthrough showing the saved async ID, correct lookup scope, terminal state and unknown/expired status. The existing plan already owns this question; it is not a separate discovery framework or extra roadmap dependency. A missing status is not evidence that a task never ran or permission to resubmit.

The earlier [cross-stream opportunities](discovery-cross-stream-pr-opportunities-2026-12-25.md) contain more detailed controls and should be read alongside this index. Ideas here are not approved new PRs, active assignments or proof of a defect. The read-only board census at `14e10589282c7718ac28abca547d7cc17adb0617` reported existing open upgrade and SolrJ jobs as well as unrelated record inconsistencies; no live job, assignment or plan was modified for this document. No Solr build or live operation was performed.
