# SolrJ update retries after HTTP/2 shutdown

**Handoff for the engineering lead · 18 December 2026**

Find which failed updates SolrJ can recover without applying an update twice. Deliver a
reproducible transport case and an independent regression for whole-request replay.
A fix for either problem can stand on its own. Report separately whether the original
immediate disconnect is resolved, still ambiguous, or never observed.

## Start here

Give one engineer ownership of D and integration. Start A, B and C in separate
worktrees while D audits the request contract. One engineer can cover all four in
the order B, A, C, D. Linux can recover old evidence immediately. It runs the new
experiments in batches after the developers push the tests. The lead owns the fix
recommendation and any coordination with maintainers.

| Work | Owner | Deliverable | When |
| --- | --- | --- | --- |
| [R · Recover old output](https://github.com/nick-boss-tech/solr/blob/21fb930522a975625d744646b473f3571f38dac7/records/assignment/solrj-transport-event-recovery-linux-20261218.json) | Linux with original workspace | Original XML, callback logs and preflight, or itemized losses | Existing open job |
| [A · Protocol and failover](protocol.json) | Jetty developer | Deterministic GOAWAY and alternate endpoint tests | Now |
| [B · Abrupt disconnect](disconnect.json) | Transport developer | Matched proxy experiments and callback ordering test | Now |
| [C · Partial writes](routes.json) | SolrCloud developer | Persisted counters and route attempts on two shards | Now |
| [D · Replay policy](policy.json) | SolrJ lead | Request semantics matrix, body tests, compatibility choices | Now |
| E · Diagnostic runs | Linux executor | Raw per-case evidence on pinned test commits | Once each batch is ready |
| F · Recommendation and implementation | Lead with relevant developers | Separate decisions and minimal patches with regression tests | After relevant E results |
| G · Verification | Linux executor, then lead | Before/after proof, mutation results and reviewed receipts | After each proposed patch is pushed |

**Dispatch status.** R was unclaimed at [board snapshot](https://github.com/nick-boss-tech/solr/tree/21fb930522a975625d744646b473f3571f38dac7).
A–D are unposted assignment drafts. E–G depend on future source commits.
For each selected draft, refresh [the board](https://github.com/nick-boss-tech/solr/blob/coordination-v3/START-HERE.md)
with `board.py census` and `board.py show <id>`, check owners, overlap and source
refs, then use `board.py post <file.json>` and read it back. Claim before work.
Use the existing R assignment once, with claim path
`records/claim/solrj-transport-event-recovery-linux-20261218.json`. No reruns in R.
Missing old data does not block A–D or justify reconstructing a historical receipt.

## Scope and evidence

Use [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341) as the working
ticket for request policy. [Smiley's reply](https://github.com/apache/solr/pull/5098#issuecomment-7843127261)
also names [SOLR-18431](https://issues.apache.org/jira/browse/SOLR-18431), which
covers a replica property API. A transposition is plausible but unconfirmed.
[SOLR-18401](https://issues.apache.org/jira/browse/SOLR-18401) introduced the
unsent marker. [SOLR-18402](https://issues.apache.org/jira/browse/SOLR-18402)
and [open PR 4829](https://github.com/apache/solr/pull/4829) cover transport
classification. The reviewed PR head was `84ebe75e482516bfda9ef4a39fa09340e79086fe`.
Respect [Nick's public hold](https://github.com/apache/solr/pull/4829#issuecomment-5920255594)
on overlapping policy work. Keep experiments on the fork. Check for updated work
before implementation. This handoff authorizes no upstream posts.

- [PR 5098](https://github.com/apache/solr/pull/5098) merged a leader-first test change.
  [Saric](https://github.com/apache/solr/pull/5098#issuecomment-7833242264) saw
  33 of 200 immediate closes produce an unmarked closed channel with the document
  absent on real-time get (RTG). Neither a missing document at one instant nor
  an exception class proves what happened to every similar update.
- [Transport runs](https://github.com/nick-boss-tech/solr/blob/3c99597ffe152191c20899e30181216b89db10de/records/report/solrj-transport-outcomes-linux-r2-20261218.json)
  reported 3 + 15 passes. The [archived console logs](https://github.com/nick-boss-tech/solr/tree/dcde52b1f61e524a34edf8363443e70f4208f34a/gate-evidence-20261218)
  lack the callback events, XML and full stacks. We cannot say whether applied
  response loss produced Saric's exact error.
- [Two-shard baseline](https://github.com/nick-boss-tech/solr/blob/7fe1280a5c1194b6e973504256dbc07760bc9356/gate-evidence-20261218/obs-baseline.log)
  showed an increment reaching **6** under injected failures. Seven of eight safety
  assertions failed. [Eight reported candidate passes](https://github.com/nick-boss-tech/solr/blob/7fe1280a5c1194b6e973504256dbc07760bc9356/gate-evidence-20261218/obs-candidate.log)
  used a copied test. The integrated branch has no complete proof at its own head.

Read the [source analysis](../solrj-http2-race-design-2026-12-18.md) and
[evidence limits](../solrj-next-decision-2026-12-18.md) for context. The common
diagnostic base is [nick-boss-tech/solr, solrj-retry-reproduction-base](https://github.com/nick-boss-tech/solr/tree/58394005b2cb595be3d4df1e22855ba4ccf7d476)
at `58394005b2cb595be3d4df1e22855ba4ccf7d476`. A–D name starting snapshots.
Create separate output branches. Leave the evidence branches intact.

## What each developer should return

Return a pushed branch and full commit, base, changed files, exact Linux commands,
case names, expected observations and deliberate failure conditions. Keep diagnostic
logging and timing loops out of production patches. No Gradle on Windows.
Use separate test classes or fixtures to avoid overlapping edits. Give the lead one
short result table per branch with links to code and unresolved cases.

### A. Which protocol rejections reach SolrJ?

Start with Jetty 12.1.14's [RetryRequestTest](https://github.com/jetty/jetty.project/blob/jetty-12.1.14/jetty-core/jetty-http2/jetty-http2-tests/src/test/java/org/eclipse/jetty/http2/tests/RetryRequestTest.java).
Use a real HTTP/2 peer to exclude a target stream with GOAWAY. Compare a stream
at or below the last stream ID and abrupt EOF. Track stream IDs, Jetty's own
attempts, the exception reaching `HttpJettySolrClient` and the synchronous and
asynchronous LB paths. Count body reads and applications at both endpoints.
If Jetty already retries, account for it before proposing another retry.
[HTTP/2 section 6.8](https://httpwg.org/specs/rfc9113#GOAWAY) distinguishes peer
processing from bytes written. Keep the no-bytes contract of
`RequestNotSentException` explicit. Treat REFUSED_STREAM separately if testable.

### B. What does the immediate cut actually tell us?

Recreate warm add → proxy close → second add → reopen → direct RTG. Use unique
IDs, 200 immediate, 200 delayed by 1 ms and 30 uncut rounds, reporting actual
counts and timeouts. Compare the common base with Saric's stated
[base](https://github.com/apache/solr/commit/cba5ce4c22eea69b2452387b108a73e5a7edebf3)
using equivalent test-only changes on separately pinned commits. The
[earlier diagnostic](https://github.com/nick-boss-tech/solr/tree/a06580c9a1da7f0dbcbbb153fd5346c3a64b50e6)
failed compilation on mixed-type document constructors. Use `addField`.
The original-base leg was never run. Record instrumentation differences.

Reuse [HttpJettyDeliveryObservationTest](https://github.com/nick-boss-tech/solr/blob/06dba5fd9e191f476f6e5078d21ef096d83d8d15/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/HttpJettyDeliveryObservationTest.java).
Prove application with RTG = 1 while the response is held and the future pending,
then cut, read again before any replay, and distinguish manual replay to 2 from
automatic retries. Fresh refusal should leave 0 and zero commits. Correlate each
failure with callbacks, full stack, client result and server observation.

Separately trace whether a real failure can reach SolrJ while commit notification
is pending after a streamed document has applied. Use a bounded barrier at a real
transport boundary if feasible. Forcing a false flag or delaying a listener by
hand only tests a hypothesis. Record any ordering guarantee that prevents the
interleaving. A timeout or an unrealizable schedule leaves the hypothesis open.

### C. Can a failed shard cause a completed update to run again?

Start with the [eight-method fixture](https://github.com/nick-boss-tech/solr/blob/14abad327ca489e571be808cda74cee8b1e0fb7f/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java).
Keep its single numeric value check via `getFieldValues`. The earlier scalar cast
failed before the important assertions. On two real shards, coordinate a successful
increment before injecting a persistent unsent marker, 503, INVALID_STATE or 404
at the LB boundary. Cover sequential and parallel routing, failure order, mixed
causes, and commit or delete-by-query failure after routed writes. Use a separate
mixed-failure case where one route applies then loses its response. Track every
attempt and the exception returned to the caller.

On persistent second-route failure the completed shard must stay at 1, the failed
shard at 0 and the caller must see the failure. On a transient, genuinely unsent
single-route failure, preserve successful failover and a final value of 1.
Check state refresh and subsequent requests even when replay is suppressed.
Trace [directUpdate](https://github.com/nick-boss-tech/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L243)
through both [outer retry paths](https://github.com/nick-boss-tech/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L732).
Prepare the recovery controls in E using the [earlier fixture](https://github.com/nick-boss-tech/solr/blob/a06580c9a1da7f0dbcbbb153fd5346c3a64b50e6/solr/core/src/test/org/apache/solr/cloud/RecoveryAfterSoftCommitTest.java)
as a reference. Record the selected endpoint, caller-visible failure, retry count
and direct RTG for the failed ID before any manual replay. A leader-first pass
alone does not exercise the failed replica.
Run the equivalent test on the open transport PR in a separate checkout if
compatible. Keep results distinct from the baseline.

### D. Which requests can be reconstructed and safely repeated?

Prepare a table with separate columns for body reconstruction, proven
nonprocessing of this attempt, safety after possible application, and scope
(endpoint, route or entire request). Compare the proposal in SOLR-18341, the
[experimental candidate](https://github.com/nick-boss-tech/solr/tree/f2aa3d0e82dfb569999ecfe010cc371f521f9a83)
and current upstream. Include wrapped requests, iterators, streams and custom
writers that consume data on the first attempt. Check synchronous and asynchronous
paths and propagation into routed requests. Cover queries and admin operations
as controls. An HTTP verb alone cannot express the policy.

Exercise atomic inc/add/set, nested or mixed updates, overwrite=false, a processor
with observable side effects, full replacements and deletes with intervening
writes. Reuse [version probes](https://github.com/nick-boss-tech/solr/tree/0bc0f16823acf220ad8880c9a692f06c6c41c212)
for −1, 0, 1, exact versions and suppressed conflicts. Version 1 checks existence.
Verify final values even on success. Record where a retry could overwrite another
writer or return a conflict after previous success.

## E. Batch the Linux evidence

The lead prepares two diagnostic batches. Combine A+B on one clean diagnostic
commit and C+D on another when compatible. Keep historical and PR comparisons
on their own pinned commits. A blocked comparison need not delay independent
cases. Run related tests together. Do not ask Linux to choose the policy,
modify the sources or assemble a patch from uncommitted files.

| Batch | Run on Linux with JDK 21 | Evidence that makes the run useful |
| --- | --- | --- |
| Transport | `:solr:solrj-jetty:test` and affected LB tests. HTTP/2 cleartext on loopback. Run deterministic controls once on seed `AC04756118EE9E42` and five times on `BB0CB6C97FF4741`. Run the sampling loop separately once per comparison head. | Negotiated protocol, stream, peer and request IDs, timestamps, body reads, all attempts, marker, complete exception chain, RTG before and after. Report unobserved races explicitly. |
| Cloud and policy | `:solr:core:test`, `:solr:solrj:test` and relevant Jetty version probes. Run the routing matrix and policy controls. Exercise `RecoveryAfterSoftCommitTest` with reused vs fresh clients and any-replica vs leader-first routing in a diagnostic fixture. | Route to shard mapping, injected fault, completed phases, counters, refreshes, attempted endpoints, returned error and skips. Separate real socket faults from injected LB failures. |

For each exact source head, prepare a new v3 gate and assignment with the same
job ID. Pin repository, branch, full SHA, base, phase, supersession, literal
commands, expected cases, claim and receipt paths. Verify the remote head and
read both records back. Send `board.py handoff <gate-id>` with links, board SHA
and claim status. The [old transport gate](https://github.com/nick-boss-tech/solr/blob/21fb930522a975625d744646b473f3571f38dac7/records/gate/solrj-transport-outcomes-linux-r2-20261218.json)
shows the command format. Its test selection covers only the old job.

**Executor instructions.** Claim the job, check prior processes and locks,
serialize builds on the host, heartbeat each leg and verify a clean checkout.
Capture head, diff, JDK, command, working directory, timestamps, exit and
stdout/stderr. Before the next invocation, copy fresh JUnit XML, Gradle test
output files and event logs into a directory unique to that leg. Confirm events
and method counts there. Preserve failures, missing output, skipped and unrun
cases. Push the archive with SHA-256 manifest, verify paths at the remote commit,
then post a per-command `records/receipt/<job-id>-receipt.json` and report.
A console pass without required artifacts leaves the affected conclusion open.

## F. Decide which changes the evidence supports

| Observation | Lead's action |
| --- | --- |
| A proves a typed rejection reaches SolrJ without an internal retry | Prototype bounded endpoint failover for a reconstructible body. Require zero first-peer applications and exactly one alternate application. Test whether the immediate cut ever yields this signal. |
| An unsent marker appears after verified application | Preserve the exact trace and prioritize correcting the classification. Suspend reliance on that marker for the affected path. |
| Abrupt closure is indistinguishable before and after application | Treat delivery as unknown. Keep automatic replay off for unsafe updates. Do not classify all closed channels as unsent. |
| C confirms completed work repeats | First prevent whole-request replay after possible partial success, including stale-state and post-route branches. Preserve cache refresh, useful failure detail and safe single-route recovery. Evaluate retrying only failed routes separately. |
| Ordinary replacements or deletes remain ambiguous | Give maintainers the tradeoff between conservative failure, explicit opt-in and last-write-wins retry. Show the concurrent-write examples. State the proposed default and compatibility cost. |

The lead should decide whether the evidence supports a narrower fix independently
of the policy discussion. Explain any remaining failures in Saric's scenario.
If transparent recovery of arbitrary applied increments is required, scope durable
server-side deduplication separately. No exception classifier establishes exactly-once
execution. Keep this distinct from leader-to-replica distribution retries.

## G. Verify before handing back a patch

1. Pin a clean base with regression tests, the proposed production head including
   those same tests, and an isolated negative control that disables just the new
   guard. Compare test hashes. Require the intended persisted-value or attempt
   assertion to fail before and with the guard removed. A setup failure cannot
   establish that the regression test detects the bug.
2. Run the applicable E cases on the fixed head along with the existing Jetty,
   LB sync/async, Cloud cache/routing, wrapper and recovery tests. Use
   `./gradlew tidy` and `./gradlew check -x test -Pvalidation.errorprone=true`
   separately from focused tests. Record exclusions. A changed tree requires
   a developer repair, new pushed commit and replacement gate.
3. Lead verifies each receipt, manifest, test event and source ref. Hand back a
   separate verdict for immediate disconnect, typed rejection, applied response
   loss, partial routing and request-policy compatibility. Include links, full
   SHAs, before/after values, limits and the exact decision still owed by
   maintainers. Keep the production branch experimental until its own proof passes.
