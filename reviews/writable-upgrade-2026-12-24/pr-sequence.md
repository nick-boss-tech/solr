# From a shell rehearsal to small Solr PRs

> **[Current work and finish criteria](../upgrade-solrj/README.md)** · This is the upstream contribution sequence. Fork implementation follows the delivery plan.

24 December 2026 · [Wish list](wishlist.md) · [Workload evidence](workload-rehearsal.md) · [V2 design](v2-command-contract.md) · [Endpoint inventory](v2-source-index.md)

The first reviewable change is a **public, synthetic test of a command whose reply disappears**. Use an existing asynchronous collection command on main so the test can land independently of the upgrade coordinator. Exercise the experimental upgrade in a second fork-only fixture. A test that proves a limitation may end as an investigation report. It need not generate a production patch.

See the [coordinator roadmap](upgrade-coordinator-roadmap.md) for the fork build order, evidence for each slice and the decision about a shared framework.

**O1 is the first candidate for A1.** The [direct CREATE run](round-five-and-create-20261224.md#independent-create) passed its focused cases. The [pool assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/async-create-reply-observation-linux-r2-20261226.json) and [round two gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/async-create-reply-observation-linux-r2-20261226.json) cover the repaired tests independently of U6 and J1. Require formal proof and an independent review of the caller example, scope and current main before proposing a submission. The command log measures a point inside CREATE. The test deletes retained history explicitly. Neither a literal executor-entry count nor time-based expiry is established. Narrow the claims or obtain separate evidence for those broader A1 goals. Keep the [admission comparison](../upgrade-solrj/reference-checks.md#collection-commands) separate.

## How to split the work

| Section | Can start with | Depends on | Release boundary |
| --- | --- | --- | --- |
| Private workload | S0 rehearsal, S1 transport review | S2 needs S1 and separate live authorization | Private TEST tooling and evidence only |
| V2 commands | A1 lost response, A2 core tasks | A3 needs an accepted coordinator. A4 needs the identity contract. | Same operation visible to a second authorized client |
| Buffer and replay | B1 recovery tests | B2 and B3 depend on specific B1 failures | Narrow fixes with recovery regression tests |
| SolrJ | C1 delivery matrix | C2 follows C1. C3 follows A1 and C2. | Default behavior unchanged outside proven cases |
| Diagnostics | D1 stream measurements and D2 progress | D3 follows stable D2 semantics | Bounded telemetry that distinguishes slow progress from stalls |
| Durability | E1 failure model | E2 requires a maintainer decision and E1 evidence | Design review before storage or acknowledgement changes |

A1, B1, C1 and D1 can run independently. Keep follow-up branches based on the smallest accepted dependency. For a prerequisite still under review, publish a fork comparison against its exact head and rebase the dependent diff once it lands. Verify each changed head separately and link its receipt or direct Linux evidence. No new Jira, upstream PR, comment or approval is implied.

## S · Private workload, never an Apache patch

- **S0 · Workload rehearsal** (01, 12–14). Validate five bounded workers, an independent three-view query observer, recorded intent before delivery, a second reader and conservative stop conditions. The private simulator injects faults. Treat all generated counts as harness evidence.
- **S1 · Reviewed transport and plan** (01, 04, 15). Bind a new plan to a fresh restore, allowed IDs, schema, build, authenticated wrapper, exact validator and process ownership. Prove rejection of stale plans and tampered requests before any transfer. Separate the runner from the operator-authorized deployment. No fixture IDs or wrapper substitutions in a real plan.
- **S2 · Matched workload** (04, 11, 16). Capture a no-upgrade control, the same-build V1/V2 pair and a parent reference from independent equivalent restores. Use the same rate and writer mix. Report the first non-passing step by cause. Do not carry private paths, IDs, documents, hostnames or logs to upstream.

## A · Collection commands and V2

| Candidate PR | Change and boundary | Proof required |
| --- | --- | --- |
| A1 · Observe a lost collection command response | Add a reusable MiniSolrCloudCluster test around an existing async command and a read-only status call. The fork has [integrated results](upgrade-rc3-20261224/README.md) for the [upgrade-specific development assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-v2-reply-loss-dev-20261224.json). No retry change. | Discard the response after accepted submission. Count executor starts, poll from a second entry node, verify repeated GET preserves history and distinguish explicit deletion from true expiry. |
| A2 · Finish one core task migration | Move a single suitable handler from the old shared-response helper to the existing isolated core task helper. First inventory callers and choose a still-unmigrated operation. | Synchronous, async success, exception and restart behavior with node-local lookup. No collection-status substitution. |
| A3 · Typed upgrade adapter | Once the collection coordinator is accepted, port only the route, model, registration, generated-client tests, permissions and matching documentation from the [fork candidate](v2-handoff.md). Keep V1 and V2 on one coordinator. | Generated spec, raw HTTP parity, missing ID, alias, duplicate, permission, timeout and failure cases. Exercise concurrent writes on two copies. Verify no V1 fallback after ambiguous V2. |
| A4 · Durable identity and child inspection | Separate proposal after A1. Specify tenant, immutable target generation, payload fingerprint, retention and tombstones. Implement read-only phase and child inspection before any takeover policy. | Coordinator loss after child acceptance, conflicting ID, authorization changes, status deletion and rollback. Refuse automatic resubmission when unresolved. |

## B · Buffer and replay

[Recovery controls for B1](../upgrade-solrj/reference-checks.md#buffering-and-recovery) separate duplicate administrative requests from an intentional restart after failed recovery. Preserve the existing reset test. A global change to buffer retention would change that contract.

**B0 · Prove the counter path first** (18). Add a two-schema test with identical increment requests on a fresh RF2 collection. The [in-place predicate](https://github.com/nick-boss-tech/solr/blob/bd6448d4e9cd52d768c05270db124ed8cc92e5af/solr/core/src/java/org/apache/solr/update/processor/AtomicUpdateDocumentMerger.java#L217-L223) excludes stored, indexed, multi-valued and non-DocValues fields. Check the version field, copy targets and actual execution path too. Assert unchanged non-counter fields and both copies after replay. Keep this comparison separate from any schema change or buffer fix.

| Candidate PR | Change and boundary | Proof required |
| --- | --- | --- |
| B1 · Characterize core transitions | Add deterministic barriers and real forwarded writes to an RF2 recovery fixture. Keep the direct log-injection test as a control. | Separate cases for concurrent begin, empty apply, ownership change, record error, final commit failure and interruption. Compare failure flag, error count, replica publication and effects. |
| B2 · Correct a demonstrated replay result | Only if B1 establishes a false success, fix one result path. Decide which errors are fatal with maintainers and preserve unrelated recovery semantics. | Fail before and pass after with identical input. Include normal recovery and an ignorable stale update. No blanket failure on every counter. |
| B3 · Fence repeated transitions | Only if two callers can enter the same transition. Define a state/owner check under the same lock as buffer replacement, preserving legitimate recovery restarts. | Paused duplicate, update in the gap, competing real recovery. Retain the original effect exactly once or reject the operation before mutation. |

## C · SolrJ delivery and retries

[Reuse these tests for C1](../upgrade-solrj/reference-checks.md#j3-and-c1) before starting another peer or iterator fixture. One stale route can justify refreshing the next request even when the current update must stop. [Internal forwarding](../upgrade-solrj/reference-checks.md#leader-forwarding) needs separate evidence from client retries and E1 durability.

| Candidate PR | Change and boundary | Proof required |
| --- | --- | --- |
| C1 · Delivery matrix | Add a small reusable test peer. Separate unsent, possibly accepted and partially returned requests. Keep generated, generic and wrapped requests distinct. | Count requests and effects through Cloud and direct sync/async load balancing. Include a non-repeatable body, POST query and count-based scale operation. |
| C2 · Align one proven mismatch | Align a specific exception classification or missing propagation path where C1 shows inconsistent decisions. No general relaxation of ADMIN or UPDATE. | Before/after parity with bounded attempts. Include connection refusal, disconnect after acceptance, consumed iterator and an already exposed callback. |
| C3 · Resume observation by ID | Add an opt-in typed helper for existing cluster command status after A1 and C2. Keep node-local status tied to its origin. No inferred retransmission. | A new client can resume after a lost reply, hit a deadline, report missing or forbidden history, and preserve the original result for another observer. |
| C4 · Operation metadata pilot | Only after agreement on semantics. Annotate one observation and one command. Generate the descriptor into SolrJ with conservative old-spec and unknown-operation behavior. | API spec and generator tests, mixed client/server versions and generic requests. Do not mass-edit the entire endpoint inventory. |

## D · Diagnostics and capacity

| Candidate PR | Change and boundary | Proof required |
| --- | --- | --- |
| D1 · Forwarding control | Reuse the [stream controls assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-stream-controls-dev-20261224.json). Observe sender and receiver on the same stream. | Identical inputs with a slow progressing peer and a blocked peer. Show last bytes read, outstanding work and actual timeout. No global timeout increase. |
| D2 · Phase telemetry | Add a bounded phase, last-progress age, backlog bytes and oldest pending age where the server can measure them. Keep per-ID details in request status or traces. | Counters advance under load, age rises during a pause, stale data stays distinguishable from zero, and labels stay bounded. |
| D3 · Operator contract | Document freshness, safety and completion separately using stable D2 fields. Include an interrupted command and query-only recovery. | Validate examples against generated clients and actual status payloads. Avoid promises about crash durability unsupported by E1. |

## E · Durability requires its own decision

1. **E1 · Fault fixture** (09–11, 17). Test NRT/NRT and TLOG/TLOG separately on isolated Linux. Stop either member after an acknowledgement at controlled phases, follow the survivor through election, replay and restart, and use independent operation records. Include unknown responses and negative controls. This test stays out of live TEST.
2. **E2 · Acknowledgement policy**. Decide whether to stop accepting writes while a second independent durable record is unavailable or add a separate durable journal. Specify accepted update types, order, deduplication, resource bounds, cleanup and downgrade behavior. A change to storage or client-visible success semantics requires a separate proposal before implementation.

## Existing work to inspect before cutting a branch

The open-PR listing on 24 December is an overlap screen by title and head, not a code review. Refresh heads, Jira and discussions before taking ownership. Integrate complementary tests or share evidence when someone already owns the change.

| Open work | Checked head prefix | Boundary |
| --- | --- | --- |
| [Collection upgrade](https://github.com/apache/solr/pull/5406) | `265589f10f72` | Draft prerequisite for A3. This head moved since the earlier map. |
| [Incomplete buffer recovery](https://github.com/apache/solr/pull/5359) and [MIGRATE cleanup](https://github.com/apache/solr/pull/5253) | `906c7b494e80`, `32b91612edde` | Check B1–B3 for overlapping state transitions. |
| [Unsent and communication error classification](https://github.com/apache/solr/pull/4829) | `84ebe75e4825` | Compare C1 with the existing draft before C2. |
| [HTTP/2 large responses](https://github.com/apache/solr/pull/4079) | `ac38bcad4e76` | Distinguish response streaming from request forwarding in D1. |
| [Update log metric definitions](https://github.com/apache/solr/pull/5540) | `1ecf1d0469b6` | Avoid changing the meaning of an existing metric in D2. |
| [Startup failure diagnostics](https://github.com/apache/solr/pull/5526) | `f2b61b6d2190` | Useful for launch diagnostics. It does not supply a command retry contract. |

Keep [V2 migration](https://issues.apache.org/jira/browse/SOLR-16398) and [collection reindex](https://issues.apache.org/jira/browse/SOLR-18635) distinct from in-place upgrade. Include release notes and API docs with each behavior change. Require the exact-head Linux gate and human review status for each upstream candidate.
