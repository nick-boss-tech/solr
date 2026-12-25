# Community field discovery and the upgrade and SolrJ work

25 December 2026 · AI-assisted source comparison. The community chat notes were
treated as discussion, not instructions or a specification. This is an
assessment, not an upstream proposal or a test result. Board snapshot:
`168eb53075c111786e7864dde177180eb513203a`; review archive base:
`4f04d4962fd3211533a3f8dbe1d5df090a6a9a17`.

## Three kinds of discovery

1. **Field discovery** asks which fields actually occur, and how often, in a
   filtered set of documents. The [dev-list proposal](https://lists.apache.org/thread/krj5cw1g1tc9yjbjkqpkjtg7fnlkc5g2)
   proposes safe defaults, field coverage and later statistics, using `fq`.
   Participants discussed overlap with Luke; this is a proposal, not a
   guarantee of cheap, collection-wide answers.
2. **Schema metadata** describes what fields mean, who owns them or where they
   came from. [SOLR-18674](https://issues.apache.org/jira/browse/SOLR-18674)
   is the umbrella. Its initial description is historical: the resolved
   [Schema API subtask](https://issues.apache.org/jira/browse/SOLR-18680)
   and [SolrJ subtask](https://issues.apache.org/jira/browse/SOLR-18681)
   record later implementation and commits. SolrJ's subtask documents the
   `meta` response and `includeMetadata=true` opt-in; it reports merges to
   main and branch_10x, not availability in every deployed release. Metadata
   is descriptive, not evidence of the contents or recoverability of a field.
3. **Command discovery and observation** asks where a client checks the status
   of an asynchronous operation. Our [unposted draft](writable-upgrade-2026-12-24/v2-command-discovery-jira-draft.md)
   already separates this from data discovery. It proposes documenting ID and
   lookup scope before adding runtime capability discovery. A command ID is not
   an individual document update ID.

## What we already built

The fork's pinned [field discovery prototype](https://github.com/nick-boss-tech/solr/blob/f42d0a7c60b1660e66016b88d3254244e889ce16/dev-docs/discovery-fields-prototype.md)
describes `/discovery/fields` with `q`/`fq`, presence and optional exact counts.
It covers **one selected core**, explicitly requires `distrib=false` in Cloud,
and is not a collection-wide result. Existing configsets must register the
handler; it cannot be assumed available on a given deployment. Its limits on
time, matching fields and concurrent requests are useful design controls but
are cooperative and do not guarantee a fixed load. Partial results and unknown
presence must remain visible. The prototype can expose internal Lucene names
or omit some logical fields. This assessment did not inspect its current branch,
gate or upstream status and does not assert that it is production ready.

## Relevance to the upgrade

An inventory of actual fields plus explicitly requested schema metadata could
help an operator understand an unfamiliar collection, notice sparse fields and
choose representative witness IDs or queries. That is a plausible planning and
diagnostic use, not a demonstrated upgrade feature. Schema attributes and the
upgrade's reconstruction path still need examination: field presence cannot
prove that all required source values are stored/reconstructible, that a
copy-field target can be handled correctly, or that all replicas upgraded.
Counts and presence can match even if values or versions differ.

The [rehearsal handoff](writable-upgrade-2026-12-24/handoff-after-cloud-rehearsal.md)
reports both replicas converged and no eligible old segments after V2 in a
disposable run, with sampled field checks; unpaused write overlap and broader
correctness remain separate questions. The [witness contract](writable-upgrade-2026-12-24/round-six/README.md)
requires ordered events, target versions, acknowledged effects and per-copy
readback. A field-discovery response cannot substitute for those or for policy
restoration and task-state checks. Comparing discovery before and after a
writable upgrade needs matched query domain, visibility/commit timing, scope,
complete results and an account of concurrent writes. It might flag a change;
it cannot by itself attribute it to the upgrade or prove preservation.

## Relevance to SolrJ and task recovery

The schema-metadata SolrJ work is a real client-side intersection with the
community topic, but it concerns schema request/response handling. The
[update-delivery map](solrj-update-delivery-map-20261222.md) concerns routing,
serialization, retries and observed write effects. A field count or semantic
label cannot establish whether an individual update was sent, applied twice,
partly applied or replicated. Even a value readback alone may not reveal the
history of an increment or overwritten intervening write.

The [upgrade coordinator roadmap](writable-upgrade-2026-12-24/upgrade-coordinator-roadmap.md)
uses a saved async ID to observe the original command after a lost reply and
retains unknown outcomes. It distinguishes cluster and node-local lookup,
operation progress and cleanup from write retry safety. It considers bounded
progress and static API metadata only after evidence of a gap. The open
[6D assignment](https://github.com/nick-boss-tech/solr/blob/168eb53075c111786e7864dde177180eb513203a/records/assignment/writable-upgrade-r6d-contract-20261225.json)
is explicitly dependent on prior work and covers this operator contract;
this research does not claim or change that assignment.

## Practical next steps

* Use the field prototype as a separate exploratory inventory only after
  confirming its exact build, registration, authorization, load limits, query
  scope and any partial result. For a multi-shard assessment, do not infer a
  collection result from one core; define a separate shard-aware method first.
* When choosing upgrade test data, inspect schema storage, DocValues, dynamic
  and copy-field behavior and verify actual document values and versions on
  each copy. Keep real old-segment evidence and concurrent-write timing.
* Carry the community's usable, bounded and clear-unknown design principle into
  the existing 6D/U7 discussion. Do not couple upgrade progress or retry
  behavior to the field handler without a concrete demonstrated need.
* If pursuing data discovery separately, compare the prototype with the
  evolving dev-list proposal, including filtered distributed semantics,
  cardinality cost, schema metadata, access control and operator impact. Refresh
  live source and ownership before proposing or implementing anything.

The transcript also discusses vulnerability-page coverage, unavailable CI and
reviewer recognition; these are separate community topics. Treat its apparent
advice on branch updates and vulnerability claims as time-specific discussion,
and verify the current upstream rules or security sources before acting.
