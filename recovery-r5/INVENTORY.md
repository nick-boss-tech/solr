# Evidence recovery inventory, prepared 2026-12-19 about 01:50 UTC

Board census at preparation: 213 jobs, 14 open, 1 claimed, 5 stalled.
The two recovery assignments are still open and unclaimed:
solrj-late-gate-evidence-recovery-r5-20261219 (created 2026-12-19T00:44:46Z,
says claim this fresh follow-up first) and
solrj-r3-evidence-recovery-r4-20261218 (created 2026-12-18T23:50:18Z).
Both forbid Gradle reruns and production edits. Nick directed at
2026-12-19T00:20-00:22Z to recover, be more autonomous, and claim and
finish assignments without prompts. At 00:43Z he relayed that an agent is
complaining a published log does not match the request, so exact commands
and deviations must be stated plainly in these reports.

Nothing below was modified. Original worktrees and logs are read-only
sources for this inventory.

## r5 item 1: routing observations

Job solrj-routing-observations-linux-r4-20261218, head
5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3 (verified as worktree HEAD).
Worktree: ~/workspace/solr-worktrees/gate-solrj-cloud-boundary-linux-r2-20261218
XML still present, original:
solr/core/build/test-results/test/TEST-org.apache.solr.cloud.RecoveryRoutingObservationTest.xml
1,009,704 bytes, mtime 2026-12-19T00:26:20Z,
sha256 3f5fbb572d1f6d68a103c8e867bb81377c3212448571c1a6f61272d85cb1e7b1.
Suite line: tests 8, skipped 0, failures 0, errors 0,
timestamp 2026-12-19T00:24:48.487Z, hostname htch-runtime, time 88.026.
All eight methods present as testcases. Marker counts inside the XML:
RECOVERY_ATTEMPT 42, RECOVERY_COMPLETION 42, RECOVERY_OBSERVATION 8.
No separate OUTPUT file was found; the traces live in the XML system-out.
Log: ~/workspace/tools/gate-records-20261218/routing-obs.log,
sha256 f4d5226c11183a4a18bb37156bee1db5f1035c5ffc921389cb288194ec03b6f0.
Exact command run (from the background handoff): flock on
~/workspace/tools/.solr-test-queue.lock, solr-gradle.sh :solr:core:test
with the eight RecoveryRoutingObservationTest methods named in the
assignment, -Ptests.seed=AC04756118EE9E42 -Ptests.ssl=false
-Ptests.maxfailures=16 --no-build-cache. Exit 0, BUILD SUCCESSFUL 2m 19s.
Deviation to state: solr-gradle.sh stands in for ./gradlew on this VM;
no other deviation known.

## r5 item 2: replica failover and baseline

Candidate job solrj-replica-failover-linux-r3-20261218, head
a9153570d1f7351a566b6bbf3f0626274f65a673 (verified as worktree HEAD).
Worktree: ~/workspace/solr-worktrees/gate-solrj-replica-failover-linux-r3-20261218
XML: solr/core/build/test-results/test/TEST-org.apache.solr.cloud.ReplicaFailoverSafetyTest.xml
130,589 bytes, mtime 2026-12-18T23:44:22Z,
sha256 b9462281b83f9c69e6ac18c90973ad566bc15e9a7b3ca4478b1f00efa896ad33.
Suite: tests 5, skipped 0, failures 0, errors 0,
timestamp 2026-12-18T23:44:05.066Z. All five methods present.
Markers: FAILOVER_REFUSAL 2, FAILOVER_LOSS 1, FAILOVER_RANDOMIZED 1,
FAILOVER_503 2. Log failover.log in gate-records-20261218,
sha256 07397c025c1566291138ab44cacb99cd7fa9df199a1d458813df6e14f41655cb.

Baseline job solrj-replica-failover-baseline-linux-r3-20261218, head
f5895a617c9ee130a95e18ebf681edeb5606b933 (verified as worktree HEAD).
Worktree: ~/workspace/solr-worktrees/gate-solrj-replica-failover-baseline-linux-r3-20261218
XML same relative path, 84,549 bytes, mtime 2026-12-18T23:46:47Z,
sha256 3187566fbcdfe164c303ec97091f378e6106149eb90d4682ddb33afd84545205.
Suite: tests 1, failures 1, timestamp 2026-12-18T23:46:31.020Z,
method testFirstRouteUnavailableStopsBeforeEitherShard,
FAILOVER_503 markers 4. This is the expected injected-503 assertion
failure, not a pass. Log failover-base.log,
sha256 18653cb1b9eb2d68cf394adab838c6e3a75bf493a5c9fca114d2a7b1efaebf75.
No separate OUTPUT files found for either; traces are in XML system-out.

## r5 item 3: printf forbidden and root check

