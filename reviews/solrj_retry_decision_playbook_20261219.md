# SolrJ retries: decision and pivot playbook

**Working notes · 19 December 2026 · AI-assisted**

Use this alongside the [engineering field guide](solrj_retry_engineering_field_guide_20261219.md).
The guide maps the current code and evidence. This document helps us respond
when maintainers choose a different goal.

## Start with the decision, not an exception name

For each request to change direction, record:

1. The behavior to change and the behavior to preserve.
2. The retry boundary: endpoint, shard route, complete Cloud request, or
   server-to-replica forwarding.
3. The required outcome for a known-unsent attempt and for an applied update
   with a lost response.
4. The request and body types in scope, including concurrent writers.
5. The evidence that would distinguish the proposed design from its closest
   alternative.

A generic `IOException`, `ClosedChannelException`, HTTP 503 or a request
type alone does not answer all five questions.

## Available directions

These are alternatives to discuss. They are not all implemented or proven.

| Direction | Goal and potential benefit | Cost or unanswered question | Minimum evidence |
| --- | --- | --- | --- |
| **A. Current conservative Cloud guard** | Stop whole-request replay after a route may have applied. Keep existing retry paths where the guard finds all relevant routes unsent. | Some split updates now fail on a first-route 503. An error leaves the caller to reconcile partial work. The general path and transport gap remain. | Exact-head route, safe-refusal, lost-response and 503 controls, plus full check. Verify the caller-visible failure and state refresh. |
| **B. Guard only after known partial success** | Preserve more first-route 503 recovery. | A route with an unknown outcome can already have applied. Retrying the batch without a successful response can still duplicate work. Parallel routes may be in flight. | A write-applied/response-lost case, plus a 503 that precedes any actual send. Show which cases may replay and why. |
| **C. Retry only the failed shard** | Recover B without resending completed A. | Must account for every B endpoint attempt, request-body reconstruction, state changes, leader movement, interruption, deadlines and later operations. A generic 503 does not itself prove B did no work. | Verify A=1, B=1, success and no second A attempt on a transient B failure. Repeat across stale state, changed leader, multi-endpoint ambiguity and an applied-but-response-lost B. |
| **D. Explicit request replay policy** | Let a request or caller state when replay after an unknown outcome is acceptable. | Defaults, compatibility, custom request classes, admin requests, one-shot writers, concurrency and version checks need a contract. A policy does not prove delivery or recreate a body. | Test defaults and opt-in for query, admin, replacement, increment, delete and stream. Include a concurrent write, exact-version conflict and `_version_=1`. Test each retry layer separately. |
| **E. Improve transport classification** | Recover more single attempts that the transport can prove unprocessed. | The proof is per attempt. A stream known unprocessed is not necessarily covered by the existing no-bytes-written marker. It does not account for other shards. | Run paired real controls for known-unsent and applied/response-lost attempts. Capture protocol, callback order, exception chain, attempt count and server state. |
| **F. Server-side deduplication** | Explore a stronger guarantee across ambiguous client outcomes. | Requires an explicit identity, storage, retention, replication, failure and client contract. It is a larger design, not a property of the current client patch. | Design and fault tests for duplicates across failover, expiry, concurrent requests and partial batches. Specify the actual guarantee before calling it exactly once. |

There is no single choice that makes arbitrary writes safe and always
available after an unknown outcome. The application may be the only party
that knows whether replay is acceptable.

## If a maintainer asks us to change focus

### “Preserve 503 recovery”

First ask which recovery must remain automatic: a single endpoint, one shard
with alternatives, or an entire multi-shard request. The current candidate
already preserves existing handling for a single direct route, but can stop a
split request on the first 503.

Compare A, B and C above with the same starting data. Include:

- A 503 before any shard applies, followed by a successful retry.
- A succeeds, then B returns 503 and would succeed on another attempt.
- B applies its update and the response is lost.
- Sequential and parallel dispatch with the actual endpoint attempt history.

Record the caller result, all counters and per-route sends before any manual
retry. A successful response with A=2 is a failure of the duplicate-write
objective. A caller error with A=1 and B=0 is an availability cost that needs
an explicit contract.

A real server shutdown response is stronger evidence than a synthetic 503,
but the earlier HTTP/1.1 fixture forced endpoint order and its baseline timed
out in teardown. Repair or replace that baseline before treating it as a
passing comparison. Do not infer that every server 503 is pre-execution.

### “Keep random replica failure coverage”

