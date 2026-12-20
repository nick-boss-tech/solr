# solrj-update-outage-linux-r2-20261220 assessment

Seed AC04756118EE9E42, CloudUpdateOutageTest, 8 methods per build, 32 cases.
Deviation: pinned capture program not run; own capture runner
(run-outage-r2.py, after gate_capture_own.py) with solr-gradle.sh launcher
instead of ./gradlew, per Nick 2026-12-20 direction. Gradle arguments,
seed, heads and test blob 780c2bac unchanged. Antora not in scope.

- 01 fallback-control f900e16f exit 1: 8 tests, 4 failures. Healthy and
  Warm pass for both providers; MissingEntry and RestoreBeforeRetry fail
  for Http and Zk with "Caller lost the first update response". Traces:
  outcome returned=false, attempts=1, wire=1, leader=1 in the failing
  cases, so the update applied once and the caller still got an error.
- 02 fallback-fix bc5e48d1 exit 0: 8/8 pass, all outcomes returned=true,
  original=true, attempts=1, wire=1, leader=1.
- 03 main-control f0a12d66 exit 1: 8 tests, 6 failures. Only Healthy
  passes; Warm, MissingEntry and RestoreBeforeRetry fail for both
  providers with the same caller-lost-response assertion, leader=1,
  wire=1.
- 04 main-fix 32544da7 exit 0: 8/8 pass, same single-effect outcomes.
- 05 spotlessJavaCheck on fallback-fix exit 0.
- 06 seal: comparison.json plus SHA256SUMS over the evidence tree,
  verified with sha256sum -c before publication.

Reading: the fallback build already covers the Warm case that main
loses; the fix additionally covers MissingEntry and RestoreBeforeRetry
on both providers and both bases. No duplicates observed: wire=1 and
leader=1 in all 32 outcome rows. Diagnostic only; no default-routing
or production-frequency claim.
