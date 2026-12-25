# SOLR-16398 core-recovery r12 successor gate evidence

This archive records the approved successor gate for `solr-16398-core-recovery-linux-r12-phone-agent-2-20261225` on coordination-v3. Candidate source head: `8a56f592a017786de3efc813d5baf1ac809fb345`; base: `004522363321349776d0082f0573027d718d536b`. The candidate checkout remained clean and no source repair or upstream write was made.

## Result

The 10 required positive gate legs exited 0. The nine-class candidate suite ran with seed `16398DEC122026`: 68 tests, 0 failures, 0 errors, 0 skips. Leg 11 is the required behavioral negative control: the old `PrepareCoreRecovery.java` implementation was restored as the only control diff, and the exact watcher test exited 1 at the intended assertion, “Expected exception SolrException but no exception was thrown.” It had 1 failure, 0 errors, and 0 skips. This is classified as the expected negative control, not an unexpected gate failure. See `gate-review.json` and `provenance/run-state.json`.

## Evidence inventory

- `generated/`: generated OpenAPI document and SolrJ `CoresApi.java`.
- `tests/candidate/` and `tests/control/`: fresh JUnit XML for all candidate classes and the negative control; `tests/summary.json` contains validated counts.
- `control/PrepareCoreRecovery.java.diff`: exact single-file restoration patch used for the control.
- `tests/candidate-control-test-file-hashes.json`: same SHA-256 for the watcher test in both checkouts.
- `logs/`: copied leg logs with credential-pattern redaction applied; the raw-log scan found no sensitive-looking matches.
- `provenance/`: raw gate runner and run-state output.
- `environment.md` and `api-contract.md`: environment, coverage exclusions, and inspected generated API contract.
- `SHA256SUMS`: checksums for every other file in this archive.

## Exclusions and limits

The Antora site build and dependent site-link checks were excluded per gate instructions. The root check used `-Prefguide.include=false`, so reference-guide subproject checks were omitted. Docker was not installed or used; Docker-dependent tests were not run. This gate includes the nine named candidate classes, module checks with tests excluded, and root check with tests/reference guide excluded; it is not a full unfiltered test suite.

The raw `provenance/run-state.json` was written before semantic review and therefore labels leg 11 as awaiting assertion review. `gate-review.json` records the completed review and final expected-negative-control classification without changing the raw run output.
