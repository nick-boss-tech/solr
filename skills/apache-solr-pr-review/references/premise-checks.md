# Decide whether a finding belongs on the PR

The [workspace premise guide](https://github.com/nick-boss-tech/solr/blob/code-review/reviews/premise-checks.md) describes Nick's standard. Use this shorter procedure when deciding what to tell a maintainer.

## Start with two claims

Write the strongest case for the PR in one sentence. What problem is the author solving, and what behavior should change or stay stable? Then state the proposed finding as a falsifiable prediction. Name the input, the supported path, the old outcome, the new outcome and who would notice.

Follow both paths far enough to answer these questions.

1. **Reachability.** Which entry point, deployment, caller and configuration exercise the change? Distinguish a default from an opt-in. Check the preceding guards, especially local versus distributed routing, request context, fallback and retries. Can all preconditions occur together?
2. **Contract.** What do the guide, API, ticket, tests, prior releases and discussion actually promise? Name the strongest evidence for the intended behavior. If the old output was accidental, stale or misleading, say so. A test may encode a historical choice that still deserves reconsideration.
3. **Causality.** Identify the changed line and the first observable difference. Would the old path fail under the same conditions? Does a later layer mask, reinterpret or retry the result? Distinguish creating a problem from widening an existing one.
4. **Consequence.** Trace from internal observation to client-visible response, correctness, recovery, resource use or operator action. Separate known reliance, plausible use and unknown incidence. Rare data loss, recovery or safety failures may matter without a known incident. Avoid inventing users or a likelihood.
5. **Counterargument.** Give the strongest maintainer explanation a fair test. Could the change be intentional? Would preserving the old value perpetuate a misleading result, defeat a deadline or create another failure? Compare options under the same assumptions.
6. **Discriminator.** State the observation that would make you withdraw or narrow the claim. Check that the proposed experiment measures that distinction. A forced schedule can show a path is possible. It cannot estimate production frequency.

## Choose a disposition

| Decision | When it fits | What Nick should see |
| --- | --- | --- |
| Retain | A concrete path and material consequence are supported. | Severity, evidence strength and requested behavior. Distinguish a source interleaving from a reproduced failure. |
| Narrow | Only some configurations, callers or consequences survive scrutiny. | Exact condition and the broader claim being dropped. |
| Ask maintainers | Reasonable contracts remain, each with a meaningful tradeoff. | One focused choice, the benefit and cost of each option, and a recommendation only as strong as the evidence. |
| Defer | A specific unanswered question could reverse the assessment. | What evidence is missing, how to obtain it if authorized, and which conclusion remains open. |
| Withdraw | The premise fails, the same behavior already exists without demonstrated worsening, or the supposed impact is unsupported. | Why the assessment changed. Identify any public statement needing separate correction. |

Decide whether to comment separately. An existing substantive thread can cover a valid concern. An optional documentation improvement may be worth recording privately. Do not convert every uncertainty into a question for the author. Conversely, state a supported defect directly when the needed behavior is clear.

## Conduct a genuine second pass

Reconstruct the case from the current source before defending the earlier draft. Start with the assumption most likely to be wrong. Inspect a different caller, counterexample, control or historical revision. Check discussion for fixes and reported intent. Distinguish a review of one finding from a second review of the entire patch.

If Nick asks to assume a result, explicitly state the provisional comparison. Explain what would follow if it held and what still would not follow. Draft in source terms or conditional language. Never claim to have run a test or treat assumed evidence as permission for a clean-gate offer.

A useful closing sentence is “I originally inferred ___ from ___. Checking ___ showed ___. I would now ___, unless ___.” Use the reasoning without forcing the wording. If the conclusion stands, explain which counterargument failed. See [worked examples](worked-examples.md) for cases where the best decision changed.
