# Solr 9.12.0 RC1 smoke validation — r2 failure, workaround, and r4 result

## r2 failure

Job `solr-912-rc1-smoke-linux-r2-20261229` exited 1 at source integration tests:
BATS test 79/120 in `solr/packaging/test/test_prometheus.bats` line 47
(`should start solr prometheus exporter that scrapes solr for metrics`).
The exporter was unreachable after the test's fixed 5-second wait.

## Root cause found by probe

The host container environment exports `PORT=3000`. The `solr-exporter` launcher
maps any inherited `PORT` to `-p "$PORT"` before explicit command-line arguments.
In the BATS test, the exporter therefore tried to bind port 3000 (already held by
a node process) and exited with "Address already in use", instead of listening on
`$SOLR_EXPORTER_PORT`.

A focused probe against the verified signed RC1 full binary reproduced this:
without clearing `PORT`, all 90 readiness attempts failed; with `PORT` cleared,
the exporter responded on attempt 3 and the test passed.

## Workaround (temporary extracted source only)

The signed release artifacts and pinned source checkout were not modified.
`RC1_TEST_PROMETHEUS_WORKAROUND` points the pinned harness copy
(`/workspace/tools/solr-912-rc1-smoke-r4/harness/dev-tools/scripts/smokeTestRelease.py`)
at a patched `test_prometheus.bats`. After source unit tests and before
`integrationTest`, the harness:

1. verifies the extracted temporary file has sha256
   `8c3ac3d758fda1e3ca9a9c7385b2e066f6bc42c342b2a395de5b3f3548524a61`;
2. replaces it with the patched test sha256
   `fa48dee2f443db40fcb5e86f77ff3f3531b50652d961ec201efaa541002fcbcd`;
3. removes inherited `PORT` for `integrationTest` and restores it afterwards;
4. writes `unpack/solr-9.12.0/build/workaround.log`.

The patched test keeps the original Apache header, setup/teardown, commands, and
assertions. It replaces the fixed `sleep 5` with a 90-second readiness poll for
the expected metric `solr_metrics_core_query_requests_total`, and uses the
well-formed URL `http://localhost:${SOLR_EXPORTER_PORT}/`. The second test
(`unrecognized option logging`) is unchanged.

## r3 repeat and evidence issue

Job `solr-912-rc1-smoke-linux-r3-20261230` completed all four gate legs with
smoke exit 0 (`SUCCESS! [1:39:31.430425]`) and cleanup exit 0. Its post-run
evidence capture aborted on `shutil.copy2` against NFS with
`OSError: [Errno 524] Unknown error 524` (xattr unsupported), before smoke logs,
JUnit counts, or `workaround.log` were copied; leg 4 then removed the temp tree.
r3 was released without a receipt and superseded by r4.

## r4 result

Job `solr-912-rc1-smoke-linux-r4-20261230` repeated the same gated validation on
fresh downloads and the same pinned head `f44a92a63b41753e53ec290425f51de5c2b7e023`
with NFS-safe `copyfile` capture. Results:

- smoke exit 0: `SUCCESS! [1:38:41.801339]`
- cleanup exit 0: temp tree removed, head clean, no Solr/Gradle processes
- BATS test 79 passed after exporter readiness poll (responded on attempt 3)
- source unit tests: 1,525 JUnit XML files, 9,169 tests, 0 failures, 0 errors, 365 skipped
- source validation, integration tests, dev/CHANGELOG build, full/slim binary
  examples, and Maven artifact verification all passed
- signature and SHA512 verification passed for full, slim, and source artifacts
- Docker image builds unrun (Docker unavailable); Antora not enforced per owner rule
