# Complete repository check evidence notes

- Head: 93ae9643f4f062adf2bb50558c0016d252f44f38
- Base: 9bc9b0b167a336a5090169ea623ef63502762c6c
- Command: `./gradlew check --no-build-cache` (no task exclusions, no test filters).
- Preflight legs 1-7 passed, including fresh download of pinned UI zip from nightlies.apache.org and SHA-256 654494303e4af3b8bfb26a83d250603f19033820295591d88db0597991ce8ad2 verified before and after staging.
- Result: leg8 `check` exited 1 after 1h 50m. `:solr:webapp:verifyUiWasm` ran and `prepareUiResources` used the downloaded artifact. Gradle reported `:solr:solrj-streaming:test` 635 tests / 2 failures / 226 skipped and `:solr:core:test` 6947 tests / 13 failures / 275 skipped, BUILD FAILED. Because test tasks failed, later tasks in the check graph (including Antora) did not run; the check is failed and incomplete.
- All fresh JUnit XML for every case are archived under `modules/<module>/xml/`; fresh `outputs/OUTPUT-*.txt` produced for the five failing suites are under `modules/*/outputs/`. See `test-results-summary.txt` for per-module totals and all 15 failures.
- No source edits or upstream writes. git diff and git status were clean after the run.
