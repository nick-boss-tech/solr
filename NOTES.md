# solrj-cloud-integrated-streaming-linux-r16-20261219 — vm2 gate notes

## Scope and host

- Job/assignment/gate: `solrj-cloud-integrated-streaming-linux-r16-20261219` (assignment/gate committed at board `c7e2c13fd9118350041dd496dab918eef7c73da2`).
- Host: `vm2` (recorded host id; system hostname is `localhost`, never used as a pool id).
- Environment: Linux aarch64 microvm, 4 CPUs, 7.8 GiB RAM, Temurin JDK `21.0.12.1+1`, `JAVA_HOME=/workspace/jdk/jdk-21.0.12.1+1`, `GRADLE_USER_HOME=/workspace/gradle-home`, writable workspace/Gradle home, loopback bind verified, no `/workspace/tools` mounts file, per-host Gradle lock free, no competing Java/Gradle process observed at preflight.
- Claim: initial claim at `2026-12-19T22:33:01Z` (lease to `23:03:01Z`), renewed `22:59:34Z` (to `23:29:34Z`), heartbeat renewal `23:28:47Z` (to `23:58:47Z`) and `23:54:41Z` (to `2026-12-20T00:24:41Z`). Heartbeats were pushed at least every five minutes throughout; all completed with rc=0 (`heartbeat.log`).
- Prior work: checked no existing claim/heartbeat for this job at board tip `c7e2c13fd9118350041dd496dab918eef7c73da2`; claimed only after the check (`preflight/host-environment.txt`). All tests ran sequentially on vm2 under the per-host Gradle lock; no concurrent tests ran in one checkout.

## Checkouts and preflight

Four distinct isolated full-history (non-shallow) clones of `https://github.com/nick-boss-tech/solr.git`:

| Role | Path | Exact HEAD | Notes |
|---|---|---|---|
| control | `/workspace/gates/solrj-r16-control` | `c6a859c61620c031fc5329dc686138023ff5f27a` | clean, 39748 commits |
| candidate | `/workspace/gates/solrj-r16-candidate` | `63fad0ff02e7ba855fefc5c3d420f10aac2ebb64` | branch `solrj-cloud-integrated-compile-r16`, direct child of `cf93ad971cf7b4f646f852bf19c3d1905afdb6ca`, 39750 commits |
| parent | `/workspace/gates/solrj-r16-parent` | `9bc9b0b167a336a5090169ea623ef63502762c6c` | clean, 39741 commits |
| r8 | `/workspace/gates/solrj-r16-r8` | `032badad9caf8446bcbbe0101ace0372bc626275` | branch `solrj-cloud-recreation-races-r8`, clean, 39745 commits |

- Realpaths are distinct and all checkouts were clean before and after the gate (`preflight/checkouts.txt`, `preflight/final-source-status.txt`, leg 18).
- Ancestry verified: candidate parent equals `cf93ad971cf7b4f646f852bf19c3d1905afdb6ca`; parent and r8 are ancestors of control and candidate; control is an ancestor of candidate (`preflight/ancestry.txt`).
- Candidate delta `cf93..63fad0ff`: only `solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java` (+6/-2), exactly the two documented `SolrInputDocument` constructor repairs (lines 594 and 866 in the repaired file; the old three-argument constructor is replaced by `new SolrInputDocument("id", ...)` plus `setField`). Candidate test-file SHA-256 `ab133adc7c14ed2618ba191a86cc77ce1021b32c544230c660776a57ec6ee3cc`; cf93/control SHA-256 `5931cb5769b1eaa7810be84e62e10f3e4a0a4d399bf0263579ae5280faa9c70c` (`preflight/source-diff.txt`). No old r12 blob hash was demanded.
- Control..candidate explicit comparison: production change `solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java` (+10/-0, the second known-stale bound in `loadDocCollection` lines 1298-1307); test change only `CloudRoutedUpdateRetryTest.java` (+6/-2). SolrJ test source diff is empty (`control..candidate solrj test diff` empty, leg 4 exit 0).
- Candidate's 10-line cache change adds a second `ref.isKnownStale()` bound inside `loadDocCollection`, after the existing first re-read; it removes the cached entry and throws `SERVICE_UNAVAILABLE` with `"Collection state changed repeatedly while refreshing: " + collection`.
- `cf93..candidate` does not touch `CloudRoutedUpdateRetryTest.java:346`, the line blamed below: blame attributes line 346 to control commit `c6a859c61620c` (`Test routing changes after update route selection`).

