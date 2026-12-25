# Writable upgrade safety repair: full gate stopped at formatting

The [full gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/writable-upgrade-r6a-safety-full-linux-r1-20261225.json) started at `272f5bc20cea1d49dc3f54fe3619c14d5f00b177`. Its first leg, `./gradlew :solr:core:spotlessJavaCheck --console=plain`, ran with JDK 21.0.13 under the host lock in a clean isolated checkout from 05:38:19 to 05:39:14 UTC on 2026-12-25. It exited 1 because the formatter found layout differences in `UpgradeCoreIndexActionTest.java`, specifically the chained update-log lookup, a long assertion, and a two-line assertion the formatter joins. No production file formatting violation was reported. The tracked checkout remained clean.

The gate stopped on this failure. Tidy, the regression suites, both Cloud modes, the historical fixtures and root checks did not run. The [focused tests](../safety-repair-focus-r1/reduced-evidence.md) passed on this head, but they do not replace full acceptance. A formatting-only commit requires a new exact-head gate.

The full log remains in restricted execution-host scratch with SHA-256 `ac54cc3f5a3079f99d53b759343c1e0f9580ec3b5d71f4e87aad9a5bbe53c290`. No shared TEST, production, deployment or upstream operation was performed.
