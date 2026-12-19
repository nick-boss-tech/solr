# SolrCloud update contract and the retry boundary

Research note, 19 December 2026. The source baseline is Apache Solr commit
[`9bc9b0b167a336a5090169ea623ef63502762c6c`](https://github.com/apache/solr/tree/9bc9b0b167a336a5090169ea623ef63502762c6c).
The diagnostic candidate is
[`63fad0ff02e7ba855fefc5c3d420f10aac2ebb64`](https://github.com/nick-boss-tech/solr/commit/63fad0ff02e7ba855fefc5c3d420f10aac2ebb64).
Statements about that candidate are source analysis unless a receipt is named.

## The contract already has useful words for this problem

The baseline contains the [SolrCloud Update Consistency Model](https://github.com/apache/solr/blob/9bc9b0b167a336a5090169ea623ef63502762c6c/solr/solr-ref-guide/modules/deployment-guide/pages/solrcloud-update-consistency.adoc),
with a companion [Distributed Update Internals](https://github.com/apache/solr/blob/9bc9b0b167a336a5090169ea623ef63502762c6c/dev-docs/distributed-update-internals.adoc).
They entered the baseline through David Smiley's merged
[PR 4716](https://github.com/apache/solr/pull/4716). His PR description says
he wanted more consistency documentation and intended a discussion of
atomicity and idempotency. That is evidence of a maintainer's stated interest,
not approval of our proposed design.

The user-facing page says the unit of atomicity is a document, not a batch:
a multi-document update is not a transaction, earlier documents may be applied
when a request fails, and successful work is not rolled back. It also says
`inc` and scalar `add` are not inherently safe to retry after an uncertain
outcome. These statements make a strong foundation for our explanation. They do
not themselves establish a general SolrJ promise that the client will never
retry, or an exactly-once guarantee.

The [partial-update guide](https://solr.apache.org/guide/solr/latest/indexing-guide/partial-document-updates.html)
describes `inc` as changing the current value and distinguishes atomic
document updates from optimistic concurrency. “Atomic” in that context does
not mean “an increment is deduplicated if a request is delivered twice.”

## Four separate boundaries

| Question | Existing evidence | What to say about our candidate |
| --- | --- | --- |
| What is the logical effect? | A document-level `inc` changes the current numeric value. The consistency page describes per-document atomicity, not a cross-document transaction. | One application of an increment and two applications have different results, even if each application is individually atomic. |
| What does a batch error mean? | The consistency page says some documents may already have been applied. The baseline's [NDJSON guide](https://github.com/apache/solr/blob/9bc9b0b167a336a5090169ea623ef63502762c6c/solr/solr-ref-guide/modules/indexing-guide/pages/indexing-with-update-handlers.adoc#L169-L193) gives a specific streaming example; it is not proof about every update format. | The candidate can return an error after partial work. It does not roll back the applied shard or reveal every operation's outcome. |
| What does success mean? | The consistency page describes leader application and attempted replication. The [replication guide](https://solr.apache.org/guide/solr/latest/deployment-guide/solrcloud-recoveries-and-write-tolerance.html) says an update can succeed with a lower achieved replication factor, `rf`. | The controlled baseline's response was successful despite an increment being applied twice. “Every requested document was applied” is not the same statement as “the logical batch was applied exactly once.” |
| What is safe to retry? | The existing [`RequestNotSentException`](https://github.com/apache/solr/blob/9bc9b0b167a336a5090169ea623ef63502762c6c/solr/solrj/src/java/org/apache/solr/client/solrj/RequestNotSentException.java) describes a particular request not written to the network. The consistency page distinguishes non-idempotent operations from reapplying an absolute value. | A known-unsent shard attempt does not mean the entire logical batch was unsent. Endpoint attempts, other shards, body repeatability and application-level retries are separate boundaries. |

Replication, durability and search visibility are distinct from replay count.
For example, a successful update can have `rf=1`; a regular search may not yet
show an applied update. RealTime Get can inspect a document before a searcher
reopens, but a later read alone does not generally identify which writer or
attempt caused a value, and a route may still be in flight after interruption.

## The controlled example and what it proves

The [baseline trace](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L3086-L3097)
used two shard counters and injected a failure at the load-balancer boundary.
One increment on A was applied; after a whole-batch retry, A was 2 and B was 1,
while the caller saw success. The r6 [candidate trace](https://github.com/nick-boss-tech/solr/blob/0c7c09a1bb47068cccf2c15be05be1b2d40a3532/traces/ROUTE_OBSERVATION.txt)
records cases with A=1, B=0 and an error. Those are real shard effects under
a controlled injection. They do not establish production frequency, that the
particular shutdown in PR 5098 had the same result, or that all retry layers
are covered. The integrated candidate's Linux proof is pending.

This is a stronger framing than “Solr batches should be transactions.” The
proposal aims to avoid a particular silent client replay after partial work;
it does not make a failed batch atomic, prove every effect happened once, or
prevent callers, internal forwarding, processors or other layers from doing
additional work.

## Compare the documented wording carefully

The consistency page states broadly that a successful response means every
document was applied. There are documented configuration exceptions: the
baseline [TolerantUpdateProcessorFactory](https://github.com/apache/solr/blob/9bc9b0b167a336a5090169ea623ef63502762c6c/solr/core/src/java/org/apache/solr/update/processor/TolerantUpdateProcessorFactory.java#L30-L38)
can return status 200 with tolerated per-command errors, and the
[versioning guide](https://solr.apache.org/guide/solr/latest/indexing-guide/partial-document-updates.html#optimistic-concurrency)
shows `failOnVersionConflicts=false` returning success while a conflicting
document is skipped. Do not cite the broad sentence as an unconditional
guarantee across those configurations. Successful response status, response
metadata, per-document outcomes, replica acknowledgement and application
count need separate interpretation.

The consistency page also describes full adds and deletes-by-id as replayable
in terms of their end state, while acknowledging that a replay can overwrite
a newer concurrent write. That is not a blanket guarantee that retry is safe
in the presence of concurrency or arbitrary update processors.

## Version preconditions are useful, but scope matters

The reference guide specifies `\_version_ > 1` as an exact version match,
`1` as “must exist,” a negative value as “must not exist,” and `0` as no
version check. An exact version used in a carefully designed per-document
protocol can reject a repeated update after a successful first application.
A subsequent 409 does not by itself prove which writer changed the document,
and it does not make a multi-document batch transactional.

[SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341) proposes a
request-level retry policy and describes operations carrying `\_version_ > 0`
as an exemption. That is a proposal, not an accepted contract: `1` means only
“must exist,” so it is not an exact-version deduplication precondition. Its
operation table's apparent idempotence also assumes suitable concurrency,
request bodies and processors. The ticket's broader policy is not implemented
by the current diagnostic candidate.

## Maintainer decisions this brings into focus

1. When a split batch has an ambiguous route, is returning an error acceptable
   even when this reduces availability for a 503 or stale route? The r7 and
   streaming findings make that tradeoff concrete.
2. Should the client expose a stable partial-outcome signal, or should this PR
   preserve exception compatibility and document that reconciliation depends
   on the application? See [caller contract](solrj_partial_failure_caller_contract_20261219.md).
3. Is a narrowly scoped Cloud replay guard the right first contribution, with
   transport classification and request-specific replay policy handled
   separately? A caller can still resubmit the entire batch after the guard
   returns; the [cross-data-center source path](solrj_partial_failure_caller_contract_20261219.md#a-real-caller-to-examine)
   illustrates why end-to-end claims must be narrower.
4. Which failure semantics and changed exception behavior need release notes
   and regression tests? Pin success, errors, per-route attempts, direct effects,
   in-flight work and caller retries; do not substitute fixture logs for a
   general exactly-once claim.

David's [PR 5098 comment](https://github.com/apache/solr/pull/5098#issuecomment-7776975230)
also explains why tests using random replica selection matter to him: they can
expose client problems. This supports keeping failure and recovery controls
visible; it is not evidence that he endorsed this particular patch or its
availability tradeoff.
