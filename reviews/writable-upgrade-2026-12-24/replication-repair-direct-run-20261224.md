# Writable upgrade: synchronous replication-factor repair and direct build

The [repaired integration head](https://github.com/nick-boss-tech/solr/commit/965936546552807daf7c77c35965705aa3586b3e) passed the prescribed direct Linux tests, root checks and slim packaging on 24 December 2026. This is a development run, not a coordination-v3 gate receipt or a live TEST result. The earlier [failed run](direct-run-r4-20261224.md) used the previous head.

## Cause and repair

In-place updates are intentionally forwarded synchronously to avoid stream-order stalls. The synchronous branch obtained the replica response but discarded it, while streamed forwarding passed responses into replication-factor tracking. Consequently an acknowledged in-place update could report RF 1 even when it had been forwarded successfully. The change routes a successful synchronous response through the same response-header accounting used by the streamed path, without crediting an exception as an acknowledgement. The original failed run alone did not prove final data consistency or explain the RF; this diagnosis follows the forwarding and tracker code and is supported by the passing targeted tests below.

The new direct-distributor test checks that a successful synchronous replica response increments the tracker and a rejected request does not. The two-replica counter test checks RF 2 on both a normal and an explicitly required in-place increment, plus the transaction-log operation, prior-version chain and final contents of each replica. The other counter case checks document reconstruction and forced in-place rejection.

An initial fix commit `e7cbd4b45d5dfd3933c02a6f7b1f50f647f60c8f` failed before executing tests because `compileTestJava` treated an unused try-with-resources warning as an error. The final head adds the scoped warning suppression. The failed compilation log is retained privately (SHA-256 `9109d716b4a399c180d2de1360380dfbe192e76ce14082e0ea829d0d38fd5c1a`).

## Exact-head results

The clean isolated checkout and fork ref matched the final full head. Java 21.0.13 was used, with one test JVM and two Gradle workers. The stopped synthetic 150,000-document Solr 9 backup matched its previously recorded manifest; all 21 files were independently checked during staging. Test task graph review passed. Fresh XML was saved separately for each leg.

| Leg | Result | Time |
| --- | --- | --- |
| Focused counter and synchronous distributor tests, seed DEC24051 | 3 passed, no skips | 65 s |
| Ten regression classes, Overseer, seed DEC24051 | 64 passed, no skips | 86 s |
| Ten regression classes, distributed commands, seed DEC24052 | 64 passed, no skips | 76 s |
| Real backup Cloud test, Overseer, seed DEC24061 | 1 passed, no skips | 66 s |
| Real backup Cloud test, distributed commands, seed DEC24061 | 1 passed, no skips | 66 s |
| Core Java formatting | Passed | 33 s |
| Tidy and clean tracked tree | Passed | 34 s |
| Root `check -x test`, maximum two workers | Passed, including normal reference-guide checks | 213 s |
| Slim and scripting packaging | Passed on retry; see below | 149 s |

The two full regression modes followed the [round-four command plan](next-build-20261224.md), including its JVM flags. The focused run additionally selected `UpgradeCounterPathTest` and `SolrCmdDistributorTest.testSynchronousReplicaResponseIsCountedOnlyOnSuccess`. The full test logs showed Overseer and distributed-command runner markers for their respective modes. The real test enforced RF 2 for 23 conditional changes and one delete per arm, checked all 149,999 remaining live documents and versions on both copies, and checked the original policy objects. The control, paused and unpaused arms used independent restores from the same staged backup.

The unpaused runs recorded five and six acknowledged old-target writes, respectively, with a returned re-add attempt during the write and another after acknowledgement in the same batch. The counts are bounded test observations: an attempt can be a dropped version conflict. They do not establish sustained throughput, safe replay, coordinator restart recovery or host-loss durability.

## Packaging and retained evidence

The packaging dry run included the source-built UI and the slim, scripting tasks, with no reference-guide tasks. The first packaging attempt failed after 109 seconds because the downloaded Node binary could not load `libatomic.so.1`. After verifying the host's existing x86-64 library, a second attempt used a private task-scoped library link and `--no-daemon`; it passed in 149 seconds. The initial build's npm output reported six advisories (one low, five high); runtime exposure was not assessed. Both attempts are retained privately.

The slim archive was copied to private evidence and its copy matched the build output. Its core JAR manifest names the final head, the upgrade API class is present and no reference-guide files were listed. The scripting module was archived separately and its JAR and manifest verified. The packaged client reported version 10.2.0; it was not started as a server.

| Artifact | Bytes | SHA-256 |
| --- | ---: | --- |
| Experimental slim snapshot | 87,166,408 | `0f6480d1c96a08bb789c4639ff1a5dd87cd6b5a3a1b37ad7099c168651e931ae` |
| Separate scripting archive | 33,281 | `5e4fa2bbb0ba2de1fdc02d96568ce7f5f82dd9b82f27e7639131329431b84237` |
| Scripting JAR | 34,019 | `24022e1186859323c3885e2a9d36adc4523cfb136550bc1a74176cf38996b9d5` |

The 76-file private evidence manifest SHA-256 is `e9e5ab52ab6c9fe2aa3223c18a64cd49223bb46124995ac07e90af86fb7ba933`. It covers logs, fresh XML and retained packages. The host lock was available after the run. These results cover the named development checks at this exact head; no formal gate, TEST installation, deployment or promotion was performed. The separate workload-wrapper and shared-TEST prerequisites in the handoff remain open.
