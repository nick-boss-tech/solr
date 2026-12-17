# Snapshot CLI branch: premise and scope second pass

Reviewed 2026-12-17 at head `12cbf087dd8007ed384c3a017fafc54f060a473e`, base `58394005b2cb595be3d4df1e22855ba4ccf7d476`. This supplements the first review; no tests or Gradle commands were run on Windows.

## Conclusion

The initial review stands: no blocker was identified for the narrow request-error patch before its Linux gate. A failed create returning zero can mislead automation that relies on exit status; the same issue affects list and describe when their server request fails. The patched status and stderr handling make those errors visible to standard shell error handling, but change behavior for scripts that capture the old stdout message or rely on zero. The existence of such scripts is unknown. A successful gate is needed before treating the patch as verified.

## Missing named snapshot

Describe fetches the list for an existing collection, looks up the requested name and prints only when present. If the name is absent, it prints nothing and returns zero. That behavior is present in the base and predates the November snapshot API migration: the older method iterated the list and printed only a match. The generated CLI reference says describe a named snapshot but does not specify the absent-name status. The v2 migration discussion explicitly preserved idempotent delete on a missing snapshot; that deletion decision does not establish a contract for describe.

An operator or script checking a snapshot before backup could reasonably interpret zero as the snapshot having been described, and a nonzero result with a clear message would be useful. Conversely, callers could use empty output as an absence signal, and changing it may break existing automation. No such caller or frequency was established. The best recommendation for this small branch is to preserve existing missing-name behavior, disclose it as an adjacent limitation, and offer a follow-up if maintainers want it changed. The gate can proceed without an owner decision on that separate behavior.

## PR formula

The historical formula on `coordination-ui:pr-formula.md` section 4 explicitly treats narrow scope versus an adjacent fix as a Limits entry with a follow-up offer for a straightforward patch. A choice section is reserved for a real design alternative a maintainer might plausibly select, with context, tradeoffs and a recommendation. This missing-name case is an adjacent unchanged behavior, so do not manufacture a choice section about scope. State the changed status and stdout-to-stderr behavior in What this change does. If credible compatibility constraints for the changed error behavior emerge, a real choice section may be warranted.

Possible Limits wording: “Describing a missing snapshot in an existing collection still exits successfully without output. That behavior is unchanged; a follow-up can address it if maintainers prefer a nonzero status.”

The Linux gate was already posted in the previous turn; it was unclaimed on the latest check. No public PR, draft, or comment was created or authorized by this review. If human review and understanding have not been confirmed, the current human-review supplement requires disclosure and an unchecked checkbox in a draft PR.
