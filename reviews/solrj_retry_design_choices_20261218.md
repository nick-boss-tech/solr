# SolrJ retries: design choices for maintainers

**Working proposal, 18 December 2026.** This document compares ways to fix
SolrJ retry behavior. It is a design discussion, not a verified patch. The
current diagnostics and their limits are in the [issue map](solrj_update_retry_issue_map_20261218.md).

## Recommendation

Make the default for an update with an unknown delivery outcome
**fail with an explicit unknown-outcome result**. Retry an individual attempt
automatically only when the client can establish that the endpoint did not
process it and can reconstruct its body. Earlier ambiguous attempts of the
same work must also be safe to repeat. Do not replay a whole Cloud update
merely because one route was unprocessed.

This default favors data correctness over silent recovery. It can expose more
errors than current behavior, including cases where the update never reached
Solr. Applications can then reconcile the result or choose a replay policy
that fits their data. Whether that behavior change belongs in a particular
release is a maintainer decision. Compatibility is a cost to measure, not a
reason to rule out the safer default.

Keep a more capable, route-aware retry design as a follow-up. Consider durable
deduplication separately if maintainers want automatic recovery for arbitrary
non-idempotent updates after a lost response.

## What the design must distinguish

The word “retryable” hides several independent questions:

1. **Delivery:** Was this attempt definitely not processed, or is its outcome
   unknown?
2. **Body:** Can the client recreate the body that this particular attempt
   needs?
3. **Effect:** If the attempt did run, is repeating it acceptable?
4. **Scope:** Does the answer cover an endpoint, a shard route, or the entire
   original request?

A single `isRetriable()` boolean can express a request's policy, but it cannot
by itself prove all four facts. [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341)
proposes a request-level method. The policy it expresses must be combined with
delivery evidence and Cloud route state.

For example, if shard A applied an increment and shard B refused its request,
B's refusal is evidence about B. It does not make a replay of A safe. Even
when B was definitely unprocessed, the client needs B's body again before it
can send B to another endpoint.

## Options for an unknown outcome

These options describe the default for an update that may already have been
applied. They can share the same transport handling for attempts that are
proven unprocessed.

| Option | Default after an unknown outcome | Benefit | Cost or risk |
| --- | --- | --- | --- |
| **A. Conservative default** | Return an explicit unknown-outcome error. Allow an application to opt in to replay. | Avoids automatic duplicate execution when delivery is ambiguous. The failure is visible to the caller. | More visible errors and application reconciliation. Changes existing retry behavior. |
| **B. Classify the operation** | Retry operations Solr considers replayable. Fail ambiguous increments, list appends and unknown operations. | Recovers ordinary updates automatically and can align with documented last-write-wins usage. | Classification is difficult for mixed or nested updates, custom processors, streams and intervening writers. A repeatable body and correct scope are still required. |
| **C. Preserve the present default** | Keep existing ambiguous retries, with a way to request conservative handling. | Reduces immediate application behavior changes and preserves existing availability in some failures. | Applications that do not opt in can still see duplicate effects. A safe mode does not protect unaware callers. |

**Recommendation: A for the default.** It gives unknown outcomes an honest
result and avoids silently repeating an increment. Option B deserves serious
consideration if maintainers want more automatic recovery. Option C is the
lowest-disruption transition, but it leaves the existing correctness risk in
the default path.