## Gate execution and wrapper

- All 18 exact gate commands were run by `/workspace/tools/gate-solrj-r16-integrated.sh` using the listed `./gradlew` invocations and `/workspace/tools/gate-solrj-r6-lib.sh`; no alternate Gradle wrapper, no timeout changes, no forced TLS beyond the explicit leg-9 `-Ptests.ssl=true`, no silent retries, no source edits.
- Every leg archived command, start/end UTC/epoch, exit code, timing, stdout, stderr, and fresh XML/OUTPUT copies when produced (`summary.txt`, `leg*/`, `observations.txt`, `xml/`, `outputs/`).
- Total gate execution window: `2026-12-19T23:03:15Z` to `2026-12-19T23:58:46Z` (plus claim/preflight before and publication after). Driver completion `r16_driver_complete 2026-12-19T23:58:46Z`.

## Leg results

| Leg | Command intent | rc | Timing / elapsed | Observed result |
|---|---|---|---:|---|
| 1 | Candidate head/parent/clean | 0 | 4s | Exact candidate, parent cf93, clean |
| 2 | Control head/clean | 0 | 5s | Exact control, clean |
| 3 | Candidate delta from cf93 | 0 | 2s | Only constructor-repair test file |
| 4 | Candidate vs control SolrJ test diff | 0 | <1s | Empty diff |
| 5 | Control cache suite | 1 | 5m24s wall / XML 4.229s | 18 tests, 1 failure, 0 errors, 0 skips; expected obsolete-state assertion |
| 6 | Candidate six SolrJ suites | 0 | 6m7s wall / 59 tests | 59 tests, 0 failures/errors/skips (six fresh XMLs) |
| 7 | Candidate core full (CloudRoutedUpdateRetryTest + ReplicaFailoverSafetyTest) | 1 | 2m9s wall | **Compile failure** at `:solr:core:compileTestJava`; 0 XML, 0 tests, 0 OUTPUT |
| 8 | Candidate eight named core methods, second seed | 1 | 2m6s wall | **Compile failure** same line; 0 XML, 0 tests, 0 OUTPUT |
| 9 | Candidate forced-TLS TestTaskManagement | 1 | 2m4s wall | **Compile failure** same line; 0 XML, 0 tests, 0 OUTPUT |
| 10 | Candidate ZooKeeper provider | 0 | 1m20s wall / XML 2.555s | 1 test, 0 failures/errors/skips |
| 11 | Candidate scoped spotless | 0 | 1m17s wall | BUILD SUCCESSFUL; no tests ran (stale XML disclosure below) |
| 12 | Parent head/clean | 0 | 5s | Exact parent, clean |
| 13 | Parent StreamDecoratorTest | 0 | 6m12s wall / XML 86.115s | 55 tests, 0 failures/errors/skips; fresh XML only (no OUTPUT file) |
| 14 | r8 head/clean | 0 | 6s | Exact r8, clean |
| 15 | r8 StreamDecoratorTest | 1 | 6m20s wall / XML 89.361s | 55 tests, 1 failure `testParallelCommitStream` (404); fresh XML + OUTPUT |
| 16 | Candidate head/clean before stream | 0 | 4s | Exact candidate, clean |
| 17 | Candidate StreamDecoratorTest | 1 | 3m20s wall / XML 88.537s | 55 tests, 1 failure `testParallelCommitStream` (404); fresh XML + OUTPUT |
| 18 | Final git clean all checkouts | 0 | 17s | All four clean; final source status archived |

### Leg 5 control cache (expected failure)