The merged [PR 5098](https://github.com/apache/solr/pull/5098) changed a
recovery test to target leaders. David identified the lost
[randomized guard](https://github.com/apache/solr/pull/5098#issuecomment-7776975230).
Our current healthy unpreferred-routing test allows either endpoint, but it
does not put a down replica in that path. Two earlier controlled cases in
[recovered XML](https://github.com/nick-boss-tech/solr/blob/29bf1b2e86034c208a9a468d450bc60a937d932a/recovery-r5/TEST-org.apache.solr.cloud.RecoveryRoutingObservationTest.xml)
did reach an alternate after selecting a cut follower. The selection was
forced, and the fixture used one shard and an ordinary add.

Keep the recovery test's purpose separate from a new client failover test.
Use real endpoint selection with one replica unavailable and an eligible
alternate. Record selected endpoints, whether the first attempt was actually
unsent, the final caller result and the stored value. Pair it with an applied
write whose response is cut. The pair must show both useful recovery and no
silent replay after an ambiguous result. Keep a negative control that prevents
the alternate from being tried.

If the randomized case does not select the down endpoint in a run, mark that
observation as unexercised. Add a controlled endpoint-order case for a
reproducible assertion rather than claiming probability guarantees coverage.

### “Solve the HTTP/2 closed-channel problem first”

[The reported experiment](https://github.com/apache/solr/pull/5098#issuecomment-7833242264)
found a recurring no-document outcome for a specific immediate proxy close.
It is a reason to investigate, not a rule that all closed-channel errors are
unsent.

First reproduce the exception, negotiated protocol, callback order and server
state. Then vary the cut to include a request applied before response loss.
Investigate a documented Jetty ordering guarantee or a controlled interleaving
for `onRequestCommit`. Distinguish no bytes written from an HTTP/2 stream
that the peer identifies as unprocessed. Check sync and async paths
separately. Coordinate classification changes with
[PR 4829](https://github.com/apache/solr/pull/4829).

Do not broaden an update retry merely by matching a general exception class,
message, or HTTP/2 shutdown stack. That could move an ambiguous write into the
retry path.

### “Make policy request-specific”

Start from [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341),
but test its assumptions. A full replacement can overwrite an intervening
write. Repeating a delete-by-query can affect newly matching documents. An
iterator or custom writer may be consumed. `_version_=1` checks existence
and does not by itself identify one exact version.

Decide whether the API expresses application consent to duplicate effects,
body repeatability, or both. Define defaults for existing subclasses and
separately define the known-unsent exception. A claim that one request is
replayable does not show that a split batch's routes have the same outcome.
Include compatibility and migration notes before changing defaults.

### “Make the PR smaller”

Keep the demonstrated two-shard regression, a successful safe-recovery
control, and the applied-response-loss control needed to describe the safety
boundary. Move broad transport experiments or timing-heavy diagnostics to a
separate branch if maintainers prefer. Preserve a readable record of their
limits and links.

Before removing a test, state what observation it supplies and where that
observation will remain. Avoid presenting a synthetic injected failure as a
full network reproduction. Re-run gates on every new source head.

### “This overlaps PR 4829”

Our [public comment](https://github.com/apache/solr/pull/4829#issuecomment-5920255594)
said we would wait for that PR before deciding on remaining request-level
policy. The user has since directed us to advance the focused Cloud change
and reference that prior work. The open draft's last GitHub update was
30 September 2026, as checked on 19 December. That does not establish why it
has been inactive or whether its author has stopped working on it.

Credit Chan Chan's transport-classification work and link the earlier review.
Explain that this candidate records Cloud route outcomes and does not implement
the transport predicates. PR 4829 also changes Cloud retry decisions, so the
scope overlaps. Re-read its current diff before submission. Compare the
implementations on the same base with the same tests before claiming one fixes
or fails a case in the other.

Offer the focused Cloud candidate for review without making PR 4829's merge a
prerequisite. Maintainers may prefer to integrate the regression or guard
there, keep separate patches, or change the order. The candidate has no
public request-policy API.

## Evidence needed for every changed design

| Question | Passing observation | What does not settle it |
| --- | --- | --- |
| Does a completed route repeat? | Counters and attempt history show the duplicate on a suitable baseline or mutation and one effect on the candidate. | A final document count, a generic exception, or a test that never reaches the fault. |
| Does safe recovery still work? | A known-unsent first attempt reaches an eligible alternate, with one final effect. | A successful request that never hit the failed endpoint. |
| Is an ambiguous write protected? | Server state proves the first effect happened before response loss, and no unintended second attempt occurs. | A connection error without a server-side observation. |
| Does stale-state handling work? | Change the leader or state version, observe refresh, then verify the next independent write reaches the correct route. | Only counting a provider read. |
| Is the caller contract stable? | Record exception type, causes, interruption, partial results and any remaining in-flight work. | A failure assertion without the exception chain or timing. |
| Does the test detect the defect? | The same test fails for the intended reason on a suitable baseline or focused mutation, then passes on the candidate. | A setup failure, timeout, skipped assertion or a different test copy. |
| Is the proposed head ready? | Receipts pin the full commit and commands, with logs, XML, skips and a complete check. Human review is recorded. | Green results from an earlier source head or a report without its evidence. |

The earlier sequential mutation is useful evidence for one guard. It does not
prove every failure path. If a pivot changes that guard, the test oracle or
the relevant source behavior, create a new exact-head negative control.
Otherwise explain why the earlier one still applies and its limits.

## Current choices and open decisions

The current branch chooses A provisionally. It does not require maintainers to
accept A as the final design. The main open choice is how much first-route
503 recovery to preserve when the complete batch outcome is uncertain. The
other open choice is how maintainers want to coordinate the overlapping
Cloud changes in PR 4829 and the broader request policy.

Keep the current branch, Linux results and this decision history identifiable
when preparing an alternative. A source change needs a new commit and a new
exact-head gate. A public reply or upstream PR needs the user's authorization
and should reflect the coordination already on record.
