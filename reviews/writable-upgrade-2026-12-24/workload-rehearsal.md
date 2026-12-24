# Writable upgrade workload rehearsal

24 December 2026 · [Shell acceptance](shell-acceptance.md) · [PR sequence](pr-sequence.md) · [Project wish list](wishlist.md)

**Exercise A passed against a loopback HTTP simulator.** Five workers ran under a shared stop condition. The longer Linux rehearsal recorded 101 intents, 101 acknowledged responses, zero pending intents and zero unknowns. A fresh process read the ledger without dispatching anything. Solr did not serve these requests. The simulated copies share one in-memory model, and the fixture injects divergence to test the checker.

**Later Cloud rehearsal.** The [progress report](progress-20261224.md) covers the separate real-index test and the interrupted Cloud control. The figures below belong to the HTTP simulator. The [Cloud checklist](shell-acceptance.md#disposable-cloud-rehearsal) requires two real copies and old-segment evidence.

## Evidence by layer

| Check | Observed | What this establishes |
| --- | --- | --- |
| Local and isolated Linux unit / HTTP suite | 18 tests passed on each host, including six retained guard tests | Same private fixture exercises validation, observation and stop paths on both platforms. These are the same tests on two hosts. |
| Local no-command, V1-shaped and V2-shaped runs | 21 acknowledged writes per run. Command submission counts were 0, 1 and 1. Each of three query views recorded 1 / 4 / 1 samples. | The client selects distinct submission paths. These are scripted protocol responses, so latency comparisons would be misleading. |
| Longer Linux V2-shaped run | 1 create, 80 versioned marker writes, 20 unit increments, 1 submission. Each query view recorded 1 / 20 / 1 samples. No query errors. | All 20 acknowledged increments fell between observed running samples. Both simulated final counter reads were 20. |
| Linux entry script | Separate fresh plan, 16 acknowledgements, 3 bracketed increments, 1 submission, no pending or unknown entries | The script checks its archive, generates a new plan, verifies the plan before use, runs under a deadline and reopens the evidence with a separate reader. |
| Independent archive check | Bundle, plan and event digests matched. Every HTTP write followed its durable intent and preceded its matching outcome. | The retained files reconcile for this synthetic run. It says nothing about persistence of Solr updates across crashes. |

The private operator packet is indexed by the [integration assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-workload-integration-20261224.json) and its report. Source bundle SHA-256 `e29b5ca551d29253970786ab5a140a4867d92d83a23953610ee61ed20ff37555`. The [V2 slim package](../writable-upgrade-v2-slim-shell-20261224.md) is independently verified at `bd6448d4e9cd52d768c05270db124ed8cc92e5af`. The [Solr API gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/writable-upgrade-v2-linux-r1-20261224.json) is a separate job.

## What the harness does

- Reconstruct the entire single-use fixture plan and check its digest, freshness, source files, allowed synthetic IDs, endpoint, limits and observed dependency hashes. Only a private loopback server can be selected. The recorded wrapper hashes are inputs for review. The fixture never authenticates to the installed wrapper.
- Reserve one writer for a dedicated synthetic counter. The remaining four use versioned markers. Permit one initial zero and only versioned increments by exactly one on that counter. Enforce a one-second minimum per worker and cap the fixture at 100 rounds, at most 501 attempted operations. This is a deliberately smaller workload than the previous shell ceiling.
- Record and sync every intent before sending. Keep conflicts, proven unsent attempts, uncertain delivery and acknowledged responses separate. Stop new work on uncertainty or insufficient reported replication. Reconcile known effects on both modeled copies and check marker preimages.
- Sample two direct views and one distributed view on independent clocks. Each connection is bounded by a request deadline and a response size limit. Status polling has separate capacity. Store phase, request counts and latency percentiles. Require observed progress for upgrade trials. The simulator advances progress by poll. Live progress must come from actual work on the server.
- Enforce independent topology, leader, heap, log, disk, staleness and overall time checks. A halted writer cannot assert cancellation of an upgrade.

## Negative controls

| Injected condition | Expected result checked |
| --- | --- |
| Changed scope, digest, code manifest, version, wrapper pin or payload, duplicate keys or reused plan | Reject before further dispatch. |
| Lost submission response, unknown status or terminal before running | No second submission. No writer launch. |
| Lost reply after counter application vs refusal before delivery | One wire increment and unknown vs zero wire increments and known unsent. Never replay either attempt automatically. |
| Delayed status, blocked query, frozen counter or failed guard during blocked write | Independent queries continue during a status stall. Failure or stale evidence stops further admission. Allow in-flight requests to settle under their deadlines. |
| Partial or oversized response, denied write, changed topology or resource pressure | Stop without reporting a successful trial. |
| Skipped or duplicated increment, stale replica, damaged preimage or unrecovered policy | Explicit fixture failure even when the HTTP response was successful. |

The first local suite exposed coarse clock resolution, an inadvertently shared lock around a delayed reply, a reused test filename and a missing observation window for the final acknowledgement. The revised fixture uses a high-resolution clock, delays the reply outside the shared lock, isolates test files and models a draining phase. The last change makes a positive control observable. A real trial without a matching window remains inconclusive.

## Remaining boundary

The fixture checks the increment payload and arithmetic. It cannot establish which indexing path Solr would take. The [candidate predicate](https://github.com/nick-boss-tech/solr/blob/bd6448d4e9cd52d768c05270db124ed8cc92e5af/solr/core/src/java/org/apache/solr/update/processor/AtomicUpdateDocumentMerger.java#L217-L223) requires an eligible numeric DocValues field. Track ordinary atomic updates and verified in-place updates separately in [B0](pr-sequence.md#b--buffer-and-replay).

The installed transport is tied to an older plan and validator. It cannot perform the new counter contract. A bounded read-only recheck found no matching prior client processes, a failed previous parent and no retained child status. No executor shutdown or cleanup can be inferred. Finish S1 in the [PR sequence](pr-sequence.md) before considering live S2. A real trial needs new target-specific preimages, effective schema and update validation, reviewed transport, real progress and health sources, independent evidence of quiescence, exact running binaries and operation authorization. No TEST writes, upgrade submission, restore, wrapper change, launch or restart were made by this assignment.