- Seed `AC04756118EE9E42`; observed locale `mdf-RU`, timezone `Africa/Brazzaville`, asserts true, UTF-8, randomized SSL false/clientAuth false.
- XML: `TEST-org.apache.solr.client.solrj.impl.CloudSolrClientCacheTest.xml`, 18 tests, 1 failure, 0 errors, 0 skipped, suite time 4.229s, timestamp `2026-12-19T23:11:41.190Z`.
- Failure: `testSecondRecreationDuringRefreshDoesNotPublishKnownStaleState` (0.045s), `java.lang.AssertionError: Waiter received known obsolete state expected same:<...third...>` at `CloudSolrClientCacheTest.java:698` (`org.junit.Assert.failNotSame`). The assertion compares a third-recreation `DocCollection` (expected, `gettingstarted_shard1_third_replica1/2`, `shard2_third_replica1/2`) with the returned second-recreation state (`...second_replica1/2`). This is the expected obsolete-state assertion/trace, not a fixture or infrastructure failure.

### Leg 6 candidate SolrJ suites

Exit 0, BUILD SUCCESSFUL in 6m3s; 59 tests total, 0 failures/errors/skips, seed `AC04756118EE9E42`, no per-suite OUTPUT files, six fresh XMLs:

| Suite | Tests | Time (s) | Fail/Err/Skip |
|---|---:|---:|---|
| CloudHttp2SolrClientRetryTest | 1 | 8.662 | 0/0/0 |
| CloudHttp2SolrClientTest | 25 | 53.396 | 0/0/0 |
| CloudSolrClientCacheTest | 18 | 2.089 | 0/0/0 |
| LBAsyncSolrClientTest | 4 | 0.045 | 0/0/0 |
| LBSolrClientRetryUnsentTest | 3 | 0.046 | 0/0/0 |
| LBSolrClientTest | 8 | 0.344 | 0/0/0 |

This includes candidate `CloudSolrClientCacheTest` passing (contrast leg 5 control failure), so the added repeated-refresh guard is exercised by its focused cache suite and passes there.

### Legs 7-9 candidate core/TLS: compile blocker

All three commands failed before executing any test at `:solr:core:compileTestJava` with the same Error Prone/`-Werror` diagnostic:

```
/workspace/gates/solrj-r16-candidate/solr/core/src/test/org/apache/solr/cloud/CloudRoutedUpdateRetryTest.java:346: warning: [try] auto-closeable resource cleanup is never referenced in body of corresponding try statement
    try (AutoCloseable cleanup =
                       ^
error: warnings found and -Werror specified
```

- Leg 7: `:solr:core:test --tests CloudRoutedUpdateRetryTest --tests ReplicaFailoverSafetyTest -Ptests.ssl=false -Ptests.seed=AC04756118EE9E42 -Ptests.maxfailures=30 --no-build-cache`; failed in 2m7s, 0 XML, 0 OUTPUT, 0 test cases.
- Leg 8: eight named methods (six `CloudRoutedUpdateRetryTest` recreation/leader-move methods and two `ReplicaFailoverSafetyTest` methods) at seed `5EEDC0DE11111111`, `-Ptests.ssl=false`; failed in 2m5s, 0 XML, 0 OUTPUT, 0 test cases.
- Leg 9: `TestTaskManagement` at seed `9C9BD6666393E856`, locale `kam`, timezone `America/Atka`, UTF-8, `-Ptests.ssl=true`; failed in 2m3s, 0 XML, 0 OUTPUT, 0 test cases.
- Consequently the required behavioral evidence is **not obtained**: the expected 25+7 core cases, 8 second-seed cases and 9 TLS cases were not compiled or executed; skips = N/A (no suites started), fixture failures = N/A (no execution). Compilation is not treated as behavioral proof. Line 346 was introduced in control `c6a859c61620c`, not in the two constructor repairs that are the sole `cf93..candidate` delta. No source was edited to work around it.
- Minimal remediation for the next gate: repair the unused `AutoCloseable cleanup` try-resource pattern in `CloudRoutedUpdateRetryTest.java` (use the resource or replace it with a correct cleanup construct), then rerun legs 7-9 unchanged.

