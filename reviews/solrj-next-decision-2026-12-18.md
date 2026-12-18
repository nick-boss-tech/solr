# SolrJ retry investigation: next decision and discriminating evidence

Status: design investigation, not a validated production fix. Source review uses
base `58394005b2cb595be3d4df1e22855ba4ccf7d476`, experimental candidate
`f2aa3d0e82dfb569999ecfe010cc371f521f9a83`, and the live transport PR head
`84ebe75e482516bfda9ef4a39fa09340e79086fe` as read on 2026-12-18. The
[evidence assessment](solrj-gate-evidence-assessment-2026-12-18.md) records
previous gate limits and links to the raw logs. This note supersedes the old
internals map's statement that version-condition jobs had not yet run.

## The concrete risk

SolrJ's Cloud client can split one update into shard requests and then do a
separate non-routable operation, such as a commit. A failure reported for one
route is not a delivery result for all the other routes. In the pinned base,
`directUpdate` collects parallel futures, or stops sequential processing on an
exception; its caller can retry the original request on a communication
failure or 503. Separately it may retry on an invalid-state or 404 result.
Source reading establishes that the replay path exists, subject to actual
exception shape, routing and state. It does not by itself establish a duplicate
in a live execution or how frequently users encounter it.

The consequence can be a repeated atomic increment on a shard that already
completed. A failure of a later commit can create the same *scope mismatch* even
with one update route: the commit's failed endpoint attempt is not proof that
the earlier update was unsent. An ordinary full-document replacement has a
different tradeoff: the Solr consistency guide permits retry under a
last-write-wins model while acknowledging a concurrent write may be overwritten.
Neither case is a transaction across shards.

Separately, Isaric's [proxy experiment](https://github.com/apache/solr/pull/5098#issuecomment-7833242264)
observed an HTTP/2 closed-channel error with the second document absent in
33 of 200 rounds. The request-commit callback is a client-side signal, not a
server application acknowledgment. A known-uncommitted attempt and an
ambiguous committed attempt must be distinguished; an exception's stack alone
does not establish which side of server application it occurred on. The
recovery log we received reproduces the same exception shape on a routed
request, but did not check the original failed update with real-time get.

## Current code and coordination

