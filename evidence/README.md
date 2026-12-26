# SOLR-16398 core-recovery Linux r15 gate evidence

Evidence for `solr-16398-core-recovery-linux-r15-20261226` on coordination-v3. Candidate source head `594fa6ccbde02e90101196c4771977cdd81f85d2`; base `004522363321349776d0082f0573027d718d536b`; test seed `16398DEC122026`. No source repair, upstream write or checkout modification to the candidate was made; the candidate tree stayed clean at head throughout.

## Result

- Legs 1-11 (clean candidate checks) passed: head/parent/ancestor/base ancestry and the three-file change, tidy with zero diff, OpenAPI generation and Error Prone compilation, all nine candidate test classes (73 tests, 0 failures, 0 errors, 0 skips) including `PrepareCoreRecoveryAPITest.testAsyncPreparationReportsWrongNode`, module checks, root `check -x test -Prefguide.include=false`, and clean status after checks.
- Leg 12 (R12 negative-control test) exited 1 with exactly three assertion failures in four methods: `PrepareCoreRecoveryWatcherTest.testWaitForReceivingReplicaToBecomeActive` failed at `Receiver is still down`; `PrepareCoreRecoveryAPITest.testPrepareRejectsEmptyAsyncId` and `RequestCoreRecoveryAPITest.testRequestRejectsEmptyAsyncId` failed because a normal response replaced the expected `RemoteSolrException`; `PrepareCoreRecoveryWatcherTest.testV1OnlyIfLeaderActiveKeepsLocalCheck` passed in both checkouts. Classified expected-negative-control.
- Legs 13-14 passed: async sibling worktree created at the candidate head and the single-line FAILED-branch mutation applied to `GetNodeCommandStatus` only; unmodified test SHA-256 hashes matched the candidate.
- Leg 15 (synthetic async negative control) exited 1 with exactly one failure in `PrepareCoreRecoveryAPITest.testAsyncPreparationReportsWrongNode`: `AssertionError: Unexpected task failure: R15 omitted failure reason`. Classified expected-negative-control. This control demonstrates only detection of a lost reason in the polled failure response.
- Legs 16-17 passed: probe test verified at Git blob `5b989649d7f45694b774942ad25270e3b1c3b8f4` and copied as the only untracked file; tracked files unmodified.
- Leg 18 passed: `testStablePrsSnapshots` ran alone with 1 test, 0 failures, 0 errors, 0 skips; its fresh XML was saved before leg 19.
- Leg 19: `testPrsChangeDuringDecision` FAILED (exit 1, 1 failure, 0 errors, 0 skips) at `java.lang.AssertionError: PRS mixed versions matched without a joint state` after the terms hook fired (hook assertion passed, middle and end PRS snapshots active) and `B is still DOWN` passed. **PRS verdict: REPRODUCED**, showing sync v2 preparation falsely matching without a joint state under this schedule. The gate is therefore **non-green** (verdict gate-failed), reported separately from the clean candidate checks which are green.

## Evidence inventory

- `logs/`: per-leg logs (header with command, host, seed, JDK and timestamps, then full output and rc) plus the failed setup attempt and heartbeat log.
- `tests/candidate` (9 XML), `tests/control` (3 XML), `tests/async` (1 XML), `tests/prs-stable` (1 XML), `tests/prs-change` (1 XML): the five separate fresh JUnit XML sets; `tests/summary.json` holds counts and per-method status. `tests/probe/` holds the exact probe test.
- `generated/`: generated OpenAPI document and SolrJ `CoresApi.java`.
- `control/r12-control.patch`: the two-file R12 restoration patch; `mutations/` holds the isolated one-line `GetNodeCommandStatus` mutation diff.
- `provenance/`: gate runner scripts, per-leg command scripts and run-state JSON.
- `environment.md`, `api-contract.md`, `gate-review.json`: environment, generated API contract inspection and per-leg classification.
- `SHA256SUMS`: checksums for every other file in this archive; the manifest digest is the SHA-256 of `SHA256SUMS`.

## Exclusions and limits

Antora site build and dependent site-link checks were excluded per gate instructions; root check used `-Prefguide.include=false` (standard reference-guide subproject checks omitted per owner standing rule). Docker was not installed or used; Docker-dependent tests were not run. The candidate suite is the nine named classes at the pinned seed, not a full test suite. No live mixed-version cluster was needed or run. Leg 15 is a synthetic mutation control only for the polled failure-reason text. Leg 19 reports reproduction under one fixed schedule and makes no inference about field frequency.
