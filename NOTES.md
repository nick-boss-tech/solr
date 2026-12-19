# Non-test repository check evidence notes

- Head: 93ae9643f4f062adf2bb50558c0016d252f44f38
- Base: 9bc9b0b167a336a5090169ea623ef63502762c6c
- Command: `./gradlew check -x test --no-build-cache` (single exclusion `-x test`, no other exclusions or filters).
- Preflight: exact head/clean, no root gradle.properties, template solr.ui pins verified, operator scratch, no solr/webapp/build; fresh download of pinned UI zip from nightlies.apache.org succeeded; SHA-256 654494303e4af3b8bfb26a83d250603f19033820295591d88db0597991ce8ad2 verified before and after staging to solr/webapp/build/ui-download/.
- Result: all 10 legs rc=0; BUILD SUCCESSFUL in 18m, 550 actionable tasks executed; `:solr:webapp:verifyUiWasm` ran and `prepareUiResources` used downloaded artifact; Antora `buildLocalAntoraSite` and `checkSiteLinks` ran; no `:test` tasks ran.
- Skipped tasks in log are upstream-configured (javadoc/ecjLintMain for no-source modules and `downloadUiWasm` because staged copy was valid); none were excluded by this gate.