### Leg 10 provider / leg 11 formatting

- Leg 10: 1 test, 0 failures/errors/skips, XML time 2.555s, `ZkClientClusterStateProviderTest.testKnownAliasDoesNotReadAliasState` 1.552s, BUILD SUCCESSFUL 1m19s.
- Leg 11: spotless checks for `:solr:solrj` and `:solr:core` succeeded in 1m15s; no tests run. **Disclosure:** the driver's `xml/` snapshot for leg 11 contains a stale copy of leg 10's `TEST-org.apache.solr.client.solrj.impl.ZkClientClusterStateProviderTest.xml` because Gradle left the previous test-results directory in place; it is not fresh leg-11 output and is not counted. See `leg11-candidate-spotless/xml-provenance.txt`.

## Streaming comparison: complete StreamDecoratorTest

Exact command on parent, r8 and candidate (same seed/order/no TLS forcing/no source edits/no retry):

```
./gradlew :solr:solrj-streaming:test --tests org.apache.solr.client.solrj.io.stream.StreamDecoratorTest \
  -Ptests.seed=9C9BD6666393E856 -Ptests.locale=agq-Latn-CM -Ptests.timezone=SystemV/YST9 \
  -Ptests.asserts=true -Ptests.file.encoding=UTF-8 -Ptests.maxfailures=30 --no-build-cache
```

### Suite/outcome summary

| Head | rc | Tests | Fail/Err/Skip | Suite time | Seed/params | XML / OUTPUT |
|---|---:|---:|---|---:|---|---|
| parent `9bc9b0b167a3` | 0 | 55 | 0/0/0 | 86.115s (ts 23:40:27.368Z) | as above; randomized SSL false/clientAuth false | fresh XML only; Gradle wrote no per-suite OUTPUT. Console `###Starting` log is inside XML `<system-err><![CDATA[...]]>` (8219 lines) |
| r8 `032badad9caf` | 1 | 55 | 1/0/0 | 89.361s (ts 23:48:29.527Z) | as above; randomized SSL false/clientAuth false | fresh XML + OUTPUT (8348 lines) |
| candidate `63fad0ff02e7` | 1 | 55 | 1/0/0 | 88.537s (ts 23:53:38.538Z) | as above; randomized SSL false/clientAuth false | fresh XML + OUTPUT (8356 lines) |
| archived r13 r8 `032badad9caf` | 1 | 55 | 1/0/0 | 82.916s | same seed/params; r13 evidence | archived r13 leg 18; same failure method |

All four runs recorded the identical 55-method order. `testParallelUpdateStream` is #15, `testParallelPriorityStream` #17, `testParallelReducerStream` #53, `testParallelCommitStream` #54 of 55; target relative order is update → priority → reducer → commit in every head.

### Per-head creation/deletion/route sequence

Common shape: `testParallelUpdateStream` creates the destination collection with one replica per shard using `replica_n3` on one shard and `replica_n1` on the other, streams a parallel update to those two cores, then unloads/deletes the collection. Later `testParallelCommitStream` recreates the same collection name with the replica numbers swapped (`replica_n1`/`replica_n3` on the opposite nodes, usually the same two node ports), starts a parallel commit stream, and a destination update is sent to the **old** core path on the old node and returns 404.

**Parent `9bc9b0b167a3` (leg 13) — passed 55/55, but also hit stale 404 routes**

