# SolrJ retry change: engineering field guide

> [Retry index](solrj-retry-index.md) · For the original replica cut, see the [Jetty admission and commit trace](solrj-jetty-connection-liveness-20261221.md) and [legacy Cloud retry comparison](solrj-apache-jetty-replica-cut-20261221.md). For an acknowledged update, see the [later outage review](solrj-update-outage-r2-review-20261221.md).

**Working notes · 19 December 2026 · AI-assisted**

Start with the [maintainer brief](solrj_retry_maintainer_brief_20261219.md) for the two-shard example,
the availability regression and the choices a reviewer can challenge.
The [cache review](solrj_retry_cache_review_20261219.md) compares PRs 5098, 5519 and 4176.
It records a source conflict with PR 5484 and the behavior to test if
the two cache changes are combined.

This guide tracks what the current Cloud retry candidate changes, why we chose
it, and what remains uncertain. Use the [decision playbook](solrj_retry_decision_playbook_20261219.md)
when a reviewer asks us to change its focus. The
[PR draft](solrj_retry_pr_body_final_candidate_20261219.md) is the short
version for a future submission. The [wishlist audit](solrj_retry_wishlist_audit_20261219.md)
tracks completed work. The [race and proof matrix](solrj_retry_races_proof_matrix_20261219.md)
tracks tested behavior and remaining gaps.

