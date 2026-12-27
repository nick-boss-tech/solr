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
import java.util.HexFormat;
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
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.CoreAdminRequest;
import org.apache.solr.client.solrj.request.GenericSolrRequest;
import org.apache.solr.cloud.MiniSolrCloudCluster;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.params.CoreAdminParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.apache.solr.core.DirectoryFactory;
import org.apache.solr.core.SolrCore;
import org.apache.solr.handler.admin.api.UpgradeCoreIndex;
import org.apache.solr.util.RefCounted;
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
  private static Path backup;
  private static ExecutorService mergeExecutor;
  private static volatile CountDownLatch selected;
  private static volatile CountDownLatch release;
  private static volatile CountDownLatch finished;
  private static final AtomicBoolean armed = new AtomicBoolean();
  private static final AtomicReference<Throwable> failure = new AtomicReference<>();
  private static final AtomicReference<String> selectedDescription = new AtomicReference<>();
  private static volatile boolean expectHistoricalMerge;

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
    configureCluster(1)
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
    if (finished != null && selected != null && selected.getCount() == 0) {
      assertTrue("Merge did not terminate", finished.await(WAIT_SECONDS, TimeUnit.SECONDS));
    }
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY = UpgradeCoreIndex::new;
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
          if (log.isInfoEnabled()) log.info("PENDING_MERGE selected={}", selectedDescription.get());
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
            (expectHistoricalMerge ? old && current : !old && current && task.segments.size() >= 2)
                && armed.compareAndSet(true, false);
        mergeExecutor.execute(
            () -> {
              if (hold) {
                selectedDescription.set(
                    task.segments.stream()
                        .map(
                            s ->
                                HexFormat.of().formatHex(s.info.getId())
                                    + ":"
                                    + s.info.getMinVersion())
                        .toList()
                        .toString());
                selected.countDown();
              }
              try {
                if (hold && !release.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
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
