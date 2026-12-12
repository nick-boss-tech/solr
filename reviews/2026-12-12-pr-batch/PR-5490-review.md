# Review: PR 5490 PR template guidance

Reviewed 2026-12-12. **No actionable defect found** in the four-line documentation change. Head `f5877433c24da144d1dce505f981352ca5e32e20`; base and merge base `83cce6688542a23d2a29a2d5bce0e5208108df32`; open, not draft. [PR and discussion](https://github.com/apache/solr/pull/5490).

## Assessment

The added instruction directs agents to read the actual PR template and retain its sections, marking inapplicable ones, and to follow its Jira instructions. The [template at this head](https://github.com/apache/solr/blob/f5877433c24da144d1dce505f981352ca5e32e20/.github/PULL_REQUEST_TEMPLATE.md) includes Description, Solution, Tests and the human-review checklist, explicitly says a not-yet-reviewed PR should be draft, and permits minor changes without Jira and committers to remove some or all of the template. The [new AGENTS instruction](https://github.com/apache/solr/blob/f5877433c24da144d1dce505f981352ca5e32e20/AGENTS.md#L18-L21) points to that existing source rather than duplicating a list that might go stale.

The human review checkbox must reflect actual human review and understanding; an agent must not infer it is satisfied by an AI review. The new text says follow the template, which retains that condition. The author's discussion notes that this PR's own brief body was explicitly requested; that is not evidence of a code defect or an additional issue to raise.

This affects agent guidance, not executable code or public API. No new fixtures, infrastructure or dependencies. It does not itself enforce a template or ensure agents obey it.

## Verification and disposition

The captured live checks report Gradle check, changelog validation and both SonarCloud checks successful. They are CI status, not independent proof that an agent follows the instruction. No local tests, compilation or formatting were run. Head and discussion were refreshed before this record; no upstream comment or approval was posted.
