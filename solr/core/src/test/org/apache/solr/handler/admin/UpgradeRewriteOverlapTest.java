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

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.lucene.index.FilterLeafReader;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.index.SegmentInfo;
import org.apache.lucene.index.SegmentReader;
import org.apache.lucene.util.Version;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.GenericSolrRequest;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.params.CoreAdminParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.apache.solr.core.SolrCore;
import org.apache.solr.handler.admin.api.UpgradeCoreIndex;
import org.apache.solr.search.SolrIndexSearcher;
import org.apache.solr.util.RefCounted;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Bounded paused and unpaused observations of a non-empty core rewrite batch. */
public class UpgradeRewriteOverlapTest extends SolrCloudTestCase {
  private static final Logger log = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());
  private static VarHandle minVersion;

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2).addConfig("conf", configset("cloud-minimal-inplace-updates")).configure();
    minVersion =
        MethodHandles.privateLookupIn(SegmentInfo.class, MethodHandles.lookup())
            .findVarHandle(SegmentInfo.class, "minVersion", Version.class);
  }

  @After
  public void restoreFactory() {
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY = UpgradeCoreIndex::new;
  }

  private enum Verdict {
    OVERLAP,
    NOT_PROVEN,
    UNKNOWN
  }

  /** All timestamps are from the same JVM monotonic clock. */
  private record Observation(
      long generation,
      long batchStart,
      long batchEnd,
      long writeStart,
      long writeEnd,
      boolean batchStarted,
      boolean batchFinished,
      boolean nonEmpty,
      boolean writeAcknowledged,
      boolean operationSucceeded,
      boolean lostEvent) {
    Verdict classify(long expectedGeneration) {
      if (generation != expectedGeneration
          || !batchStarted
          || !batchFinished
          || !nonEmpty
          || !writeAcknowledged
          || !operationSucceeded
          || lostEvent
          || batchEnd - batchStart <= 0
          || writeEnd - writeStart <= 0) {
        return Verdict.UNKNOWN;
      }
      return writeStart - batchStart > 0 && batchEnd - writeEnd > 0
          ? Verdict.OVERLAP
          : Verdict.NOT_PROVEN;
    }
  }

  @Test
  public void testWitnessRejectsIncompleteOrOutsideIntervals() {
    var complete = new Observation(7, 10, 50, 20, 30, true, true, true, true, true, false);
    assertEquals(Verdict.OVERLAP, complete.classify(7));
    assertEquals(Verdict.UNKNOWN, complete.classify(8));
    assertEquals(
        Verdict.NOT_PROVEN,
        new Observation(7, 10, 50, 51, 60, true, true, true, true, true, false).classify(7));
    assertEquals(
        Verdict.NOT_PROVEN,
        new Observation(7, 10, 50, 5, 20, true, true, true, true, true, false).classify(7));
    assertEquals(
        Verdict.NOT_PROVEN,
        new Observation(7, 10, 50, 10, 30, true, true, true, true, true, false).classify(7));
    assertEquals(
        Verdict.NOT_PROVEN,
        new Observation(7, 10, 50, 20, 50, true, true, true, true, true, false).classify(7));
    assertEquals(
        Verdict.UNKNOWN,
        new Observation(7, 10, 50, 20, 30, false, true, true, true, true, false).classify(7));
    assertEquals(
        Verdict.UNKNOWN,
        new Observation(7, 10, 50, 20, 30, true, false, true, true, true, false).classify(7));
    assertEquals(
        Verdict.UNKNOWN,
        new Observation(7, 10, 50, 20, 30, true, true, false, true, true, false).classify(7));
    assertEquals(
        Verdict.UNKNOWN,
        new Observation(7, 10, 50, 20, 30, true, true, true, false, true, false).classify(7));
    assertEquals(
        Verdict.UNKNOWN,
        new Observation(7, 10, 50, 20, 30, true, true, true, true, false, false).classify(7));
    assertEquals(
        Verdict.UNKNOWN,
        new Observation(7, 10, 50, 20, 30, true, true, true, true, true, true).classify(7));
    assertEquals(
        Verdict.UNKNOWN,
        new Observation(7, 50, 10, 20, 30, true, true, true, true, true, false).classify(7));
    assertEquals(
        Verdict.UNKNOWN,
        new Observation(7, 10, 50, 30, 20, true, true, true, true, true, false).classify(7));
  }

  @Test
  public void testAcknowledgedWriteWithinPausedNonEmptyBatch() throws Exception {
    runObservation("rewrite_overlap_paused", true);
  }

  @Test
  public void testUnpausedBatchObservation() throws Exception {
    runObservation("rewrite_overlap_unpaused", false);
  }

  private void runObservation(String collection, boolean pause) throws Exception {
    CollectionAdminRequest.createCollection(collection, "conf", 1, 2)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 2);
    cluster.getSolrClient().add(collection, sdoc("id", "old", "inplace_updatable_int", 1));
    cluster.getSolrClient().commit(collection);
    Replica leader = cluster.getZkStateReader().getLeaderRetry(collection, "shard1");
    var original = readLeader(leader, "old");
    assertNotNull(original);
    Object originalVersion = original.getFieldValue("_version_");
    assertNotNull("Original document version is required", originalVersion);
    try (SolrCore core =
        cluster.getReplicaJetty(leader).getCoreContainer().getCore(leader.getCoreName())) {
      RefCounted<SolrIndexSearcher> searcher = core.getSearcher();
      try {
        for (LeafReaderContext leaf : searcher.get().getTopReaderContext().leaves()) {
          SegmentReader reader = (SegmentReader) FilterLeafReader.unwrap(leaf.reader());
          minVersion.set(
              reader.getSegmentInfo().info, Version.fromBits(Version.LATEST.major - 1, 0, 0));
        }
      } finally {
        searcher.decref();
      }
    }

    long generation = 1;
    var entered = new CountDownLatch(1);
    var resume = new CountDownLatch(1);
    var first = new AtomicBoolean();
    var finished = new AtomicBoolean();
    long[] batch = new long[2];
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
        (container, tracker, req, rsp) ->
            new UpgradeCoreIndex(container, tracker, req, rsp) {
              @Override
              protected void duringReindexBatch(SolrCore core) {
                if (!first.compareAndSet(false, true)) return;
                batch[0] = System.nanoTime();
                entered.countDown();
                if (!pause) return;
                try {
                  if (!resume.await(30, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Timed out waiting for the writer");
                  }
                } catch (InterruptedException e) {
                  Thread.currentThread().interrupt();
                  throw new IllegalStateException(e);
                }
              }

              @Override
              protected void afterReindexBatch(SolrCore core) {
                if (first.get() && finished.compareAndSet(false, true)) {
                  batch[1] = System.nanoTime();
                }
              }
            };

    long outsideStart;
    long outsideEnd;
    try (var writer =
        new HttpJettySolrClient.Builder(cluster.getReplicaJetty(leader).getBaseUrl().toString())
            .withConnectionTimeout(5, TimeUnit.SECONDS)
            .withRequestTimeout(15, TimeUnit.SECONDS)
            .build()) {
      outsideStart = System.nanoTime();
      assertEquals(
          0, writer.add(collection, sdoc("id", "early", "inplace_updatable_int", 4)).getStatus());
      outsideEnd = System.nanoTime();
    }

    var executor =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("rewrite-overlap"));
    try {
      var upgrade =
          executor.submit(
              () -> {
                var params = new ModifiableSolrParams();
                params.set(CoreAdminParams.ACTION, "UPGRADEINDEX");
                params.set(CoreAdminParams.CORE, leader.getCoreName());
                try (var client =
                    new HttpJettySolrClient.Builder(
                            cluster.getReplicaJetty(leader).getBaseUrl().toString())
                        .withConnectionTimeout(5, TimeUnit.SECONDS)
                        .withRequestTimeout(45, TimeUnit.SECONDS)
                        .build()) {
                  return client.request(
                      new GenericSolrRequest(
                          SolrRequest.METHOD.GET,
                          "/admin/cores",
                          SolrRequest.SolrRequestType.ADMIN,
                          params));
                }
              });
      long writeStart;
      long writeEnd;
      try {
        assertTrue("No returned first re-add attempt", entered.await(30, TimeUnit.SECONDS));
        try (var writer =
            new HttpJettySolrClient.Builder(cluster.getReplicaJetty(leader).getBaseUrl().toString())
                .withConnectionTimeout(5, TimeUnit.SECONDS)
                .withRequestTimeout(15, TimeUnit.SECONDS)
                .build()) {
          writeStart = System.nanoTime();
          assertEquals(
              0, writer.add(collection, sdoc("id", "new", "inplace_updatable_int", 7)).getStatus());
          writeEnd = System.nanoTime();
        }
      } finally {
        resume.countDown();
      }
      var result = upgrade.get(60, TimeUnit.SECONDS);
      assertEquals("UPGRADE_SUCCESSFUL", result.get("upgradeStatus"));
      assertTrue("No completed non-empty batch", finished.get());
      // This verifies an eventual effect, not that the particular observed attempt applied.
      var rewritten = readLeader(leader, "old");
      assertNotNull("Original document must remain present", rewritten);
      assertNotNull("Rewritten document version is required", rewritten.getFieldValue("_version_"));
      assertNotEquals(
          "Expected an applied re-add", originalVersion, rewritten.getFieldValue("_version_"));
      assertEquals(1, ((Number) rewritten.getFieldValue("inplace_updatable_int")).intValue());
      var written = readLeader(leader, "new");
      assertNotNull("Acknowledged write must remain present", written);
      assertEquals(7, ((Number) written.getFieldValue("inplace_updatable_int")).intValue());
      var observation =
          new Observation(
              generation,
              batch[0],
              batch[1],
              writeStart,
              writeEnd,
              true,
              true,
              true,
              true,
              true,
              false);
      Verdict observed = observation.classify(generation);
      if (pause) {
        assertEquals(Verdict.OVERLAP, observed);
      } else {
        assertNotEquals(Verdict.UNKNOWN, observed);
        log.info(
            "Unpaused rewrite batch: verdict={}, durationNanos={}, writeStartOffsetNanos={},"
                + " writeEndOffsetNanos={}",
            observed,
            batch[1] - batch[0],
            writeStart - batch[0],
            writeEnd - batch[0]);
      }
      var outside =
          new Observation(
              generation,
              batch[0],
              batch[1],
              outsideStart,
              outsideEnd,
              true,
              true,
              true,
              true,
              true,
              false);
      assertEquals(
          "A write before the batch does not prove overlap",
          Verdict.NOT_PROVEN,
          outside.classify(generation));
      cluster.getSolrClient().commit(collection);
      assertEquals(
          1,
          cluster
              .getSolrClient()
              .query(collection, params("q", "id:new"))
              .getResults()
              .getNumFound());
    } finally {
      resume.countDown();
      executor.shutdownNow();
      assertTrue("Upgrade client did not stop", executor.awaitTermination(60, TimeUnit.SECONDS));
      restoreFactory();
    }
  }

  private SolrDocument readLeader(Replica leader, String id) throws Exception {
    try (var client =
        new HttpJettySolrClient.Builder(cluster.getReplicaJetty(leader).getBaseUrl().toString())
            .withDefaultCollection(leader.getCoreName())
            .withConnectionTimeout(5, TimeUnit.SECONDS)
            .withRequestTimeout(15, TimeUnit.SECONDS)
            .build()) {
      return client.getById(id);
    }
  }
}