The [r8 cache experiment](solrj_stale_404_decision_20261219.md#the-r8-experiment)
is on a separate branch. It tests whether a writer can avoid old core
addresses after observing a collection replacement. Linux proof is pending.
The candidate and results below refer to r6.

The candidate is fork commit
[`93ae9643f4f062adf2bb50558c0016d252f44f38`](https://github.com/nick-boss-tech/solr/commit/93ae9643f4f062adf2bb50558c0016d252f44f38),
based on Apache main commit
[`9bc9b0b167a336a5090169ea623ef63502762c6c`](https://github.com/apache/solr/commit/9bc9b0b167a336a5090169ea623ef63502762c6c).
It is a review candidate, not a verified or accepted fix. No upstream PR has
been opened for it. Read the live gate board before making a status claim.

## The issue in one picture

An application sends one update with two atomic increments. The counters
start at zero. Cloud routes one increment to each shard.

```text
                    Original update
                    /             \
           route A                 route B
       A applies: 0 -> 1        B attempt fails
                    \             /
                     Cloud sees a failure
                             |
                 Existing outer retry can
                 resend the original update
                    /             \
           A applies again       B later succeeds
              1 -> 2               0 -> 1
                             |
                  Caller can see success
```

This is a silent duplicate if the application intended one increment on each
shard. The [sequential baseline trace](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L3086-L3097)
and [parallel baseline trace](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/routing2.log#L1001-L1012)
record A=2, B=1 and caller success. The fixture performs a real write to A
and injects B's fault at the client load-balancer boundary. It uses one
endpoint per route. It proves that this constructed sequence can duplicate
a write. It does not establish production frequency or prove a particular
network failure caused the original CI symptom.

A different failure can leave the same client error with two possible server
outcomes: the server never received the update, or it applied the update and
the response was lost. That ambiguity exists even for one shard.

## Where the retry decision is made

```mermaid
flowchart TD
  App[Application update] --> Cloud[CloudSolrClient]
  Cloud --> Route{Direct routing possible?}
  Route -->|Yes| Split[One request per shard route]
  Route -->|No| General[General request path]
  Split --> LB[LBSolrClient]
  General --> LB
  LB --> Http[HTTP client and transport]
  Http --> Server[Solr endpoint]
  Http -. delivery signal for one attempt .-> LB
  LB -. possible endpoint failover .-> Http
  Split -. route failures reach Cloud .-> Cloud
```

| Boundary | Question | Important limit |
| --- | --- | --- |
| HTTP transport | What can this client establish about one attempt? | A closed connection alone does not prove whether a write ran. A local commit callback is not a server acknowledgment. |
| Load balancer | Should this route try a different endpoint? | An unsent signal for B says nothing about A. The final exception may not describe every endpoint tried. |
| Cloud request | Can Cloud send the original request again? | It must account for successful, failed, unknown and still-running routes, plus later operations. |
| Application | What should happen after an error? | The exception does not undo successful writes. Blindly resending the whole batch can duplicate them. |
| Server-to-replica | How does Solr forward and recover a distributed write? | This is a separate retry boundary. Client evidence alone does not prove its behavior. |

See [Cloud direct routing and dispatch](https://github.com/nick-boss-tech/solr/blob/93ae9643f4f062adf2bb50558c0016d252f44f38/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L318-L457),
[LB failure handling](https://github.com/nick-boss-tech/solr/blob/93ae9643f4f062adf2bb50558c0016d252f44f38/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L633-L697)
and the [Jetty commit listener](https://github.com/nick-boss-tech/solr/blob/93ae9643f4f062adf2bb50558c0016d252f44f38/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L503-L558).

## Four questions before repeating work

1. **Delivery:** What establishes that each relevant attempt did not run?
   A transport failure can leave the answer unknown.
2. **Body:** Can the actual request writer produce the body again? An
   iterator, stream or custom writer can be one-shot.
3. **Effect:** If an earlier attempt did run, is repeating it acceptable?
   Atomic increments can double. A replacement can overwrite a newer write.
   A repeated delete can remove a document created after the first delete.
4. **Scope:** Does the evidence cover an endpoint, a shard route, or the
   complete request? A per-endpoint answer cannot establish a batch outcome.

These questions are related but independent. A repeatable body does not make
an ambiguous increment safe. A known-unsent endpoint does not establish the
outcome of an earlier attempt to a different endpoint.

`RequestNotSentException` has a specific [no-bytes-written contract](https://github.com/nick-boss-tech/solr/blob/93ae9643f4f062adf2bb50558c0016d252f44f38/solr/solrj/src/java/org/apache/solr/client/solrj/RequestNotSentException.java#L23-L29).
A protocol signal that a peer did not process a stream is a different
statement. Do not reuse the marker for that signal without resolving the
contract and consumers.

## What the candidate actually does

The change is in `CloudSolrClient`. Its private
[`RoutedUpdateFailure` marker and helpers](https://github.com/nick-boss-tech/solr/blob/93ae9643f4f062adf2bb50558c0016d252f44f38/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L248-L315)
carry a decision from direct dispatch to the outer retry handler. They do not
add a public request policy or a new transport classifier.

| Situation in the direct update path | Candidate behavior | Consequence |
| --- | --- | --- |
| Sequential, several routes, a prior route returned success | Stop the outer whole-request replay when a later route fails. | A completed route is not resent by that outer retry. The caller gets a failure. |
| Sequential, several routes, first route fails | Let existing retry handling consider it only if the helper classifies the failure as unsent and the route has exactly one eligible endpoint. | An eligible existing retry may recover before any route has succeeded. It is not a promise of recovery. |
| Parallel, several routes | Wait for the submitted futures. The helper requires a failure for every route and an unsent classification for each before allowing existing retry handling. | A success or ambiguous failure blocks whole-request replay. Error collection order does not make a different shard safe. |
| Waiting for a parallel route is interrupted | Restore the interrupt and stop outer replay. | Submitted work can still finish after the caller stops waiting. |
| A commit-like parameter or delete-by-query request fails after direct routed work | Stop the outer replay, including when there was only one routed shard. | Earlier routed writes are not repeated by the outer handler. |
| One direct route fails | The multi-route guard is not applied to that route failure. Existing handling remains relevant. | Do not describe the patch as a universal no-retry rule. |
| Direct routing returns no routes or uses the general path | The multi-route guard above is not reached. | This PR does not establish safety for every update type or client path. |

For a route to qualify as unsent, the helper requires one endpoint, rejects a
cause chain containing `SolrException`, and accepts a root
`ConnectException`, a root `UnknownHostException`, or a
`RequestNotSentException` in the chain. This is the candidate's conservative
classification, not a new proof that every underlying transport signal is
correct. It does not track an arbitrary sequence of endpoint attempts.

The marker reaches the
[outer handler](https://github.com/nick-boss-tech/solr/blob/93ae9643f4f062adf2bb50558c0016d252f44f38/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L788-L796),
which refreshes or invalidates state where indicated and returns a failure
instead of entering the usual retry catches. It preserves a
`SolrException` cause; other causes are wrapped in `SolrServerException`.
Check caller-visible exception type, causes and interrupt status in any
redesign. A cache refresh request is not proof that the next write used the
correct new leader.

### The 503 tradeoff

A 503 response does not, by itself, establish that every relevant attempt was
unsent. The candidate can return a 503 for a split request on its first route,
even before any shard is known to have succeeded. That reduces automatic
recovery in some cases.

This matters because [PR 5315](https://github.com/apache/solr/pull/5315)
intentionally widened Cloud's 503 handling for graceful shutdown. A separate
controlled [HTTP/1.1 shutdown test](https://github.com/nick-boss-tech/solr/blob/03673d931876d22def75f211ef96316b0cea52c4/recovery-20261218/shutdown503r5.xml#L4-L21)
observed single-route recovery and a split-request 503 with both counters at
zero. It forced endpoint order. The
[baseline trace](https://github.com/nick-boss-tech/solr/blob/6f971fb185bab603921b390f26687ac38b1223db/recovery-20261218/shutdown503r5base.xml#L16-L25)
shows a successful retry, but that run timed out during teardown. It is an
observation, not a passing baseline test. Neither run proves HTTP/2 or
randomized-routing behavior.

## What the evidence can and cannot establish

| Evidence | What it supports | Boundary |
| --- | --- | --- |
| Two-shard baseline traces above | Whole-request replay duplicated a real increment under injected route failures. | One endpoint per route, controlled injection, earlier base. |
| [Final-head core receipt](https://github.com/nick-boss-tech/solr/blob/a1683db3991d3e6579314e2b74a2dd4bcdd3dcc6/records/receipt/solrj-cloud-pr-core-tests-linux-r6-20261219-receipt.json) | 21 core cases passed with no skips. Both transient split-update traces show A=1, B=0 and a caller error. All 41 evidence-manifest hashes match. | Route failures are controlled injections. The real refusal and response-loss controls cover separate, single-shard cases. |
| [Earlier candidate core log](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/boundary.log#L81-L105) | 25 core tests reported success at an earlier head. | Aggregate output does not identify each permitted outcome. It is not a final-head gate. |
| [Sequential mutation trace](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/mutation.log#L549-L560) | Removing the sequential completed-shard check allowed A=2 again. One of three selected cases failed. | This is a focused negative control on an earlier head, not proof for every path. |
| [Recovered routing XML](https://github.com/nick-boss-tech/solr/blob/29bf1b2e86034c208a9a468d450bc60a937d932a/recovery-r5/TEST-org.apache.solr.cloud.RecoveryRoutingObservationTest.xml) | Two single-shard cases selected a cut follower, then reached the leader and returned success; the write was visible on the leader. One used a fresh client and one a warmed client. The XML checksum matches its manifest. | The fixture forced preference. It does not prove random selection, reuse of a particular TCP connection, multi-shard partial-failure recovery or final-head behavior. |
| [Replica failover report](https://github.com/nick-boss-tech/solr/blob/3682170a3062bf84d4b69c0a803f39a08989ad69/records/report/solrj-replica-failover-linux-r3-20261218.json) | The agent reported five passing cases on an earlier test branch, including refusal and lost response. | The published report summarizes XML; the final branch changes executor setup. The healthy unpreferred-routing case does not prove failover from a down randomly selected replica. |
| [Six SolrJ suite report](https://github.com/nick-boss-tech/solr/blob/3682170a3062bf84d4b69c0a803f39a08989ad69/records/report/solrj-cloud-solrj-suites-linux-r3-20261218.json) | The earlier suite command reported success. | It does not supply per-case proof for the final head. |
| [Saric's HTTP/2 experiment](https://github.com/apache/solr/pull/5098#issuecomment-7833242264) | He reported 33 unmarked closed-channel failures in 200 rounds; the second document was absent in those 33. | That sample does not prove all matching failures are unprocessed. This Cloud guard does not fix that transport gap. |

The final candidate tests include a real refusal control and a response-loss
control. They also include synthetic route failures. Read each test before
claiming it models a real shutdown, every replica order or every transport.
The final-head [core](https://github.com/nick-boss-tech/solr/blob/e0b63386975b385cb4ae36d866d1128b09d075ce/records/assignment/solrj-cloud-pr-core-tests-linux-r6-20261219.json),
[SolrJ](https://github.com/nick-boss-tech/solr/blob/e0b63386975b385cb4ae36d866d1128b09d075ce/records/assignment/solrj-cloud-pr-solrj-tests-linux-r6-20261219.json),
[non-test check](https://github.com/nick-boss-tech/solr/blob/e0b63386975b385cb4ae36d866d1128b09d075ce/records/assignment/solrj-cloud-pr-root-check-linux-r6-20261219.json)
and [complete check](https://github.com/nick-boss-tech/solr/blob/e0b63386975b385cb4ae36d866d1128b09d075ce/records/assignment/solrj-cloud-pr-complete-check-linux-r6-20261219.json)
ran on the candidate head. Core passed 21 tests, SolrJ passed 55, and the
non-test check passed. The complete check failed with 15 reported test
failures. A paired test then found five stale-route 404 failures on the
candidate and none on its exact parent. The [receipt review](solrj_r6_gate_receipt_review_20261219.md)
and [404 decision note](solrj_stale_404_decision_20261219.md) map the evidence.
The [exact-parent mutation](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solrj-cloud-pr-mutation-linux-r6-20261219.json) remains queued. Check the live board for later results.

## What maintainers have said

- David Smiley said the merged test change hid a real client robustness
  problem and that [random replica selection itself provides coverage](https://github.com/apache/solr/pull/5098#issuecomment-7776975230).
  He asked for [SolrCloud expertise before merging](https://github.com/apache/solr/pull/5098#issuecomment-7777234927).
  Our healthy any-replica test does not yet replace the lost down-replica
  recovery coverage.
- [PR 4829](https://github.com/apache/solr/pull/4829) addresses transport
  classification and overlapping Cloud retry decisions. On 19 December it
  was still open as a draft at
  `84ebe75e482516bfda9ef4a39fa09340e79086fe`. Its scope and eventual
  outcome can change.
- Our [public comment](https://github.com/apache/solr/pull/4829#issuecomment-5920255594)
  said we would hold the related work and wait for PR 4829 before deciding
  on remaining request-level policy. That was our stated plan, not a
  maintainer-imposed dependency. On 19 December, the user asked to advance
  the focused Cloud patch and credit the earlier work instead. The draft had
  last been updated on 30 September. Our current plan is to proceed with the
  Cloud candidate, disclose the overlap, and invite coordination. Do not claim
  the inactive PR was abandoned or that its author agreed to this change.
- [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341) proposes a
  request-level retry contract. The ticket's operation table and its claim
  about all positive versions are proposals to review, not proven guarantees.
  In particular, `_version_=1` is an existence condition, not an exact-version
  check. Replays must also account for concurrent writers and one-shot bodies.
- David's reply mentions SOLR-18431, whose actual issue concerns replica
  properties. He also names SOLR-18341 and SOLR-18402. Treat a digit
  transposition as a plausible interpretation, not a confirmed correction.

## Current boundaries and next evidence

The candidate does not claim exactly-once execution, repair the HTTP/2
closed-channel race, add server-side deduplication, or retry a failed shard
alone after partial success. It also does not establish that the current
`onRequestCommit` ordering rules out every dangerous interleaving.

Before calling the candidate PR-ready, read the final-head Linux receipts and
per-test artifacts, review the changed code and exception behavior with a
human, and address the first-route 503 tradeoff and upstream review comments.
The PR branch has no changelog fragment. Solr [leaves the choice to
contributors](https://github.com/apache/solr/blob/9bc9b0b167a336a5090169ea623ef63502762c6c/dev-docs/changelog.adoc#L124-L130) and
[allows a follow-up](https://github.com/apache/solr/blob/9bc9b0b167a336a5090169ea623ef63502762c6c/dev-docs/changelog.adoc#L16-L26).
The change affects callers who retry errors. See the [proposed release
note](solrj_retry_wishlist_audit_20261219.md#final-verification).

## Related working documents

- [Decision playbook](solrj_retry_decision_playbook_20261219.md): alternatives,
  maintainer requests, and evidence needed for each pivot.
- [Earlier issue map](solrj_update_retry_issue_map_20261218.md): background,
  transport signals and operation examples. Its status and assignments are
  historical.
- [Earlier design choices](solrj_retry_design_choices_20261218.md) and
  [premise audit](solrj_premise_audit_20261218.md): design history and
  challenges.
- [PR draft](solrj_retry_pr_body_final_candidate_20261219.md): submission
  summary. Update it when evidence or the candidate changes.
