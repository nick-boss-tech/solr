# solrj-admission-timing-linux-r1-20261221 assessment

Verdict: gate incomplete, hook failure. Diagnostic question inconclusive; no natural sample, sham, detail, or forced observation was obtained. A repair needs another head and gate; no leg was overwritten, repaired, or rerun in place.

Source: nick-boss-tech/solr branch solrj-jetty-admission-timing, head 988f4f634688912e2c52d6bcc5f162706f8bc996, parent 9f8635aa711fb8757bcf11a9311dd5cce3fe8052. Remote branch head verified equal to pinned head before init; checkout clean before and after every executed leg (result.json dirty="").

Host: phone-agent Linux VM, 4 CPUs visible (test JVM pinned ActiveProcessorCount=1 by runner), load average 0.19/0.31/0.37 before init, JDK 21.0.12.1+1, Gradle 9.7.0, Python 3. One gate on host, queue flock held during executed legs, heartbeat renewals posted before each executed leg and during 01-forced.

Claim recovery note: a prior 15-minute gate watch claimed the job at 2026-12-21T06:35:36Z and created the clean checkout at the pinned head, then died with no leg run and no runner or Gradle process alive. This run recovered that same claim on the same host and executed from init; nothing was duplicated.

Deviations, named plainly:
- ADMISSION_GRADLE=/home/hatch/workspace/tools/solr-gradle.sh instead of ./gradlew. That launcher wraps the isolated installed Gradle 9.7.0 with JDK 21, forces the IPv4 stack via JAVA_TOOL_OPTIONS, and routes Gradle HTTP through the local proxy relay on 127.0.0.1:3129. Wrapper access is unavailable on this VM. The literal gate commands, order, seeds, and runner arguments were unchanged; init recorded launcher=/home/hatch/workspace/tools/solr-gradle.sh and gradle-version.log shows Gradle 9.7.0.
- Outer capture is this host's own runner (run-admission-timing-r1.py), full log per executed leg in the -outer directory, outside the sealed directory.
- Stop-rule handling: 01-forced failed with a hook failure (below). The gate says stop on hook failure and run independent modes only for a schedule assertion failure. Diagnosis was made while 02-baseline (no agent) was already in flight; that leg was allowed to finish rather than be killed mid-run, the runner was then stopped before 03-sham, and seal was run to seal the partial evidence. Legs 03-sham through 09-baseline are not run, not passed.
- Antora excluded per Nick 2026-12-18; no Antora command was in this gate.

Per-leg results (exact commands in outer summary.json and each outer leg log):
1. init: exit 0, 2026-12-21T06:52:02Z to 06:52:11Z. Whitespace, JDK 21, Gradle 9.7.0, agent compile all ok. Agent jar sha256 982fa378164d1f3c92c142929218c10965f861f874c9d321c63151c51018b568 (runtime sibling excluded from archive).
2. 01-forced: exit 1, 06:52:15Z to 06:56:04Z. No test ran, no XML. Test executor exited 134 (SIGABRT): java.security.AccessControlException, access denied ("java.lang.RuntimePermission" "accessClassInPackage.jdk.internal.org.objectweb.asm"), then FATAL ERROR processing of -javaagent failed in premain. Cause: tests.useSecurityManager defaults true on JDK 21 (gradle/testing/randomization.gradle), solrj-jetty does not override it, and the test policy does not grant the agent jar access to the internal ASM package. This is a branch hook defect, not a schedule assertion and not a host environment failure; every agent arm (forced, sham, sample, detail) loads the same agent the same way. Forced controls (uncut, eofFirst, gap, commitCut) therefore produced no observations; no forced event is counted as natural.
3. 02-baseline: exit 0, 06:56:09Z to 06:58:00Z, seed AC04756118EE9E42, warm_failures 0, one fresh XML, 270 distinct trial IDs. Counts: uncut n=20 committed 20 reused 20 refused 0 marked 0 unmarked_shutdown 0. immediate n=200 committed 22 reused 41 refused 145 marked 178 unmarked_shutdown 14. delayed n=50 committed 0 reused 0 refused 50 marked 50 unmarked_shutdown 0. Baseline has no agent, so admitted/sampled/input_before_admission are null by design; no input-before-admission inference is possible from this leg.
4. 03-sham: not run (hook failure stop rule).
5. 04-sample: not run.
6. 05-detail: not run.
7. 06-detail: not run.
8. 07-sample: not run.
9. 08-sham: not run.
10. 09-baseline: not run.
11. seal: exit 1, 06:58:40Z to 06:58:41Z, complete=false, incomplete observations as expected. seal/comparison.json written, no observer-deltas.json (incomplete), SHA256SUMS written and verified locally with sha256sum -c, all 21 sealed files OK.

Limits: zero natural positives were observed because the sampling arms never ran; that is not evidence about the race frequency, admission safety, or replay safety. The single baseline leg shows the fixture's outcome mix without instrumentation for one seed only. No observer-effect comparison is possible. This fixture does not exercise load balancer or Cloud policy. Session flusher times were not used. A fixed agent (for example a policy grant, a different ASM source, or disabling the security manager for this test in the branch) needs a new head and a new gate round.