- Update window: start log ms 22964; created at 23215: `parallelDestinationCollection_shard1_replica_n3 @ 127.0.0.1:39543`, `shard2_replica_n1 @ 127.0.0.1:40205`; collection create 23217. `/stream` requests at 23611 worker0 on `127.0.0.1:36915` and 23614 worker1 on `127.0.0.1:35999` serialize update connection as all four HTTP URLs `[39543, 35999, 36915, 40205]` and inner search as ZK `127.0.0.1:40391/solr`. Destination `CLUSTERSTATUS collection=parallelDestinationCollection&includeAll=false` on node 40205 at 23617. Seven updates at 23648-23998 returned status 0 to the two old cores with `_stateVer_=parallelDestinationCollection:7`; cleanup closing/unload at 24027-24140, state deleted 24142, collection delete 24154; test end 24259.
- Commit window: start 73833; created at 74079: `shard2_replica_n3 @ 40205`, `shard1_replica_n1 @ 39543`; collection create 74080. `/stream` at 74483 worker0 (36915) and 74486 worker1 (35999), same four-HTTP-URL connection and ZK search connection. At **74488** two destination updates returned **404**: `http://127.0.0.1:39543/solr/parallelDestinationCollection_shard1_replica_n3/update?...` and `http://127.0.0.1:40205/solr/parallelDestinationCollection_shard2_replica_n1/update?...` (old update-test names). At 74489 the old client logged `Request to collection [parallelDestinationCollection] failed due to (404) ... retry=0 maxRetries=5 commError=false errorCode=404`; at 74490 a destination `CLUSTERSTATUS` refresh was requested; at 74520-74522 five updates returned status 0 to the new cores (`shard2_replica_n3` on 40205, `shard1_replica_n1` on 39543) with `_stateVer_=parallelDestinationCollection:7`; commits at 74863/74868 returned status 0. Cleanup 74886-74993; test passed.
- Update-destination fetch (23617) to commit 404 (74488): **50,871 ms**, below the 60s cache TTL. There was no destination `CLUSTERSTATUS` between 23617 and 74488.

**r8 `032badad9caf` (leg 15) — failed `testParallelCommitStream`**

- Update window: start 23310; created at 23573/23574: `shard1_replica_n3 @ 127.0.0.1:33715`, `shard2_replica_n1 @ 127.0.0.1:46639`; collection create 23576. `/stream` at 23980 worker0 on `43735` and 23981 worker1 on `46757`; update connection HTTP `[46639, 46757, 33715, 43735]`, inner search ZK `33817`. Destination `CLUSTERSTATUS` at 23987 on 46757. Seven updates 24019-24404 status 0 to old cores with `_stateVer_:7`; cleanup/delete 24437-24562; test end 24667.
- Commit window: start 77540; created at 77784/77785: `shard1_replica_n1 @ 33715`, `shard2_replica_n3 @ 46639`; collection create 77787. `/stream` at 78186 worker0 (43735) and 78187 worker1 (46757), same HTTP connection. At **78192** two 404s to old cores: `http://127.0.0.1:33715/solr/parallelDestinationCollection_shard1_replica_n3/update?_stateVer_=parallelDestinationCollection%3A7&wt=javabin` and the old `shard2_replica_n1` on 46639. No destination `CLUSTERSTATUS` occurred between the update-test fetch at 23987 and 78192; the next destination fetch was at 78205, after the 404. `ExceptionStream` logged ERROR at 78203 with `CloudSolrClient$RouteException` from `directUpdate(CloudSolrClient.java:438)` / `getRouteException(CloudSolrClient.java:509)` through `requestWithRetryOnStaleState`; URL in the failure is old `shard1_replica_n3` on 33715. Cleanup/delete 78216-78297; test failed in 0.778s.
- Update-destination fetch (23987) to commit 404 (78192): **54,205 ms** (<60s). Failing commit window had exactly two destination update HTTP requests, both 404; no 2xx destination shard update in that window.

**Candidate `63fad0ff02e7` (leg 17) — failed `testParallelCommitStream`**

