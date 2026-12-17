# r2 evidence recovery

r1 XML preserved: old-test-r1.xml, sha256 in checksums.txt. It is the old-test
run, 10 tests, 1 failure, Broken pipe cause chain. Merged-test XML was
overwritten by the old-test run and is unavailable; console logs were not
retained beyond tail output. No instrumentation existed in r1; commit state
was inferred from code, not observed.

Controlled comparison and deterministic cases from r2 remain unimplemented in
this pass; blockers: four-mode probe needs new test harness code in
AbstractFullDistribZkTestBase shape, two-shard increment probe needs routed
collection setup. Recommendation unchanged from r1 REPORT.md.
