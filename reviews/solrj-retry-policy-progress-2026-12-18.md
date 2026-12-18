# SolrJ retry policy: working matrix and Linux handoff

Status: diagnostic preparation, not a production recommendation or a verified fix.
This is a source-based working matrix. The new tests below require Linux results;
no statement here makes an exactly-once guarantee. The coordination hold on
overlapping public policy work in [the transport discussion](https://github.com/apache/solr/pull/4829#issuecomment-5920255594) remains in effect.

## Scope of the decision

Four separate questions are necessary: can the actual writer reconstruct the
body; is this **attempt** known not to have been processed; can this operation
be repeated after an unknown outcome; and does that evidence apply to an
endpoint attempt, one route, or the whole Cloud request? A yes in one column
does not imply a yes in another. A successful response or later RTG is not a
universal statement about a different attempt.

| Request or condition | Body reconstruction | Outcome and replay after possible application | Scope and status |
| --- | --- | --- | --- |
| Query | Normally reconstructible, subject to its writer and custom request | Repeating reads is generally the proposed default, but external side effects and request-specific semantics need consideration | Endpoint; generic request extension cannot be assumed safe solely from its HTTP verb |
| Admin or security request | Request-specific | CREATE, DELETE and similar administrative calls can change state even with GET | Conservative request-specific policy; do not treat GET as a safety signal |
| Materialized full replacement or atomic `set` | Built-in writers can be probed for repeatable serialization; a configured custom writer may consume independent state | Repeating the same value can overwrite an intervening writer; last-write-wins may be an accepted compatibility tradeoff, not exactly-once | Endpoint, route and complete Cloud request have different prior effects |
| Atomic `inc` or scalar `add` | A materialized body can be serializable again | Repeating after application can increment or append again | Do not infer whole-request safety from one failed shard |
| Delete by ID or query | Depends on writer and request | A later recreation or a change in the query's matching set can make replay remove new work | The ticket's unchanged-index idempotence assumption does not cover concurrent writers |
| Nested or mixed update, `overwrite=false`, side-effecting processor | Depends on complete nested data and writer | Operation mix, duplicate documents and processor effects require separate evidence; recursive classification alone does not establish safety | Treat as unresolved until cases are exercised |
| Iterator, input stream, wrapped request or custom writer | An iterator or one-shot writer can be consumed; wrapper and writer behavior matters | A known-unprocessed attempt still needs a reconstructible body for retry | Four reconstruction controls were prepared at `106879d20323d38d9f74262fbd372d82169a72b2`; not yet executed |
| Connection refusal or a valid per-stream unprocessed signal | The body still must be reconstructible | A proven outcome applies to the identified attempt and peer; EOF or closed channel alone does not provide this proof | HTTP/2 GOAWAY can concern a transmitted stream; do not equate it to the existing no-bytes `RequestNotSentException` contract |
| Version `1`, `0`, `-1`, exact positive version | Independent of serialization | `1` is existence, not exact match; `0` imposes no constraint; `-1` is create-only. A specific exact version can reject a repeated write, but conflict suppression can conceal the rejection | Prior worker reported four server probes and a classifier probe green; missing canonical receipt and per-case XML limit that evidence |
| Partial Cloud routing or failure after routed writes | Reconstructing the original body is not proof every earlier route was unprocessed | A later route or commit can fail after a different route completed | Preventing whole-request replay is distinct from retrying one proven-unprocessed route |

The current [ticket proposal](https://issues.apache.org/jira/browse/SOLR-18341)
proposes a per-request `isRetriable` answer, exemptions for connection failures
and positive versions, and content-based update classification. The version-1
case and writer reconstruction are material qualifications. The proposed
`f2aa3d0e82dfb569999ecfe010cc371f521f9a83` candidate is experimental: its
integration proof was incomplete, and a materialized `UpdateRequest` alone
cannot establish repeatability of a configured custom writer. The current
[transport candidate](https://github.com/apache/solr/pull/4829), head
`84ebe75e482516bfda9ef4a39fa09340e79086fe` when checked, is an independent
comparison, not this task's production fix.

## Handoff state

The independent Linux legs are separated by exact source head so that an
unfinished comparison cannot block another observation. Group them into a
transport batch and a Cloud/policy batch, serializing builds on a shared host:

| Batch | Job | Source head |
| --- | --- | --- |
| Transport | `solrj-protocol-diagnostics-linux-r1-20261218` | `ace4659bbbb17451d4e4dca10d08b94a1030e754` |
| Transport | `solrj-disconnect-sampling-linux-r1-20261218` | `2ccf8f0ad61534c2026d257a6cfb1756e3440e27` |
| Transport comparison | `solrj-disconnect-historical-linux-r1-20261218` | `68db8ae6336e7926b160da34440ca5b79ac5a283` |
| Cloud | `solrj-routing-diagnostics-linux-r1-20261218` | `5922875c51906e964ef14fd1b4234292ce5a2489` |
| Cloud comparison | `solrj-routing-comparison-linux-r1-20261218` | `1a8f3cdcd2afbc2ab7d019d0e89832838b69c09d` |
| Policy | `solrj-body-reconstruction-linux-r1-20261218` | `106879d20323d38d9f74262fbd372d82169a72b2` |
| Policy | `solrj-intervening-writes-linux-r1-20261218` | `0bc0f16823acf220ad8880c9a692f06c6c41c212` |

Each job has its own assignment, gate, claim and receipt paths under
`records/` on `coordination-v3`. The two shutdown test files have identical
Git blob `2294a620f549ab8d8a22378abd59539781985326`. The two Cloud
comparison files have identical blobs on both heads. Exact commands, outcomes
and archival requirements are in each gate. Expected baseline assertion
failures are observations; fixture, compile and setup failures are inconclusive.
The earlier original-output recovery job remains separately claimed and has no
report at the checked board snapshot. Reconcile its ownership and process state
before another executor takes over; do not reconstruct its missing receipt.

The body test does not cover the full policy table, and the sampled close does
not prove whether failure can occur after server application while commit
notification remains pending. The old update-semantics job did not run its
named server probes despite a partial report; the new intervening-writes job
requests those cases on a separately pinned diagnostic head. These are
outstanding work, not positive results.

## Decision after the receipts

Review per-case raw evidence before choosing transport and Cloud changes. If a
sound per-stream signal reaches SolrJ, evaluate bounded failover only with a
reconstructible body. Independently, if a completed shard is replayed, consider
a minimal Cloud guard, preserving cache refresh and useful failure reporting;
compare the availability regression with retrying only a known failed route.
Do not classify generic EOF as unprocessed. Ambiguous replay policy and any
deduplication protocol need their own compatibility decisions.

For a selected production head, prepare a new exact-head gate with unchanged
regression tests on base, fix and a narrowly scoped guard-removal mutation;
require the intended persisted-value or attempt assertion to fail before and
under mutation. Include affected Jetty/LB/Cloud tests, `tidy`, and root
`check -x test` with Error Prone, fresh XML and logs per leg, a verified evidence
archive and receipt. A compile failure or a stale/copied test is not a valid
negative control. No such production verdict exists yet.