The [SolrCloud consistency guide](https://github.com/apache/solr/blob/58394005b2cb595be3d4df1e22855ba4ccf7d476/solr/solr-ref-guide/modules/deployment-guide/pages/solrcloud-update-consistency.adoc)
describes retries of ordinary replacements and deletes under a last-write-wins
model. It also acknowledges that a retry can overwrite a concurrent write.
That documented behavior supports option B or C as deliberate compatibility
choices. It does not eliminate the cost of silent duplicate increments under
ambiguous delivery.

### What an explicit replay policy would mean

An application that opts in must accept the effect of repetition. A policy
could distinguish conservative handling from application-authorized replay.
The API name and exact contract are design proposals, not existing Solr APIs.

The opt-in must not claim that an update was unprocessed. It also cannot make
an exhausted stream repeatable. The client must still enforce retry limits and
consider the full scope of a Cloud request. Document that a full replacement
or delete can undo another writer's later change. A caller that needs stronger
ordering can use a suitable exact version condition, while still handling
conflicts and partial batches.

The error contract matters too. Callers need to distinguish a failure known to
precede processing from an unknown outcome and a potentially partial request.
The implementation could add structured information to an existing exception
or introduce a new exception type. Maintainers should weigh API and binary
compatibility, and ensure the result does not imply knowledge of a shard whose
outcome the client could not observe. A successful response should keep its
existing meaning and must not imply a new replication or durability guarantee.

Do not treat `_version_=1` as an exact version. It checks existence. A repeated
increment can satisfy that condition twice. A specific exact-version condition
can reject a repeat, but it does not make a multi-document request atomic, and
suppressed conflicts change what the caller can infer from a response.

## Options for partial Cloud success

The ambiguous-outcome default and the Cloud retry scope are separate choices.
For a request that spans multiple shards, maintainers could choose:

| Option | Behavior when one route fails after another may have finished | Benefit | Cost or risk |
| --- | --- | --- | --- |
| **1. Stop whole-request replay** | Return the failure when replay could repeat completed work. Retain cluster-state refresh where it is independently needed. | Smallest safety boundary. Avoids treating one route's result as a result for all routes. | Some recoverable requests now fail. Callers still need to handle partial success. |
| **2. Retry only a proven-unprocessed route** | Keep successful routes complete and retry a failed route only when its delivery evidence and body permit it. | Recovers more failures without resending known completed routes. | Requires reliable per-route outcomes, reconstruction, bounded retries and careful handling of parallel requests, leader changes and later commit or delete-by-query phases. |
| **3. Replay the original request under a policy** | Use request or application policy to permit replay despite possible partial success. | Simpler for applications that explicitly accept last-write-wins or duplicate effects. | Must describe precisely which effects can repeat. Content classification cannot promise safety for custom processors or all concurrent writes. |

**Recommendation: implement and verify option 1 first.** Then evaluate option 2
as a separate improvement. Option 3 can be an explicit policy where the
application accepts its consequences. It must not convert a shard-local
`RequestNotSentException` into a claim that every shard was untouched.

This changes existing behavior and can reduce automatic recovery. That is the
point maintainers need to assess against the demonstrated duplicate-write
case. The earlier two-shard fixture recorded a counter reaching 6 under
injected failures, rather than the intended 1. It is useful evidence for the
problem, not an estimate of production frequency. [Baseline log](https://github.com/nick-boss-tech/solr/blob/7fe1280a5c1194b6e973504256dbc07760bc9356/gate-evidence-20261218/obs-baseline.log).

## Transport design

Give the retry decision a per-attempt delivery outcome. Internally, the first
version could use two states:

```text
KNOWN_UNPROCESSED    Evidence says this attempt was not processed by its peer.
UNKNOWN              The available evidence cannot establish what happened.
```

These names are a sketch. A successful response and an application error need
their own handling. `UNKNOWN` must not mean that Solr processed the update.
The design should retain the original exception and the scope of the evidence.

When a request body is reconstructible, `KNOWN_UNPROCESSED` can support a
bounded retry of that attempt. Earlier attempts of the same logical work must
also be safe to repeat under the chosen policy. A later refusal does not erase
an earlier unknown outcome. Connection refusal before send is one candidate.
HTTP/2 also defines GOAWAY and `REFUSED_STREAM` cases that identify an
unprocessed stream. The tests must establish what the pinned Jetty version
actually exposes through SolrJ, including intermediate peers and wrappers.
[RFC 9113, request reliability](https://www.rfc-editor.org/rfc/rfc9113.html#section-8.7).

Keep the existing `RequestNotSentException` contract distinct: it says no
request bytes were written to the network. A GOAWAY signal can establish that
a stream was unprocessed even when bytes were sent. Broadening the old marker
would require a deliberate contract change and compatibility review.

An EOF or `ClosedChannelException` alone remains `UNKNOWN` unless a stronger
guarantee applies. This design may therefore still return the error in Saric's
immediate-close experiment. A safe patch should say that explicitly if the
tests cannot find a reliable unprocessed signal for that path.

### Audit the existing commit callback

The pinned synchronous Jetty client uses `onRequestCommit` when it classifies
some failures. It remains an open question whether an adverse real execution
can report a failure before the callback while Solr has already applied part
of a streamed update. The current source analysis raises that question but
does not prove the interleaving. Resolve it with an actual transport-boundary
test or a documented ordering guarantee before expanding reliance on the
marker.

## Longer-term alternative: durable deduplication

If the desired outcome is “retry an increment after a lost response without
incrementing twice,” the server needs a durable way to recognize the same
logical operation. A design could attach an operation ID and record that ID
with the update result. A later retry with the same ID would return or recover
the earlier outcome instead of applying the operation again.

That is a separate project, not a small client retry change. The design must
settle at least these questions:

- How are the operation ID and applied update recorded atomically and
  durably, including after a crash?
- How do leader changes, replication, recovery, shard splits and rerouting
  preserve the decision?
- Is the identity per document, route or request? How are partial batches and
  later commit or delete-by-query operations represented?
- How long are IDs retained? What happens to a retry after expiration?
- How are duplicate IDs with different bodies rejected, and how are IDs
  scoped to avoid collisions between clients or collections?
- What guarantee can be made for custom processors and external side effects?

Until those questions have answers and tests, describe this as an option for
stronger guarantees, not as existing exactly-once support.

## A practical sequence

1. **Finish the diagnostic runs.** Separate the immediate-close result, typed
   HTTP/2 rejections, applied response loss, partial routing and one-shot
   bodies. Preserve the exact heads, per-case output and Linux receipts.
2. **Choose the semantics with maintainers.** Present the default policy and
   Cloud-scope options above, including the errors and behavior changes each
   causes. State which cases the evidence does not resolve.
3. **Prepare a narrow Cloud patch.** If maintainers accept the direction,
   prevent unsafe whole-request replay while preserving needed state refresh
   and useful failure details. Test sequential and parallel routing, failure
   order, 503, stale-state paths and failures after routed work.
4. **Prepare transport changes independently where justified.** Classify only
   signals whose semantics and propagation are established. Exercise sync and
   async paths and make sure a real retryable body is available.
5. **Verify each candidate on Linux.** Pin the same regression tests on a base,
   the proposed fix and a focused mutation that disables the new guard. Require
   the expected persisted-value or attempt assertion to fail on the base and
   mutation, then pass on the fix. Run relevant regression, formatting and
   build checks. A compile or setup failure is not a negative proof.
6. **Evaluate route-only recovery and deduplication separately.** These can
   improve availability or guarantees without delaying a narrow safety fix.

Use one retry deadline and an explicit attempt budget across the layers, or
account for each layer's attempts in an equivalent way. Otherwise an endpoint
retry inside each Cloud retry can multiply the number of writes. Cancellation
and timeout must stop or account for in-flight routes before their outcomes are
used to justify replay. Instrument attempt counts and outcome categories
without logging update bodies or sensitive request data.

The related [transport PR discussion](https://github.com/apache/solr/pull/4829#issuecomment-5920255594)
already contains a proposal to prevent Cloud from replaying an update because
one route was unsent. It also records a hold on overlapping policy work until
that PR lands. Coordinate before proposing overlapping upstream changes. The
current request does not authorize a public comment or PR.

## Questions to put to maintainers

After the diagnostics, I would bring a short decision request:

> When an update may already have been applied, should SolrJ return an
> unknown-outcome error by default, or automatically replay operations that
> Solr classifies as safe under last-write-wins semantics? We recommend the
> conservative default, with an application opt-in for accepted replay.
>
> Independently, should the first Cloud fix stop whole-request replay after
> possible partial success, even though that exposes more errors? We recommend
> that boundary first, then a separate route-only recovery improvement.

The request should include one observed duplicate-write example, one case
where the proposed default returns an error for an update that may not have
run, and the exact evidence limits. Ask separately whether a behavior change
belongs in the target release and what migration path the project wants.
