# V2 writable-upgrade slim packaging evidence

2026-12-24 UTC. Gate `writable-upgrade-v2-slim-shell-r1-20261224`; source `nick-boss-tech/solr:writable-upgrade-v2-command` at `bd6448d4e9cd52d768c05270db124ed8cc92e5af`, parent `035261ea7cfd76e863695aa5131bfe60d5eeba78`. The fork ref was rechecked after the build and still matched. A clean isolated checkout was checked both before and after packaging. Java: OpenJDK 21.0.13. Linux private scratch, two Gradle workers. No binary was uploaded to the fork.

## Commands and results

- Head/clean-worktree verification: exit 0 before and after. The Git commands used `--no-pager` per resident-lane rules. `git diff --exit-code` passed.
- `./gradlew :solr:packaging:installSlimDist :solr:packaging:slimDistTar :solr:modules:scripting:assemblePackaging -Psolr.ui.buildFromSource=true -Prefguide.include=false --max-workers=2 --dry-run`: exit 0; task graph had no Antora or reference-guide task.
- The same command without `--dry-run`: exit 0. Gradle reported 46 actionable tasks, 42 executed and 4 up-to-date.
- Slim tar: 87,154,752 bytes, SHA-256 `05cd8072fd674ab77cb48ab01667997ef4822752bf9c7446f017405c941449f7`, 1,614 listed entries. The installed slim tree and archive omitted `modules` and `example`. Packaged client reported `10.2.0`.
- Scripting module JAR: 34,019 bytes, SHA-256 `43385f38a65980f55117142fe067c8c08be910a8d78dab8c5ac2cd96076d0485`. Separate module tar: 33,092 bytes, SHA-256 `121d84d28bfc1526f2e0cb6afc135a3be34b19358233563aeb3c0d9002784864`; the JAR extracted from that archive had the same digest.
- The installed slim tree's JAR listings contained `org/apache/solr/handler/admin/api/UpgradeCollectionIndex.class`, `org/apache/solr/client/api/model/UpgradeCollectionIndexRequestBody.class`, and `org/apache/solr/client/solrj/request/CollectionsApi$UpgradeCollectionIndex.class`.
- Both archives were copied to a new owner-only private handoff. `sha256sum -c` passed there, and a separate byte comparison of each retained copy against its build output passed. A private manifest identifies the full head. Detailed internal paths and raw logs remain in the operator workspace.

## Timing and build environment

The new task-owned Gradle home was cold at the start. The isolated checkout took 6 seconds (05:28:27–05:28:33); the Gradle dry run took 110 seconds (05:28:51–05:30:41), including initial tooling setup; packaging took 190 seconds (05:31:29–05:34:39); archive, class and private-copy verification took 3 seconds (05:35:24–05:35:27). These measured steps total 309 seconds. The elapsed window from checkout start through verification end was 7 minutes, including orchestration gaps. No TEST transfer or deployment was performed or timed. Task-specific `LD_LIBRARY_PATH` exposed one already-installed `libatomic.so.1` for the downloaded Node runtime; no shared library was changed.

The source-built UI progressed through WebAssembly compilation and optimization during the build. Per-task durations were not collected, so its exact contribution is unknown. npm printed deprecation warnings and an audit summary of six vulnerabilities (one low, five high); these notices were not investigated and do not by themselves establish impact in the shipped artifact. Error Prone was disabled for this non-CI packaging run.

## Scope

This is packaging evidence only, for the exact source head above. It does not prove V2 functional tests, concurrency, live behavior, security-audit resolution, or release readiness. The independent V2 Linux test gate remains separate. No TEST installation, launcher change, live data access, service start or restart was performed.
