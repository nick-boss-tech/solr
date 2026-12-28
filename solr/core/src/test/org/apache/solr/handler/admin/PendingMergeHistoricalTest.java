/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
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

import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.commons.io.file.PathUtils;
import org.apache.lucene.index.FilterLeafReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.LogDocMergePolicy;
import org.apache.lucene.index.MergePolicy;
import org.apache.lucene.index.MergeScheduler;
import org.apache.lucene.index.MergeTrigger;
import org.apache.lucene.index.SegmentInfos;
import org.apache.lucene.index.SegmentReader;
import org.apache.lucene.util.Version;
import org.apache.solr.client.api.model.GetClusterCommandStatusResponse.CommandStatus.RequestState;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.CoreAdminRequest;
import org.apache.solr.client.solrj.request.GenericSolrRequest;
import org.apache.solr.cloud.MiniSolrCloudCluster;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.params.CoreAdminParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.core.DirectoryFactory;
import org.apache.solr.core.SolrCore;
import org.apache.solr.handler.admin.api.UpgradeCoreIndex;
import org.apache.solr.index.LatestVersionMergePolicy;
import org.apache.solr.util.RefCounted;
import org.apache.solr.util.TimeOut;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Experiments on a stopped and independently verified historical backup. */
@SolrCloudTestCase.NoPrs
public class PendingMergeHistoricalTest extends SolrCloudTestCase {
  private static final Logger log = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());
  private static final int WAIT_SECONDS = 90;
  private static final int NEW_DOCS = 50;
  private static final UpgradeStatusReader STATUS =
      new UpgradeStatusReader(Duration.ofSeconds(120), Duration.ofSeconds(5));
  private static Path backup;
  private static ExecutorService mergeExecutor;
  private static volatile CountDownLatch selected;
  private static volatile CountDownLatch release;
  private static volatile CountDownLatch finished;
  private static final AtomicBoolean armed = new AtomicBoolean();
  private static final AtomicReference<Throwable> failure = new AtomicReference<>();
  private static final AtomicReference<String> selectedDescription = new AtomicReference<>();
  private static final AtomicReference<int[]> selectedLiveCounts = new AtomicReference<>();
  private static volatile boolean expectHistoricalMerge;
  // A restored collection can have several writers with the same scheduler class.
  // Only the instance obtained from the designated writer may consume the latch.
  private static volatile MergeScheduler selectedScheduler;
  private String cleanupCollection;
  private String cleanupRequestId;

  @BeforeClass
  public static void setupCluster() throws Exception {
    String source = System.getenv("SOLR_REAL_CLOUD_BACKUP");
    assumeTrue("Requires independently staged Solr 9 backup", source != null && !source.isBlank());
    Path input = Path.of(source);
    assertTrue(input.isAbsolute() && Files.isDirectory(input.resolve("fixture_backup")));
    backup = createTempDir("merge-historical-backup").toAbsolutePath();
    PathUtils.copyDirectory(input, backup);
    mergeExecutor =
        ExecutorUtil.newMDCAwareCachedThreadPool(new SolrNamedThreadFactory("pending-merge"));
    configureCluster(2)
        .addConfig("pending-merge", configset("pending-merge-historical"))
        .withSolrXml(
            MiniSolrCloudCluster.DEFAULT_CLOUD_SOLR_XML.replace(
                "${solr.security.allow.paths:}",
                backup.toString().replace("&", "&amp;").replace("<", "&lt;")))
        .configure();
  }

  @After
  public void releaseHeldMerge() throws Exception {
    armed.set(false);
    if (release != null) release.countDown();
    try {
      if (finished != null && selected != null && selected.getCount() == 0) {
        assertTrue("Merge did not terminate", finished.await(WAIT_SECONDS, TimeUnit.SECONDS));
      }
    } finally {
      try {
        reconcileSubmittedChildren();
      } finally {
        selectedScheduler = null;
        UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY = UpgradeCoreIndex::new;
        cleanupCollection = null;
        cleanupRequestId = null;
      }
    }
  }

  @AfterClass
  public static void stopMergeExecutor() {
    if (release != null) release.countDown();
    if (mergeExecutor != null) ExecutorUtil.shutdownAndAwaitTermination(mergeExecutor);
  }

  @Test
  public void testSelectedMergeReleasedAfterSuccess() throws Exception {
    runHistorical(true, false);
  }

  @Test
  public void testSelectedMergeReleasedDuringPass() throws Exception {
    runHistorical(true, true);
  }

  @Test
  public void testNoPendingMergeControl() throws Exception {
    runHistorical(false, false);
  }

  @Test
  public void testCurrentFormatMergeControl() throws Exception {
    runCurrentFormatControl();
  }

  @Test
  public void testCollectionNoPendingMergeControl() throws Exception {
    String collection = "collection_historical_control";
    String id = "collection_historical_control_upgrade";
    CollectionAdminRequest.restoreCollection(collection, "fixture_backup")
        .setLocation(backup.toUri().toString())
        .setConfigName("pending-merge")
        .setNrtReplicas(2)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 2);
    Replica leader = cluster.getZkStateReader().getLeaderRetry(collection, "shard1");
    var replicas = getCollectionState(collection).getSlice("shard1").getReplicas();
    assertEquals(2, replicas.size());
    cluster.getSolrClient().deleteByQuery(collection, "*:* AND -id:old_0000");
    for (int i = 0; i < NEW_DOCS; i++) {
      cluster
          .getSolrClient()
          .add(
              collection,
              sdoc("id", "current_" + i, "load_count_l", 200000 + i, "load_marker_s", "current"));
    }
    cluster.getSolrClient().commit(collection);
    Object oldVersion =
        cluster.getSolrClient().getById(collection, "current_0").getFieldValue("_version_");
    assertNotNull(oldVersion);
    Map<String, MergePolicy> originalPolicies = new HashMap<>();
    for (Replica replica : replicas) {
      snapshot(replica, "collection-control-before");
      originalPolicies.put(replica.getCoreName(), mergePolicy(replica));
    }
    AtomicBoolean updated = new AtomicBoolean();
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
        (container, tracker, req, rsp) ->
            new UpgradeCoreIndex(container, tracker, req, rsp) {
              @Override
              protected void beforeReindexPass(SolrCore core, int pass) {
                if (!core.getName().equals(leader.getCoreName())
                    || !updated.compareAndSet(false, true)) {
                  return;
                }
                try {
                  cluster.getSolrClient().deleteById(collection, "current_1");
                  cluster
                      .getSolrClient()
                      .add(
                          collection,
                          sdoc(
                              "id",
                              "current_0",
                              "load_count_l",
                              999999,
                              "load_marker_s",
                              "replaced"));
                  var stale = sdoc("id", "current_0", "load_count_l", 1, "_version_", oldVersion);
                  SolrException conflict =
                      expectThrows(
                          SolrException.class,
                          () -> cluster.getSolrClient().add(collection, stale));
                  assertEquals(409, conflict.code());
                } catch (Exception e) {
                  throw new IllegalStateException(e);
                }
              }
            };
    submitCollectionUpgrade(collection, id);
    try (var observer = UpgradeReplyProbe.newObserver(cluster.getJettySolrRunner(1))) {
      var result = STATUS.await(observer, id, RequestState.COMPLETED);
      Map<?, ?> shard = result.onlyShard("shard1");
      assertEquals("COMPLETE", shard.get("phase"));
      assertEquals("VALIDATED", shard.get("validation"));
      assertEquals("COMPLETE", shard.get("cleanup"));
      var children = UpgradeStatusReader.resultMap(shard.get("children"));
      for (Replica replica : replicas) {
        var child = UpgradeStatusReader.resultMap(children.get(replica.getCoreName()));
        assertEquals("VALIDATED", child.get("state"));
        assertEquals("RESTORED", child.get("policy"));
        assertTrue(child.get("id") instanceof String);
      }
      if (log.isInfoEnabled()) {
        log.info("PENDING_MERGE collection={} shard={}", id, shard);
      }
    }
    assertTrue("expected acknowledged writes during a leader pass", updated.get());
    cluster.getSolrClient().commit(collection);
    Map<String, Map<String, Object>> versions = new HashMap<>();
    for (Replica replica : replicas) {
      assertSame(originalPolicies.get(replica.getCoreName()), mergePolicy(replica));
      assertEquals(Boolean.TRUE, request(replica, "checkOnly", "true").get("indexUpgraded"));
      snapshot(replica, "collection-control-after");
      versions.put(replica.getCoreName(), assertReplacementAndDeletion(replica));
    }
    for (Replica replica : replicas) {
      CoreAdminRequest.reloadCore(
          replica.getCoreName(), cluster.getReplicaJetty(replica).getSolrClient());
    }
    cluster.waitForActiveCollection(collection, 1, 2);
    for (Replica replica : replicas) {
      assertEquals(Boolean.TRUE, request(replica, "checkOnly", "true").get("indexUpgraded"));
      snapshot(replica, "collection-control-after-reopen");
      assertEquals(versions.get(replica.getCoreName()), assertReplacementAndDeletion(replica));
    }
  }

  private MergePolicy mergePolicy(Replica replica) throws Exception {
    try (SolrCore core =
        cluster.getReplicaJetty(replica).getCoreContainer().getCore(replica.getCoreName())) {
      RefCounted<IndexWriter> writer = core.getSolrCoreState().getIndexWriter(core);
      try {
        return writer.get().getConfig().getMergePolicy();
      } finally {
        writer.decref();
      }
    }
  }

  @Test
  public void testCollectionMixedMergeAfterRefusal() throws Exception {
    runCollectionMixedMerge("refusal");
  }

  @Test
  public void testCollectionHeldMergeValidationRefusal() throws Exception {
    runCollectionMixedMerge("validation");
  }

  @Test
  public void testCollectionMixedMergeDuringPass() throws Exception {
    runCollectionMixedMerge("during");
  }

  @Test
  public void testCollectionMixedMergeAfterSuccessDiagnostic() throws Exception {
    runCollectionMixedMerge("success");
  }

  @Test
  public void testCollectionCurrentFormatMergeControl() throws Exception {
    runCollectionMixedMerge("current");
  }

  private void runCollectionMixedMerge(String mode) throws Exception {
    String collection = "collection_historical_" + mode;
    String id = collection + "_upgrade";
    selected = new CountDownLatch(1);
    release = new CountDownLatch(1);
    finished = new CountDownLatch(1);
    failure.set(null);
    selectedDescription.set(null);
    selectedLiveCounts.set(null);
    CollectionAdminRequest.restoreCollection(collection, "fixture_backup")
        .setLocation(backup.toUri().toString())
        .setConfigName("pending-merge")
        .setNrtReplicas(2)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 2);
    Replica leader = cluster.getZkStateReader().getLeaderRetry(collection, "shard1");
    var replicas = getCollectionState(collection).getSlice("shard1").getReplicas();
    assertEquals(2, replicas.size());
    cluster.getSolrClient().deleteByQuery(collection, "*:* AND -id:old_0000");
    for (int i = 0; i < NEW_DOCS; i++) {
      cluster
          .getSolrClient()
          .add(
              collection,
              sdoc("id", "current_" + i, "load_count_l", 200000 + i, "load_marker_s", "current"));
    }
    cluster.getSolrClient().commit(collection);
    for (Replica replica : replicas) snapshot(replica, "collection-refusal-before");
    if (mode.equals("current")) {
      submitCollectionUpgrade(collection, id + "_prepare");
      try (var observer = UpgradeReplyProbe.newObserver(cluster.getJettySolrRunner(1))) {
        STATUS.await(observer, id + "_prepare", RequestState.COMPLETED);
      }
      cleanupCollection = null;
      cleanupRequestId = null;
      for (Replica replica : replicas) {
        assertEquals(Boolean.TRUE, request(replica, "checkOnly", "true").get("indexUpgraded"));
        snapshot(replica, "collection-current-before-selection");
      }
    }
    try (SolrCore core =
        cluster.getReplicaJetty(leader).getCoreContainer().getCore(leader.getCoreName())) {
      RefCounted<IndexWriter> reference = core.getSolrCoreState().getIndexWriter(core);
      try {
        IndexWriter writer = reference.get();
        writer.getConfig().setMergePolicy(new LogDocMergePolicy());
        selectedScheduler = writer.getConfig().getMergeScheduler();
        assertTrue(selectedScheduler instanceof HeldMergeScheduler);
        expectHistoricalMerge = !mode.equals("current");
        armed.set(true);
        writer.forceMerge(1, false);
        assertTrue(
            "Designated writer did not select a mixed merge",
            selected.await(WAIT_SECONDS, TimeUnit.SECONDS));
        assertFalse("Selected merge must be registered", writer.getMergingSegments().isEmpty());
        assertNotNull(selectedDescription.get());
        int[] live = selectedLiveCounts.get();
        assertNotNull(live);
        if (!mode.equals("current")) {
          assertEquals("selected old live documents", 1, live[0]);
          assertEquals("selected current live documents", NEW_DOCS, live[1]);
        } else {
          assertEquals("current-only merge selected old live documents", 0, live[0]);
        }
      } finally {
        reference.decref();
      }
    }
    if (log.isInfoEnabled()) {
      log.info(
          "PENDING_MERGE designated={} selected={}",
          leader.getCoreName(),
          selectedDescription.get());
    }
    Map<String, MergePolicy> originalPolicies = new HashMap<>();
    for (Replica replica : replicas)
      originalPolicies.put(replica.getCoreName(), mergePolicy(replica));
    Object previous =
        cluster.getSolrClient().getById(collection, "current_0").getFieldValue("_version_");
    assertNotNull(previous);
    cluster.getSolrClient().deleteById(collection, "current_1");
    cluster
        .getSolrClient()
        .add(
            collection,
            sdoc("id", "current_0", "load_count_l", 999999, "load_marker_s", "replaced"));
    SolrException conflict =
        expectThrows(
            SolrException.class,
            () ->
                cluster
                    .getSolrClient()
                    .add(
                        collection,
                        sdoc("id", "current_0", "load_count_l", 1, "_version_", previous)));
    assertEquals(409, conflict.code());
    AtomicBoolean releasedDuringPass = new AtomicBoolean();
    if (mode.equals("during")) {
      UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
          (container, tracker, req, rsp) ->
              new UpgradeCoreIndex(container, tracker, req, rsp) {
                @Override
                protected void beforeReindexPass(SolrCore core, int pass) {
                  if (!core.getName().equals(leader.getCoreName())
                      || !releasedDuringPass.compareAndSet(false, true)) return;
                  release.countDown();
                  try {
                    if (!finished.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
                      throw new IllegalStateException("Selected merge did not finish during pass");
                    }
                    if (failure.get() != null) throw new IllegalStateException(failure.get());
                    snapshot(leader, "collection-during-after-merge-before-pass-resumes");
                  } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                  } catch (Exception e) {
                    throw new IllegalStateException(e);
                  }
                }
              };
    }
    submitCollectionUpgrade(collection, id);
    String childId = null;
    try (var observer = UpgradeReplyProbe.newObserver(cluster.getJettySolrRunner(1))) {
      RequestState state = awaitCollectionTerminal(observer, id);
      var result = STATUS.await(observer, id, state);
      var shard = result.onlyShard("shard1");
      if (log.isInfoEnabled())
        log.info("PENDING_MERGE collection={} state={} shard={}", id, state, shard);
      if (mode.equals("refusal") || mode.equals("validation")) {
        assertEquals(RequestState.FAILED, state);
      }
      if (mode.equals("success") || mode.equals("current")) {
        assertEquals(
            "INCONCLUSIVE: parent did not succeed while the merge was held",
            RequestState.COMPLETED,
            state);
      }
      var children = UpgradeStatusReader.resultMap(shard.get("children"));
      var child = UpgradeStatusReader.resultMap(children.get(leader.getCoreName()));
      assertTrue(child.get("id") instanceof String);
      childId = (String) child.get("id");
      if (state == RequestState.FAILED) {
        assertEquals("UPGRADE", shard.get("phase"));
        assertEquals("PENDING", shard.get("validation"));
        assertEquals("DEFERRED", shard.get("cleanup"));
        assertTrue(shard.get("policyOwner") instanceof String);
        assertEquals("UNKNOWN", child.get("state"));
        assertEquals(leader.getNodeName(), child.get("node"));
        for (Replica replica : replicas) {
          assertTrue(mergePolicy(replica) instanceof LatestVersionMergePolicy);
          var replicaChild = UpgradeStatusReader.resultMap(children.get(replica.getCoreName()));
          assertEquals("OWNED", replicaChild.get("policy"));
          if (!replica.getCoreName().equals(leader.getCoreName())) {
            assertEquals("PENDING", replicaChild.get("state"));
            assertNull(replicaChild.get("id"));
          }
        }
      } else {
        assertEquals("VALIDATED", child.get("state"));
        assertEquals("VALIDATED", shard.get("validation"));
        assertEquals("COMPLETE", shard.get("cleanup"));
        for (Replica replica : replicas) {
          var completedChild = UpgradeStatusReader.resultMap(children.get(replica.getCoreName()));
          assertEquals("VALIDATED", completedChild.get("state"));
          assertTrue(completedChild.get("id") instanceof String);
          assertEquals("RESTORED", completedChild.get("policy"));
          assertSame(originalPolicies.get(replica.getCoreName()), mergePolicy(replica));
        }
        if (mode.equals("success") || mode.equals("current")) {
          assertEquals("merge must remain held during both successes", 1L, finished.getCount());
          for (Replica replica : replicas) {
            assertEquals(Boolean.TRUE, request(replica, "checkOnly", "true").get("indexUpgraded"));
          }
        }
      }
      if (mode.equals("refusal"))
        assertEquals("merge must still be held when the parent refuses", 1L, finished.getCount());
      if (mode.equals("validation")) {
        assertEquals("merge must still be held at validation", 1L, finished.getCount());
        var childResult = awaitTerminalChild(leader, childId);
        assertEquals("failed", childResult.get("STATUS"));
        assertTrue(
            "Child must report an old-format validation failure: " + childResult,
            String.valueOf(childResult.get("response")).contains("Validation failed for core"));
        assertEquals(Boolean.FALSE, request(leader, "checkOnly", "true").get("indexUpgraded"));
        assertCommittedOldSegmentsHaveNoLiveDocs(leader);
        childId = null;
      }
      if (mode.equals("during"))
        assertTrue("merge must finish during the selected writer's pass", releasedDuringPass.get());
      if (log.isInfoEnabled()) {
        log.info("PENDING_MERGE collection={} shard={}", id, shard);
      }
      if (state == RequestState.COMPLETED) childId = null;
    }
    release.countDown();
    assertTrue("Selected merge did not finish", finished.await(WAIT_SECONDS, TimeUnit.SECONDS));
    assertNull("Selected merge failed", failure.get());
    if (childId != null) awaitTerminalChild(leader, childId);
    cluster.getSolrClient().commit(collection);
    Map<String, Object> checks = new HashMap<>();
    Map<String, Map<String, Object>> versions = new HashMap<>();
    for (Replica replica : replicas) {
      snapshot(replica, "collection-refusal-after-commit");
      Object checked = request(replica, "checkOnly", "true").get("indexUpgraded");
      checks.put(replica.getCoreName(), checked);
      if (log.isInfoEnabled()) {
        log.info("PENDING_MERGE {} checkOnly={}", replica.getCoreName(), checked);
      }
      versions.put(replica.getCoreName(), assertReplacementAndDeletion(replica));
    }
    for (Replica replica : replicas) {
      CoreAdminRequest.reloadCore(
          replica.getCoreName(), cluster.getReplicaJetty(replica).getSolrClient());
    }
    cluster.waitForActiveCollection(collection, 1, 2);
    for (Replica replica : replicas) {
      snapshot(replica, "collection-refusal-after-reopen");
      Object checked = request(replica, "checkOnly", "true").get("indexUpgraded");
      assertEquals(checks.get(replica.getCoreName()), checked);
      if (log.isInfoEnabled()) {
        log.info("PENDING_MERGE {} reopenedCheckOnly={}", replica.getCoreName(), checked);
      }
      assertEquals(versions.get(replica.getCoreName()), assertReplacementAndDeletion(replica));
    }
    if (mode.equals("success") || mode.equals("current")) {
      for (Replica replica : replicas) {
        assertEquals(
            "A completed upgrade must stay current after the held merge",
            Boolean.TRUE,
            checks.get(replica.getCoreName()));
      }
    }
  }

  private void submitCollectionUpgrade(String collection, String id) throws Exception {
    cleanupCollection = collection;
    cleanupRequestId = id;
    ModifiableSolrParams params = new ModifiableSolrParams();
    params.set("action", "UPGRADEINDEX");
    params.set("name", collection);
    params.set("async", id);
    params.set("acknowledgeCopyFieldRisk", true);
    cluster
        .getSolrClient()
        .request(
            new GenericSolrRequest(
                SolrRequest.METHOD.GET,
                "/admin/collections",
                SolrRequest.SolrRequestType.ADMIN,
                params));
  }

  private void reconcileSubmittedChildren() throws Exception {
    if (cleanupRequestId == null) return;
    try (var observer = UpgradeReplyProbe.newObserver(cluster.getJettySolrRunner(1))) {
      RequestState state = awaitCollectionTerminal(observer, cleanupRequestId);
      var result = STATUS.await(observer, cleanupRequestId, state);
      if (state == RequestState.COMPLETED) return;
      var shard = result.onlyShard("shard1");
      var children = UpgradeStatusReader.resultMap(shard.get("children"));
      for (Replica replica :
          getCollectionState(cleanupCollection).getSlice("shard1").getReplicas()) {
        var child = UpgradeStatusReader.resultMap(children.get(replica.getCoreName()));
        Object childState = child.get("state");
        if ("UNKNOWN".equals(childState)
            || "ACTIVE".equals(childState)
            || "DISPATCHED".equals(childState)) {
          assertTrue("Missing accepted child ID", child.get("id") instanceof String);
          awaitTerminalChild(replica, (String) child.get("id"));
        } else if ("PENDING".equals(childState)) {
          assertNull("Pending child unexpectedly has an ID", child.get("id"));
        } else {
          assertTrue(
              "Unrecognized child state " + childState,
              "COMPLETED".equals(childState) || "VALIDATED".equals(childState));
        }
      }
    }
  }

  private RequestState awaitCollectionTerminal(
      org.apache.solr.client.solrj.SolrClient observer, String id) throws Exception {
    var timeout = new TimeOut(120, TimeUnit.SECONDS, TimeSource.NANO_TIME);
    while (!timeout.hasTimedOut()) {
      RequestState state = UpgradeStatusReader.readStatus(observer, id);
      if (state == RequestState.COMPLETED || state == RequestState.FAILED) return state;
      assertTrue(state == RequestState.SUBMITTED || state == RequestState.RUNNING);
      timeout.sleep(250);
    }
    throw new AssertionError("No terminal collection status for " + id);
  }

  private NamedList<Object> awaitTerminalChild(Replica replica, String id) throws Exception {
    var timeout = new TimeOut(120, TimeUnit.SECONDS, TimeSource.NANO_TIME);
    while (!timeout.hasTimedOut()) {
      ModifiableSolrParams params = new ModifiableSolrParams();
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
      String state = (String) response.get("STATUS");
      if ("completed".equals(state) || "failed".equals(state)) {
        if (log.isInfoEnabled()) {
          log.info("PENDING_MERGE child={} terminal={}", id, state);
        }
        return response;
      }
      assertEquals("An unavailable child cannot establish termination", "running", state);
      timeout.sleep(250);
    }
    throw new AssertionError("Child did not reach a terminal state: " + id);
  }

  private void assertCommittedOldSegmentsHaveNoLiveDocs(Replica replica) throws Exception {
    try (SolrCore core =
        cluster.getReplicaJetty(replica).getCoreContainer().getCore(replica.getCoreName())) {
      var factory = core.getDirectoryFactory();
      var directory =
          factory.get(
              core.getIndexDir(),
              DirectoryFactory.DirContext.DEFAULT,
              core.getSolrConfig().indexConfig.lockType);
      try {
        int oldSegments = 0;
        for (var segment : SegmentInfos.readLatestCommit(directory)) {
          var version = segment.info.getMinVersion();
          if (version == null || version.major < Version.LATEST.major) {
            oldSegments++;
            assertEquals(
                "Committed old segment must have no live documents",
                0,
                segment.info.maxDoc() - segment.getDelCount());
          }
        }
        assertTrue("Validation must see a committed old segment", oldSegments > 0);
        if (log.isInfoEnabled()) {
          log.info("PENDING_MERGE validation-refusal oldSegments={} oldLiveDocs=0", oldSegments);
        }
      } finally {
        factory.release(directory);
      }
    }
  }

  private Map<String, Object> assertReplacementAndDeletion(Replica replica) throws Exception {
    try (var client = cluster.getReplicaJetty(replica).newSolrClient(replica.getCoreName())) {
      var query =
          params(
              "q",
              "*:*",
              "distrib",
              "false",
              "rows",
              "100",
              "fl",
              "id,_version_,load_marker_s,load_count_l");
      var response = client.query(query);
      assertEquals(NEW_DOCS, response.getResults().getNumFound());
      Map<String, Object> versions = new HashMap<>();
      for (var doc : response.getResults()) {
        String id = (String) doc.getFieldValue("id");
        assertNotNull(doc.getFieldValue("_version_"));
        versions.put(id, doc.getFieldValue("_version_"));
        if (id.equals("current_0")) {
          assertEquals("replaced", doc.getFieldValue("load_marker_s"));
          assertEquals(999999L, ((Number) doc.getFieldValue("load_count_l")).longValue());
        } else if (id.startsWith("current_")) {
          int number = Integer.parseInt(id.substring("current_".length()));
          assertEquals("current", doc.getFieldValue("load_marker_s"));
          assertEquals(200000L + number, ((Number) doc.getFieldValue("load_count_l")).longValue());
        }
      }
      assertTrue(versions.containsKey("old_0000"));
      assertTrue(versions.containsKey("current_0"));
      assertFalse(versions.containsKey("current_1"));
      for (int i = 2; i < NEW_DOCS; i++) assertTrue(versions.containsKey("current_" + i));
      if (log.isInfoEnabled())
        log.info("PENDING_MERGE replica={} versions={}", replica.getCoreName(), versions);
      return versions;
    }
  }

  private void runHistorical(boolean scheduleMerge, boolean releaseDuringPass) throws Exception {
    String collection =
        "historical_" + (scheduleMerge ? (releaseDuringPass ? "during" : "after") : "control");
    selected = new CountDownLatch(1);
    release = new CountDownLatch(1);
    finished = new CountDownLatch(1);
    failure.set(null);
    selectedDescription.set(null);
    CollectionAdminRequest.restoreCollection(collection, "fixture_backup")
        .setLocation(backup.toUri().toString())
        .setConfigName("pending-merge")
        .setNrtReplicas(1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    Replica replica = cluster.getZkStateReader().getLeaderRetry(collection, "shard1");
    cluster.getSolrClient().deleteByQuery(collection, "*:* AND -id:old_0000");
    for (int i = 0; i < NEW_DOCS; i++) {
      cluster
          .getSolrClient()
          .add(
              collection,
              sdoc("id", "current_" + i, "load_count_l", 200000 + i, "load_marker_s", "current"));
    }
    cluster.getSolrClient().commit(collection);
    assertEquals(Boolean.FALSE, request(replica, "checkOnly", "true").get("indexUpgraded"));
    assertNotNull(cluster.getSolrClient().getById(collection, "old_0000"));
    Object currentVersion =
        cluster.getSolrClient().getById(collection, "current_0").getFieldValue("_version_");
    assertNotNull(currentVersion);
    snapshot(replica, "before-upgrade");

    if (scheduleMerge) {
      try (SolrCore core =
          cluster.getReplicaJetty(replica).getCoreContainer().getCore(replica.getCoreName())) {
        RefCounted<IndexWriter> reference = core.getSolrCoreState().getIndexWriter(core);
        try {
          IndexWriter writer = reference.get();
          writer.getConfig().setMergePolicy(new LogDocMergePolicy());
          selectedScheduler = writer.getConfig().getMergeScheduler();
          expectHistoricalMerge = true;
          armed.set(true);
          writer.forceMerge(1, false);
          assertTrue(
              "No merge containing both old and current segments was selected",
              selected.await(WAIT_SECONDS, TimeUnit.SECONDS));
          assertFalse(
              "Selected merge must still be registered before upgrade",
              writer.getMergingSegments().isEmpty());
          assertNotNull(selectedDescription.get());
          if (log.isInfoEnabled()) {
            log.info("PENDING_MERGE selected={}", selectedDescription.get());
          }
        } finally {
          reference.decref();
        }
      }
    }
    if (releaseDuringPass) {
      UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
          (container, tracker, req, rsp) ->
              new UpgradeCoreIndex(container, tracker, req, rsp) {
                @Override
                protected void beforeReindexPass(SolrCore core, int pass) {
                  release.countDown();
                  try {
                    if (!finished.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
                      throw new IllegalStateException("Selected merge did not finish");
                    }
                  } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                  }
                }
              };
    }
    NamedList<Object> outcome = null;
    Exception error = null;
    try {
      outcome = request(replica);
    } catch (Exception e) {
      error = e;
    }
    if (scheduleMerge && !releaseDuringPass) {
      assertNull("Upgrade failed before release", error);
      assertEquals("UPGRADE_SUCCESSFUL", outcome.get("upgradeStatus"));
      assertEquals(Boolean.TRUE, request(replica, "checkOnly", "true").get("indexUpgraded"));
      release.countDown();
      assertTrue("Selected merge did not finish", finished.await(WAIT_SECONDS, TimeUnit.SECONDS));
    }
    if (scheduleMerge) assertNull("Selected merge failed", failure.get());
    cluster.getSolrClient().commit(collection);
    NamedList<Object> after = request(replica, "checkOnly", "true");
    snapshot(replica, "after-release-and-commit");
    assertEquals(
        NEW_DOCS + 1,
        cluster.getSolrClient().query(collection, params("q", "*:*")).getResults().getNumFound());
    assertNotNull(cluster.getSolrClient().getById(collection, "old_0000"));
    assertEquals(
        currentVersion,
        cluster.getSolrClient().getById(collection, "current_0").getFieldValue("_version_"));
    for (int i = 0; i < NEW_DOCS; i++) {
      var doc = cluster.getSolrClient().getById(collection, "current_" + i);
      assertNotNull("Missing current document " + i, doc);
      assertEquals("current", doc.getFieldValue("load_marker_s"));
      assertEquals(200000L + i, ((Number) doc.getFieldValue("load_count_l")).longValue());
      assertNotNull(doc.getFieldValue("_version_"));
    }
    if (log.isInfoEnabled()) {
      log.info(
          "PENDING_MERGE mode={} error={} result={} checkOnly={} initialCurrentVersion={}"
              + " finalCurrentVersion={}",
          releaseDuringPass ? "during" : scheduleMerge ? "after" : "control",
          error == null ? "none" : error.toString(),
          outcome,
          after,
          currentVersion,
          cluster.getSolrClient().getById(collection, "current_0").getFieldValue("_version_"));
    }
    if (!scheduleMerge) {
      assertNull(error);
      assertEquals("UPGRADE_SUCCESSFUL", outcome.get("upgradeStatus"));
      assertEquals(Boolean.TRUE, after.get("indexUpgraded"));
    } else if (!releaseDuringPass) {
      assertEquals(
          "INCONCLUSIVE: released merge did not expose an old segment",
          Boolean.FALSE,
          after.get("indexUpgraded"));
    } else {
      assertNotNull("INCONCLUSIVE: the released merge did not cause a reported stop", error);
      assertTrue("Unexpected error: " + error, error.toString().contains("no progress"));
    }
    Object beforeReopen = after.get("indexUpgraded");
    CoreAdminRequest.reloadCore(
        replica.getCoreName(), cluster.getReplicaJetty(replica).getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    snapshot(replica, "after-reopen");
    assertEquals(beforeReopen, request(replica, "checkOnly", "true").get("indexUpgraded"));
    assertEquals(
        NEW_DOCS + 1,
        cluster.getSolrClient().query(collection, params("q", "*:*")).getResults().getNumFound());
    CollectionAdminRequest.deleteCollection(collection).process(cluster.getSolrClient());
  }

  private void runCurrentFormatControl() throws Exception {
    String collection = "historical_current_control";
    selected = new CountDownLatch(1);
    release = new CountDownLatch(1);
    finished = new CountDownLatch(1);
    failure.set(null);
    CollectionAdminRequest.restoreCollection(collection, "fixture_backup")
        .setLocation(backup.toUri().toString())
        .setConfigName("pending-merge")
        .setNrtReplicas(1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    Replica replica = cluster.getZkStateReader().getLeaderRetry(collection, "shard1");
    cluster.getSolrClient().deleteByQuery(collection, "*:* AND -id:old_0000");
    cluster.getSolrClient().commit(collection);
    assertEquals("UPGRADE_SUCCESSFUL", request(replica).get("upgradeStatus"));
    cluster.getSolrClient().add(collection, sdoc("id", "current_a", "load_count_l", 200001));
    cluster.getSolrClient().commit(collection);
    cluster.getSolrClient().add(collection, sdoc("id", "current_b", "load_count_l", 200002));
    cluster.getSolrClient().commit(collection);
    snapshot(replica, "current-before-merge");
    try (SolrCore core =
        cluster.getReplicaJetty(replica).getCoreContainer().getCore(replica.getCoreName())) {
      RefCounted<IndexWriter> reference = core.getSolrCoreState().getIndexWriter(core);
      try {
        IndexWriter writer = reference.get();
        writer.getConfig().setMergePolicy(new LogDocMergePolicy());
        selectedScheduler = writer.getConfig().getMergeScheduler();
        expectHistoricalMerge = false;
        armed.set(true);
        writer.forceMerge(1, false);
        assertTrue(
            "No current-format merge selected", selected.await(WAIT_SECONDS, TimeUnit.SECONDS));
      } finally {
        reference.decref();
      }
    }
    assertEquals(Boolean.TRUE, request(replica, "checkOnly", "true").get("indexUpgraded"));
    release.countDown();
    assertTrue(finished.await(WAIT_SECONDS, TimeUnit.SECONDS));
    assertNull(failure.get());
    cluster.getSolrClient().commit(collection);
    snapshot(replica, "current-after-merge");
    assertEquals(Boolean.TRUE, request(replica, "checkOnly", "true").get("indexUpgraded"));
    assertEquals(
        3,
        cluster.getSolrClient().query(collection, params("q", "*:*")).getResults().getNumFound());
    CoreAdminRequest.reloadCore(
        replica.getCoreName(), cluster.getReplicaJetty(replica).getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    snapshot(replica, "current-after-reopen");
    assertEquals(Boolean.TRUE, request(replica, "checkOnly", "true").get("indexUpgraded"));
    CollectionAdminRequest.deleteCollection(collection).process(cluster.getSolrClient());
  }

  private void snapshot(Replica replica, String phase) throws Exception {
    try (SolrCore core =
        cluster.getReplicaJetty(replica).getCoreContainer().getCore(replica.getCoreName())) {
      core.withSearcher(
          searcher -> {
            for (var leaf : searcher.getIndexReader().leaves()) {
              SegmentReader reader = (SegmentReader) FilterLeafReader.unwrap(leaf.reader());
              var info = reader.getSegmentInfo().info;
              if (log.isInfoEnabled())
                log.info(
                    "PENDING_MERGE {} searcher id={} minVersion={} live={}",
                    phase,
                    HexFormat.of().formatHex(info.getId()),
                    info.getMinVersion(),
                    reader.numDocs());
            }
            return null;
          });
      var factory = core.getDirectoryFactory();
      var directory =
          factory.get(
              core.getIndexDir(),
              DirectoryFactory.DirContext.DEFAULT,
              core.getSolrConfig().indexConfig.lockType);
      try {
        for (var segment : SegmentInfos.readLatestCommit(directory)) {
          if (log.isInfoEnabled())
            log.info(
                "PENDING_MERGE {} commit id={} minVersion={} live={}",
                phase,
                HexFormat.of().formatHex(segment.info.getId()),
                segment.info.getMinVersion(),
                segment.info.maxDoc() - segment.getDelCount());
        }
      } finally {
        factory.release(directory);
      }
    }
  }

  private NamedList<Object> request(Replica replica, String... extra) throws Exception {
    ModifiableSolrParams params = new ModifiableSolrParams();
    params.set(CoreAdminParams.ACTION, CoreAdminParams.CoreAdminAction.UPGRADEINDEX.toString());
    params.set(CoreAdminParams.CORE, replica.getCoreName());
    params.set("collectionUpgrade", true);
    params.set("acknowledgeCopyFieldRisk", true);
    for (int i = 0; i < extra.length; i += 2) params.set(extra[i], extra[i + 1]);
    return cluster
        .getReplicaJetty(replica)
        .getSolrClient()
        .request(
            new GenericSolrRequest(
                SolrRequest.METHOD.GET, "/admin/cores", SolrRequest.SolrRequestType.ADMIN, params));
  }

  /** Pauses a selected mixed-version merge after the writer registered it. */
  public static class HeldMergeScheduler extends MergeScheduler {
    @Override
    public void merge(MergeSource source, MergeTrigger trigger) {
      MergePolicy.OneMerge merge;
      while ((merge = source.getNextMerge()) != null) {
        MergePolicy.OneMerge task = merge;
        boolean old =
            task.segments.stream()
                .anyMatch(
                    s ->
                        s.info.getMinVersion() == null
                            || s.info.getMinVersion().major < Version.LATEST.major);
        boolean current =
            task.segments.stream()
                .anyMatch(
                    s ->
                        s.info.getMinVersion() != null
                            && s.info.getMinVersion().major == Version.LATEST.major);
        boolean hold =
            this == selectedScheduler
                && (expectHistoricalMerge
                    ? old && current
                    : !old && current && task.segments.size() >= 2)
                && armed.compareAndSet(true, false);
        mergeExecutor.execute(
            () -> {
              if (hold) {
                int[] live = new int[2];
                for (var segment : task.segments) {
                  boolean isOld =
                      segment.info.getMinVersion() == null
                          || segment.info.getMinVersion().major < Version.LATEST.major;
                  live[isOld ? 0 : 1] += segment.info.maxDoc() - segment.getDelCount();
                }
                selectedLiveCounts.set(live);
                selectedDescription.set(
                    task.segments.stream()
                        .map(
                            s ->
                                HexFormat.of().formatHex(s.info.getId())
                                    + ":"
                                    + s.info.getMinVersion()
                                    + ":live="
                                    + (s.info.maxDoc() - s.getDelCount()))
                        .toList()
                        .toString());
                selected.countDown();
              }
              try {
                if (hold && !release.await(300, TimeUnit.SECONDS)) {
                  failure.compareAndSet(
                      null, new IOException("Timed out waiting for merge release"));
                }
              } catch (InterruptedException e) {
                failure.compareAndSet(null, e);
                Thread.currentThread().interrupt();
              }
              try {
                source.merge(task);
              } catch (Throwable t) {
                failure.compareAndSet(null, t);
              } finally {
                if (hold) finished.countDown();
              }
            });
      }
    }
  }
}