- Update window: start 24322; created at 24614: `shard2_replica_n1 @ 127.0.0.1:36855`, `shard1_replica_n3 @ 127.0.0.1:37229`; collection create 24617. `/stream` at 25157 worker0 on `34381` and 25161 worker1 on `32943`; update connection HTTP `[36855, 32943, 37229, 34381]`, inner search ZK `38579`. Destination `CLUSTERSTATUS` at 25164 on 34381. Seven updates 25195-25650 status 0 to old cores with `_stateVer_:7`; cleanup/delete 25680-25817; test end 25922.
- Commit window: start 76620; created at 76867/76868: `shard2_replica_n3 @ 36855`, `shard1_replica_n1 @ 37229`; collection create 76870. `/stream` at 77262 worker0 (34381) and 77265 worker1 (32943), same HTTP connection. At **77269** two 404s to old cores: old `shard1_replica_n3` on 37229 and old `shard2_replica_n1` on 36855; the exception URL is `http://127.0.0.1:36855/solr/parallelDestinationCollection_shard2_replica_n1/update?_stateVer_=parallelDestinationCollection%3A7&wt=javabin`. `ExceptionStream` ERROR at 77284 with same `CloudSolrClient$RouteException` `getRouteException`/`directUpdate` stack; next destination `CLUSTERSTATUS` only at 77286 after the error. Cleanup/delete 77297-77377; test failed in 0.781s.
- Update-destination fetch (25164) to commit 404 (77269): **52,105 ms** (<60s). Failing commit window again had exactly two destination update HTTP requests, both 404; no 2xx destination shard update in that window.

**Archived r13 comparison (r8 `032badad9caf`, leg 18)**: same 55-method order, suite 82.916s, failure `testParallelCommitStream` 0.776s with two 404s; old update cores were `shard2_replica_n3`/`shard1_replica_n1` and commit recreated the reversed names; update fetch to 404 gap **49,059 ms** (<60s); same no-successful-commit-update pattern.

### Streaming causal assessment and limits

