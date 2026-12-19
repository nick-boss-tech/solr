# SolrJ update retries: issue map

> Historical investigation snapshot. For the current candidate and evidence,
> start with the [engineering field guide](solrj_retry_engineering_field_guide_20261219.md)
> and [decision playbook](solrj_retry_decision_playbook_20261219.md).

**Status: investigation in progress.** This map uses the Solr source at
[`58394005b2cb595be3d4df1e22855ba4ccf7d476`](https://github.com/nick-boss-tech/solr/tree/58394005b2cb595be3d4df1e22855ba4ccf7d476).
The Linux diagnostics are still in progress. No production fix has passed the
required verification.

## The problem in one minute

When a connection drops during a Solr update, the client may not know whether
Solr applied the update. A retry can recover an update that never ran. It can
also repeat an update that already ran.

SolrCloud adds another complication. It can split one client request across
shards. One shard can finish before another shard fails. If the client retries
the **whole request**, it can repeat work on the shard that already succeeded.

The investigation therefore has two goals:

1. Recover more updates when the client can establish that a particular
   attempt was not processed.
2. Avoid repeating completed work when the result is unknown or the request
   has already had partial success.

These goals affect availability and correctness. A conservative client can
return an error for an update that never ran. A client that retries an ambiguous
update can change data twice. The right behavior depends on what the client
knows and on the application's tolerance for replay.

## What the client can see

Consider one update, such as “add 1 to `counter`.” The client sends it and the
connection closes. Two timelines can produce an error at the client:

```text
Timeline A: Solr did not apply the update

Client                 Connection                  Solr
  |--- update ------------X                          |
  |<-- connection error                              |  counter stays 10

Timeline B: Solr applied the update, but the reply was lost

Client                 Connection                  Solr
  |--- update -------------------------------------->|  counter becomes 11
  |                        X<-------- response ------|
  |<-- connection error                              |
```

The same kind of connection error does not always tell the client which
timeline occurred. If it retries in timeline A, the counter becomes 11. If it
retries in timeline B, the counter can become 12.

These are illustrative timelines. The investigation has not established that
the original reported exception had both outcomes under the same conditions.
The controlled response-loss test is intended to compare them.

## Where a retry can happen

```mermaid
flowchart TD
    App[Application sends one update request] --> Cloud[CloudSolrClient]
    Cloud --> Split{Can Cloud route the update by shard?}
    Split -->|Yes| Routes[Create a request for each shard]
    Split -->|No| General[Send through the general request path]
    Routes --> LB[LBSolrClient selects an endpoint for each route]
    General --> LB
    LB --> Jetty[HttpJettySolrClient uses Jetty HTTP]
    Jetty --> Solr[Solr node receives the attempt]
    LB -.->|Possible endpoint failover| Jetty
    Routes -.->|Failure can trigger Cloud retry logic| Cloud
```

The exact path depends on the request and its configuration. The diagram shows
the relevant boundaries, not every client or server path.

| Layer | Responsibility in this investigation | Scope of its knowledge |
| --- | --- | --- |
| Application | Creates the update and receives a response or exception. | It knows what it asked for, but an error may leave the result unknown. |
| `CloudSolrClient` | Routes eligible updates to shards. It also has retry paths for communication and stale-state failures. | It must account for **all** routes and any later operations before replaying the original request. |
| `LBSolrClient` | Selects an endpoint and can try another one for certain failures. | A failure signal usually describes one endpoint attempt. It does not establish what another shard did. |
| `HttpJettySolrClient` and Jetty | Send an HTTP request and expose connection or stream failures. | They can supply transport signals for a particular attempt. A client callback is not an acknowledgment that Solr applied the update. |
| Solr node | Receives and processes the update, possibly forwarding work within the cluster. | A server-side forwarding or replica retry is a separate decision from a SolrJ client retry. |

The relevant source is [`CloudSolrClient`](https://github.com/nick-boss-tech/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L243),
[`LBSolrClient`](https://github.com/nick-boss-tech/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L634),
and [`HttpJettySolrClient`](https://github.com/nick-boss-tech/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L505).

## How a partial update can be repeated

Suppose the application sends one request with two atomic increments. The
documents belong to different shards, and both counters start at zero.

| Step | Shard A | Shard B | What the client knows |
| --- | --- | --- | --- |
| 1. Cloud splits the request. | Waiting | Waiting | One original request has two routes. |
| 2. A succeeds. | Counter becomes **1**. | Waiting | A has completed its part. |
| 3. B fails. | Still **1**. | Counter stays **0** in this example. | B's failure says nothing about whether A ran. |
| 4. The whole request is sent again. | Counter can become **2**. | Its result depends on the retry. | The application intended one increment on each shard. |

The same scope problem can occur if the routed writes finish and a later part
of the request, such as a commit, fails. A failure at that later step does not
undo the earlier writes.

In an earlier [two-shard baseline run](https://github.com/nick-boss-tech/solr/blob/7fe1280a5c1194b6e973504256dbc07760bc9356/gate-evidence-20261218/obs-baseline.log),
an increment reached **6** under injected failures. Seven of eight safety
assertions failed. That is evidence from the tested fixture, not a frequency
estimate for production. The failures were injected at a client boundary, so
the run also does not prove which real network error would produce each path.

## What the HTTP/2 symptom tells us

In [the discussion of PR 5098](https://github.com/apache/solr/pull/5098#issuecomment-7833242264),
Saric reported 33 unmarked `ClosedChannelException` failures in 200 immediate
proxy-close trials. A real-time get did not find the second document in those
33 trials. That observation explains why a retry can be useful in this
scenario. It does not prove that every matching exception means an update was
not applied.

An earlier [cluster test log](https://github.com/nick-boss-tech/solr/blob/ddbf76a1a9c1364290fb51d9d3b203687e8adb15/gate-evidence-20261218/map-recovery.log)
also showed a `ClosedChannelException` in a recovery test. That log did not
establish whether the failed update took effect. The earlier transport runs
were reported as passing, but their archived console summaries lack the
callback events, full test XML and stacks needed for the planned comparison.
See the [evidence assessment](https://github.com/nick-boss-tech/solr/blob/33603b36597897eb0acadfd10dc9192bdaee9435/reviews/solrj-gate-evidence-assessment-2026-12-18.md).

There are several different signals to investigate:

| Signal | What it can tell us | What remains to check |
| --- | --- | --- |
| A connection is refused before this attempt is sent. | This attempt did not reach that endpoint. | The client still needs to reconstruct the request body, and other routes may already have run. |
| `RequestNotSentException` | Its documented contract says no part of the request was written to the network. | The investigation must confirm when the Jetty client can safely produce this marker. |
| HTTP/2 GOAWAY excludes a stream above the peer's last stream ID. | The protocol identifies that stream as unprocessed by that peer, even if some bytes were sent. | Tests must show which signal reaches SolrJ and whether another endpoint can be tried safely. |
| EOF or `ClosedChannelException` | The connection or stream closed. | The exception alone does not establish whether Solr applied the update. |

The HTTP/2 rules for GOAWAY are in [RFC 9113](https://www.rfc-editor.org/rfc/rfc9113.html#section-6.8).
Jetty's typed rejection and the ordinary closed-channel path need separate
tests. A known-unprocessed stream also has different wording from Solr's
[no-bytes-written exception contract](https://github.com/nick-boss-tech/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solrj/src/java/org/apache/solr/client/solrj/RequestNotSentException.java).

### The `onRequestCommit` question

The pinned synchronous Jetty client records an `onRequestCommit` callback. It
uses that local flag when classifying some failures. The callback does not say
that Solr applied an update.

The open question is narrower: can a real failure reach SolrJ while that
callback is still pending, after Solr has already applied part of a streamed
update? Source inspection identified the question. The current evidence does
not show that this interleaving can occur, and the new sampling test alone will
not settle it. A controlled transport-boundary experiment or a documented
ordering guarantee is still needed.

## Whether an operation can be repeated

Even when a request can be sent again, its effect may differ from the first
attempt. The examples below assume the first attempt may have applied.

| Operation | What a repeat can do |
| --- | --- |
| Atomic increment | Add the amount twice. |
| Add a scalar to a list | Append the value twice. |
| Replace a document or set a value | Restore the same value, but overwrite a newer change from another writer. |
| Delete by ID | Delete a document that another writer recreated after the first delete. |
| Delete by query | Delete documents that began matching after the first delete. |
| Mixed, nested or custom-processor update | Repeat only some effects or repeat external side effects. Its behavior needs case-specific evidence. |

Solr documents a last-write-wins model for ordinary updates and discusses the
tradeoff when retrying them. That is useful context for compatibility. It does
not make an atomic increment safe to repeat or preserve intervening writes.
See the [SolrCloud update consistency guide](https://github.com/nick-boss-tech/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solr-ref-guide/modules/deployment-guide/pages/solrcloud-update-consistency.adoc).

The client also needs the original bytes or an equivalent body. An iterator or
stream can be consumed by the first attempt. A custom writer can have its own
one-shot input even when the request holds documents in memory. The prepared
body tests examine these cases, but have not produced a report yet.

### Version checks need care

`_version_=1` is an existence condition. It is not a check for one exact
document version. If a document still exists, an increment with that condition
can pass again. A historical retry classifier treated all positive versions as
protected. That shortcut therefore needs correction before reuse.

A specific exact-version condition can reject a repeated write with a
conflict. If conflicts are suppressed, a response can succeed while a
conflicting operation is skipped. Earlier version probes were reported as
passing, but their archived output lacks the full per-case evidence and
canonical receipt. The [evidence assessment](https://github.com/nick-boss-tech/solr/blob/33603b36597897eb0acadfd10dc9192bdaee9435/reviews/solrj-gate-evidence-assessment-2026-12-18.md)
separates those reported results from what the saved logs prove.

## Four questions for every retry

Before retrying, the design needs answers at the right scope:

1. **Delivery:** What proves this particular attempt was not processed? If
   the outcome is unknown, record it as unknown.
2. **Body:** Can the actual writer produce the same request again?
3. **Effect:** If an earlier attempt did run, is repeating the operation
   acceptable to the application, including concurrent writes?
4. **Scope:** Does the evidence describe one endpoint, one shard route, or
   the complete original request and its later operations?

For example, a refusal at shard B can answer question 1 for B's attempt. It
does not answer question 1 for shard A. A repeatable body answers question 2,
but does not make an already-applied increment safe under question 3.

## The work needed for a fix

The proposed [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341)
contract asks each request whether it can be retried after an unknown outcome.
That is a useful policy question. The investigation also needs per-attempt
delivery evidence and a separate decision about partial Cloud requests.

The existing [transport classification PR](https://github.com/apache/solr/pull/4829)
is related work. The fork's integrated candidate is experimental and has no
complete verification at its own head. Its earlier test failures occurred in a
counter reader before the important assertions, so they do not establish
whether the candidate fixes the issue.

The working direction is to keep the decisions separate:

- **Transport:** Identify any reliable signal that an individual attempt was
  unprocessed. Check that a body can be rebuilt before retrying it.
- **Cloud routing:** Prevent a failure on one route or later operation from
  being treated as proof that the entire original update did not run. A
  conservative whole-request guard and a targeted route retry have different
  availability and complexity costs.
- **Policy:** Decide which operations may be repeated when delivery is
  unknown. Include the documented last-write-wins behavior, concurrent
  writers, one-shot bodies and compatibility.

No client-side exception classifier can guarantee exactly-once execution for
every arbitrary update after a lost response. A stronger guarantee would need
a separate server-side deduplication design and its own failure analysis.

## Evidence still needed

The Linux handoff has two batches. The [policy and handoff map](https://github.com/nick-boss-tech/solr/blob/e42a3947bf85684a3f60d8114ec1d62cf2dc080d/reviews/solrj-retry-policy-progress-2026-12-18.md)
links the jobs and their exact source heads.

| Batch | What it should establish |
| --- | --- |
| Transport | Compare GOAWAY, refused streams, abrupt closure, applied response loss and fresh refusal. Record the actual protocol, callbacks, exception, attempts and server observations. |
| Cloud and policy | Measure route attempts and persisted counters on two shards. Check recovery routing, body reconstruction and replay after intervening writes. |

At the board check on 18 December 2026, one of the seven new diagnostic jobs
was claimed and none had a report. The earlier evidence-recovery job had a
stalled claim and no report. A claim or expired lease does not establish that
an earlier executor stopped.

After the diagnostic receipts arrive, the lead can select and implement a
production change. Its Linux gate must run the same regression tests against
the base and fix, and against a focused mutation that removes the new guard.
It must also run the affected regression suites, formatting and build checks at
the exact proposed head. A setup failure or missing result cannot count as a
successful negative test.

## Related issues and source material

- [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341): request-level retry policy.
- [SOLR-18401](https://issues.apache.org/jira/browse/SOLR-18401): the unsent-request marker.
- [SOLR-18402 and PR 4829](https://github.com/apache/solr/pull/4829): transport error classification.
- [SOLR-18530 and PR 5098](https://github.com/apache/solr/pull/5098): the recovery-test symptom and its discussion.
- [Engineering handoff and investigation plan](https://github.com/nick-boss-tech/solr/blob/33603b36597897eb0acadfd10dc9192bdaee9435/reviews/solrj-retry-handoff-2026-12-18/README.md): test cases, evidence requirements and open decisions.
