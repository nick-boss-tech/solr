# What was proved, on which revision?

Use this guide to assess existing evidence, or to prepare a comparison when Nick requests proof. For ordinary review describe the most useful missing test without creating or running it. Follow the [workspace map](workspace-map.md) for the current board, publication rules and host responsibilities.

## Choose who runs the checks

When Nick requests execution, distinguish the two routes even when the Gradle commands are identical.

- **Build-and-test at home.** The Windows agent uses the `solr-build-test-deploy` skill to drive an authorized Linux shell through SecureCRT and collect the results directly. Gradle runs only on Linux. The agent can run the gate this way without waiting for a pool worker.
- **Linux gate for pickup.** [Publish the assignment and gate record](#issue-a-linux-gate-when-requested) on the fork's `coordination-v3` branch. An eligible pool worker or the phone agent acting as a gate worker claims the job, runs it on Linux and returns the receipt.

Check existing claims, host locks and actual execution before starting either route. For a formal gate at home, the authorized Linux executor must meet the same assignment, claim, heartbeat and [receipt requirements](#read-the-return). Avoid duplicate dispatch. A standalone run can support a finding, but only a matching gate receipt establishes completion for the specified commit.

## State the strongest supported claim

| Evidence | Safe inference | Check before relying on it |
| --- | --- | --- |
| Source trace | A path or interleaving is reachable under the stated assumptions. | Guards, real caller, defaults, exact base and head. |
| Ticket, release or prior review | History supports a premise or usage example. | Same implementation and scope? Did a later review change the interpretation? |
| Author's test or benchmark | The author reports that result. | Revision, workload, controls, environment, metric and logs. Attribute it. |
| CI | The named job reported a conclusion for its actual revision. | Inspect the run's head SHA, tasks, skipped tests and artifacts. Analysis jobs alone prove no runtime behavior. `action_required` means pending approval. |
| Independent Linux run | The recorded legs executed at one identified source and test revision. | Read the receipt, outputs, assertions and fresh XML. Reconcile skips, exclusions and environment failures. |
| Matched observations | Under controlled conditions these specific outputs changed or stayed the same. | Compare the outcome that matters, not just process exits. Separately assess the contract, incidence and consequences. |
| Hypothetical or queued result | A prediction or a pending question. | Label it. Never promote it to evidence or use it to authorize a post. |

A run one commit ahead with only workflow differences may corroborate the same Java tree. Compare the trees and describe the limit. A green run on a follow-up branch does not establish that the contributor has incorporated it.

## Find proof before scheduling work

Read the assignment, gate, claim, heartbeat, receipt, report and supersession at a consistent board snapshot. Search by job, branch and SHA when no ticket exists. Resolve legacy references by reading their historical records. A report, archive summary or closed assignment alone cannot establish the required legs.

Compare the live PR head, the exact offered fork head and the receipt head. Name which one is tested. Reconcile existing work and host execution before issuing a duplicate. If a fresh Linux investigation still lacks an executable method, route that preparation to a capable development worker. A gate-only worker needs a runnable comparison.

## Design the smallest discriminating comparison

- **Regression.** Pin the reviewed merge base and PR head, or the particular two revisions Nick requested. Decide in advance which result on each side would support the claim, which would refute it and which would be inconclusive. Include positive and negative controls.
- **Behavioral observation.** The same test can pass on both revisions. Capture status, response shape, order, counts or state transitions explicitly. Separate missing keys from present nulls, an inner change from a client-visible result, and a controlled timing window from normal prevalence.
- **Coverage only.** Both original and augmented suites may pass. Where required, demonstrate a new assertion with an isolated mutation while keeping a compilable API and the tests fixed. Archive the mutation and intended assertion failure. A missing API, failed startup or skip cannot prove the assertion distinguishes anything.
- **Performance.** Match workload, harness, settings and measurement. Distinguish allocations, latency and throughput. State limits on transferring results between versions.

Keep the probe, seed, JDK, fixture, test options and observation points identical within a pair. A test-only overlay may be appropriate when the test exists only on one side. Pin its commit and blob, verify the original source and record exactly what was added. A test-only commit on each side instead needs the actual tested SHAs, parent SHAs and identical test content. If behavior requires a changed fixture, explain the difference and limits. Keep any production fix separate.

## Issue a Linux gate when requested

1. Publish and verify the exact fork source refs and shareable supporting artifacts. Use descriptive metadata for another contributor's work. Keep credentials and internal paths out of public material.
2. Give each independently tested head a separate `linux-gate` assignment and corresponding gate record under the current v3 schema. Use the same job and exact source in both records for that gate. Link the parent task, peer, phase and superseded work. The Linux worker claims its own job. A posted assignment proves no execution.
3. Specify commands that can actually run on that revision. Include source and cleanliness checks, exact module task and method filters, seed, environment, timeout or repetitions where relevant, expected outcomes and failure decisions. Identify required formatting, root checks and negative proof, or explicitly scope them out for a diagnostic run. Do not invent a green-build requirement for an observation.
4. Require a fresh isolated checkout, authorized Linux host, host lock and current heartbeat cadence. Capture the actual command, exit, timestamps, host, JDK, seed, relevant stdout/stderr, fresh per-test XML and observation data before another run. Archive sanitized evidence with checksums and verified links. Stick to the job's retry and repair instructions.
5. Put the gate ID, canonical gate, claim and expected receipt paths, repository, branch and full SHA in the assignment. Use the verified board writer. Read back both records. Use its `handoff <gate-id>` output verbatim. Give clickable assignment and gate links, the board snapshot SHA and claim state at that snapshot. See the [four-job handoff](https://github.com/nick-boss-tech/solr/blob/f7fe5fd937884e6cd364281c035ca8e12a8d4dae/reviews/2026-12-24-query-schema-readiness/linux-probes/handoff.md) for a worked layout.

## Read the return

Compare every required command with its receipt leg. Inspect actual assertions, observation rows and test counts. Identify unrun, cached, skipped, setup-failed and unrelated failures explicitly. An unexpected failure needs diagnosis before retry. A source or formatting change needs a new pinned gate. A changed shared probe requires comparable fresh legs on both sides.

Report reproduced, not observed under the tested conditions, mixed, or inconclusive. If one side is missing, report only the observations available. Record what would change the [review disposition](premise-checks.md). Keep release, execution, proof, permission to post and the public PR state separate.
