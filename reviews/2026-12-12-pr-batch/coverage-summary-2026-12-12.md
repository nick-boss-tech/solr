# Open pull request review coverage — December 12, 2026

This batch covers the 31 contributor PRs named in the [coverage comparison](https://github.com/nick-boss-tech/solr/blob/c059802ef3731f395a40c0fb0e744b59f30d95d0/reviews/2026-12-12-open-pr-coverage.md), plus Nick's PR 5491. Each record gives its exact reviewed head and limits. Heads were checked during individual reviews; they can move after that. The source reviews are static unless the record cites existing CI or another person's tests. No tests were run on Windows and no public PR reviews or comments were posted.

## Findings and questions needing attention

- [5465](PR-5465-review.md): the local-repository backup completion marker can become visible before its properties are fully written; an interrupted write can strand an apparently finalized point. Overlapping retries need a separate fencing check. Static analysis; Linux fault proof needed. Captured build jobs failed compiling a different file; causation is unresolved.
- [5411](PR-5411-review.md): shared failure results may make a later async MIGRATE subrequest skip polling after an earlier phase failed, allowing cleanup while the later operation remains in flight. Timing-dependent and not reproduced.
- [5423](PR-5423-review.md): the new description promises the script's wait period for in-flight requests, but Jetty's separate server stop timeout defaults to five seconds. Decide the intended contract and test it; a Windows CI failure remains unattributed.
- [5435](PR-5435-review.md): grouping with a non-stored docValues unique key may still fail for a wildcard field list when `useDocValuesAsStored=false`. This is a gap in the proposed fix, not a regression of a previously working grouping path; reproduce on Linux.
- [5470](PR-5470-review.md): a new fallback test unconditionally expects an assertion even though the supported assertions-disabled setting changes the production behavior. Draft; source-traced.
- [5478](PR-5478-review.md): the include-file migration silently ignores Windows `@set` assignments. The review is focused, not exhaustive, and a separate security-sensitive question is held privately.
- [5450](PR-5450-review.md): captured Gradle CI reports invalid log calls in the new test. A green ordinary suite does not establish the nightly test is stable.
- [5491](PR-5491-review.md): the evidence does not yet establish that increasing the wait fixes the reported leader-terms failure; the PR's cleanup changes have a separate rationale.
- [5489](PR-5489-review.md): the suite timeout applies across repetitions in long stress runs. An override exists; automatic scaling versus documentation is a maintainer choice.
- [5424](PR-5424-review.md): the proposed reporting workflow may exceed the standard token's hourly API limit at observed repository activity. The actual Apache token allowance is unknown; verify before calling this a failure.
- [5442](PR-5442-review.md): a configuration using `luceneMatchVersion=LATEST` can cross the new indexing gate during an upgrade even without editing the config; the operational guidance should address that case. Reproduction remains pending.
- [5408](PR-5408-review.md): copied links in the security workflow configuration resolve outside the Solr checkout instead of to the intended Magpie documents.
- [5443](PR-5443-review.md): logging all admin bodies by default is a privacy and policy choice. An existing comment's claim that a Java API is unavailable is incorrect; do not repeat it.
- [5399](PR-5399-review.md): an existing public thread already covers a mixed-case Windows environment-variable problem; do not duplicate it.
- [5402](PR-5402-review.md): the timing change matches the documented maxTime direction, but the test counts scheduling rather than durable completion. The captured cloud failure is not yet attributed.
- [5427](PR-5427-review.md): the new source-role restriction merits checking against supported role-transition operations; no actual regression was established.

## Other reviewed heads

No new actionable defect was established within the stated scope for [5490](PR-5490-review.md), [5488](PR-5488-review.md), [5486](PR-5486-review.md), [5485](PR-5485-review.md), [5445](PR-5445-review.md), [5444](PR-5444-review.md), [5440](PR-5440-review.md), [5439](PR-5439-review.md), [5436](PR-5436-review.md), [5434](PR-5434-review.md), [5433](PR-5433-review.md), [5428](PR-5428-review.md), [5405](PR-5405-review.md), and [5397](PR-5397-review.md). This is not a blanket approval or proof of correctness; each record identifies relevant prior discussion and gaps.

[5406](PR-5406-review.md) is an explicitly unfinished collection-index-upgrade draft: its core slice was reviewed, but its collection command is not ready for a final verdict. [5429](PR-5429-review.md) has no changed files or substantive description and has only a status record; it has not received a security or source review. The large CLI review and the schema-description review also state their specific coverage limits.

Captured snapshots are in [evidence](evidence/). The CLI PR exceeded GitHub's diff endpoint limit; its bundle includes metadata, checks and a changed-file inventory, while its exact head remains available in Git.
