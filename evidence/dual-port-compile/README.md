# Dual-port diagnostic: compilation blocked

The matched diagnostic ran serially on an authorized Linux executor with OpenJDK 21.0.13, Python 3.13.18, seed `6A3E5A0126122601`, one test JVM and a maximum of two Gradle workers. The assigned overlay and fixture hashes were checked by the preflight leg. These are results for the pinned probe, not a product gate.

| Revision | Full commit | Preflight | Overlay and fixture | Test command | Cleanup |
| --- | --- | --- | --- | --- | --- |
| Base | `004522363321349776d0082f0573027d718d536b` | 0 | 0 | 1 | 0 |
| Head | `d8f4c4318218516d622ff420f2ca758d0146ae83` | 0 | 0 | 1 | 0 |

Each number is the command exit code. The test commands failed in `:solr:core:compileTestJava`, before the requested test method executed. The pinned `DualPortStatusProbeTest.java` line 183 produced a Java `[try]` warning because the `ZooKeeper` resource's `close()` may throw `InterruptedException`; compilation then failed because warnings are errors. The same warning was observed for both revisions. No test XML or behavioral observations were generated, so the matched comparison is inconclusive.

| Revision | Leg | UTC start | UTC end | Elapsed seconds |
| --- | --- | --- | --- | ---: |
| Base | Preflight | 06:26:58 | 06:26:59 | 0.92 |
| Base | Fixture | 06:27:13 | 06:27:14 | 1.07 |
| Base | Test | 06:27:46 | 06:29:08 | 81.75 |
| Base | Cleanup | 06:30:02 | 06:30:02 | 0.17 |
| Head | Preflight | 06:33:40 | 06:33:41 | 0.87 |
| Head | Fixture | 06:34:15 | 06:34:16 | 0.97 |
| Head | Test | 06:34:32 | 06:35:46 | 73.98 |
| Head | Cleanup | 06:42:32 | 06:42:32 | 0.17 |

All timestamps are December 26, 2026. Cleanup was completed after recovery of the waiting head runner, and both cleanup commands verified clean source status. Original logs remain in restricted scratch. This sanitized extract excludes internal paths, generated stores, passwords, keys, test working directories, data directories and raw environment. The assigned commands are recorded in the gate and receipt records.
