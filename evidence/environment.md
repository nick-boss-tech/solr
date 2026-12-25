# Environment and gate execution

- Platform: Linux, kernel 6.18.38+; authorized Linux pool host.
- Java: JDK 21.0.12.1.
- Build: repository Gradle wrapper 9.7.0 (`gradle-9.7.0-bin.zip`); no wrapper substitution.
- Candidate and control checkouts both used `./gradlew` at source head `8a56f592a017786de3efc813d5baf1ac809fb345` and identical ignored `gradle.properties` (6,432 bytes; SHA-256 `eb076ee3bc70a961f9e76061af6a2ffdee2cf3dcb0c09a9edc51006dd35e6494`).
- Required serialized Gradle locks: `/workspace/tools/.gradle-cue-gate-sandbox.lock` and `/workspace/tools/.gradle-phone-agent-2.lock`. The runner acquired both for each Gradle command and released them between commands.
- Runner started `2026-12-25T20:52:41Z` and completed `2026-12-25T21:04:18Z`. Finite per-leg timeouts and live process/output monitoring were used; no leg timed out.
- Free inode fraction was 20.8% at the start and 18.3% after the control run; the required stop floor was 15%. No stop threshold was reached.
- No Docker runtime was installed or invoked. Docker-dependent tests were not run.
- The root check command explicitly used `-Prefguide.include=false`. The Antora site build and dependent site-link tasks were excluded; the root-check log contains no `antora` or `checkSiteLinks` execution.
- The control checkout differs from the candidate only in `solr/core/src/java/org/apache/solr/handler/admin/api/PrepareCoreRecovery.java`. The watcher test file hashes match exactly.
