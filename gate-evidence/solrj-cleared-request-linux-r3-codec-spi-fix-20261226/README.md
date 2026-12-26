# SolrJ J1 r3 evidence archive

This evidence-only branch is based on fixed source commit `cd7dd7608925088642bedb7d1c8979a00ee67d41`; the source branch remains unchanged.

**Verdict: inconclusive.** The spotless Java check passed. The `testClearControls` leg stopped before its test method because test-suite initialization failed with a Log4j provider/context `ClassCastException`. The two delivery-seed legs were unrun under the stop-on-first-unexpected-result rule. The XML records `codec=Asserting(Lucene104)`, but the failed setup does not establish a gate pass or a fix to delivery behavior. The original r2 attempt remains separately released/inconclusive.

- `evidence.tar.gz` contains the fresh XML, console logs, run-state, pre/postflight metadata, board records, heartbeat, provenance, internal file checksums, and an explicit explanation that no PRIOR/DELIVERY rows were produced.
- `SHA256SUMS` verifies the archive file.

Antora site-build and dependent link checks were excluded. Docker was not used.