The open [transport classification PR](https://github.com/apache/solr/pull/4829)
at the head above has `mayReplay = non-update || wasRequestUnsent(exc)` in
the outer Cloud retry. Its cause-chain predicate can describe one failed route
without proving another route did not apply. The PR leaves the INVALID_STATE /
404 retry separately in place. Our [existing public follow-up](https://github.com/apache/solr/pull/4829#issuecomment-5920255594)
already raised the multi-route issue and said we would hold overlapping policy
work. No additional public communication has been authorized here.

The `f2aa...` candidate is an experiment, not a recommended upstream patch. It
guards known multi-route and post-route failures against whole-request replay,
adds an opt-in ambiguous retry, and preserves some single-route unsent retries.
Its integration run failed in the test counter reader before 10 important
assertions; it has no complete green gate. It also infers a replayable body
for an `UpdateRequest` without a document iterator, which is not proof that a
custom request writer can recreate bytes or side effects. Its INVALID_STATE /
404 handling and parallel error aggregation deserve independent review. Do
not merge this branch into the other contributor's PR or present it as proven.

The historical [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341)
classifier considered `_version_ > 0` guarded. Code treats version 1 as
existence-only, so repeating an atomic increment can pass twice. The worker
reported four server-version probes and one old-classifier probe green; their
console summaries and checksums were recovered, but the canonical receipt,
per-case output, fresh XML and full preflight are still missing. If the named
tests ran as reported, they support the version-1 counterexample; they do not
show that the current candidate uses that classifier.

## Recommendation to develop, not yet a final design

1. Preserve transport classification as an endpoint-local fact. Use a
   genuinely unsent indication to fail over a reconstructible individual
   route at the load-balancer boundary. Do not turn one route's exception
   into proof that an entire split update was unsent.
2. Audit every outer whole-request retry branch, including communication,
   503, INVALID_STATE, 404, sequential and parallel aggregation, and the
   post-route phase. A conservative first safety option is to return partial
   failure rather than automatically replay an update when another route may
   have completed. This changes existing availability behavior and needs a
   maintainer decision and compatibility discussion; it is not a claim that
   the old implementation always duplicates.
3. A more available option is retrying only a specifically identified failed
   route when non-delivery and body reconstruction are proven. That requires
   retaining route outcomes, handling concurrent in-flight routes, preserving
   error semantics and considering post-route operations. It is development
   work, not just a flag or an exception-type switch.
4. Keep ambiguous replay policy separate. Automatic replay of documented
   last-write-wins updates, explicit opt-in/opt-out, and conservative failure
   each have usability and compatibility costs. Examine document content,
   `overwrite=false`, delete-by-query, custom processors, intervening writers,
   mixed requests and streaming writers before proposing a default. Exact
   versions greater than one can reject replay but may produce a conflict;
   suppressed conflicts can conceal a rejected operation. Version 1 alone is
   not an exact-match guard. No client-only policy supplies exactly-once
   semantics for arbitrary updates.
5. Investigate whether Jetty offers a documented per-stream refusal signal
   for this exact race. Do not treat GOAWAY, EOF, or every closed channel as
   proof of non-delivery. Even a sound signal only applies to its own stream.

## Next measurement and what it can decide

The diagnostic branch `solrj-multishard-observation` head
`14abad327ca489e571be808cda74cee8b1e0fb7f` adds one test file to the pinned
base. It uses two real SolrCloud shards and injects route or post-route
failures at the LB boundary after an actual successful write. The counter
reader accepts a one-element collection and asserts it contains one number;
it prints IDs, shard mapping, values, attempts and exception before the route
safety assertions, and records the exception chain and single-route control.
This addresses the known gate failure and makes unexpected
results observable. It has not been compiled or run on Windows.

The [Linux assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solrj-multishard-observation-linux-r2-20261218.json)
runs the same eight tests on that base and on the experimental production head
with the diagnostic file copied in, recording the mixed-head status. It
includes parallel and sequential route failures, INVALID_STATE and 503,
single-route unsent control, and failed commit after update. Baseline failures
are possible observations, not an automatic gate failure. If the base repeats
the increment, record exact attempts and final values and identify the retry
branch responsible. If it does not, inspect the exception and path before
claiming the risk is absent. If the candidate differs, verify that it still
preserves the control, then review the implementation and compatibility; this
comparison is not the candidate's exact-head production gate. Independent
fresh logs, XML and hashes are required.

The current real-network response-loss task did not select a test, and the
earlier HTTP/2 diagnostic did not compile. A second deliberately controlled
transport experiment still needs development: (a) a definitely unsent
control and (b) a server-applied update followed by response loss, each with
client callback timeline, exception chain, actual attempt count, RTG before
any replay, and protocol. Compare them with Isaric's loop; do not assign a
worker a stack-only classification question. Add a repeatable one-shot body
control and route/commit ordering checks where they can discriminate a design.
These are separate from the two-shard injected-failure measurement.

Once the transport PR settles, reconcile its actual head and scope, then build
the smallest compatible follow-up rather than a second competing retry stack.
Before offering any production patch, run explicit negative proof on the base,
positive proof at the exact candidate head, and a test or mutation that shows
the protection would fail if removed. A maintainer should decide the default
ambiguous-update contract and acceptable retry/availability tradeoff.

## Update: measured partial updates and new transport controls

The worker's [two-shard report](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/report/solrj-multishard-observation-linux-r2-20261218.json)
points to raw evidence at `7fe1280a5c1194b6e973504256dbc07760bc9356`. The
SHA-256 hashes of both [baseline](https://github.com/nick-boss-tech/solr/blob/7fe1280a5c1194b6e973504256dbc07760bc9356/gate-evidence-20261218/obs-baseline.log)
and [candidate](https://github.com/nick-boss-tech/solr/blob/7fe1280a5c1194b6e973504256dbc07760bc9356/gate-evidence-20261218/obs-candidate.log)
logs match the archive manifest. On the reported baseline, each of the six
sequential/parallel route-failure cells recorded applied counter 6, failed
counter 0, six attempts for each route, and the reported exception. The
post-route commit failure likewise recorded counter 6, six applied attempts and
six failed commit attempts. The single-route unsent control recorded counter 1,
one failed attempt and one applied attempt. Seven of eight tests failed their
no-replay assertions, as expected for this injected scenario. This is direct
evidence that the test's real servers applied duplicate increments under those
controlled failures, not a measurement of production frequency or proof of
network delivery in the original CI failure.

The candidate console log reports eight tests successful, and the worker says
the diagnostic test was copied onto production head `f2aa...`. That is
encouraging comparison evidence. The current archive does not contain the
individual passing test output, JUnit XML, copied-file comparison, preflight
logs or a canonical receipt, so it does not independently establish all gate
requirements or a green production gate. The candidate comparison is mixed
head even if the copy is later verified.

For the next transport question, test-only branch `solrj-transport-outcomes`
at `79e7efff58e7980e177c7471971c55153f965b99` contains three standalone
Jetty tests. An uncut HTTP/2 increment establishes the setup; a TCP gate then
holds response bytes while a direct real-time-get observes the target
increment, checks the future is pending, and cuts the connection. It records
Jetty request callbacks, the exception chain and the server value before a
deliberate manual replay. The refused-connection control closes the listening
socket and uses a fresh client before observing callbacks and server state.
The proxy covers new as well as existing connections; the applied cell requires
the target to reuse the single warmed connection. The test registers Jetty
listeners through the existing factory and does not change product code.

The [transport assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solrj-transport-outcomes-linux-r1-20261218.json)
requests exact-head Linux tests, a five-iteration repeat, raw event timelines,
fresh XML and output files. At assignment time, the tests had not been compiled
or run; the compile failure and repair are recorded below.
They use a standalone Solr server and an injected TCP gate; they do not on their
own reproduce the original immediate-close race or prove a general HTTP/2
delivery rule. The assignment calls for serialization with the earlier job.

### Transport gate compile failure and repair

The [r1 report](https://github.com/nick-boss-tech/solr/blob/d1ed3b78ff9692ee2893dac45a214c3a72bd13cc/records/report/solrj-transport-outcomes-linux-r1-20261218.json)
records a compilation failure and says the repeat was not run. The
[archived raw log](https://github.com/nick-boss-tech/solr/blob/8479fe71bf95aecaa19f83c26049abd7381791f8/gate-evidence-20261218/transport-1.log)
has SHA-256 `4a10059b1ce8fb5835d605de4b807bd77ae2ce0bf5c17d325e74fd2e2022c250`,
verified against the manifest. It shows **two** `-Xlint:try` warnings at lines
138 and 182 for explicit `close()` on a try-with-resources variable; `-Werror`
stopped `compileTestJava`. No delivery test ran, so there is no new evidence
about Jetty's behavior. At the checked board snapshot, these were reports, not
canonical receipt records.

Test-only repair `06dba5fd9e191f476f6e5078d21ef096d83d8d15` uses a named
`cutNetwork()` operation at both intentional fault sites; the proxy's
automatic `close()` calls that same operation for cleanup. The replacement
[r2 assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solrj-transport-outcomes-linux-r2-20261218.json)
pins the new head and requires the r1 executor and host locks to be checked
before running. The repair was not yet verified when that assignment was
posted. No conclusions about delivery or the production candidate follow from
the earlier compiler result.

### Transport r2 result and evidence gap

The [r2 report](https://github.com/nick-boss-tech/solr/blob/3c99597ffe152191c20899e30181216b89db10de/records/report/solrj-transport-outcomes-linux-r2-20261218.json)
states that the repaired diagnostic head ran successfully: three tests on seed
`AC04756118EE9E42` and 15 with `tests.iters=5` on `BB0CB6C97FF4741`. The
[first](https://github.com/nick-boss-tech/solr/blob/dcde52b1f61e524a34edf8363443e70f4208f34a/gate-evidence-20261218/transport2-1.log)
and [repeat](https://github.com/nick-boss-tech/solr/blob/dcde52b1f61e524a34edf8363443e70f4208f34a/gate-evidence-20261218/transport2-2.log)
console logs confirm those counts and successful builds. Both logs' SHA-256
hashes were verified against the published manifest. The branch ref still
matched the reported test head when checked.

The successful console output does not include individual test results,
`DELIVERY_EVENT` lines, exception chains, test XML, preflight commands, or a
canonical receipt. Thus the report's `gate-green` label is not independently
substantiated against all the gate's evidence requirements. If the named
methods actually ran at the reported head without skips, their source
assertions entail that the warm connection negotiated HTTP/2, the server's
increment was visible before the proxy cut, the pending request was not marked
`RequestNotSentException`, and a deliberate subsequent increment raised the
counter from one to two. The fresh-connection control accepted either a
`ConnectException` or an unsent marker, and asserted no commit callback and
counter zero. Those statements are conditional on the reported method/head
identity; the console summaries alone do not show the exact exception, callback
ordering, per-method results or attempt counts. In particular, they do not
establish that the response-loss error was the same `ClosedChannelException`
stack seen in Isaric's independent immediate-cut experiment.

The [recovery assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solrj-transport-event-recovery-linux-20261218.json)
asks the Linux worker to locate and publish the original Gradle output files,
XML, command/preflight records and source status without rerunning tests. It
requires honest per-seed attribution and explicit disclosure if earlier output
was overwritten. The original gate's canonical receipt is still absent at this
snapshot.

Design implication, conditional on those tests: a post-commit transport
failure cannot be made safe for arbitrary updates merely because a similar
failure sometimes occurs before delivery. Keep endpoint-local proven-unsent
failover separate from whole-request retry, and keep the request-body
repeatability and update replay policy explicit. The real two-shard baseline
observation independently shows the risk of promoting one failed route into a
whole-request replay. Whether ordinary last-write-wins additions should retry
on ambiguous failures remains a compatibility and maintainer decision; these
tests do not choose that policy or fix Isaric's scenario by default.
