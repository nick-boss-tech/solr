# What was proved, on which revision?

Use this guide to design comparisons and interpret results. For a PR, follow the [workspace map](workspace-map.md). For a roadmap or board question, use the supplied scope and verified records directly. An ordinary review can recommend a test without creating, scheduling or running it.

## Choose who runs the checks

A request for a comparison design or a verdict stops at that deliverable. For requested execution, use `solr-build-test-deploy` for a home run or [the gate procedure](#issue-a-linux-gate-when-requested) for pool pickup. Only the assigned gate receipt can establish formal completion for its head and phase.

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

Use `solr-coordination` to reconcile the assignment, gate, receipt and execution. For PR work compare the live PR head, the exact offered fork head and the receipt head. Identify which one was tested. Check whether an existing comparison already answers the question.

## Design the smallest discriminating comparison

- **Regression.** Pin the reviewed merge base and PR head, or the particular two revisions Nick requested. Decide in advance which result on each side would support the claim, which would refute it and which would be inconclusive. Include positive and negative controls.
- **Behavioral observation.** The same test can pass on both revisions. Capture status, response shape, order, counts or state transitions explicitly. Separate missing keys from present nulls, an inner change from a client-visible result, and a controlled timing window from normal prevalence.
- **Coverage only.** Both original and augmented suites may pass. Where required, demonstrate a new assertion with an isolated mutation while keeping a compilable API and the tests fixed. Archive the mutation and intended assertion failure. A missing API, failed startup or skip cannot prove the assertion distinguishes anything.
- **Performance.** Match workload, harness, settings and measurement. Distinguish allocations, latency and throughput. State limits on transferring results between versions.

Keep the probe, seed, JDK, fixture, test options and observation points identical within a pair. A test-only overlay may be appropriate when the test exists only on one side. Pin its commit and blob, verify the original source and record exactly what was added. A test-only commit on each side instead needs the actual tested SHAs, parent SHAs and identical test content. If behavior requires a changed fixture, explain the difference and limits. Keep any production fix separate.

## Issue a Linux gate when requested

Use the installed `solr-coordination` skill and its [Linux gate procedure](https://github.com/nick-boss-tech/solr/blob/code-review/reviews/solr-skills/solr-coordination/references/linux-gates.md) at `references/linux-gates.md`. Supply the tested revisions, runnable commands, controls, predicted outcomes, required negative proof and evidence to retain. The procedure covers both records, readback, the generated handoff and formal home runs. If working without the skill, follow the current workspace and board gate rules.

## Read the return

After matching the receipt to the required commands, inspect actual assertions, observation rows and test counts. Identify unrun, cached, skipped, setup-failed and unrelated failures explicitly. An unexpected failure needs diagnosis before retry. A source or formatting change needs a new pinned gate. A changed shared probe requires comparable fresh legs on both sides.

Report reproduced, not observed under the tested conditions, mixed, or inconclusive. If one side is missing, report only the observations available. For a PR, record what would change the [review disposition](premise-checks.md). Keep release, execution, proof, permission to post and the public PR state separate.
