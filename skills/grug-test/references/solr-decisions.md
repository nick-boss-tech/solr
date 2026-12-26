# Solr decisions and proof

Use the current assignment, workspace instructions and live board rules for authority. Separate what happened, what behavior is desirable, and who can authorize action. A result may settle only one of these.

## Decide one question at a time

Apply the [approved ladder](https://github.com/nick-boss-tech/solr/blob/0d91325c0c618abb14f4be29884fc681cf07886b/material/decision-ladder.md) in order within delegated scope. The first decisive rung ends that question. Required proof, review and publication checks still apply.

1. **Code and history.** Trace the supported caller, configuration, defaults and guards through base and head. Check the introducing change, prior tests and specs. A test written with the change may repeat its assumption.
2. **Probe or mutation.** If two factual explanations survive, choose the observation that separates them. Predict what would support, refute or leave the claim open. Use existing matched evidence or obtain the smallest authorized comparison. If a necessary probe is unavailable, keep the fact open. Intent cannot supply a missing result.
3. **Stated intent.** For unresolved behavior choices, identify the decisive sentence in the ticket, PR or assignment. Respect the original scope. A promise to preserve responses during one optimization need not define a permanent API contract.
4. **Judgment.** Weigh defensible options under the same assumptions, including doing nothing. Choose the best supported option within delegation and record the material tradeoff. Reserve a genuine open public contract choice for maintainers. Frame one question with consequences in the authorized deliverable. A question does not authorize posting.
5. **Owner.** Ask one focused question only when guidance leaves a decision that belongs to Nick and blocks progress with no authorized alternative. Honor existing approvals and holds. Route missing Linux evidence to the qualified worker.

Record the decisive rung, choice and source in the existing claim when known at claim time. For later decisions use the permitted report and deliverable. Follow the active private [workflow](https://github.com/nick-boss-tech/solr-coordination/blob/main/WORKFLOW.md); public `coordination-v3` is historical and read-only. Preserve any late public-v3 write and reconcile it on private main instead of treating it as a second authority. Use `needs-owner` only as a report verdict when its escalation test holds. Never rewrite claims or add schema fields.

## Return to the step the evidence changes

- **Finding challenged.** Apply [premise checks](https://github.com/nick-boss-tech/solr/blob/code-review/reviews/premise-checks.md) to the patch and each finding. Trace the first difference to user impact. Consider the strongest case for the change. A reproduced difference can warrant a compatibility question without proving harm. Rare recovery risks can matter even when frequency is unknown. Follow the review skill's optional second-pass rule. On that pass use a different caller, control or counterexample and report what changed or held up.
- **Proof inconclusive.** Check the assertion reached, actual outputs, head and required legs. A setup failure says nothing about the target. A new regression assertion that never failed for the intended reason on base or mutation only pins behavior. A matched observation can distinguish outputs even when both commands pass. Diagnose before retrying under the gate rules.
- **Work in flight.** Use [solr-coordination](../../solr-coordination/SKILL.md) for board records, uncertain writes, takeover checks and Linux gate handoffs. Use [solr-workstream-manager](../../solr-workstream-manager/SKILL.md) for dependency and finish decisions. Reopen only affected steps.

Use [apache-solr-pr-review](../../apache-solr-pr-review/SKILL.md) for review, comparisons and feedback. Use the operator’s local host-specific instructions for requested home runs and authorized TEST work. Solr builds and tests run on verified Linux hosts. A review alone grants no test or upstream posting authority. Follow workspace rules for saving review artifacts to the fork.
