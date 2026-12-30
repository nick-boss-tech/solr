# Solr 9.12.0 RC1 signed smoke triage (vm6, 2026-12-29/30 UTC)

Job: solr-912-rc1-smoke-linux-r2-20261229
Head: f44a92a63b41753e53ec290425f51de5c2b7e023 (parent bf226e0f548ffa3530329997efec2316118b30bb)
Verdict: smoke-failed (non-green). Leg 3 (smokeTestRelease.py) exited 1; leg 4 cleanup exited 0.

## Passed before the failure
- KEYS fetched from https://downloads.apache.org/solr/KEYS (sha256 ad17d9f81c5f63f1175af8e7d5451f8aed25aa2869543bfda3c01cc0f4930a69, 63 pub keys).
- SHA512 digests and signatures verified for solr-9.12.0.tgz, solr-9.12.0-slim.tgz, solr-9.12.0-src.tgz.
- Full binary example (techproducts) and slim binary example (films) launched, queried, and stopped successfully.
- Source distribution: no JARs/WARs check passed; `./gradlew --no-daemon check -p solr/documentation` passed (script proceeded to unit tests); unit tests `./gradlew --no-daemon test -Dtests.nightly=false` passed (script proceeded to integration tests). JUnit evidence: 1525 XML files, 9169 tests, 0 failures, 0 errors, 360 skipped.
- Source integration tests ran BATS 1..120; tests 1-78 and 80-120 passed.

## Failure
- BATS test 79/120 `should start solr prometheus exporter that scrapes solr for metrics` failed in 20260 ms.
- File: solr/packaging/test/test_prometheus.bats line 47; `assert_output --partial 'solr_metrics_core_query_requests_total'` failed.
- Curl output: `curl: (7) Failed to connect to localhost port 46063 after 0 ms: Connection refused`.
- Test starts Solr (port 45963), then starts solr-exporter on 46063 in background with `run ... >&3 &`, sleeps 5 seconds, and curls the exporter.
- Gradle result: `> Task :solr:packaging:integrationTests FAILED`, `BUILD FAILED in 22m 19s` (106 actionable tasks: 71 executed, 35 up-to-date).
- smokeTestRelease.py aborted in verifySrcUnpacked at line 656 and did not reach source dev build, CHANGELOG check, or Maven artifact checks.

## Triage (decision ladder rung 1 + recorded history)
- The failing test lines are unchanged from the 2024 introduction of test_prometheus.bats (git blame: 3d268bc57d7b 2024-05-31; line 41 from 6db5cf75886 2024-10-28; last test-file change f5199e4c8c8 SOLR-17638 2025-04-25). No RC1-specific change is indicated by code history.
- The test uses a fixed 5-second wait after backgrounding solr-exporter and does not capture exporter stderr for assertion (output captured by `run`). Known Solr history documents prometheus exporter tests failing when the exporter port is not online yet (SOLR-13786) and Java 21 problems running test_prometheus.bats (apache/solr PR #2602 discussion: same assertion failed on Java 21).
- Local check confirmed curl reparses the single-slash URL `http:/localhost:46063/` the same way and produces the same connection-refused diagnostic, so the malformed-looking URL is not the cause.
- Probable cause: timing-sensitive exporter readiness on this host under the fixed 5-second wait. This is not proven by a rerun; no rerun was performed because the gate rule forbids relaunching a run that executed tests and failed.

## Verification and cleanup
- Temp tree /tmp/solr-912-rc1-smoke-r2-20261229 removed; head clean at f44a92a63b41753e53ec290425f51de5c2b7e023; no smokeTestRelease.py or solr-9.12.0 processes; build lock released at 2026-12-30T00:54:29Z.
- Docker image build legs unrun (Docker unavailable). Antora/ref-guide not enforced per owner standing rule. Maven artifacts checks unrun because smokeTestRelease.py stopped at source integration tests.