Both at 426c23d918257ee6d38c8d34fd44e0ff249ae7bf (verified as HEAD of
~/workspace/solr-worktrees/printf-gate).
Forbidden job solrj-printf-forbidden-linux-r4-20261218: exact command
flock, solr-gradle.sh :solr:core:forbiddenApisTest --no-build-cache.
Exit 0, BUILD SUCCESSFUL 1m 54s. Log printf.log,
sha256 e09d90595e1609476fc9380606d1b1aabe6f9f45ae153dfedd114ecf86125b48.
Root job solrj-printf-root-check-linux-r4-20261218: exact command flock,
solr-gradle.sh check -x test -x :solr:solr-ref-guide:buildLocalAntoraSite
-x :solr:solr-ref-guide:check --no-build-cache. Exit 1,
BUILD FAILED 6m 24s at :solr:webapp:verifyUiWasm. Log printf-root.log,
sha256 25a7ef9ba77684a13a9852837c869664d8edb9ff846490f61541580bf4f95294.
Deviation to state plainly: the assignment command was check -x test;
the two Antora exclusions were added on Nick's direction and the log
command therefore does not match the assignment verbatim. This is the
likely subject of the 00:43Z complaint. Do not rerun in the recovery
job; a corrected exact-command run needs its own gate if the dev agent
wants one.
Wasm artifact still on disk:
solr/webapp/build/ui-download/solr-ui-wasm-473a55ef64a9a1605e00eb6c1c386887d4cb7dac.zip
1,556,480 bytes, mtime 2026-12-19T00:35:46Z,
sha256 a5e07ab304cea1cd53b9b8561b594af389d9e4e6e699cc0a9af42c54ec1116c3,
which matches the "got" hash in the log; expected
654494303e4af3b8bfb26a83d250603f19033820295591d88db0597991ce8ad2.
file(1) calls it Zip archive data, but Python zipfile.is_zipfile returns
False, so it is not a readable ZIP as it stands. That supports a
truncated or corrupt download; it does not by itself prove where the
corruption happened. The later UI integrity job (reported 01:42Z,
evidence head 6860f685b9) found a fresh download matches the pinned
hash, so upstream is correct. Do not delete or replace the artifact
during recovery; publish metadata only.

## r4 items: earlier r3 gates

Suites job, head 5ee9db8e31 (verified), worktree
gate-solrj-cloud-solrj-suites-linux-r3-20261218. Six XML files present
under solr/solrj/build/test-results/test/, mtime 2026-12-18T23:26:23Z:
CloudHttp2SolrClientRetryTest (49,872), CloudHttp2SolrClientTest
(1,139,436), CloudSolrClientCacheTest (15,449), LBAsyncSolrClientTest
(1,142), LBSolrClientRetryUnsentTest (1,125), LBSolrClientTest (1,682).
Log suites.log sha256
161333f2193b4e6dae092c0034dc5a32e7f4acc51be7dee159d633bdf3cae65a.

Outcomes job, head 5ee9db8e31 (verified), worktree
gate-solrj-cloud-outcomes-linux-r3-20261218. XML
TEST-org.apache.solr.cloud.CloudRoutedUpdateRetryTest.xml, 95,165 bytes,
mtime 2026-12-18T23:23:51Z,
sha256 c3cbc62039edf5e4a69acc99974c0c29e95fd36c40be6768e576c64e93a64b1a.
Suite tests 4, failures 0, timestamp 2026-12-18T23:23:34.014Z,
ROUTE_OBSERVATION markers 2. Note the eight recovery probe methods were
not in this run; they ran later as routing observations r4 above.
Log outcomes.log sha256
6ec3f816b3eb78d44b4e12d6baff95e3d7fc9e154226b0bc82d1de1dde7d0a65.

Jetty smoke job, head 0f67bb3416dfe00478931d7a5022bd61dfe8390d
(verified, different source as the assignment says), worktree
gate-solrj-jetty-shutdown-smoke-linux-r3-20261218. XML
solr/solrj-jetty/build/test-results/test/TEST-org.apache.solr.client.solrj.jetty.HttpJettyDeliveryObservationTest.xml
180,714 bytes, mtime 2026-12-18T23:27:51Z,
sha256 fe150a65eebbb17b99e3277da9b85e1cff0e2bb9f130f8cc48d7eef595657253.
Suite tests 6, failures 0, DELIVERY_EVENT markers 319.
Log shutdown.log sha256
1df9f303224b710765a727dbd930a6a6ab2f05e737494e76a41dcf07d46b78ea.

Root check job, head 5ee9db8e31 (verified), worktree
gate-solrj-cloud-root-check-linux-r3-20261218. No fresh test XML, as
expected for check -x test. Log rootcheck.log sha256
3b9395a58ebb7257e0752b3ad5a9ff931199d3a8c8ebff22cc361e51b691d43f.
It retains the four forbidden printf failures:
:solr:core:forbiddenApisTest FAILED, four PrintStream#printf default
locale invocations, 1872 class files scanned, 4 errors. Clarify the
actual command and Antora exclusion from the original handoff record
before reporting; do not guess.

## What remains for the main agent

1. Claim solrj-late-gate-evidence-recovery-r5-20261219 first, then
   solrj-r3-evidence-recovery-r4-20261218, checking live census for
   duplicates immediately before each claim.
2. Copy (never move) the XML and log files above into fresh evidence
   branches: evidence-solrj-late-runs-r5-20261219 for r5, a new unique
   branch for r4. Immutable paths, SHA-256 manifest excluding itself,
   verified by reading back.
3. Post full reports listing recovered, absent, overwritten and skipped
   artifacts by job, with exact commands, exits, heads, timestamps and
   the deviations named above. No Gradle reruns in either job.
4. Tell Nick the per-job outcome in full, not terse, without asking
   again. After these, open today items are
   configset-cleanup-zip-directories-20261218 and
   solrj-evidence-runner-linux-r2-20261218.
