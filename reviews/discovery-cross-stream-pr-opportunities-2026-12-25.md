# Field discovery, capability discovery and writable upgrades: PR opportunities

**Follow-up, 25 December.** The [expanded assessment](upgrade-solrj-roadmap-extensions-2026-12-25.md)
revises the priorities below. [MCP issue 343](https://github.com/apache/solr-mcp/issues/343)
already proposes the description join in candidate 2. [Solr PR 5552](https://github.com/apache/solr/pull/5552)
proposes derived copy sources relevant to candidate 1. Start with a stored
copy whose list may change even when coverage matches, and a separate
comparison of conditional writes during a rewrite.

25 December 2026 · AI-assisted research, not an implementation or upstream
proposal. Board snapshot `5c11f4707c7a9820a967e2cfc5dadd22e14c0994`; archive
base `fa09298260530a5790fe4fbbd97160d94c64f684`. Apache main was observed at
`004522363321349776d0082f0573027d718d536b`. Overlap searches are bounded by
available GitHub/Jira search, the pinned sources and their descriptions; absence
from search is not proof nobody is working on an idea.

## Existing work, before proposing more

* The [dev-list field-discovery proposal](https://lists.apache.org/thread/krj5cw1g1tc9yjbjkqpkjtg7fnlkc5g2)
  seeks filtered field coverage and safer statistics. Our [fork prototype](https://github.com/nick-boss-tech/solr/blob/f42d0a7c60b1660e66016b88d3254244e889ce16/dev-docs/discovery-fields-prototype.md)
  is single-core, requires `distrib=false` in Cloud and has bounded/cooperative
  limits. Its current fork tip was `f42d0a7c60b1660e66016b88d3254244e889ce16`.
* The earlier community thread's MCP gap has changed: [solr-mcp PR 288](https://github.com/apache/solr-mcp/pull/288)
  merged a Luke-based `list-fields` tool. Its description says it reports
  dynamic bases, flags and some document counts; it describes version-dependent
  distributed coverage and unavailable counts for some field structures. The
  open [solr-mcp PR 314](https://github.com/apache/solr-mcp/pull/314), head
  `b177c615bb89879d108f5c1263275bd900b20d2e`, proposes passing schema metadata
  through `get-schema`. Neither establishes filtered field coverage. Do not
  duplicate these or imply that MCP cannot list dynamic fields today.
* Our [PR sequence](writable-upgrade-2026-12-24/pr-sequence.md) already proposes
  A1/C3 (lost-reply test and observer), C1/C2 (delivery tests and a proven
  mismatch), and C4 (operation metadata). [Roadmap O7](writable-upgrade-2026-12-24/upgrade-coordinator-roadmap.md)
  proposes a static OpenAPI lookup-metadata pilot, with runtime capability
  discovery only if a measured gap remains. The [6D assignment](https://github.com/nick-boss-tech/solr/blob/5c11f4707c7a9820a967e2cfc5dadd22e14c0994/records/assignment/writable-upgrade-r6d-contract-20261225.json)
  already covers typed upgrade/status contract and defers U7. These are planned
  work, not completed upstream PRs or fresh proposals.
* [Upgrade PR 5406](https://github.com/apache/solr/pull/5406) is the author's
  open draft, head `fb359bdaf521d9ab09bab56e8f4a3159e8b69ff8`. Its description
  says collection orchestration and preflight for inactive shards, down
  replicas and aliases remain to come. Its author prioritizes correctness and
  has discussed V2 help. Do not present a second coordinator or topology
  preflight as independent unowned work.
* [Solr PR 4829](https://github.com/apache/solr/pull/4829) addresses transport
  classification and portions of retry behavior; [PR 5543](https://github.com/apache/solr/pull/5543)
  is a dropped-connection reproducer. A new broad retry classifier would overlap.

## Candidates outside those boundaries

### 1. Field-aware upgrade risk inventory: investigate first

**User story.** Before an in-place rewrite, an operator wants to identify fields
whose original input may not be reconstructible and inspect copy-field targets,
dynamic fields and update-chain assumptions. The fork's [upgrade path](https://github.com/nick-boss-tech/solr/blob/3ba93ef8d8700945b28ce0ac49e2ff53ec394cc7/solr/core/src/java/org/apache/solr/handler/admin/api/UpgradeCoreIndex.java)
reads stored fields and decorates selected DocValues; the [scope review](index-upgrade-scope-review-2026-12-23.md)
already identifies copy-field limitations. A filtered field inventory could
help focus that analysis, while the schema provides declarations.

**Smallest slice.** Build a read-only diagnostic fixture/report on an exact
candidate head. Compare declared fields and dynamic rules, observed physical
field names, stored/DocValues properties, copy mappings and update-chain facts.
Return concrete observations and reasons for unknowns; do not declare an index
safe. First demonstrate that the output changes an operator decision and that
current schema, Luke and segment APIs do not already answer the same question.
The existing PR's planned topology preflight is distinct but may grow to cover
schema restrictions; coordinate with its author before a separate upstream PR.

**Required controls.** Stored-only, DocValues-only and neither; a dynamic field;
copy destination supplied directly versus populated by copy; old segments and
changed schema; incomplete discovery and custom processing. Compare the report
with the *actual reconstructed document* and final per-copy values. A field name
may map to multiple physical fields; deleted/hidden data and missing visibility
are not proof of absence. The relevant feature may be documentation or a
focused upgrade test rather than a new endpoint. Risk: a simplistic warning can
mislead or alarm on a harmless schema; real use and useful classification need
demonstration.

### 2. Joined field catalog for agents: distinct MCP follow-up

**User story.** An analyst sees an actual dynamic field, e.g. `price_eur_d`,
and wants the matching schema rule, descriptive metadata and evidence of what
is known about data coverage in one view. Present `list-fields` facts beside
`get-schema` metadata, including the source and freshness of each; do not infer
inheritance or claim that human-supplied metadata describes every dynamic name.

**Boundary and overlap.** PR 288 already lists actual names and dynamic bases;
PR 314 already proposes schema metadata. A follow-up would join those outputs,
not replace either. Prefer an example or client-side composition first. A new
tool is justified only if the join and uncertainty handling materially help
consumers; coordinate with PR 314's author. This is a plausible new consumer
experience, not evidence the existing tools are broken.

**Required controls.** Explicit, dynamic, empty and unmapped fields; conflicting
or missing metadata; older Solr, unsupported metadata, unavailable counts and
one failed input. Preserve shard/core scope, count accuracy and partial status;
do not show missing counts as zero. Check authorization for both source reads,
metadata exposure and payload limits. Test multi-shard and older Luke behavior.
This is useful beyond upgrades but does not certify upgrade eligibility.

### 3. Comparable discovery snapshots: test or client utility, not an oracle

**User story.** A migration operator wants an inexpensive before/after signal
that a population or field coverage changed unexpectedly. Prototype a small
client-side snapshot and comparison against equivalent disposable restores,
using whichever existing discovery surfaces are actually available.

**What is new.** Field listing supplies one observation; this supplies a
comparison envelope: same concrete collection identity, filter, source,
scope, version, per-shard coverage, timing, accuracy, partial/failure state and
schema fingerprint. Explicitly return incomparable when inputs differ or are
incomplete. Do not add a server endpoint before demonstrating a need. The
[shell acceptance checks](writable-upgrade-2026-12-24/shell-acceptance.md)
already require matched workloads and per-copy verification; this would be an
optional broad diagnostic layer, not a replacement for that work.

**Controls and limits.** One field loses coverage, one value changes while
counts stay equal, concurrent writes, uncommitted/stale searchers, missing
shard, unknown counts, changed filter/schema and incomplete result. Some exact
consistency may require quiescence or a supported consistent snapshot; otherwise
say the data can legitimately move. A mismatch does not prove the upgrade
caused it, and a match cannot prove values, versions, deletes or durability.
Drop this idea if ordinary existing query comparisons are equally usable.

### 4. Runtime capability evidence: narrow refinement of existing O7

This is **not an additional independent PR yet**. Form a concrete rolling-node
or disabled-handler case that static OpenAPI and existing endpoint inspection
cannot answer. Compare per-target version/registration, configured availability,
authorization and staleness; a response from a random entry node is not proof
all target nodes support a feature. Distinguish unsupported, forbidden, absent
and unknown. A capability check has a time-of-check/time-of-use gap and must
never authorize a retry after an ambiguous write. Unknowns stay unknown.

The smallest deliverable is a test and decision note against [O7](writable-upgrade-2026-12-24/upgrade-coordinator-roadmap.md)
and the [V2 draft](writable-upgrade-2026-12-24/v2-command-discovery-jira-draft.md),
not a general endpoint. If current APIs suffice, document their use and stop.

## Suggested order and limits

Start with candidate 1 as an evidence-gathering slice on a disposable fixture,
in coordination with the upstream upgrade author. In parallel, candidate 2 can
be assessed as a client/agent experience using existing tools, after inspecting
PR 314's latest revision. Candidate 3 should start as a tiny example and be
dropped if it adds little. Candidate 4 belongs under existing O7, not a second
workstream. None is an approved public API or ready-to-submit patch. The
snapshot's 6B report records a failed first gate and a pause for base safety
investigation; consult later board records before drawing current execution
conclusions. No tests, live operations, assignments or upstream posts were made.