- **What the traces establish:** The streaming expression in all runs explicitly serializes the update/commit `solrConnection` as four HTTP base URLs, while the inner `search(collection1...)` connection is ZK. The worker receiving all export partitions (worker0) issued the destination requests; the other worker issued none. In each failing r8/candidate commit window the two destination requests went to the *previous* collection incarnation's core names/nodes and returned 404, with no destination `CLUSTERSTATUS` refresh between the earlier update-test state fetch and the 404, at 49-54s after that fetch (all inside the 60s cache TTL). Both the old and recreated states carried `_stateVer_=parallelDestinationCollection:7`, so a stale route could retain the same collection version across delete/recreate. Server-side HTTP access logs corroborate that only two destination update requests occurred in the failing commit window and neither succeeded; this does not rely solely on the client-side 404 to establish absence of a 2xx request in that window, though it is not a distributed apply audit.
- **Parent versus r8/candidate:** Parent passed **despite also receiving two stale-route 404s** in its commit test. Its old `CloudSolrClient` catch path treats 404 as stale collection state, logs the retry, invalidates/refreshes the cache (`CLUSTERSTATUS` at 74490), and retries successfully against the new cores (`74520-74522`, status 0). r8 and candidate contain commit `93ae9643f4f0` from the branch, which introduces `RoutedUpdateFailure`; `CloudSolrClient.directUpdate` throws it for a multi-route update failure when routes were not all unsent (candidate/r8 lines 426/440/453/493), and `requestWithRetryOnStaleState` catches `RoutedUpdateFailure` at line 792, calls `refreshAfterRoutedFailure`, then immediately rethrows the underlying exception instead of retrying. That branch behavior makes the same stale-route 404 fatal on r8 and candidate. Parent does not contain `RoutedUpdateFailure` or that catch block (grep confirms its line-795 retry path). Thus the r16 parent result is not evidence that stale caching is absent; it shows the old retry path recovering from stale routes, while r8/candidate fail on them.
- **Candidate's new guard:** The added second bound in `loadDocCollection` only runs when `ref.isKnownStale()` returns true. Ordinary HTTP-backed `BaseHttpClusterStateProvider` collection refs default `isKnownStale()` to false (no stale signal), and the candidate run logged **zero** occurrences of `Collection state changed repeatedly`, `isKnownStale`/`knownStale`, `BaseHttpClusterStateProvider`, `InternalSolrClientCache`, `SolrClientCache`, `getCloudSolrClient`, `ExpiringCachedDocCollection` or `RoutedUpdateFailure` in the streaming OUTPUT (and zero in parent/r8 too). The observed candidate failure is therefore consistent with the new guard being inactive on the HTTP-provider path, and is produced by the inherited r8 `RoutedUpdateFailure` no-retry behavior. The candidate's focused `CloudSolrClientCacheTest` passes (leg 6), but that test does not exercise the streaming HTTP cache path.
- **What remains inferential / missing instrumentation:** The logs prove HTTP-URL connections and stale old routes on all heads, but do not directly log the server-side `StreamHandler` cache lookup result, whether an HTTP-backed `CloudSolrClient` was actually retrieved from `InternalSolrClientCache`, the cache key/hit/miss, the exact `DocCollection`/`ClusterState.CollectionRef` identity, `knownStale` flag, cache timestamp/TTL, or refresh request/result. No log line names `BaseHttpClusterStateProvider` or the cache classes. Therefore we cannot prove from these traces alone which cached client instance caused the stale route or why it retained it; the HTTP-backed cache path remains the best-supported inference. We also cannot infer zero applied updates from the client-side 404 alone; the server-side access logs in the failing commit window show only the two 404 update requests, but this is an HTTP log observation, not a per-shard apply audit.
- **Reproduction and limits:** Parent: 55/55 pass with a 404 recovery, no failure; r8: fails `testParallelCommitStream` with stale-route 404; candidate: fails the same method with stale-route 404. r13's archived run also failed r8 the same way. This is one randomized run per head at one seed (plus one archived run); it is not a failure-rate estimate or proof of causality or of a new regression. The suite order is fixed by the seed, and the ~50s timing is sensitive to the 60s TTL; different seeds/orders could avoid or alter the failure. Candidate may fail for a different reason in other conditions, and we did not change production retry behavior on inference. Parent and candidate differ not only in the cache guard but also in the inherited replay guard; the controlled comparison cannot isolate the guard alone.
- **Smallest deterministic follow-up if this evidence is insufficient:** (1) Add temporary/focused diagnostics at `StreamHandler`/`SolrClientCache`/`InternalSolrClientCache.getCloudSolrClient` and `CloudSolrClient.loadDocCollection`/`refreshAfterRoutedFailure` recording provider class, cache key and hit/miss, collection name/ref/version/`isKnownStale`, cache age vs TTL, refresh trigger and resulting version/route, and request retry decision; rerun one StreamDecoratorTest at the fixed seed and preserve logs. (2) Add a focused deterministic test that holds one `CloudSolrClient` with explicit HTTP connections, creates collection `C` with old replica cores, updates/deletes `C`, recreates `C` with changed replica names on the same nodes within the TTL, then streams a commit/update through that client and asserts whether the request uses old or new routes, with a debug hook exposing the cached provider/ref/version. Keep production retry unchanged until that deterministic test and diagnostics are reviewed. (3) Separately fix the `CloudRoutedUpdateRetryTest.java:346` compile warning and rerun core legs 7-9; this is required before claiming the integrated core behavioral counts.

## Disclosures, exclusions, and limits

- Legs 7-9 are not skipped: they were run exactly but failed at compilation, so no behavioral counts exist for the expected 25+7, 8 and 9 cases. No XML/OUTPUT was produced for them. They must be rerun after fixing the pre-existing line-346 warning.
- Leg 11 produced no fresh test XML; its snapshot XML is a stale leg-10 leftover and is excluded from counts.
- Parent leg 13 has no per-suite OUTPUT file; the complete console log is in the XML `<system-err>` CDATA and was parsed from there.
- All randomized SSL conditions are reported as observed (false/clientAuth false for all StreamDecorator runs and control cache; TLS was forced only in leg 9, which never compiled). No test order changes, no timeout changes, no masked exits, no silent retries, no source edits.
- No branch promotion, upstream writes, public messages, Windows Gradle, repository-wide check, UI or Antora were run. The final full repository check and documented replay-guard mutation remain separate gates for the eventual final PR head.
- Exclusions: root/full repository build, Antora site/ref-guide, UI, Windows Gradle, unrelated suites, mutation/promotion.
