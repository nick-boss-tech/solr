/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.solr.handler.admin;

import static org.apache.solr.handler.admin.UpgradeStatusReader.readStatus;
import static org.apache.solr.handler.admin.UpgradeStatusReader.resultMap;

import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.commons.io.file.PathUtils;
import org.apache.lucene.index.FilterLeafReader;
import org.apache.lucene.index.MergePolicy;
import org.apache.lucene.index.SegmentInfos;
import org.apache.lucene.index.SegmentReader;
import org.apache.lucene.tests.util.LuceneTestCase;
import org.apache.solr.client.api.model.GetClusterCommandStatusResponse.CommandStatus.RequestState;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.GenericSolrRequest;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.cloud.MiniSolrCloudCluster;
import org.apache.solr.cloud.RecoveryStrategy;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.params.CoreAdminParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.apache.solr.common.util.SuppressForbidden;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.core.DirectoryFactory;
import org.apache.solr.core.SolrCore;
import org.apache.solr.handler.IndexFetcher;
import org.apache.solr.handler.admin.RewriteBatchWitness.Timing;
import org.apache.solr.handler.admin.RewriteBatchWitness.Write;
import org.apache.solr.handler.admin.UpgradeReplyProbe.Reply;
import org.apache.solr.handler.admin.api.UpgradeCoreIndex;
import org.apache.solr.handler.component.TrackingShardHandlerFactory;
import org.apache.solr.index.LatestVersionMergePolicy;
import org.apache.solr.request.SolrQueryRequestBase;
import org.apache.solr.response.SolrQueryResponse;
import org.apache.solr.search.SolrIndexSearcher;
import org.apache.solr.update.AddUpdateCommand;
import org.apache.solr.update.CommitUpdateCommand;
import org.apache.solr.util.LogListener;
import org.apache.solr.util.SolrMetricTestUtils;
import org.apache.solr.util.TimeOut;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Consumes the isolated Solr 9 backup described in dev-tools/real-upgrade/CLOUD-OVERLAP.md. */
@LuceneTestCase.SuppressCodecs({"SimpleText"})
@SolrCloudTestCase.NoPrs
public class RealCloudRewriteOverlapTest extends SolrCloudTestCase {
  private static final Logger log = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());
  private static final int SIZE = 150_000;
  private static final int WRITES = 24;
  private static final boolean MEASURE_REPLICA_WORK =
      Boolean.getBoolean("solr.test.measureReplicaWork");
  private static final UpgradeStatusReader STATUS =
      new UpgradeStatusReader(Duration.ofSeconds(210), Duration.ofSeconds(5));
  private static Path backup;
  private static String previousMetricsEnabled;
  private static boolean metricsPropertyChanged;

  @BeforeClass
  public static void setupCluster() throws Exception {
    String source = System.getenv("SOLR_REAL_CLOUD_BACKUP");
    assumeTrue("Requires staged Solr 9 Cloud backup", source != null && !source.isBlank());
    Path input = Path.of(source);
    assertTrue(input.isAbsolute() && Files.isDirectory(input.resolve("fixture_backup")));
    if (MEASURE_REPLICA_WORK) {
      previousMetricsEnabled = System.getProperty("metricsEnabled");
      System.setProperty("metricsEnabled", "true");
      metricsPropertyChanged = true;
    }
    backup = createTempDir("cloud-backup").toAbsolutePath();
    PathUtils.copyDirectory(input, backup);
    configureCluster(2)
        .withJettyConfig(b -> b.withFilter(UpgradeReplyProbe.Ingress.class, "/*"))
        .withSolrXml(
            MiniSolrCloudCluster.DEFAULT_CLOUD_SOLR_XML
                .replace("HttpShardHandlerFactory", TrackingShardHandlerFactory.class.getName())
                .replace(
                    "${solr.security.allow.paths:}",
                    backup.toString().replace("&", "&amp;").replace("<", "&lt;")))
        .configure();
  }

  @AfterClass
  public static void restoreMetricsProperty() {
    if (metricsPropertyChanged) {
      if (previousMetricsEnabled == null) System.clearProperty("metricsEnabled");
      else System.setProperty("metricsEnabled", previousMetricsEnabled);
    }
  }

  @After
  public void resetHook() {
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY = UpgradeCoreIndex::new;
  }

  private enum Arm {
    CONTROL,
    PAUSED,
    UNPAUSED,
    LOST,
    LOST_RESTORE_FAILURE
  }

  private record Target(int ordinal, String segment, String id, long version) {}

  private record Mutation(Target target, Write write, long newVersion) {}

  @Test
  public void testRealCloudOverlap() throws Exception {
    List<Target> reference = run(Arm.CONTROL, null);
    run(Arm.PAUSED, reference);
    run(Arm.UNPAUSED, reference);
    run(Arm.LOST, reference);
    run(Arm.LOST_RESTORE_FAILURE, reference);
  }

  /** A first, normal-operation TLOG comparison; promotion is a separate experiment. */
  @Test
  public void testTlogNormalComparison() throws Exception {
    var reference = runTlogNormal(false, null);
    runTlogNormal(true, reference);
  }

  private List<Target> runTlogNormal(boolean upgrade, List<Target> reference) throws Exception {
    String name = upgrade ? "old_cloud_tlog_upgrade" : "old_cloud_tlog_control";
    CollectionAdminRequest.restoreCollection(name, "fixture_backup")
        .setLocation(backup.toUri().toString())
        .setNrtReplicas(0)
        .setTlogReplicas(2)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(name, 1, 2);
    var slice = getCollectionState(name).getSlice("shard1");
    Replica leader = slice.getLeader();
    assertNotNull(leader);
    Replica follower =
        slice.getReplicas().stream()
            .filter(replica -> !replica.getName().equals(leader.getName()))
            .findFirst()
            .orElseThrow();
    assertNotEquals(leader.getNodeName(), follower.getNodeName());
    assertEquals(Replica.Type.TLOG, leader.getType());
    assertEquals(Replica.Type.TLOG, follower.getType());
    List<Target> originalTargets = targets(leader);
    if (reference != null) assertEquals(reference, originalTargets);
    assertEquals(originalTargets, targets(follower));
    long[] initial = initialVersions(leader);
    assertArrayEquals(initial, initialVersions(follower));
    for (Replica replica : List.of(leader, follower)) {
      assertEquals(SIZE, committedOldLiveDocs(replica));
      assertFalse(upgraded(replica));
    }

    var leaderPolicy = policy(leader);
    var followerPolicy = policy(follower);
    double leaderAddsBefore = MEASURE_REPLICA_WORK ? submittedAdds(leader, false) : 0;
    double followerAddsBefore = MEASURE_REPLICA_WORK ? submittedAdds(follower, false) : 0;
    var entered = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    var held = new AtomicBoolean();
    var progress = new AtomicInteger();
    var attempts = new AtomicInteger();
    if (upgrade) {
      UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
          (container, tracker, req, rsp) ->
              new UpgradeCoreIndex(container, tracker, req, rsp) {
                @Override
                protected void afterReindexAttempt(SolrCore core, int docId, int inBatch) {
                  if (core.getName().equals(leader.getCoreName())) attempts.incrementAndGet();
                }

                @Override
                protected void duringReindexBatch(SolrCore core) {
                  if (!core.getName().equals(leader.getCoreName())
                      || !held.compareAndSet(false, true)) return;
                  entered.countDown();
                  try {
                    if (!release.await(120, TimeUnit.SECONDS))
                      throw new IllegalStateException("No writer");
                  } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                  }
                }

                @Override
                protected void afterReindexBatch(SolrCore core) {
                  if (core.getName().equals(leader.getCoreName())) progress.incrementAndGet();
                }
              };
    }
    String runId = UUID.randomUUID().toString();
    ExecutorService submitter =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("tlog-submit"));
    List<Mutation> writes;
    String leaderLogsBefore = tlogSnapshot(leader);
    String logsBefore = tlogSnapshot(follower);
    Set<String> beforeSegments = committedSegmentIds(follower);
    try (var downloads = LogListener.info(IndexFetcher.class).substring("Bytes downloaded:");
        var probe = upgrade ? new UpgradeReplyProbe(cluster, name, runId) : null;
        var writer = connect(leader);
        var reader = connect(follower);
        var searches =
            new SearchTraffic(
                reader, follower.getCoreName(), progress, upgrade ? Arm.PAUSED : Arm.CONTROL)) {
      searches.awaitReady();
      Future<?> submission = null;
      if (upgrade) {
        submission =
            submitter.submit(
                () -> {
                  probe.submit(Reply.DELIVER);
                  return null;
                });
        assertTrue("Leader did not enter its first batch", entered.await(120, TimeUnit.SECONDS));
      }
      writes = writeTargets(writer, name, runId, originalTargets, release, searches, () -> {});
      if (upgrade) {
        submission.get(75, TimeUnit.SECONDS);
        UpgradeStatusReader.Result result;
        try (var observer = probe.newObserver()) {
          result = STATUS.await(observer, runId, RequestState.COMPLETED);
        }
        probe.assertTraffic(1, result.reads(), 0);
        var shard = result.onlyShard("shard1");
        assertEquals("COMPLETE", shard.get("phase"));
        assertEquals("COMPLETE", shard.get("cleanup"));
        var children =
            probe.assertDispatches(
                List.of(leader.getCoreName()),
                List.of(leader.getCoreName(), follower.getCoreName()));
        assertEquals("VALIDATED", shard.get("validation"));
        assertTrue(
            shard.get("validatedReplicas") instanceof List<?> validated
                && validated.size() == 2
                && validated.containsAll(List.of(leader.getCoreName(), follower.getCoreName())));
        var child = resultMap(resultMap(shard.get("children")).get(leader.getCoreName()));
        assertEquals(children.get(leader.getCoreName()), child.get("id"));
        assertEquals("VALIDATED", child.get("state"));
        assertEquals("RESTORED", child.get("policy"));
      }
      var freshnessQuery =
          new ModifiableSolrParams()
              .set("q", "load_marker_s:frozen")
              .set("rows", 0)
              .set("distrib", false);
      long visibleBeforeFinalCommit =
          reader.query(follower.getCoreName(), freshnessQuery).getResults().getNumFound();
      String logsBeforeCommit = tlogSnapshot(follower);
      String leaderLogsBeforeCommit = tlogSnapshot(leader);
      long commitStart = java.time.Instant.now().toEpochMilli();
      cluster.getSolrClient().commit(name);
      long commitEnd = java.time.Instant.now().toEpochMilli();
      var timeout = new TimeOut(180, TimeUnit.SECONDS, TimeSource.NANO_TIME);
      while (!committedSegmentIds(leader).equals(committedSegmentIds(follower))
          || !commitMetadata(leader).containsKey("commitTimeMSec")
          || !commitMetadata(leader).equals(commitMetadata(follower))) {
        assertFalse(
            "Follower's committed segments did not match the leader", timeout.hasTimedOut());
        timeout.sleep(500);
      }
      long followerDownloadedBytes = followerDownloadedBytes(downloads, follower);
      Set<String> afterSegments = committedSegmentIds(follower);
      assertTrue(
          "INCONCLUSIVE: no positive follower-specific download observed",
          followerDownloadedBytes > 0);
      assertNotEquals(
          "INCONCLUSIVE: follower committed segments did not change",
          beforeSegments,
          afterSegments);
      if (log.isInfoEnabled())
        log.info(
            "TLOG_NORMAL upgrade={} commitStartMs={} commitEndMs={} leaderCommit={}"
                + " followerCommit={} followerSegmentsChanged={} sameSegments={}"
                + " followerDownloadedBytes={} searchBeforeFinalCommit={} leaderLogsBefore={}"
                + " leaderLogsBeforeCommit={} leaderLogsAfter={} tlogsBefore={}"
                + " tlogsBeforeCommit={} tlogsAfter={} leaderAttempts={} ",
            upgrade,
            commitStart,
            commitEnd,
            commitMetadata(leader),
            commitMetadata(follower),
            !beforeSegments.equals(afterSegments),
            committedSegmentIds(leader).equals(afterSegments),
            followerDownloadedBytes,
            visibleBeforeFinalCommit,
            leaderLogsBefore,
            leaderLogsBeforeCommit,
            tlogSnapshot(leader),
            logsBefore,
            logsBeforeCommit,
            tlogSnapshot(follower),
            attempts.get());
    } finally {
      release.countDown();
      resetHook();
      ExecutorUtil.shutdownNowAndAwaitTermination(submitter);
    }
    assertEquals(
        leader.getName(), getCollectionState(name).getSlice("shard1").getLeader().getName());
    assertSame(leaderPolicy, policy(leader));
    assertSame(followerPolicy, policy(follower));
    long[] leaderVersions = verifyEffects(leader, writes, upgrade ? Arm.UNPAUSED : Arm.CONTROL);
    assertArrayEquals(
        leaderVersions, verifyEffects(follower, writes, upgrade ? Arm.UNPAUSED : Arm.CONTROL));
    if (MEASURE_REPLICA_WORK) {
      int changed = 0;
      for (int i = 0; i < SIZE; i++)
        if (leaderVersions[i] != 0 && leaderVersions[i] != initial[i]) changed++;
      if (log.isInfoEnabled())
        log.info(
            "TLOG_NORMAL upgrade={} changedLiveVersions={} leaderHandlerAdds={}"
                + " followerHandlerAdds={}",
            upgrade,
            changed,
            submittedAdds(leader, true) - leaderAddsBefore,
            submittedAdds(follower, true) - followerAddsBefore);
    }
    CollectionAdminRequest.deleteCollection(name).process(cluster.getSolrClient());
    return originalTargets;
  }

  private static Map<String, String> commitMetadata(Replica replica) throws IOException {
    try (var core = openCore(replica)) {
      var data = core.getDeletionPolicy().getLatestCommit().getUserData();
      var result = new HashMap<String, String>();
      for (String key : List.of("commitTimeMSec", "commitCommandVer")) {
        if (data.containsKey(key)) result.put(key, data.get(key));
      }
      return result;
    }
  }

  @SuppressForbidden(reason = "Inspect logging context to attribute replica downloads")
  private static long followerDownloadedBytes(LogListener downloads, Replica follower) {
    long result = -1;
    org.apache.logging.log4j.core.LogEvent event;
    while ((event = downloads.getQueue().poll()) != null) {
      String coreName = event.getContextData().getValue("core");
      if (!follower.getCoreName().equals(coreName)) continue;
      var match =
          java.util.regex.Pattern.compile("Bytes downloaded: ([0-9]+),")
              .matcher(event.getMessage().getFormattedMessage());
      assertTrue("Cannot parse follower download observation", match.find());
      result = Math.max(result, Long.parseLong(match.group(1)));
    }
    return result;
  }

  private static String tlogSnapshot(Replica replica) throws IOException {
    try (var core = openCore(replica)) {
      Path directory = Path.of(core.getUpdateHandler().getUpdateLog().getTlogDir());
      try (var files = Files.list(directory)) {
        return files
            .filter(Files::isRegularFile)
            .map(
                path -> {
                  try {
                    return path.getFileName() + ":" + Files.size(path);
                  } catch (IOException failure) {
                    throw new java.io.UncheckedIOException(failure);
                  }
                })
            .sorted()
            .toList()
            .toString();
      }
    }
  }

  /** Promotion is exercised on a fresh restore, separate from the normal comparison. */
  @Test
  public void testTlogPromotionWithAcknowledgedUpdates() throws Exception {
    String name = "old_cloud_tlog_promotion";
    CollectionAdminRequest.restoreCollection(name, "fixture_backup")
        .setLocation(backup.toUri().toString())
        .setNrtReplicas(0)
        .setTlogReplicas(2)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(name, 1, 2);
    var slice = getCollectionState(name).getSlice("shard1");
    Replica leader = slice.getLeader();
    assertNotNull(leader);
    Replica follower =
        slice.getReplicas().stream()
            .filter(replica -> !replica.getName().equals(leader.getName()))
            .findFirst()
            .orElseThrow();
    assertEquals(Replica.Type.TLOG, leader.getType());
    assertEquals(Replica.Type.TLOG, follower.getType());
    assertNotEquals(leader.getNodeName(), follower.getNodeName());
    assertEquals(SIZE, committedOldLiveDocs(leader));
    assertEquals(SIZE, committedOldLiveDocs(follower));
    var originalTargets = targets(leader);
    assertEquals(originalTargets, targets(follower));
    assertArrayEquals(initialVersions(leader), initialVersions(follower));
    var commitBefore = commitMetadata(leader);
    assertTrue("Missing initial hard-commit timestamp", commitBefore.containsKey("commitTimeMSec"));
    var writes = new ArrayList<Mutation>();
    var oldLeaderJetty = cluster.getReplicaJetty(leader);
    try (var writer = connect(leader);
        var reader = connect(follower)) {
      for (int i = 0; i < WRITES; i++) {
        writes.add(mutate(writer, name, "tlog-promotion", originalTargets.get(i), i == WRITES - 1));
      }
      assertEquals(
          "INCONCLUSIVE: leader hard committed the offered writes",
          commitBefore,
          commitMetadata(leader));
      var query =
          new ModifiableSolrParams()
              .set("q", "load_marker_s:frozen")
              .set("rows", 0)
              .set("distrib", false);
      assertEquals(
          "INCONCLUSIVE: follower searcher already installed the writes",
          0,
          reader.query(follower.getCoreName(), query).getResults().getNumFound());
      try (var core = openCore(follower)) {
        assertTrue(
            "INCONCLUSIVE: follower has no current transaction log",
            core.getUpdateHandler().getUpdateLog().getCurrentLogSizeFromStream() > 0);
      }
      if (log.isInfoEnabled()) {
        log.info(
            "TLOG_PROMOTION beforeStop commit={} followerLogs={}",
            commitBefore,
            tlogSnapshot(follower));
      }
    }

    try (var replay =
        LogListener.info("org.apache.solr.cloud.ShardLeaderElectionContext")
            .substring("Replaying tlog before become new leader")) {
      try {
        oldLeaderJetty.stop();
        waitForState(
            "TLOG follower was not promoted",
            name,
            120,
            TimeUnit.SECONDS,
            state ->
                state != null
                    && state.getSlice("shard1") != null
                    && state.getSlice("shard1").getLeader() != null
                    && state.getSlice("shard1").getLeader().getName().equals(follower.getName())
                    && state.getSlice("shard1").getLeader().getState() == Replica.State.ACTIVE);
        assertNotNull(
            "INCONCLUSIVE: no promotion replay observed", replay.pollMessage(30, TimeUnit.SECONDS));
        // These reads happen before a new client commit. The leader-election path waits
        // for its current-log replay before publishing the new leader.
        try (var promoted = connect(follower)) {
          for (Mutation write : writes) {
            var doc = promoted.getById(name, write.target().id());
            if (write.newVersion() == 0) {
              assertNull(doc);
            } else {
              assertNotNull(doc);
              assertEquals(
                  write.newVersion(), ((Number) doc.getFieldValue("_version_")).longValue());
              assertEquals("frozen", doc.getFieldValue("load_marker_s"));
            }
          }
          // Open a searcher without a hard commit and inspect all fields and versions,
          // so an RTG response alone is not mistaken for an indexed replay.
          promoted.commit(name, false, true, true);
        }
        verifyEffects(follower, writes, Arm.CONTROL);
        cluster.getSolrClient().commit(name);
        verifyEffects(follower, writes, Arm.CONTROL);
      } finally {
        if (!oldLeaderJetty.isRunning()) oldLeaderJetty.start();
      }
    }
    cluster.waitForActiveCollection(name, 1, 2);
    var timeout = new TimeOut(180, TimeUnit.SECONDS, TimeSource.NANO_TIME);
    while (!committedSegmentIds(follower).equals(committedSegmentIds(leader))
        || !commitMetadata(follower).equals(commitMetadata(leader))) {
      assertFalse("INCONCLUSIVE: restarted copy did not converge", timeout.hasTimedOut());
      timeout.sleep(500);
    }
    assertArrayEquals(
        verifyEffects(follower, writes, Arm.CONTROL), verifyEffects(leader, writes, Arm.CONTROL));
    CollectionAdminRequest.deleteCollection(name).process(cluster.getSolrClient());
  }

  @Test
  public void testDivergentHistoricalLayout() throws Exception {
    runDivergent(false);
    runDivergent(true);
  }

  @Test
  public void testDivergentOrdinaryRecoveryControl() throws Exception {
    String name = "old_cloud_divergent_recovery";
    CollectionAdminRequest.restoreCollection(name, "fixture_backup")
        .setLocation(backup.toUri().toString())
        .setNrtReplicas(2)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(name, 1, 2);
    var slice = getCollectionState(name).getSlice("shard1");
    Replica leader = slice.getLeader();
    assertNotNull(leader);
    Replica follower =
        slice.getReplicas().stream()
            .filter(replica -> !replica.getName().equals(leader.getName()))
            .findFirst()
            .orElseThrow();
    assertEquals(targets(leader), targets(follower));
    long[] versions = initialVersions(leader);
    assertArrayEquals(versions, initialVersions(follower));
    rewriteLeaderLocallyPreservingVersions(leader);
    assertArrayEquals(versions, initialVersions(leader));
    assertArrayEquals(versions, initialVersions(follower));
    assertTrue(upgraded(leader));
    assertFalse(upgraded(follower));
    Set<String> leaderSegments = committedSegmentIds(leader);
    Set<String> followerSegmentsBefore = committedSegmentIds(follower);
    assertNotEquals(leaderSegments, followerSegmentsBefore);

    // This is the only recovery requested while these listeners are installed. Completion
    // must be observed before reading ACTIVE; an already-active replica is not a receipt.
    try (var routes =
            LogListener.info(RecoveryStrategy.class)
                .regex(
                    "PeerSync stage of recovery was successful|Replication Recovery was"
                        + " successful");
        var finished =
            LogListener.info(RecoveryStrategy.class)
                .substring("Finished recovery process, successful=[true]");
        var downloads = LogListener.info(IndexFetcher.class).substring("Bytes downloaded:");
        var client = connect(follower)) {
      var params = new ModifiableSolrParams();
      params.set(CoreAdminParams.ACTION, "REQUESTRECOVERY");
      params.set(CoreAdminParams.CORE, follower.getCoreName());
      client.request(
          new GenericSolrRequest(
              SolrRequest.METHOD.GET, "/admin/cores", SolrRequest.SolrRequestType.ADMIN, params));
      String route = routes.pollMessage(180, TimeUnit.SECONDS);
      assertNotNull("Recovery did not report PeerSync or replication", route);
      assertNotNull(
          "Recovery did not report completion", finished.pollMessage(180, TimeUnit.SECONDS));
      cluster.waitForActiveCollection(name, 1, 2);
      assertEquals(
          leader.getName(), getCollectionState(name).getSlice("shard1").getLeader().getName());
      assertArrayEquals(versions, initialVersions(leader));
      assertArrayEquals(versions, initialVersions(follower));
      Set<String> followerSegmentsAfter = committedSegmentIds(follower);
      String download = downloads.pollMessage();
      long downloadedBytes = -1;
      if (download != null) {
        var match =
            java.util.regex.Pattern.compile("Bytes downloaded: ([0-9]+),").matcher(download);
        assertTrue("Cannot parse download observation", match.find());
        downloadedBytes = Long.parseLong(match.group(1));
      }
      boolean peerSync = route.contains("PeerSync stage");
      boolean sameCommittedSegments = leaderSegments.equals(followerSegmentsAfter);
      boolean installationObserved = !peerSync && downloadedBytes > 0 && sameCommittedSegments;
      if (log.isInfoEnabled()) {
        log.info(
            "NRT_RECOVERY peerSync={} replication={} downloadedBytes={} installationObserved={}"
                + " sameCommittedSegments={} followerSegmentsChanged={} visibleOldLive={}"
                + " committedOldLive={}",
            peerSync,
            !peerSync,
            downloadedBytes,
            installationObserved,
            sameCommittedSegments,
            !followerSegmentsBefore.equals(followerSegmentsAfter),
            oldLiveDocs(follower),
            committedOldLiveDocs(follower));
      }
      // A replication route, positive downloaded bytes and matching committed segment IDs are
      // evidence of file installation. A route or ACTIVE state alone is not.
      routes.clearQueue();
      finished.clearQueue();
      downloads.clearQueue();
    }
    CollectionAdminRequest.deleteCollection(name).process(cluster.getSolrClient());
  }

  private void runDivergent(boolean upgrade) throws Exception {
    String name = upgrade ? "old_cloud_divergent_upgrade" : "old_cloud_divergent_control";
    CollectionAdminRequest.restoreCollection(name, "fixture_backup")
        .setLocation(backup.toUri().toString())
        .setNrtReplicas(2)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(name, 1, 2);
    var slice = getCollectionState(name).getSlice("shard1");
    Replica leader = slice.getLeader();
    assertNotNull(leader);
    Replica follower =
        slice.getReplicas().stream()
            .filter(replica -> !replica.getName().equals(leader.getName()))
            .findFirst()
            .orElseThrow();
    var originalTargets = targets(leader);
    assertEquals(originalTargets, targets(follower));
    long[] versions = initialVersions(leader);
    assertArrayEquals(versions, initialVersions(follower));
    assertEquals(SIZE, committedOldLiveDocs(leader));
    assertEquals(SIZE, committedOldLiveDocs(follower));

    rewriteLeaderLocallyPreservingVersions(leader);

    assertEquals(
        leader.getName(), getCollectionState(name).getSlice("shard1").getLeader().getName());
    assertArrayEquals(versions, initialVersions(leader));
    assertArrayEquals(versions, initialVersions(follower));
    assertEquals(originalTargets, targets(follower));
    assertEquals(0, oldLiveDocs(leader));
    assertEquals(0, committedOldLiveDocs(leader));
    assertTrue(upgraded(leader));
    assertEquals(SIZE, oldLiveDocs(follower));
    assertEquals(SIZE, committedOldLiveDocs(follower));
    assertFalse(upgraded(follower));

    Map<String, MergePolicy> policies = new HashMap<>();
    policies.put(leader.getCoreName(), policy(leader));
    policies.put(follower.getCoreName(), policy(follower));
    double leaderAddsBefore = MEASURE_REPLICA_WORK ? submittedAdds(leader, false) : 0;
    double followerAddsBefore = MEASURE_REPLICA_WORK ? submittedAdds(follower, false) : 0;
    var entered = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    var held = new AtomicBoolean();
    var followerPasses = new AtomicInteger();
    var followerFirstPassOldLive = new AtomicInteger(-1);
    var followerAttempts = new AtomicInteger();
    if (upgrade) {
      UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
          (container, tracker, req, rsp) ->
              new UpgradeCoreIndex(container, tracker, req, rsp) {
                @Override
                protected void beforeReindexPass(
                    SolrCore core, int pass, SolrIndexSearcher passReader) {
                  if (!core.getName().equals(follower.getCoreName())) return;
                  followerPasses.incrementAndGet();
                  if (pass == 1) followerFirstPassOldLive.set(oldLiveDocs(passReader));
                }

                @Override
                protected void afterReindexAttempt(SolrCore core, int docId, int inBatch) {
                  if (core.getName().equals(follower.getCoreName()))
                    followerAttempts.incrementAndGet();
                }

                @Override
                protected void duringReindexBatch(SolrCore core) {
                  if (!core.getName().equals(follower.getCoreName())
                      || !held.compareAndSet(false, true)) return;
                  entered.countDown();
                  try {
                    if (!release.await(120, TimeUnit.SECONDS))
                      throw new IllegalStateException("No writer");
                  } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                  }
                }
              };
    }
    String runId = UUID.randomUUID().toString();
    ExecutorService submitter =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(
            new SolrNamedThreadFactory("divergent-submit"));
    List<Mutation> writes = new ArrayList<>();
    try (var probe = upgrade ? new UpgradeReplyProbe(cluster, name, runId) : null;
        var writer = connect(leader)) {
      Future<?> submission = null;
      if (upgrade) {
        submission =
            submitter.submit(
                () -> {
                  probe.submit(Reply.DELIVER);
                  return null;
                });
        assertTrue("Follower did not enter its first batch", entered.await(120, TimeUnit.SECONDS));
        assertEquals(SIZE, followerFirstPassOldLive.get());
      }
      for (int i = 0; i < WRITES; i++) {
        writes.add(mutate(writer, name, runId, originalTargets.get(i), i == WRITES - 1));
      }
      release.countDown();
      if (upgrade) {
        submission.get(75, TimeUnit.SECONDS);
        UpgradeStatusReader.Result result;
        try (var observer = probe.newObserver()) {
          result = STATUS.await(observer, runId, RequestState.COMPLETED);
        }
        probe.assertTraffic(1, result.reads(), 0);
        var shard = result.onlyShard("shard1");
        assertEquals("COMPLETE", shard.get("phase"));
        assertEquals("COMPLETE", shard.get("cleanup"));
        var replicas = List.of(leader, follower);
        assertValidatedWriters(
            replicas,
            shard,
            probe.assertDispatches(replicas.stream().map(Replica::getCoreName).toList()),
            null);
      }
    } finally {
      release.countDown();
      resetHook();
      ExecutorUtil.shutdownNowAndAwaitTermination(submitter);
    }
    cluster.getSolrClient().commit(name);
    assertEquals(
        leader.getName(), getCollectionState(name).getSlice("shard1").getLeader().getName());
    for (Replica replica : List.of(leader, follower)) {
      assertSame(policies.get(replica.getCoreName()), policy(replica));
    }
    long[] leaderVersions = verifyEffects(leader, writes, upgrade ? Arm.UNPAUSED : Arm.CONTROL);
    assertArrayEquals(
        leaderVersions, verifyEffects(follower, writes, upgrade ? Arm.UNPAUSED : Arm.CONTROL));
    for (Replica replica : List.of(leader, follower)) {
      try (var reader = connect(replica)) {
        var params = new ModifiableSolrParams().set("rows", 0).set("distrib", false);
        params.set("q", "*:*");
        assertEquals(
            SIZE - 1, reader.query(replica.getCoreName(), params).getResults().getNumFound());
        params.set("q", "load_marker_s:frozen");
        assertEquals(
            WRITES - 1, reader.query(replica.getCoreName(), params).getResults().getNumFound());
        params.set("q", "id:" + writes.getLast().target().id());
        assertEquals(0, reader.query(replica.getCoreName(), params).getResults().getNumFound());
      }
    }
    if (upgrade) {
      assertTrue(upgraded(leader));
      assertTrue(upgraded(follower));
      assertTrue(followerPasses.get() > 0);
      assertTrue(followerAttempts.get() > 0);
      assertEquals(0, committedOldLiveDocs(follower));
    } else {
      assertTrue(upgraded(leader));
      assertFalse(upgraded(follower));
      assertTrue(committedOldLiveDocs(follower) > 0);
    }
    if (log.isInfoEnabled() && MEASURE_REPLICA_WORK) {
      log.info(
          "NRT_DIVERGENT upgrade={} leaderHandlerAdds={} followerHandlerAdds={} "
              + "followerReturnedAttempts={} followerPasses={} followerFirstPassOldLive={}",
          upgrade,
          submittedAdds(leader, true) - leaderAddsBefore,
          submittedAdds(follower, true) - followerAddsBefore,
          followerAttempts.get(),
          followerPasses.get(),
          followerFirstPassOldLive.get());
    }
    CollectionAdminRequest.deleteCollection(name).process(cluster.getSolrClient());
  }

  @Test
  public void testDeferredCleanupWhileChildIsRunning() throws Exception {
    String name = "old_cloud_uncertain";
    CollectionAdminRequest.restoreCollection(name, "fixture_backup")
        .setLocation(backup.toUri().toString())
        .setNrtReplicas(2)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(name, 1, 2);
    var slice = getCollectionState(name).getSlice("shard1");
    Replica first = slice.getLeader();
    assertNotNull(first);
    Replica other =
        slice.getReplicas().stream()
            .filter(replica -> !replica.getName().equals(first.getName()))
            .findFirst()
            .orElseThrow();
    var replicas = List.of(first, other);
    assertEquals(targets(first), targets(other));
    for (Replica replica : replicas) {
      assertFalse(upgraded(replica));
      assertFalse(policy(replica) instanceof LatestVersionMergePolicy);
    }
    var started = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    var held = new AtomicBoolean();
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
        (container, tracker, req, rsp) ->
            new UpgradeCoreIndex(container, tracker, req, rsp) {
              @Override
              protected void afterReindexBatch(SolrCore core) {
                if (!core.getName().equals(first.getCoreName()) || !held.compareAndSet(false, true))
                  return;
                started.countDown();
                try {
                  if (!release.await(120, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Child was not released");
                  }
                } catch (InterruptedException e) {
                  Thread.currentThread().interrupt();
                  throw new IllegalStateException(e);
                }
              }
            };
    String id = UUID.randomUUID().toString();
    String childId = null;
    var probe = new UpgradeReplyProbe(cluster, name, id);
    Throwable primaryFailure = null;
    try (probe) {
      probe.failChildReplyAfterStart(first.getCoreName(), started);
      probe.submit(Reply.DROP);
      assertTrue("Child did not reach its first batch", started.await(60, TimeUnit.SECONDS));
      UpgradeStatusReader.Result result;
      try (var observer = probe.newObserver()) {
        result = STATUS.await(observer, id, RequestState.FAILED);
      }
      probe.assertTraffic(1, result.reads(), 0);
      var writers = replicas.stream().map(Replica::getCoreName).toList();
      childId = probe.assertDeferredDispatches(writers, first.getCoreName());
      var shard = result.onlyShard("shard1");
      assertEquals("UPGRADE", shard.get("phase"));
      assertEquals("PENDING", shard.get("validation"));
      assertEquals("DEFERRED", shard.get("cleanup"));
      var children = resultMap(shard.get("children"));
      var attempted = resultMap(children.get(first.getCoreName()));
      assertEquals(childId, attempted.get("id"));
      assertEquals(first.getNodeName(), attempted.get("node"));
      assertEquals("UNKNOWN", attempted.get("state"));
      assertEquals("OWNED", attempted.get("policy"));
      var pending = resultMap(children.get(other.getCoreName()));
      assertEquals("PENDING", pending.get("state"));
      assertEquals("OWNED", pending.get("policy"));
      assertNull(pending.get("id"));
      assertEquals("running", childStatus(first, childId));
      for (Replica replica : replicas)
        assertTrue(policy(replica) instanceof LatestVersionMergePolicy);
    } catch (Exception | Error e) {
      primaryFailure = e;
      throw e;
    } finally {
      release.countDown();
      try {
        String runningId = childId != null ? childId : probe.uncertainChildId();
        if (runningId != null) awaitChildCompletion(first, runningId);
      } catch (Exception | Error cleanupFailure) {
        if (primaryFailure == null) throw cleanupFailure;
        primaryFailure.addSuppressed(cleanupFailure);
      } finally {
        resetHook();
      }
    }
    for (Replica replica : replicas)
      assertTrue(policy(replica) instanceof LatestVersionMergePolicy);
    CollectionAdminRequest.deleteCollection(name).process(cluster.getSolrClient());
  }

  private static String childStatus(Replica replica, String id) throws Exception {
    var params = new ModifiableSolrParams();
    params.set(CoreAdminParams.ACTION, "REQUESTSTATUS");
    params.set(CoreAdminParams.REQUESTID, id);
    var response =
        cluster
            .getReplicaJetty(replica)
            .getSolrClient()
            .request(
                new GenericSolrRequest(
                    SolrRequest.METHOD.GET,
                    "/admin/cores",
                    SolrRequest.SolrRequestType.ADMIN,
                    params));
    return (String) response.get("STATUS");
  }

  private static void awaitChildCompletion(Replica replica, String id) throws Exception {
    var timeout = new TimeOut(120, TimeUnit.SECONDS, TimeSource.NANO_TIME);
    while (!timeout.hasTimedOut()) {
      String state = childStatus(replica, id);
      if ("completed".equals(state) || "failed".equals(state)) {
        assertEquals("completed", state);
        return;
      }
      assertEquals("running", state);
      timeout.sleep(250);
    }
    fail("Child did not finish after release: " + id);
  }

  private List<Target> run(Arm arm, List<Target> reference) throws Exception {
    String name = "old_cloud_" + arm.name().toLowerCase(Locale.ROOT);
    CollectionAdminRequest.restoreCollection(name, "fixture_backup")
        .setLocation(backup.toUri().toString())
        .setNrtReplicas(2)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(name, 1, 2);
    var slice = getCollectionState(name).getSlice("shard1");
    Replica leader = slice.getLeader();
    assertNotNull(leader);
    Replica follower =
        slice.getReplicas().stream()
            .filter(r -> !r.getName().equals(leader.getName()))
            .findFirst()
            .orElseThrow();
    assertNotEquals(leader.getNodeName(), follower.getNodeName());
    var replicas = List.of(leader, follower);
    double leaderAddsBefore = MEASURE_REPLICA_WORK ? submittedAdds(leader, false) : 0;
    double followerAddsBefore = MEASURE_REPLICA_WORK ? submittedAdds(follower, false) : 0;
    long[] initialVersions = MEASURE_REPLICA_WORK ? initialVersions(leader) : null;
    if (MEASURE_REPLICA_WORK) assertArrayEquals(initialVersions, initialVersions(follower));
    Map<String, MergePolicy> policies = new HashMap<>();
    List<Target> targets = targets(leader);
    if (reference != null) assertEquals(reference, targets);
    assertEquals(targets, targets(follower));
    for (Replica replica : replicas) {
      assertEquals(Replica.Type.NRT, replica.getType());
      assertFalse(upgraded(replica));
      if (MEASURE_REPLICA_WORK) {
        assertEquals(SIZE, oldLiveDocs(replica));
        assertEquals(SIZE, committedOldLiveDocs(replica));
      }
      MergePolicy policy = policy(replica);
      assertFalse(policy instanceof LatestVersionMergePolicy);
      policies.put(replica.getCoreName(), policy);
    }

    String runId = UUID.randomUUID().toString();
    Path savedId = createTempDir("upgrade-request").resolve("id");
    RewriteBatchWitness trace = new RewriteBatchWitness(runId, SIZE);
    CountDownLatch entered = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    AtomicBoolean first = new AtomicBoolean();
    // Count completed leader batches, or acknowledged writes in the no-upgrade control.
    var progress = new AtomicInteger();
    var restoreFailures = new AtomicInteger();
    var leaderAttempts = new AtomicInteger();
    var followerAttempts = new AtomicInteger();
    var followerPasses = new AtomicInteger();
    var followerFirstPassOldLive = new AtomicInteger(-1);
    List<Mutation> writes;
    if (arm != Arm.CONTROL) {
      UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
          (container, tracker, req, rsp) ->
              new UpgradeCoreIndex(container, tracker, req, rsp) {
                @Override
                public PolicyChange setLatestVersionMergePolicy(
                    String coreName, boolean enable, String owner) throws IOException {
                  if (arm == Arm.LOST_RESTORE_FAILURE
                      && !enable
                      && leader.getCoreName().equals(coreName)) {
                    restoreFailures.incrementAndGet();
                    throw new IOException("injected policy restore failure");
                  }
                  return super.setLatestVersionMergePolicy(coreName, enable, owner);
                }

                private boolean monitored(SolrCore core) {
                  return core.getName().equals(leader.getCoreName());
                }

                @Override
                protected void beforeReindexPass(
                    SolrCore core, int pass, SolrIndexSearcher passReader) {
                  if (core.getName().equals(follower.getCoreName())) {
                    followerPasses.incrementAndGet();
                    if (pass == 1) {
                      followerFirstPassOldLive.set(oldLiveDocs(passReader));
                    }
                  }
                  if (!monitored(core)) return;
                  if (pass != 1)
                    throw new IllegalStateException("Expected exactly one leader pass");
                  try {
                    if (!targets.equals(readTargets(passReader))) {
                      throw new IllegalStateException("Old target versions changed before pass");
                    }
                  } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                  }
                }

                @Override
                protected void afterReindexAttempt(SolrCore core, int docId, int inBatch) {
                  if (monitored(core)) {
                    leaderAttempts.incrementAndGet();
                    trace.returned(docId, inBatch, System.nanoTime());
                  } else if (core.getName().equals(follower.getCoreName())) {
                    followerAttempts.incrementAndGet();
                  }
                }

                @Override
                protected void duringReindexBatch(SolrCore core) {
                  if (!monitored(core) || !first.compareAndSet(false, true)) return;
                  entered.countDown();
                  if (arm != Arm.PAUSED) return;
                  try {
                    if (!release.await(30, TimeUnit.SECONDS))
                      throw new IllegalStateException("No writer");
                  } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                  }
                }

                @Override
                protected void afterReindexBatch(SolrCore core) {
                  if (monitored(core)) {
                    trace.finished(System.nanoTime());
                    progress.incrementAndGet();
                  }
                }
              };
    }

    ExecutorService submitter =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("upgrade-submit"));
    try (var probe = arm == Arm.CONTROL ? null : new UpgradeReplyProbe(cluster, name, runId);
        var writer = connect(leader);
        var reader = connect(follower);
        var searches = new SearchTraffic(reader, follower.getCoreName(), progress, arm)) {
      searches.awaitReady();
      // Establish the direct writer connection before the first batch.
      assertNotNull(writer.getById(name, targets.get(0).id()));
      Future<?> submission = null;
      if (arm != Arm.CONTROL) {
        Files.writeString(savedId, runId);
        try (var observer = probe.newObserver()) {
          assertEquals(RequestState.NOT_FOUND, readStatus(observer, runId));
          probe.holdAcceptedReply();
          Reply reply =
              arm == Arm.LOST || arm == Arm.LOST_RESTORE_FAILURE ? Reply.DROP : Reply.DELIVER;
          submission =
              submitter.submit(
                  () -> {
                    probe.submit(reply);
                    return null;
                  });
          probe.awaitAcceptedReply();
          assertTrue("Missing first batch", entered.await(60, TimeUnit.SECONDS));
          assertEquals(RequestState.RUNNING, readStatus(observer, runId));
        }
      }
      Future<?> acceptedSubmission = submission;
      writes =
          writeTargets(
              writer,
              name,
              runId,
              targets,
              release,
              searches,
              () -> {
                if (probe != null) {
                  probe.releaseAcceptedReply();
                  acceptedSubmission.get(75, TimeUnit.SECONDS);
                }
              });
      if (probe != null) {
        RequestState expected =
            arm == Arm.LOST_RESTORE_FAILURE ? RequestState.FAILED : RequestState.COMPLETED;
        // The submitting client and the initial observer are both closed. No ack is needed.
        UpgradeStatusReader.Result result;
        try (var reconnected = probe.newObserver()) {
          result = STATUS.await(reconnected, Files.readString(savedId), expected);
        }
        probe.assertTraffic(1, result.reads() + 2, 0);
        List<String> writers = replicas.stream().map(Replica::getCoreName).toList();
        var shard = result.onlyShard("shard1");
        assertEquals(arm == Arm.LOST_RESTORE_FAILURE ? "CLEANUP" : "COMPLETE", shard.get("phase"));
        assertEquals(arm == Arm.LOST_RESTORE_FAILURE ? "FAILED" : "COMPLETE", shard.get("cleanup"));
        assertValidatedWriters(
            replicas,
            shard,
            probe.assertDispatches(writers),
            arm == Arm.LOST_RESTORE_FAILURE ? leader.getCoreName() : null);
      }
    } finally {
      release.countDown();
      resetHook();
      ExecutorUtil.shutdownNowAndAwaitTermination(submitter);
    }
    assertEquals(arm == Arm.LOST_RESTORE_FAILURE ? 1 : 0, restoreFailures.get());
    cluster.getSolrClient().commit(name);
    assertEquals(
        leader.getName(), getCollectionState(name).getSlice("shard1").getLeader().getName());
    long[] finalVersions = verifyReplicas(replicas, policies, writes, arm);
    verifyObservations(arm, trace, targets, writes);
    if (MEASURE_REPLICA_WORK) {
      double leaderAdds = submittedAdds(leader, true) - leaderAddsBefore;
      double followerAdds = submittedAdds(follower, true) - followerAddsBefore;
      assertTrue("Leader add counter moved backwards", leaderAdds >= 0);
      assertTrue("Follower add counter moved backwards", followerAdds >= 0);
      if (arm == Arm.CONTROL) {
        assertEquals(WRITES - 1, leaderAdds, 0.0);
        assertEquals(WRITES - 1, followerAdds, 0.0);
      }
      int changedVersions = 0;
      int deleted = 0;
      for (int i = 0; i < SIZE; i++) {
        if (finalVersions[i] == 0) deleted++;
        else if (initialVersions[i] != finalVersions[i]) changedVersions++;
      }
      assertEquals(1, deleted);
      log.info(
          "NRT_BASELINE arm={} changedLiveVersions={} deleted={}", arm, changedVersions, deleted);
      for (Replica replica : replicas) {
        int visibleOld = oldLiveDocs(replica);
        int committedOld = committedOldLiveDocs(replica);
        if (arm == Arm.CONTROL) {
          assertTrue(visibleOld > 0);
          assertTrue(committedOld > 0);
        } else {
          assertEquals(0, visibleOld);
          assertEquals(0, committedOld);
        }
        if (log.isInfoEnabled()) {
          log.info(
              "NRT_BASELINE arm={} replica={} visibleOldLive={} committedOldLive={}",
              arm,
              replica.getName(),
              visibleOld,
              committedOld);
        }
      }
      if (log.isInfoEnabled()) {
        log.info(
            "NRT_BASELINE arm={} leaderHandlerAdds={} followerHandlerAdds={} "
                + "leaderReturnedAttempts={} followerReturnedAttempts={} "
                + "followerPasses={} followerFirstPassOldLive={}",
            arm,
            leaderAdds,
            followerAdds,
            leaderAttempts.get(),
            followerAttempts.get(),
            followerPasses.get(),
            followerFirstPassOldLive.get());
      }
    }
    CollectionAdminRequest.deleteCollection(name).process(cluster.getSolrClient());
    return targets;
  }

  private static long[] verifyReplicas(
      List<Replica> replicas, Map<String, MergePolicy> policies, List<Mutation> writes, Arm arm)
      throws Exception {
    long[] versions = null;
    for (Replica replica : replicas) {
      if (arm == Arm.LOST_RESTORE_FAILURE && replica.equals(replicas.getFirst())) {
        assertTrue(policy(replica) instanceof LatestVersionMergePolicy);
      } else {
        assertSame(policies.get(replica.getCoreName()), policy(replica));
      }
      assertEquals(arm != Arm.CONTROL, upgraded(replica));
      long[] current = verifyEffects(replica, writes, arm);
      if (versions != null) assertArrayEquals(versions, current);
      versions = current;
    }
    return versions;
  }

  private static HttpJettySolrClient connect(Replica replica) {
    return new HttpJettySolrClient.Builder(cluster.getReplicaJetty(replica).getBaseUrl().toString())
        .withConnectionTimeout(5, TimeUnit.SECONDS)
        .withRequestTimeout(15, TimeUnit.SECONDS)
        .build();
  }

  /** One independent, rate-limited follower query at a time, including during status polling. */
  private static final class SearchTraffic implements AutoCloseable {
    private static final int WAIT_SECONDS = 20; // Allow one 15-second request to finish.
    // Bound even a lost stop signal. Include setup, submission, writes and both observation waits.
    private static final long MAX_NANOS =
        TimeUnit.SECONDS.toNanos(15L * (WRITES + 3) + 60 + 210 + WAIT_SECONDS);
    private final ExecutorService executor =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("rewrite-search"));
    private final CountDownLatch stop = new CountDownLatch(1);
    private final CompletableFuture<Void> ready = new CompletableFuture<>();
    private final CompletableFuture<Void> controlSample = new CompletableFuture<>();
    private final AtomicInteger progress;
    private final Arm arm;
    private final Future<?> task;

    SearchTraffic(SolrClient reader, String core, AtomicInteger progress, Arm arm) {
      this.progress = progress;
      this.arm = arm;
      task =
          executor.submit(
              () -> {
                try {
                  observe(reader, core);
                } catch (Exception | AssertionError failure) {
                  ready.completeExceptionally(failure);
                  controlSample.completeExceptionally(failure);
                  throw failure;
                }
                return null;
              });
    }

    void awaitReady() throws Exception {
      ready.get(WAIT_SECONDS, TimeUnit.SECONDS);
    }

    void acknowledged() throws Exception {
      // The entire no-upgrade burst can finish before the next query. Pace only that control.
      if (arm == Arm.CONTROL && progress.incrementAndGet() == 1) {
        controlSample.get(WAIT_SECONDS, TimeUnit.SECONDS);
      }
    }

    private void observe(SolrClient reader, String core) throws Exception {
      var params = new ModifiableSolrParams().set("q", "*:*").set("rows", 0).set("distrib", false);
      long start = System.nanoTime();
      int searches = 0;
      int firstEnd = -1;
      do {
        assertTrue("Follower search deadline exceeded", System.nanoTime() - start < MAX_NANOS);
        int before = progress.get();
        var result = reader.query(core, params);
        int after = progress.get();
        assertEquals(0, result.getStatus());
        assertTrue(SolrQueryResponse.haveCompleteResults(result.getResponseHeader()));
        long found = result.getResults().getNumFound();
        assertTrue("Unexpected follower count: " + found, found == SIZE || found == SIZE - 1);
        if (before > 0 && firstEnd < 0) {
          firstEnd = after;
          if (arm == Arm.CONTROL) controlSample.complete(null);
        }
        searches++;
        if (searches == 1) {
          assertEquals(SIZE, found);
          ready.complete(null);
        }
      } while (!stop.await(20, TimeUnit.MILLISECONDS));

      // A complete query must fall between two distinct completions. This does not establish
      // movement within a single batch, which is checked independently for the writes.
      int total = progress.get();
      if (log.isInfoEnabled()) {
        log.info("U6 arm={} searches={} firstEnd={} progress={}", arm, searches, firstEnd, total);
      }
      assertTrue(
          "INCONCLUSIVE: no search bracketed by progress in " + arm,
          firstEnd > 0 && firstEnd < total);
    }

    @Override
    public void close() {
      stop.countDown();
      try {
        task.get(WAIT_SECONDS, TimeUnit.SECONDS);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new AssertionError("Interrupted waiting for follower searches", e);
      } catch (ExecutionException | TimeoutException e) {
        throw new AssertionError("Follower searches failed", e);
      } finally {
        ExecutorUtil.shutdownNowAndAwaitTermination(executor);
      }
    }
  }

  @FunctionalInterface
  private interface AfterFirstWrite {
    void run() throws Exception;
  }

  private static List<Mutation> writeTargets(
      SolrClient writer,
      String name,
      String runId,
      List<Target> targets,
      CountDownLatch release,
      SearchTraffic searches,
      AfterFirstWrite afterFirst)
      throws Exception {
    List<Mutation> writes = new ArrayList<>();
    try {
      for (int i = 0; i < WRITES; i++) {
        writes.add(mutate(writer, name, runId, targets.get(i), i == WRITES - 1));
        searches.acknowledged();
        if (i == 0) {
          afterFirst.run();
          release.countDown();
        }
      }
      return writes;
    } finally {
      release.countDown();
    }
  }

  private static Mutation mutate(
      SolrClient writer, String name, String runId, Target target, boolean delete)
      throws Exception {
    var request = new UpdateRequest();
    request.setParam("versions", "true");
    if (delete) {
      request.deleteById(target.id(), target.version());
    } else {
      request.add(
          sdoc(
              "id",
              target.id(),
              "_version_",
              target.version(),
              "load_marker_s",
              Map.of("set", "frozen")));
    }
    long sent = System.nanoTime();
    var response = request.process(writer, name);
    long ack = System.nanoTime();
    assertEquals(0, response.getStatus());
    assertEquals(2, response.getResponseHeader().get("rf"));
    long newVersion = 0;
    if (!delete) {
      var adds = (NamedList<?>) response.getResponse().get("adds");
      assertEquals(1, adds.size());
      newVersion = ((Number) adds.get(target.id())).longValue();
      assertTrue(newVersion > 1 && newVersion != target.version());
    }
    return new Mutation(
        target, new Write(runId, target.ordinal(), target.version(), sent, ack), newVersion);
  }

  private static void assertValidatedWriters(
      List<Replica> replicas, Map<?, ?> shard, Map<String, String> childIds, String failedRestore) {
    assertEquals("VALIDATED", shard.get("validation"));
    assertTrue(
        shard.get("validatedReplicas") instanceof List<?> validated
            && validated.size() == childIds.size()
            && validated.containsAll(childIds.keySet()));
    var children = resultMap(shard.get("children"));
    assertEquals(childIds.keySet(), children.keySet());
    for (Replica replica : replicas) {
      String core = replica.getCoreName();
      var child = resultMap(children.get(core));
      assertEquals(replica.getNodeName(), child.get("node"));
      assertEquals(childIds.get(core), child.get("id"));
      assertEquals("VALIDATED", child.get("state"));
      assertEquals(core.equals(failedRestore) ? "UNKNOWN" : "RESTORED", child.get("policy"));
    }
  }

  private static boolean upgraded(Replica replica) throws Exception {
    var params = new ModifiableSolrParams();
    params.set(CoreAdminParams.ACTION, "UPGRADEINDEX");
    params.set(CoreAdminParams.CORE, replica.getCoreName());
    params.set("checkOnly", true);
    var check =
        cluster
            .getReplicaJetty(replica)
            .getSolrClient()
            .request(
                new GenericSolrRequest(
                    SolrRequest.METHOD.GET,
                    "/admin/cores",
                    SolrRequest.SolrRequestType.ADMIN,
                    params));
    int eligible = ((Number) check.get("numSegmentsEligibleForUpgrade")).intValue();
    assertTrue(eligible >= 0);
    assertEquals(Boolean.valueOf(eligible == 0), check.get("indexUpgraded"));
    return eligible == 0;
  }

  private static SolrCore openCore(Replica replica) {
    return cluster.getReplicaJetty(replica).getCoreContainer().getCore(replica.getCoreName());
  }

  // This counter is incremented on entry to the local update handler, after distributed
  // version filtering. It is not by itself proof that every indexing operation succeeded.
  private static double submittedAdds(Replica replica, boolean requirePoint) {
    try (var core = openCore(replica)) {
      var point =
          SolrMetricTestUtils.getCounterDatapoint(
              core,
              "solr_core_update_submitted_ops",
              SolrMetricTestUtils.newCloudLabelsBuilder(core)
                  .label("category", "UPDATE")
                  .label("ops", "adds")
                  .build());
      if (requirePoint) assertNotNull("Missing submitted-add counter", point);
      return point == null ? 0 : point.getValue();
    }
  }

  private static int oldLiveDocs(Replica replica) throws Exception {
    try (var core = openCore(replica)) {
      return core.withSearcher(RealCloudRewriteOverlapTest::oldLiveDocs);
    }
  }

  private static long[] initialVersions(Replica replica) throws Exception {
    try (var core = openCore(replica)) {
      return core.withSearcher(
          searcher -> {
            long[] result = new long[SIZE];
            assertEquals(SIZE, searcher.getIndexReader().numDocs());
            for (var leaf : searcher.getIndexReader().leaves()) {
              var live = leaf.reader().getLiveDocs();
              var versions = leaf.reader().getNumericDocValues("_version_");
              var fields = leaf.reader().storedFields();
              for (int i = 0; i < leaf.reader().maxDoc(); i++) {
                if (live != null && !live.get(i)) continue;
                var doc = fields.document(i);
                int n = Math.toIntExact(doc.getField("load_count_l").numericValue().longValue());
                assertTrue(n >= 0 && n < SIZE);
                assertEquals(0L, result[n]);
                String label = n < 20 ? "old" : "filler";
                assertEquals(
                    String.format(Locale.ROOT, n < 20 ? "old_%04d" : "filler_%08d", n),
                    doc.get("id"));
                assertEquals(label, doc.get("load_marker_s"));
                assertEquals(label + "-" + n, doc.get("load_payload_s"));
                assertTrue(versions.advanceExact(i));
                result[n] = versions.longValue();
                assertTrue(result[n] > 1);
              }
            }
            return result;
          });
    }
  }

  // Fixture construction only: bypass distributed forwarding while retaining every original
  // version. The resulting layout is artificial; the follower segments are genuine Solr 9.
  private static void rewriteLeaderLocallyPreservingVersions(Replica leader) throws Exception {
    try (var core = openCore(leader);
        var req = new SolrQueryRequestBase(core, new ModifiableSolrParams())) {
      var writer = core.getSolrCoreState().getIndexWriter(core);
      MergePolicy original = writer.get().getConfig().getMergePolicy();
      assertFalse(original instanceof LatestVersionMergePolicy);
      try {
        writer.get().getConfig().setMergePolicy(new LatestVersionMergePolicy(original));
        int rewritten =
            core.withSearcher(
                searcher -> {
                  int count = 0;
                  for (var leaf : searcher.getIndexReader().leaves()) {
                    var live = leaf.reader().getLiveDocs();
                    var versions = leaf.reader().getNumericDocValues("_version_");
                    var fields = leaf.reader().storedFields();
                    for (int i = 0; i < leaf.reader().maxDoc(); i++) {
                      if (live != null && !live.get(i)) continue;
                      var doc = fields.document(i);
                      assertTrue(versions.advanceExact(i));
                      long version = versions.longValue();
                      var add = new AddUpdateCommand(req);
                      add.solrDoc =
                          sdoc(
                              "id", doc.get("id"),
                              "load_marker_s", doc.get("load_marker_s"),
                              "load_payload_s", doc.get("load_payload_s"),
                              "load_count_l",
                                  doc.getField("load_count_l").numericValue().longValue(),
                              "_version_", version);
                      add.setVersion(version);
                      core.getUpdateHandler().addDoc(add);
                      count++;
                    }
                  }
                  return count;
                });
        assertEquals(SIZE, rewritten);
        var commit = new CommitUpdateCommand(req, false);
        commit.waitSearcher = true;
        core.getUpdateHandler().commit(commit);
      } finally {
        writer.get().getConfig().setMergePolicy(original);
        writer.decref();
      }
    }
  }

  // The synthetic fixture has ordinary hard deletions and no Lucene soft-delete field.
  private static int committedOldLiveDocs(Replica replica) throws IOException {
    try (var core = openCore(replica)) {
      var factory = core.getDirectoryFactory();
      var directory =
          factory.get(
              core.getIndexDir(),
              DirectoryFactory.DirContext.DEFAULT,
              core.getSolrConfig().indexConfig.lockType);
      try {
        int result = 0;
        for (var segment : SegmentInfos.readLatestCommit(directory)) {
          var version = segment.info.getMinVersion();
          if (version == null || version.major < org.apache.lucene.util.Version.LATEST.major) {
            result += segment.info.maxDoc() - segment.getDelCount();
          }
        }
        return result;
      } finally {
        factory.release(directory);
      }
    }
  }

  private static Set<String> committedSegmentIds(Replica replica) throws IOException {
    try (var core = openCore(replica)) {
      var factory = core.getDirectoryFactory();
      var directory =
          factory.get(
              core.getIndexDir(),
              DirectoryFactory.DirContext.DEFAULT,
              core.getSolrConfig().indexConfig.lockType);
      try {
        Set<String> result = new HashSet<>();
        for (var segment : SegmentInfos.readLatestCommit(directory)) {
          assertTrue(result.add(HexFormat.of().formatHex(segment.info.getId())));
        }
        assertFalse(result.isEmpty());
        return result;
      } finally {
        factory.release(directory);
      }
    }
  }

  private static int oldLiveDocs(SolrIndexSearcher searcher) {
    int result = 0;
    for (var leaf : searcher.getIndexReader().leaves()) {
      var segment = (SegmentReader) FilterLeafReader.unwrap(leaf.reader());
      var version = segment.getSegmentInfo().info.getMinVersion();
      if (version == null || version.major < org.apache.lucene.util.Version.LATEST.major) {
        result += leaf.reader().numDocs();
      }
    }
    return result;
  }

  private static MergePolicy policy(Replica replica) throws Exception {
    try (var core = openCore(replica)) {
      var writer = core.getSolrCoreState().getIndexWriter(core);
      try {
        return writer.get().getConfig().getMergePolicy();
      } finally {
        writer.decref();
      }
    }
  }

  private static List<Target> targets(Replica replica) throws Exception {
    try (var core = openCore(replica)) {
      return core.withSearcher(RealCloudRewriteOverlapTest::readTargets);
    }
  }

  // Take distinct IDs from the end of the actual pass order, independent of producer flush order.
  private static List<Target> readTargets(SolrIndexSearcher searcher) throws IOException {
    var reader = searcher.getIndexReader();
    assertEquals(SIZE, reader.numDocs());
    assertEquals(SIZE, reader.maxDoc());
    List<Target> selected = new ArrayList<>();
    for (var leaf : reader.leaves()) {
      var segment = (SegmentReader) FilterLeafReader.unwrap(leaf.reader());
      var info = segment.getSegmentInfo().info;
      assertEquals(9, info.getVersion().major);
      assertNotNull(info.getMinVersion());
      assertEquals(9, info.getMinVersion().major);
      String segmentId = HexFormat.of().formatHex(info.getId());
      var versions = leaf.reader().getNumericDocValues("_version_");
      var fields = leaf.reader().storedFields();
      int from = Math.max(0, SIZE - WRITES - leaf.docBase);
      for (int i = from; i < leaf.reader().maxDoc(); i++) {
        String id = fields.document(i).get("id");
        assertNotNull(id);
        assertTrue(versions.advanceExact(i));
        long version = versions.longValue();
        assertTrue(version > 1);
        selected.add(new Target(leaf.docBase + i, segmentId, id, version));
      }
    }
    assertEquals(WRITES, selected.size());
    assertEquals(WRITES, selected.stream().map(Target::id).distinct().count());
    return selected;
  }

  /** Compare all live IDs, preserved fields and exact acknowledged versions on each copy. */
  private static long[] verifyEffects(Replica replica, List<Mutation> writes, Arm arm)
      throws Exception {
    var updated = new HashMap<String, Long>();
    for (Mutation write : writes) {
      assertNull(updated.put(write.target().id(), write.newVersion()));
    }
    String deleted = writes.getLast().target().id();
    try (var core = openCore(replica)) {
      return core.withSearcher(
          searcher -> {
            var reader = searcher.getIndexReader();
            assertEquals(SIZE - 1, reader.numDocs());
            long[] actual = new long[SIZE];
            for (var leaf : reader.leaves()) {
              var segment = (SegmentReader) FilterLeafReader.unwrap(leaf.reader());
              if (arm != Arm.CONTROL && segment.numDocs() > 0) {
                var info = segment.getSegmentInfo().info;
                assertEquals(10, info.getVersion().major);
                assertNotNull(info.getMinVersion());
                assertEquals(10, info.getMinVersion().major);
              }
              var versions = leaf.reader().getNumericDocValues("_version_");
              var live = leaf.reader().getLiveDocs();
              var fields = leaf.reader().storedFields();
              for (int i = 0; i < leaf.reader().maxDoc(); i++) {
                if (live != null && !live.get(i)) continue;
                var doc = fields.document(i);
                String id = doc.get("id");
                assertNotEquals(deleted, id);
                int n = Math.toIntExact(doc.getField("load_count_l").numericValue().longValue());
                assertTrue(id, n >= 0 && n < SIZE);
                assertEquals(id, 0L, actual[n]);
                assertEquals(
                    String.format(Locale.ROOT, n < 20 ? "old_%04d" : "filler_%08d", n), id);
                String label = n < 20 ? "old" : "filler";
                assertEquals(id, label + "-" + n, doc.get("load_payload_s"));
                assertTrue(versions.advanceExact(i));
                actual[n] = versions.longValue();
                assertTrue(id, actual[n] > 1);
                Long expected = updated.get(id);
                assertEquals(id, expected == null ? label : "frozen", doc.get("load_marker_s"));
                if (expected != null) assertEquals(id, expected.longValue(), actual[n]);
              }
            }
            // SIZE - 1 distinct members of the original set and the deleted member is absent.
            return actual;
          });
    }
  }

  private static void verifyObservations(
      Arm arm, RewriteBatchWitness trace, List<Target> targets, List<Mutation> writes) {
    int old = 0;
    int moving = 0;
    int joint = 0;
    for (int i = 0; i < writes.size(); i++) {
      Write write = writes.get(i).write();
      boolean proven = trace.oldTargetProven(write, targets.get(i).version());
      Timing timing =
          trace.timing(
              write,
              movement -> {
                if (log.isInfoEnabled()) {
                  log.info(
                      "U6 arm={} targetOrdinal={} oldTarget={} {}",
                      arm,
                      write.ordinal(),
                      proven,
                      movement);
                }
              });
      if (arm == Arm.CONTROL) {
        assertEquals(Timing.UNKNOWN, timing);
        assertFalse(proven);
      } else {
        assertNotEquals("INCONCLUSIVE: incomplete leader trace", Timing.UNKNOWN, timing);
      }
      if (arm == Arm.PAUSED && i == 0) assertEquals(Timing.CONTAINED, timing);
      if (proven) old++;
      if (timing == Timing.MOVEMENT) {
        moving++;
        if (proven) joint++;
      }
    }
    if (log.isInfoEnabled()) {
      log.info(
          "U6 arm={} writes={} oldTargets={} moving={} joint={}",
          arm,
          writes.size(),
          old,
          moving,
          joint);
    }
    if (arm != Arm.CONTROL && arm != Arm.PAUSED) {
      assertTrue(
          "INCONCLUSIVE: no acknowledged old-target write with observed movement", joint > 0);
    } else if (arm == Arm.PAUSED) {
      assertTrue(trace.oldTargetProven(writes.getFirst().write(), targets.getFirst().version()));
    }
  }
}
