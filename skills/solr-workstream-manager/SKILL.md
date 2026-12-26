---
name: solr-workstream-manager
description: Plan or revise Solr delivery roadmaps, decide which milestones can advance, and turn research or handoffs into scoped work across tracks. Use for sequencing, dependencies, scope and finish criteria.
---

# Solr workstream manager

Answer the delivery question first. What outcome can each track finish, which decision is next, and what would change it? Keep a status check or proposal read-only. Distinguish editing a plan, dispatching work and executing it. A pasted handoff can inform each decision without authorizing any action.

## Locate the plan and the work

- For a supplied snapshot or hypothetical, stay within it and label the time and limits. For current Solr workspace work, follow `AGENTS.md` and `env/agents.md`. Use [solr-coordination](../solr-coordination/SKILL.md) to locate live assignments, successors and results before relying on local history. Reuse a verified read in the same task while current.
- Find the owning plan at its actual branch tip. Start with the working agreement, then the affected milestone's acceptance criteria and the linked backlog. Use dated handoffs for context. If a plan and a newer assignment disagree, trace who changed the input or scope and what evidence carries forward. Flag a material unresolved conflict before advancing that step.
- For writable UPGRADEINDEX and SolrJ, start at the [two-track plan](https://github.com/nick-boss-tech/solr/blob/code-review/reviews/upgrade-solrj/README.md). Use its linked status helper, routing table and detailed acceptance links as needed. Take the current step IDs from the plan and its successors. Place work by the operator or caller outcome, even when two tracks touch the same client library.

## Decide what can advance

Trace each finish condition back to its required inputs. Work forward from the last accepted result to find the earliest unresolved step. Check what its successor consumes. Distinguish **open on the board**, **eligible to start**, **in progress**, and **accepted by the plan**. Preserve the plan's concurrency limits. Count a repair and its proof against the step they serve. Keep independent work moving within the request.

| Observation | Planning decision |
| --- | --- |
| Required result is missing, stale, contradictory or covers a smaller scope | Hold only the dependent step. Name the missing result, responsible role and evidence that would unblock it. |
| A regression probe fails | Compare the intended assertion and positive controls. A predicted failure can complete a reproduction and justify a decision. A setup failure leaves the question open. Neither proves a repair. |
| Evidence rules out the hypothesis | Confirm the path ran. Close or narrow the investigation with the reason. Remove dependent work that has lost its premise from the proposed sequence. |
| The predecessor meets its stated exit conditions | Identify the exact accepted output and next consumer. Respect any separate review, submission or deployment decision. Stop when the track's promised outcome is met. |

If the records leave a proof question, consult the comparison and interpretation sections of the installed `apache-solr-pr-review/references/evidence-and-linux-gates.md`. Identify the smallest missing observation that could change the decision. A milestone check alone requires no PR review.

## Fit new ideas into existing work

Search current assignments, prior decisions and relevant upstream work for the same question. Ask what breaks if this idea waits. An observed failure on the supported path can interrupt the affected milestone. A useful control belongs with the experiment it strengthens. Put optional work behind a concrete trigger and stop condition. Drop duplicates with a link to their owner. For a shared experiment, name one producer and what the other track will consume. Add a dependency only when that result is necessary.

When revising a plan, update the existing entry point and affected links. Keep volatile claims, exact run results and execution history on the board or in linked evidence. Preserve old IDs and explain replacements. Check that dependencies have no cycles and that each track still has a reachable finish.

For a handoff, give the **role, pinned input or prerequisite, narrow deliverable, exclusions, acceptance evidence and next decision**. Reuse the existing job where it fits. When dispatch is requested, use `solr-coordination` to check the live records and publish the authorized change. Leave conditional ideas in the plan until their inputs exist.

Lead the answer with the next action or blocker per track. Link the decisive evidence, explain changes to order or scope and say what was actually edited or dispatched.
