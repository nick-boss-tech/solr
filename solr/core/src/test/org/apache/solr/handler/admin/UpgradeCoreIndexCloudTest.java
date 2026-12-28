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

import static org.apache.solr.handler.admin.UpgradeStatusReader.assertStableShardResults;
import static org.apache.solr.handler.admin.UpgradeStatusReader.readStatus;
import static org.apache.solr.handler.admin.UpgradeStatusReader.resultMap;
import static org.hamcrest.CoreMatchers.containsString;

import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntPredicate;
import org.apache.lucene.index.FilterLeafReader;
import org.apache.lucene.index.IndexFileNames;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.index.MergePolicy;
import org.apache.lucene.index.SegmentInfo;
import org.apache.lucene.index.SegmentInfos;
import org.apache.lucene.index.SegmentReader;
import org.apache.lucene.store.Directory;
import org.apache.lucene.store.IOContext;
import org.apache.lucene.util.BytesRef;
import org.apache.lucene.util.Version;
import org.apache.solr.client.api.model.GetClusterCommandStatusResponse.CommandStatus.RequestState;
import org.apache.solr.client.solrj.RemoteSolrException;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.request.ClusterApi;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.CollectionsApi;
import org.apache.solr.client.solrj.request.GenericSolrRequest;
import org.apache.solr.client.solrj.response.QueryResponse;
import org.apache.solr.client.solrj.response.RequestStatusState;
import org.apache.solr.cloud.MiniSolrCloudCluster;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.cloud.DocCollection;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.params.CoreAdminParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.core.DirectoryFactory;
import org.apache.solr.core.SolrCore;
import org.apache.solr.embedded.JettySolrRunner;
import org.apache.solr.handler.admin.UpgradeReplyProbe.Reply;
import org.apache.solr.handler.admin.api.UpgradeCoreIndex;
import org.apache.solr.handler.component.TrackingShardHandlerFactory;
import org.apache.solr.index.LatestVersionMergePolicy;
import org.apache.solr.request.SolrQueryRequestBase;
import org.apache.solr.search.SolrIndexSearcher;
import org.apache.solr.update.AddUpdateCommand;
import org.apache.solr.update.CommitUpdateCommand;
import org.apache.solr.update.UpdateLog;
import org.apache.solr.util.RefCounted;
import org.apache.solr.util.TimeOut;
import org.eclipse.jetty.client.StringRequestContent;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Tests the CoreAdmin UPGRADEINDEX action in SolrCloud, where re-adds go through the distributed
 * update path and the shard leader arbitrates versions.
 */
public class UpgradeCoreIndexCloudTest extends SolrCloudTestCase {
  private static final String CONFIG = "conf";
  private static final String CUSTOM_CHAIN_CONFIG = "custom_chain_conf";
  private static final String CUSTOM_CHAIN = "mark-reindexed";
  private static final String CHAIN_FIELD = "reindexed_by";
  private static final String SHARD = "shard1";
  private static final String INPLACE_FIELD = "inplace_updatable_int";
  private static final String UPDATED_DOC_ID = "0";
  private static final int NUM_DOCS = 10;
  private static final int INPLACE_INCREMENT = 100;
  private static final int REPLICATION_TIMEOUT_SECS = 30;
  private static final int OVERWRITTEN_VALUE = 999;
  private static final long MISPLACED_DOC_VERSION = 1234L;
  private static final UpgradeStatusReader STATUS =
      new UpgradeStatusReader(Duration.ofSeconds(120), Duration.ofSeconds(5));

  private static VarHandle segmentInfoMinVersionHandle;

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2)
        .withSolrXml(
            MiniSolrCloudCluster.DEFAULT_CLOUD_SOLR_XML.replace(
                "HttpShardHandlerFactory", TrackingShardHandlerFactory.class.getName()))
        .withJettyConfig(b -> b.withFilter(UpgradeReplyProbe.Ingress.class, "/*"))
        .addConfig(CONFIG, configset("cloud-minimal-inplace-updates"))
        .addConfig(CUSTOM_CHAIN_CONFIG, configsetWithCustomChain())
        .configure();
    segmentInfoMinVersionHandle =
        MethodHandles.privateLookupIn(SegmentInfo.class, MethodHandles.lookup())
            .findVarHandle(SegmentInfo.class, "minVersion", Version.class);
  }

  private static Path configsetWithCustomChain() throws Exception {
    String chain =
        String.format(
            Locale.ROOT,
            """
        <updateRequestProcessorChain name="%s">
          <processor class="solr.DistributedUpdateProcessorFactory"/>
          <processor class="solr.DefaultValueUpdateProcessorFactory">
            <str name="fieldName">%s</str>
            <str name="value">%s</str>
          </processor>
          <processor class="solr.RunUpdateProcessorFactory"/>
        </updateRequestProcessorChain>
        </config>""",
            CUSTOM_CHAIN,
            CHAIN_FIELD,
            CUSTOM_CHAIN);
    Path source = configset("cloud-minimal-inplace-updates");
    Path copy = createTempDir();
    Files.copy(source.resolve("schema.xml"), copy.resolve("schema.xml"));
    String config = Files.readString(source.resolve("solrconfig.xml"));
    Files.writeString(copy.resolve("solrconfig.xml"), config.replace("</config>", chain));
    return copy;
  }

  @After
  public void restoreUpgradeFactory() {
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY = UpgradeCoreIndex::new;
  }

  /**
   * Both replicas hold the same documents in one older segment, with no merges, so their segment
   * layouts are identical. The leader's run re-adds every document and forwards each one, which
   * replaces the follower's older copy by id. The follower's run must commit before it reads, to
   * see those forwarded re-adds; it then finds nothing left and reports 0 passes. Without that
   * commit it would read its stale view, re-send all the documents (which the leader drops as
   * stale), and report 1 pass.
   *
   * <p>0 passes holds only because the layouts match. In general a follower still needs passes for
   * documents that its own merges put into older-stamped segments; see {@link
   * #testFollowerReindexesSegmentsOldOnlyOnFollower}.
   */
  @Test
  public void testFollowerRunAfterLeaderSeesForwardedReAdds() throws Exception {
    final String collection = "leader_then_follower";
    createCollectionWithOldSegments(collection, 2, 0);

    NamedList<Object> rsp = upgradeIndex(leader(collection));
    assertEquals("UPGRADE_SUCCESSFUL", rsp.get("upgradeStatus"));
    assertEquals(1, rsp.get("numPasses"));

    NamedList<Object> followerRsp = upgradeIndex(follower(collection));
    assertEquals("UPGRADE_SUCCESSFUL", followerRsp.get("upgradeStatus"));
    assertEquals(0, followerRsp.get("numPasses"));

    cluster.getSolrClient().commit(collection);
    assertAllReplicasUpgraded(collection);
    assertVersionsMatchAcrossReplicas(collection);
  }

  /**
   * Only the follower holds older-stamped segments, while the leader's copies of the same documents
   * are current. This is the layout left when a follower's own merge combined an older segment with
   * documents written after the binary upgrade: the merged segment takes the oldest {@code
   * minVersion} of its inputs, but the leader still holds those documents in current-format
   * segments, so the leader's run skips them. The follower's run must re-add them itself; each
   * re-add goes to the leader, which checks the version, assigns a new one and forwards it back, so
   * all replicas end up with the same version for every document.
   */
  @Test
  public void testFollowerReindexesSegmentsOldOnlyOnFollower() throws Exception {
    final String collection = "old_only_on_follower";
    createCollectionWithDocs(collection, 2, 0);
    markSegmentsAsPreviousMajor(List.of(follower(collection)));

    NamedList<Object> rsp = upgradeIndex(follower(collection));
    assertEquals("UPGRADE_SUCCESSFUL", rsp.get("upgradeStatus"));
    assertEquals(1, rsp.get("numPasses"));

    cluster.getSolrClient().commit(collection);
    assertAllReplicasUpgraded(collection);
    assertVersionsMatchAcrossReplicas(collection);
  }

  @Test
  public void testInPlaceUpdateDuringFollowerPassIsRetried() throws Exception {
    final String collection = "follower_inplace_retry";
    createCollectionWithDocs(collection, 2, 0);
    markSegmentsAsPreviousMajor(List.of(follower(collection)));
    beforePass(pass -> pass == 1, () -> incrementInPlace(collection));

    NamedList<Object> rsp = upgradeIndex(follower(collection));
    assertEquals("UPGRADE_SUCCESSFUL", rsp.get("upgradeStatus"));
    assertEquals(2, rsp.get("numPasses"));

    cluster.getSolrClient().commit(collection);
    assertAllReplicasUpgraded(collection);
    assertInPlaceUpdatePreserved(collection);
  }

  @Test
  public void testConcurrentDeletesAndOverwriteWin() throws Exception {
    final String collection = "concurrent_writes";
    createCollectionWithOldSegments(collection, 2, 0);
    beforePass(
        pass -> pass == 1,
        () -> {
          cluster.getSolrClient().deleteByQuery(collection, "id:1");
          cluster.getSolrClient().deleteById(collection, "2");
          SolrInputDocument overwrite = new SolrInputDocument();
          overwrite.setField("id", "3");
          overwrite.setField(INPLACE_FIELD, OVERWRITTEN_VALUE);
          cluster.getSolrClient().add(collection, overwrite);
        });

    NamedList<Object> rsp = upgradeIndex(leader(collection));
    assertEquals("UPGRADE_SUCCESSFUL", rsp.get("upgradeStatus"));

    cluster.getSolrClient().commit(collection);
    for (Replica replica : replicas(collection)) {
      assertEquals(replica.getCoreName(), NUM_DOCS - 2, numDocs(replica));
      assertEquals(0, query(replica, "id:1").getResults().getNumFound());
      assertEquals(0, query(replica, "id:2").getResults().getNumFound());
      assertEquals(OVERWRITTEN_VALUE, inPlaceFieldValue(replica, "3"));
      assertEquals(Boolean.TRUE, upgradeIndex(replica, "checkOnly", "true").get("indexUpgraded"));
    }
  }

  @Test
  public void testDocumentInWrongShardIsRejected() throws Exception {
    final String collection = "wrong_shard";
    CollectionAdminRequest.createCollection(collection, CONFIG, 2, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 2, 2);
    DocCollection state = getCollectionState(collection);

    // Write a document straight into the core of the shard its id does not route to.
    final String id = "misplaced";
    String routedShard =
        state
            .getRouter()
            .getTargetSlice(id, null, null, new ModifiableSolrParams(), state)
            .getName();
    String otherShard = "shard1".equals(routedShard) ? "shard2" : "shard1";
    Replica wrongLeader = cluster.getZkStateReader().getLeaderRetry(collection, otherShard);
    try (SolrCore core =
        cluster
            .getReplicaJetty(wrongLeader)
            .getCoreContainer()
            .getCore(wrongLeader.getCoreName())) {
      SolrInputDocument doc = new SolrInputDocument();
      doc.setField("id", id);
      doc.setField("_version_", MISPLACED_DOC_VERSION);
      try (SolrQueryRequestBase req = new SolrQueryRequestBase(core, new ModifiableSolrParams())) {
        AddUpdateCommand cmd = new AddUpdateCommand(req);
        cmd.solrDoc = doc;
        cmd.setVersion(MISPLACED_DOC_VERSION);
        core.getUpdateHandler().addDoc(cmd);
        core.getUpdateHandler().commit(new CommitUpdateCommand(req, false));
      }
    }
    markSegmentsAsPreviousMajor(List.of(wrongLeader));

    SolrException e = expectThrows(SolrException.class, () -> upgradeIndex(wrongLeader));
    assertThat(e.getMessage(), containsString("does not match the collection's document routing"));
  }

  @Test
  public void testInPlaceUpdateDuringPassIsRetriedInNextPass() throws Exception {
    final String collection = "inplace_retry";
    createCollectionWithOldSegments(collection, 2, 0);
    beforePass(pass -> pass == 1, () -> incrementInPlace(collection));

    NamedList<Object> rsp = upgradeIndex(leader(collection));
    assertEquals("UPGRADE_SUCCESSFUL", rsp.get("upgradeStatus"));
    assertEquals(2, rsp.get("numPasses"));

    cluster.getSolrClient().commit(collection);
    assertAllReplicasUpgraded(collection);
    assertInPlaceUpdatePreserved(collection);
  }

  @Test
  public void testPassWithoutProgressFails() throws Exception {
    final String collection = "no_progress";
    createCollectionWithOldSegments(collection, 1, 0);
    beforePass(pass -> true, () -> incrementInPlace(collection));

    SolrException e = expectThrows(SolrException.class, () -> upgradeIndex(leader(collection)));
    assertThat(e.getMessage(), containsString("made no progress in pass 2"));
  }

  @Test
  public void testMaxPassesExceededFails() throws Exception {
    final String collection = "max_passes";
    createCollectionWithOldSegments(collection, 1, 0);
    beforePass(pass -> pass == 1, () -> incrementInPlace(collection));

    SolrException e =
        expectThrows(SolrException.class, () -> upgradeIndex(leader(collection), "maxPasses", "1"));
    assertThat(e.getMessage(), containsString("maxPasses=1"));
  }

  @Test
  public void testPullReplicaCannotReindexButCanBeChecked() throws Exception {
    final String collection = "pull_guard";
    createCollectionWithOldSegments(collection, 1, 1);
    Replica pull =
        getCollectionState(collection)
            .getSlice(SHARD)
            .getReplicas(EnumSet.of(Replica.Type.PULL))
            .get(0);

    SolrException e = expectThrows(SolrException.class, () -> upgradeIndex(pull));
    assertThat(e.getMessage(), containsString("is a PULL replica"));
    e =
        expectThrows(
            SolrException.class, () -> upgradeIndex(pull, "latestVersionMergePolicy", "enable"));
    assertThat(e.getMessage(), containsString("is a PULL replica"));

    NamedList<Object> rsp = upgradeIndex(pull, "checkOnly", "true");
    assertEquals("UPGRADE_NEEDED", rsp.get("upgradeStatus"));
  }

  @Test
  public void testCheckOnlyIncludesOldDurableSegmentsWithoutCommitting() throws Exception {
    Replica follower = prepareSoftCommittedFollower("soft_check");
    DurableState before = durableState(follower);
    assertTrue(before.oldSegments() > 0);
    assertEquals(0, visibleOldSegments(follower));

    NamedList<Object> response = upgradeIndex(follower, "checkOnly", "true");
    assertEquals("UPGRADE_NEEDED", response.get("upgradeStatus"));
    assertEquals(Boolean.FALSE, response.get("indexUpgraded"));
    assertTrue(((Number) response.get("numSegmentsEligibleForUpgrade")).intValue() > 0);
    assertEquals(before, durableState(follower));
  }

  @Test
  public void testUpgradeDoesNotReturnEarlyForOldDurableSegments() throws Exception {
    Replica follower = prepareSoftCommittedFollower("soft_upgrade");
    DurableState before = durableState(follower);
    assertTrue(before.oldSegments() > 0);
    assertEquals(0, visibleOldSegments(follower));

    NamedList<Object> response = upgradeIndex(follower);
    assertEquals("UPGRADE_SUCCESSFUL", response.get("upgradeStatus"));
    assertEquals(0, response.get("numPasses"));
    assertEquals(0, durableState(follower).oldSegments());
    assertEquals(0, visibleOldSegments(follower));
    assertEquals(Boolean.TRUE, upgradeIndex(follower, "checkOnly", "true").get("indexUpgraded"));
  }

  @Test
  public void testRequestedUpdateChainRunsOnBothCopies() throws Exception {
    String collection = "custom_chain";
    createCollectionWithDocs(collection, CUSTOM_CHAIN_CONFIG, 2, 0);
    markSegmentsAsPreviousMajor(collection);
    assertEquals(
        "UPGRADE_SUCCESSFUL",
        upgradeIndex(leader(collection), "update.chain", CUSTOM_CHAIN).get("upgradeStatus"));
    cluster.getSolrClient().commit(collection);
    for (Replica replica : replicas(collection)) {
      assertEquals(
          replica.getCoreName(),
          NUM_DOCS,
          query(replica, CHAIN_FIELD + ":" + CUSTOM_CHAIN).getResults().getNumFound());
    }
  }

  @Test
  public void testReadOnlyCollectionIsRejected() throws Exception {
    final String collection = "read_only";
    createCollectionWithDocs(collection, 1, 0);
    // Setting readOnly reloads the cores, so mark the segments afterwards.
    CollectionAdminRequest.modifyCollection(collection, Map.of("readOnly", true))
        .process(cluster.getSolrClient());
    waitForState("collection did not become read-only", collection, DocCollection::isReadOnly);
    markSegmentsAsPreviousMajor(collection);

    SolrException e = expectThrows(SolrException.class, () -> upgradeIndex(leader(collection)));
    assertThat(e.getMessage(), containsString("read-only"));
  }

  @Test
  public void testCollectionUpgradePreservesConcurrentWrites() throws Exception {
    final String collection = "collection_concurrent_writes";
    createCollectionWithOldSegments(collection, 2, 0);
    Map<String, MergePolicy> originalPolicies = new HashMap<>();
    for (Replica replica : replicas(collection)) {
      MergePolicy policy = mergePolicy(replica);
      assertFalse(replica.getCoreName(), policy instanceof LatestVersionMergePolicy);
      originalPolicies.put(replica.getCoreName(), policy);
    }
    AtomicBoolean updated = new AtomicBoolean();
    beforePass(
        pass -> pass == 1 && updated.compareAndSet(false, true),
        () -> {
          cluster.getSolrClient().deleteById(collection, "2");
          SolrInputDocument overwrite = new SolrInputDocument();
          overwrite.setField("id", "3");
          overwrite.setField(INPLACE_FIELD, OVERWRITTEN_VALUE);
          cluster.getSolrClient().add(collection, overwrite);
        });

    String requestId = "collection_upgrade_concurrent";
    submitCollectionUpgrade(collection, requestId);
    assertV1Outcome(requestId, RequestState.COMPLETED);
    assertTrue("the concurrent updates must run during a pass", updated.get());
    cluster.getSolrClient().commit(collection);
    for (Replica replica : replicas(collection)) {
      assertSame(
          replica.getCoreName(), originalPolicies.get(replica.getCoreName()), mergePolicy(replica));
      assertEquals(NUM_DOCS - 1, numDocs(replica));
      assertEquals(0, query(replica, "id:2").getResults().getNumFound());
      assertEquals(OVERWRITTEN_VALUE, inPlaceFieldValue(replica, "3"));
      assertEquals(Boolean.TRUE, upgradeIndex(replica, "checkOnly", "true").get("indexUpgraded"));
    }
  }

  /** A separate synthetic control: the historical fixture's count field has no DocValues. */
  @Test
  public void testCollectionUpgradePreservesWitnessedInPlaceUpdate() throws Exception {
    String collection = "collection_witnessed_inplace";
    createCollectionWithOldSegments(collection, 2, 0);
    Replica leader = leader(collection);
    AtomicBoolean updated = new AtomicBoolean();
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
        (container, tracker, req, rsp) ->
            new UpgradeCoreIndex(container, tracker, req, rsp) {
              @Override
              protected void beforeReindexPass(SolrCore core, int pass) {
                if (!core.getName().equals(leader.getCoreName())
                    || !updated.compareAndSet(false, true)) return;
                try {
                  long before =
                      ((Number)
                              cluster
                                  .getSolrClient()
                                  .getById(collection, UPDATED_DOC_ID)
                                  .getFieldValue("_version_"))
                          .longValue();
                  incrementInPlace(collection);
                  for (Replica replica : replicas(collection)) {
                    try (SolrCore copy =
                        cluster
                            .getReplicaJetty(replica)
                            .getCoreContainer()
                            .getCore(replica.getCoreName())) {
                      var entry =
                          (List<?>)
                              copy.getUpdateHandler()
                                  .getUpdateLog()
                                  .lookup(new BytesRef(UPDATED_DOC_ID));
                      assertNotNull(replica.getCoreName(), entry);
                      assertEquals(
                          replica.getCoreName(),
                          UpdateLog.UPDATE_INPLACE,
                          (int) entry.get(UpdateLog.FLAGS_IDX) & UpdateLog.OPERATION_MASK);
                      assertEquals(
                          before, ((Number) entry.get(UpdateLog.PREV_VERSION_IDX)).longValue());
                    }
                  }
                } catch (Exception e) {
                  throw new IllegalStateException(e);
                }
              }
            };
    String id = "collection_upgrade_witnessed_inplace";
    submitCollectionUpgrade(collection, id);
    assertV1Outcome(id, RequestState.COMPLETED);
    assertTrue("the witnessed update must run during the leader's pass", updated.get());
    cluster.getSolrClient().commit(collection);
    assertInPlaceUpdatePreserved(collection);
    assertAllReplicasUpgraded(collection);
  }

  @Test
  public void testCollectionUpgradePreservesWritesBetweenBatches() throws Exception {
    final String collection = "collection_batch_writes";
    createCollectionWithOldSegments(collection, 2, 0);
    AtomicBoolean updated = new AtomicBoolean();
    AtomicInteger completedBatches = new AtomicInteger();
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
        (coreContainer, asyncTracker, req, rsp) ->
            new UpgradeCoreIndex(coreContainer, asyncTracker, req, rsp) {
              @Override
              protected int reindexBatchSize() {
                return 2;
              }

              @Override
              protected void afterReindexBatch(SolrCore core) {
                completedBatches.incrementAndGet();
                if (!updated.compareAndSet(false, true)) return;
                try {
                  cluster.getSolrClient().deleteById(collection, "2");
                  for (int i = 0; i < NUM_DOCS; i++) {
                    if (i == 2) continue;
                    SolrInputDocument doc = new SolrInputDocument();
                    doc.setField("id", Integer.toString(i));
                    doc.setField(INPLACE_FIELD, OVERWRITTEN_VALUE + i);
                    cluster.getSolrClient().add(collection, doc);
                  }
                } catch (Exception e) {
                  throw new RuntimeException(e);
                }
              }
            };

    String requestId = "collection_upgrade_batch_writes";
    submitCollectionUpgrade(collection, requestId);
    assertV1Outcome(requestId, RequestState.COMPLETED);
    assertTrue("writes must occur between batches", updated.get());
    assertTrue("more than one batch must finish", completedBatches.get() > 1);
    cluster.getSolrClient().commit(collection);
    for (Replica replica : replicas(collection)) {
      assertEquals(NUM_DOCS - 1, numDocs(replica));
      assertEquals(0, query(replica, "id:2").getResults().getNumFound());
      for (int i = 0; i < NUM_DOCS; i++) {
        if (i != 2) {
          assertEquals(OVERWRITTEN_VALUE + i, inPlaceFieldValue(replica, Integer.toString(i)));
        }
      }
      assertEquals(Boolean.TRUE, upgradeIndex(replica, "checkOnly", "true").get("indexUpgraded"));
    }
  }

  @Test
  public void testCollectionUpgradeFailsAfterBatchFailure() throws Exception {
    final String collection = "collection_batch_failure";
    createCollectionWithOldSegments(collection, 2, 0);
    AtomicInteger completedBatches = new AtomicInteger();
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
        (coreContainer, asyncTracker, req, rsp) ->
            new UpgradeCoreIndex(coreContainer, asyncTracker, req, rsp) {
              @Override
              protected int reindexBatchSize() {
                return 2;
              }

              @Override
              protected void afterReindexBatch(SolrCore core) {
                completedBatches.incrementAndGet();
                throw new IllegalStateException("injected batch failure");
              }
            };

    String requestId = "collection_upgrade_batch_failure";
    submitCollectionUpgrade(collection, requestId);
    // Verify that both V2 readers preserve the partial result of a V1 submission.
    try (var observer = UpgradeReplyProbe.newObserver(cluster.getJettySolrRunner(1))) {
      var result = STATUS.await(observer, requestId, RequestState.FAILED);
      var shard = result.onlyShard(SHARD);
      assertEquals("UPGRADE", shard.get("phase"));
      assertEquals("PENDING", shard.get("validation"));
      assertEquals("DEFERRED", shard.get("cleanup"));
      var children = resultMap(shard.get("children"));
      var first = leader(collection);
      var attempted = resultMap(children.get(first.getCoreName()));
      assertEquals(first.getNodeName(), attempted.get("node"));
      assertEquals("UNKNOWN", attempted.get("state"));
      assertTrue(attempted.get("id") instanceof String id && id.startsWith(requestId));
      var pending = resultMap(children.get(follower(collection).getCoreName()));
      assertEquals("PENDING", pending.get("state"));
      assertNull(pending.get("id"));
    }
    assertEquals(
        RequestStatusState.FAILED,
        CollectionAdminRequest.requestStatus(requestId)
            .process(cluster.getSolrClient())
            .getRequestStatus());
    assertEquals(RequestState.FAILED, collectionStatus(requestId));
    assertEquals(1, completedBatches.get());
    for (Replica replica : replicas(collection)) {
      assertTrue(replica.getCoreName(), mergePolicy(replica) instanceof LatestVersionMergePolicy);
    }
  }

  @Test
  public void testV2CleanupFailureRetainsValidation() throws Exception {
    String collection = "upgrade_v2_cleanup_failure";
    createCollectionWithOldSegments(collection, 2, 0);
    Replica first = leader(collection);
    Replica other = follower(collection);
    MergePolicy original = mergePolicy(other);
    var failures = new AtomicInteger();
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
        (container, tracker, req, rsp) ->
            new UpgradeCoreIndex(container, tracker, req, rsp) {
              @Override
              public PolicyChange setLatestVersionMergePolicy(
                  String coreName, boolean enable, String owner) throws IOException {
                if (!enable && first.getCoreName().equals(coreName)) {
                  failures.incrementAndGet();
                  throw new IOException("injected policy restore failure");
                }
                return super.setLatestVersionMergePolicy(coreName, enable, owner);
              }
            };
    var id = UUID.randomUUID().toString();
    try (var probe = new UpgradeReplyProbe(cluster, collection, id)) {
      probe.submit(Reply.DELIVER);
      try (var observer = probe.newObserver()) {
        var result = STATUS.await(observer, id, RequestState.FAILED);
        probe.assertTraffic(1, result.reads(), 0);
        var writers = List.of(first.getCoreName(), other.getCoreName());
        var shard = result.onlyShard(SHARD);
        assertEquals("CLEANUP", shard.get("phase"));
        assertEquals("FAILED", shard.get("cleanup"));
        assertValidatedWriters(
            collection, shard, probe.assertDispatches(writers), first.getCoreName());
      }
    } finally {
      restoreUpgradeFactory();
    }
    assertEquals(1, failures.get());
    assertTrue(mergePolicy(first) instanceof LatestVersionMergePolicy);
    assertSame(original, mergePolicy(other));
    assertAllReplicasUpgraded(collection);
    CollectionAdminRequest.deleteCollection(collection).process(cluster.getSolrClient());
  }

  @Test
  public void testFailedCollectionUpgradeRetainsMergePolicies() throws Exception {
    final String collection = "collection_failed_upgrade";
    createCollectionWithOldSegments(collection, 2, 0);
    for (Replica replica : replicas(collection)) {
      assertFalse(replica.getCoreName(), mergePolicy(replica) instanceof LatestVersionMergePolicy);
    }
    AtomicBoolean reachedPass = new AtomicBoolean();
    beforePass(
        pass -> reachedPass.compareAndSet(false, true),
        () -> {
          throw new IllegalStateException("injected core upgrade failure");
        });

    String requestId = "collection_upgrade_failure";
    submitCollectionUpgrade(collection, requestId);
    assertV1Outcome(requestId, RequestState.FAILED);
    assertTrue("the failure must occur during a core pass", reachedPass.get());
    for (Replica replica : replicas(collection)) {
      assertTrue(replica.getCoreName(), mergePolicy(replica) instanceof LatestVersionMergePolicy);
    }
  }

  @Test
  public void testWritableUpgradeWithSolrJTraffic() throws Exception {
    runWritableUpgradeWithSolrJTraffic(false);
  }

  @Test
  public void testWritableV2UpgradeWithSolrJTraffic() throws Exception {
    runWritableUpgradeWithSolrJTraffic(true);
  }

  private void runWritableUpgradeWithSolrJTraffic(boolean v2) throws Exception {
    final String collection = v2 ? "upgrade_v2_traffic" : "upgrade_solrj_traffic";
    final String requestId = v2 ? "upgrade_v2_with_traffic" : "upgrade_with_traffic";
    final int size = 512;
    final int increments = 24;
    var client = cluster.getSolrClient();
    createCollectionWithDocs(collection, 2, 0);
    List<SolrInputDocument> extra = new ArrayList<>();
    for (int i = NUM_DOCS; i < size; i++) {
      extra.add(sdoc("id", Integer.toString(i), INPLACE_FIELD, i));
    }
    client.add(collection, extra);
    client.commit(collection);
    markSegmentsAsPreviousMajor(collection);
    var targets = replicas(collection);
    assertEquals(2, targets.size());
    Map<String, MergePolicy> policies = new HashMap<>();
    for (Replica target : targets) {
      assertEquals(size, numDocs(target));
      policies.put(target.getCoreName(), mergePolicy(target));
    }

    // Pause after the first batch until the test thread has sent traffic. Let later batches
    // proceed concurrently and hold the fourth boundary until the workload has finished.
    var started = new CountDownLatch(1);
    var firstWrite = new CountDownLatch(1);
    var finished = new CountDownLatch(1);
    var batches = new AtomicInteger();
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
        (coreContainer, asyncTracker, req, rsp) ->
            new UpgradeCoreIndex(coreContainer, asyncTracker, req, rsp) {
              @Override
              protected void afterReindexBatch(SolrCore core) {
                int batch = batches.incrementAndGet();
                if (batch != 1 && batch != 4) return;
                started.countDown();
                try {
                  if (!(batch == 1 ? firstWrite : finished).await(60, TimeUnit.SECONDS)) {
                    throw new IllegalStateException(
                        "Timed out waiting for traffic at batch " + batch);
                  }
                } catch (InterruptedException e) {
                  Thread.currentThread().interrupt();
                  throw new IllegalStateException(e);
                }
              }
            };

    if (v2) {
      assertEquals(RequestState.NOT_FOUND, collectionStatus(requestId));
      submitV2Upgrade(collection, requestId);
    } else {
      submitCollectionUpgrade(collection, requestId);
    }
    try {
      assertTrue("No completed upgrade batch", started.await(60, TimeUnit.SECONDS));
      if (v2) {
        // The first batch is blocked until the first write. Reusing the live ID must fail.
        var duplicate =
            expectThrows(RemoteSolrException.class, () -> submitV2Upgrade(collection, requestId));
        assertEquals(400, duplicate.code());
        assertThat(duplicate.getMessage(), containsString("same requestid"));
      }
      assertEquals(0, client.add(collection, sdoc("id", "counter", INPLACE_FIELD, 0)).getStatus());
      assertEquals(0, client.deleteById(collection, Integer.toString(size - 1)).getStatus());
      assertEquals(
          0,
          client
              .add(
                  collection,
                  sdoc("id", Integer.toString(size - 2), INPLACE_FIELD, OVERWRITTEN_VALUE))
              .getStatus());
      for (int i = 0; i < increments; i++) {
        var update = sdoc("id", "counter", INPLACE_FIELD, Map.of("inc", 1));
        assertEquals(0, client.add(collection, update).getStatus());
        var read = client.query(collection, new ModifiableSolrParams().set("q", "id:1"));
        assertEquals(0, read.getStatus());
        assertEquals(1, read.getResults().getNumFound());
        firstWrite.countDown();
      }
    } finally {
      firstWrite.countDown();
      finished.countDown();
      if (v2) {
        waitForUpgrade(requestId, RequestState.COMPLETED);
      } else {
        assertV1Outcome(requestId, RequestState.COMPLETED);
      }
    }
    if (v2) {
      assertEquals(RequestState.COMPLETED, collectionStatus(requestId));
    }
    assertTrue("Expected multiple default-size batches", batches.get() >= 4);
    client.commit(collection);
    Map<String, Long> versions = new HashMap<>();
    for (Replica target : targets) {
      assertSame(policies.get(target.getCoreName()), mergePolicy(target));
      assertEquals(Boolean.TRUE, upgradeIndex(target, "checkOnly", "true").get("indexUpgraded"));
      var results = query(target, "*:*", size).getResults();
      assertEquals(size, results.getNumFound());
      Map<String, Long> actual = new HashMap<>();
      for (SolrDocument doc : results) {
        String id = doc.getFieldValue("id").toString();
        int expected;
        if ("counter".equals(id)) {
          expected = increments;
        } else {
          int n = Integer.parseInt(id);
          assertTrue(id, n >= 0 && n < size - 1);
          expected = n == size - 2 ? OVERWRITTEN_VALUE : n;
        }
        assertEquals(id, expected, ((Number) doc.getFieldValue(INPLACE_FIELD)).intValue());
        assertNull(id, actual.put(id, ((Number) doc.getFieldValue("_version_")).longValue()));
      }
      assertEquals(size, actual.size());
      if (versions.isEmpty()) versions.putAll(actual);
      assertEquals(target.getCoreName(), versions, actual);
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
  public void testV2RejectsInvalidRequestsBeforeQueueing() throws Exception {
    String collection = "upgrade_v2_validation";
    createCollectionWithDocs(collection, 1, 0);
    String alias = collection + "_alias";
    CollectionAdminRequest.createAlias(alias, collection).process(cluster.getSolrClient());
    String id = "upgrade_invalid";
    var req = new CollectionsApi.UpgradeCollectionIndex(collection);
    req.setAsync(id);
    req.setReplicaConvergenceTimeoutSecs(0);
    var invalid =
        expectThrows(RemoteSolrException.class, () -> req.process(cluster.getSolrClient()));
    assertEquals(400, invalid.code());
    assertThat(invalid.getMessage(), containsString("replicaConvergenceTimeoutSecs"));
    assertEquals(
        404, expectThrows(RemoteSolrException.class, () -> submitV2Upgrade(alias, id)).code());
    assertEquals(RequestState.NOT_FOUND, collectionStatus(id));
    for (String body :
        List.of(
            "{}",
            "{\"async\":\"\"}",
            "{\"async\":\"  \"}",
            "{\"async\":\"upgrade_invalid\",\"replicaConvergenceTimeoutSecs\":-1}")) {
      assertEquals(400, postUpgrade(collection, body));
    }
    assertEquals(404, postUpgrade(alias, "{\"async\":\"upgrade_invalid\"}"));
    assertEquals(RequestState.NOT_FOUND, collectionStatus(id));
  }

  private int postUpgrade(String collection, String body) throws Exception {
    var node = cluster.getJettySolrRunner(0);
    return node.getSolrClient()
        .getHttpClient()
        .POST(node.getBaseURLV2() + "/collections/" + collection + "/upgrade-index")
        .body(new StringRequestContent("application/json", body))
        .timeout(15, TimeUnit.SECONDS)
        .send()
        .getStatus();
  }

  @Test
  public void testExplicitCommandDeletionDoesNotUndoUpgrade() throws Exception {
    String name = "upgrade_delete_history";
    createCollectionWithOldSegments(name, 2, 0);
    String id = UUID.randomUUID().toString();
    try (var probe = new UpgradeReplyProbe(cluster, name, id)) {
      probe.submit(Reply.DELIVER);
      try (var observer = probe.newObserver()) {
        var result = STATUS.await(observer, id, RequestState.COMPLETED);
        probe.assertTraffic(1, result.reads(), 0);
        probe.assertDispatches(List.of(leader(name).getCoreName(), follower(name).getCoreName()));
        var deleted = new ClusterApi.DeleteClusterCommandStatus(id).process(observer);
        assertEquals("successfully removed stored response for [" + id + "]", deleted.status);
        assertEquals(RequestState.NOT_FOUND, readStatus(observer, id));
        probe.assertTraffic(1, result.reads() + 1, 1);
      }
    }
    assertAllReplicasUpgraded(name);
  }

  @Test
  public void testV2ReportsFailedUpgrade() throws Exception {
    String collection = "upgrade_v2_read_only";
    createCollectionWithDocs(collection, 1, 0);
    CollectionAdminRequest.modifyCollection(collection, Map.of("readOnly", true))
        .process(cluster.getSolrClient());
    waitForState("collection did not become read-only", collection, DocCollection::isReadOnly);
    String id = "upgrade_read_only";
    submitV2Upgrade(collection, id);
    waitForUpgrade(id, RequestState.FAILED);
  }

  @Test
  public void testV2UpgradeReplyLoss() throws Exception {
    observeUpgrade("reply_control", Reply.DELIVER, false);
    observeUpgrade("reply_lost", Reply.DROP, false);
    // Negative control: a rejected extra POST must still be visible at ingress.
    observeUpgrade("reply_conflict", Reply.DELIVER, true);
  }

  @Test
  public void testClientTimeoutDoesNotCancelUpgrade() throws Exception {
    observeUpgrade("reply_timeout", Reply.TIMEOUT, false);
  }

  private void observeUpgrade(String collection, Reply reply, boolean conflict) throws Exception {
    createCollectionWithOldSegments(collection, 2, 0);
    String id = UUID.randomUUID().toString();
    List<String> writers =
        List.of(leader(collection).getCoreName(), follower(collection).getCoreName());
    Map<String, MergePolicy> original = new HashMap<>();
    for (Replica target : replicas(collection)) {
      original.put(target.getCoreName(), mergePolicy(target));
    }
    var started = new CountDownLatch(1);
    var resume = new CountDownLatch(1);
    beforePass(
        pass -> true,
        () -> {
          started.countDown();
          if (!resume.await(60, TimeUnit.SECONDS))
            throw new IllegalStateException("Writer never ran");
        });

    try (var probe = new UpgradeReplyProbe(cluster, collection, id)) {
      probe.submit(reply);
      try (var observer = probe.newObserver()) {
        try {
          assertTrue("No upgrade pass for " + id, started.await(60, TimeUnit.SECONDS));
          assertEquals(RequestState.RUNNING, readStatus(observer, id));
          if (conflict) {
            var duplicate =
                expectThrows(RemoteSolrException.class, () -> probe.submit(Reply.CONFLICT));
            assertEquals(400, duplicate.code());
            assertThat(duplicate.getMessage(), containsString("same requestid"));
          }
          var update = sdoc("id", UPDATED_DOC_ID, INPLACE_FIELD, Map.of("inc", INPLACE_INCREMENT));
          assertEquals(0, cluster.getSolrClient().add(collection, update).getStatus());
          assertEquals(0, cluster.getSolrClient().deleteById(collection, "1").getStatus());
          assertEquals(
              0,
              cluster
                  .getSolrClient()
                  .add(collection, sdoc("id", "2", INPLACE_FIELD, OVERWRITTEN_VALUE))
                  .getStatus());
          assertEquals(
              0,
              cluster
                  .getSolrClient()
                  .add(collection, sdoc("id", "new", INPLACE_FIELD, 7))
                  .getStatus());
          assertEquals(RequestState.RUNNING, readStatus(observer, id));
        } finally {
          resume.countDown();
        }
        var result = STATUS.await(observer, id, RequestState.COMPLETED);
        int reads = 2 + result.reads();
        probe.assertTraffic(conflict ? 2 : 1, reads, 0);
        var shard = result.onlyShard(SHARD);
        assertEquals("COMPLETE", shard.get("phase"));
        assertEquals("COMPLETE", shard.get("cleanup"));
        assertValidatedWriters(collection, shard, probe.assertDispatches(writers), null);
      }
    } finally {
      resume.countDown();
      restoreUpgradeFactory();
    }
    cluster.getSolrClient().commit(collection);
    assertAllReplicasUpgraded(collection);
    assertInPlaceUpdatePreserved(collection);
    Map<String, Long> versions = new HashMap<>();
    for (Replica target : replicas(collection)) {
      assertSame(original.get(target.getCoreName()), mergePolicy(target));
      assertEquals(0, query(target, "id:1").getResults().getNumFound());
      assertEquals(OVERWRITTEN_VALUE, inPlaceFieldValue(target, "2"));
      assertEquals(7, inPlaceFieldValue(target, "new"));
      Map<String, Long> actual = new HashMap<>();
      for (SolrDocument doc : query(target, "*:*", NUM_DOCS).getResults()) {
        String key = doc.getFieldValue("id").toString();
        assertNull(key, actual.put(key, ((Number) doc.getFieldValue("_version_")).longValue()));
      }
      assertEquals(NUM_DOCS, actual.size());
      if (versions.isEmpty()) versions.putAll(actual);
      assertEquals(target.getCoreName(), versions, actual);
    }
    CollectionAdminRequest.deleteCollection(collection).process(cluster.getSolrClient());
  }

  @Test
  public void testV2UpgradeReplyBoundaries() throws Exception {
    String collection = "reply_boundaries";
    createCollectionWithDocs(collection, 1, 0);
    String missing = UUID.randomUUID().toString();
    try (var probe = new UpgradeReplyProbe(cluster, collection, missing);
        var observer = probe.newObserver()) {
      assertEquals(RequestState.NOT_FOUND, readStatus(observer, missing));
      probe.assertTraffic(0, 1, 0);
      probe.assertNoDispatch();
    }
    try (var probe = new UpgradeReplyProbe(cluster, collection, missing)) {
      probe.submit(Reply.BEFORE_DISPATCH);
      try (var observer = probe.newObserver()) {
        assertEquals(RequestState.NOT_FOUND, readStatus(observer, missing));
        probe.assertTraffic(1, 1, 0);
        probe.assertNoDispatch();
      }
    }

    CollectionAdminRequest.modifyCollection(collection, Map.of("readOnly", true))
        .process(cluster.getSolrClient());
    waitForState("collection did not become read-only", collection, DocCollection::isReadOnly);
    String failed = UUID.randomUUID().toString();
    try (var probe = new UpgradeReplyProbe(cluster, collection, failed)) {
      probe.submit(Reply.DROP);
      try (var observer = probe.newObserver()) {
        var result = STATUS.await(observer, failed, RequestState.FAILED);
        assertNull("Preflight failure must precede shard dispatch", result.shardResults());
        int reads = result.reads();
        probe.assertTraffic(1, reads, 0);
        probe.assertDispatches(List.of());
      }
    }
    CollectionAdminRequest.deleteCollection(collection).process(cluster.getSolrClient());
  }

  @Test
  public void testRetainedResultAndDeadlineGuards() {
    var first = Map.of("shard1", Map.of("validatedReplicas", List.of("core1")));
    var different = Map.of("shard1", Map.of("validatedReplicas", List.of("core2")));
    assertStableShardResults(RequestState.COMPLETED, first, first);
    expectThrows(
        AssertionError.class,
        () -> assertStableShardResults(RequestState.COMPLETED, first, different));
    expectThrows(
        AssertionError.class, () -> assertStableShardResults(RequestState.COMPLETED, first, null));
    expectThrows(
        AssertionError.class, () -> assertStableShardResults(RequestState.COMPLETED, null, null));
    var malformed = Map.of("shard1", Map.of("message", "validatedReplicas"));
    expectThrows(
        AssertionError.class,
        () -> assertStableShardResults(RequestState.COMPLETED, malformed, malformed));
    assertStableShardResults(RequestState.FAILED, null, null);
    var partial = Map.of("shard1", Map.of("cleanup", "DEFERRED"));
    assertStableShardResults(RequestState.FAILED, partial, partial);
    expectThrows(
        AssertionError.class, () -> assertStableShardResults(RequestState.FAILED, partial, null));
    long requestNanos = STATUS.requestTimeout().toNanos();
    assertTrue(STATUS.canStartRead(requestNanos));
    assertFalse(STATUS.canStartRead(requestNanos - 1));
  }

  private void assertValidatedWriters(
      String collection, Map<?, ?> shard, Map<String, String> childIds, String failedRestore) {
    assertEquals("VALIDATED", shard.get("validation"));
    assertTrue(
        shard.get("validatedReplicas") instanceof List<?> validated
            && validated.size() == childIds.size()
            && validated.containsAll(childIds.keySet()));
    var children = resultMap(shard.get("children"));
    assertEquals(childIds.keySet(), children.keySet());
    for (Replica writer : replicas(collection)) {
      String core = writer.getCoreName();
      var child = resultMap(children.get(core));
      assertEquals(writer.getNodeName(), child.get("node"));
      assertEquals(childIds.get(core), child.get("id"));
      assertEquals("VALIDATED", child.get("state"));
      assertEquals(core.equals(failedRestore) ? "UNKNOWN" : "RESTORED", child.get("policy"));
    }
  }

  private void submitV2Upgrade(String collection, String requestId) throws Exception {
    var request = new CollectionsApi.UpgradeCollectionIndex(collection);
    request.setAsync(requestId);
    assertEquals(requestId, request.process(cluster.getSolrClient()).requestId);
  }

  private RequestState collectionStatus(String requestId) throws Exception {
    return new ClusterApi.GetClusterCommandStatus(requestId)
        .process(cluster.getSolrClient())
        .status
        .state;
  }

  private void waitForUpgrade(String requestId, RequestState expected) throws Exception {
    var timeout = new TimeOut(120, TimeUnit.SECONDS, TimeSource.NANO_TIME);
    RequestState state;
    do {
      state = collectionStatus(requestId);
      if (state == RequestState.COMPLETED || state == RequestState.FAILED) {
        assertEquals(expected, state);
        return;
      }
      timeout.sleep(250);
    } while (!timeout.hasTimedOut());
    fail("Timed out waiting for " + requestId + ", last state " + state);
  }

  private void assertV1Outcome(String id, RequestState expected) throws Exception {
    waitForUpgrade(id, expected);
    // RequestStatus.waitFor deletes the result. A single V1 status read must leave it intact.
    assertEquals(
        expected.getKey(),
        CollectionAdminRequest.requestStatus(id)
            .process(cluster.getSolrClient())
            .getRequestStatus()
            .getKey());
    assertEquals(expected, collectionStatus(id));
  }

  private void submitCollectionUpgrade(String collection, String requestId) throws Exception {
    ModifiableSolrParams params = new ModifiableSolrParams();
    params.set("action", "UPGRADEINDEX");
    params.set("name", collection);
    params.set("async", requestId);
    cluster
        .getSolrClient()
        .request(
            new GenericSolrRequest(
                SolrRequest.METHOD.GET,
                "/admin/collections",
                SolrRequest.SolrRequestType.ADMIN,
                params));
  }

  private void createCollectionWithOldSegments(String collection, int numNrt, int numPull)
      throws Exception {
    createCollectionWithDocs(collection, numNrt, numPull);
    markSegmentsAsPreviousMajor(collection);
  }

  private void createCollectionWithDocs(String collection, int numNrt, int numPull)
      throws Exception {
    createCollectionWithDocs(collection, CONFIG, numNrt, numPull);
  }

  private void createCollectionWithDocs(String collection, String config, int numNrt, int numPull)
      throws Exception {
    CollectionAdminRequest.createCollection(collection, config, 1, numNrt, 0, numPull)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, numNrt + numPull);

    List<SolrInputDocument> docs = new ArrayList<>();
    for (int i = 0; i < NUM_DOCS; i++) {
      SolrInputDocument doc = new SolrInputDocument();
      doc.setField("id", Integer.toString(i));
      doc.setField(INPLACE_FIELD, i);
      docs.add(doc);
    }
    cluster.getSolrClient().add(collection, docs);
    cluster.getSolrClient().commit(collection);
    if (numPull > 0) {
      Replica pull =
          getCollectionState(collection)
              .getSlice(SHARD)
              .getReplicas(EnumSet.of(Replica.Type.PULL))
              .get(0);
      new TimeOut(REPLICATION_TIMEOUT_SECS, TimeUnit.SECONDS, TimeSource.NANO_TIME)
          .waitFor("PULL replica did not replicate the documents", () -> numDocs(pull) == NUM_DOCS);
    }
  }

  /** Simulates an index written by the previous Lucene major version on every replica. */
  private void markSegmentsAsPreviousMajor(String collection) {
    markSegmentsAsPreviousMajor(replicas(collection));
  }

  private void markSegmentsAsPreviousMajor(List<Replica> replicas) {
    Version previousMajor = Version.fromBits(Version.LATEST.major - 1, 0, 0);
    for (Replica replica : replicas) {
      try (SolrCore core =
          cluster.getReplicaJetty(replica).getCoreContainer().getCore(replica.getCoreName())) {
        RefCounted<SolrIndexSearcher> searcherRef = core.getSearcher();
        try {
          for (LeafReaderContext ctx : searcherRef.get().getTopReaderContext().leaves()) {
            SegmentReader reader = (SegmentReader) FilterLeafReader.unwrap(ctx.reader());
            segmentInfoMinVersionHandle.set(reader.getSegmentInfo().info, previousMajor);
          }
        } finally {
          searcherRef.decref();
        }
      }
    }
  }

  private Replica prepareSoftCommittedFollower(String collection) throws Exception {
    createCollectionWithOldSegments(collection, 2, 0);
    Replica follower = follower(collection);
    persistSegmentMinVersions(follower);
    assertTrue(durableState(follower).oldSegments() > 0);
    assertEquals("UPGRADE_SUCCESSFUL", upgradeIndex(leader(collection)).get("upgradeStatus"));
    try (SolrCore core =
            cluster.getReplicaJetty(follower).getCoreContainer().getCore(follower.getCoreName());
        SolrQueryRequestBase req = new SolrQueryRequestBase(core, new ModifiableSolrParams())) {
      CommitUpdateCommand cmd = new CommitUpdateCommand(req, false);
      cmd.softCommit = true;
      core.getUpdateHandler().commit(cmd);
    }
    return follower;
  }

  private void persistSegmentMinVersions(Replica replica) throws Exception {
    try (SolrCore core =
        cluster.getReplicaJetty(replica).getCoreContainer().getCore(replica.getCoreName())) {
      core.withSearcher(
          searcher -> {
            for (LeafReaderContext ctx : searcher.getTopReaderContext().leaves()) {
              SegmentInfo info =
                  ((SegmentReader) FilterLeafReader.unwrap(ctx.reader())).getSegmentInfo().info;
              info.dir.deleteFile(IndexFileNames.segmentFileName(info.name, "", "si"));
              info.getCodec().segmentInfoFormat().write(info.dir, info, IOContext.DEFAULT);
            }
            return null;
          });
    }
  }

  private record DurableState(long generation, int oldSegments) {}

  private DurableState durableState(Replica replica) throws Exception {
    try (SolrCore core =
        cluster.getReplicaJetty(replica).getCoreContainer().getCore(replica.getCoreName())) {
      Directory directory =
          core.getDirectoryFactory()
              .get(
                  core.getIndexDir(),
                  DirectoryFactory.DirContext.DEFAULT,
                  core.getSolrConfig().indexConfig.lockType);
      try {
        SegmentInfos infos = SegmentInfos.readLatestCommit(directory);
        int oldSegments = 0;
        for (var segment : infos) {
          Version version = segment.info.getMinVersion();
          if (version == null || version.major < Version.LATEST.major) oldSegments++;
        }
        return new DurableState(infos.getGeneration(), oldSegments);
      } finally {
        core.getDirectoryFactory().release(directory);
      }
    }
  }

  private int visibleOldSegments(Replica replica) throws Exception {
    try (SolrCore core =
        cluster.getReplicaJetty(replica).getCoreContainer().getCore(replica.getCoreName())) {
      return core.withSearcher(
          searcher -> {
            int oldSegments = 0;
            for (LeafReaderContext ctx : searcher.getTopReaderContext().leaves()) {
              Version version =
                  ((SegmentReader) FilterLeafReader.unwrap(ctx.reader()))
                      .getSegmentInfo()
                      .info
                      .getMinVersion();
              if (version == null || version.major < Version.LATEST.major) oldSegments++;
            }
            return oldSegments;
          });
    }
  }

  /** Runs {@code action} at the start of each upgrade pass that {@code onPass} matches. */
  private void beforePass(IntPredicate onPass, ThrowingRunnable action) {
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
        (coreContainer, asyncTracker, req, rsp) ->
            new UpgradeCoreIndex(coreContainer, asyncTracker, req, rsp) {
              @Override
              protected void beforeReindexPass(SolrCore core, int pass) {
                if (!onPass.test(pass)) {
                  return;
                }
                try {
                  action.run();
                } catch (Throwable t) {
                  throw new RuntimeException(t);
                }
              }
            };
  }

  private void incrementInPlace(String collection) throws Exception {
    SolrInputDocument doc = new SolrInputDocument();
    doc.setField("id", UPDATED_DOC_ID);
    doc.setField(INPLACE_FIELD, Map.of("inc", INPLACE_INCREMENT));
    cluster.getSolrClient().add(collection, doc);
  }

  /** The concurrent in-place update was not overwritten by the stale re-add of the first pass. */
  private void assertInPlaceUpdatePreserved(String collection) {
    for (Replica replica : replicas(collection)) {
      assertEquals(
          Integer.parseInt(UPDATED_DOC_ID) + INPLACE_INCREMENT,
          inPlaceFieldValue(replica, UPDATED_DOC_ID));
    }
  }

  /** Every re-add got its version from the leader, so all replicas agree on each document. */
  private void assertVersionsMatchAcrossReplicas(String collection) {
    List<Replica> replicas = replicas(collection);
    for (int i = 0; i < NUM_DOCS; i++) {
      String id = Integer.toString(i);
      Object expected = query(replicas.get(0), "id:" + id).getResults().get(0).get("_version_");
      for (Replica replica : replicas) {
        assertEquals(
            replica.getCoreName() + " id=" + id,
            expected,
            query(replica, "id:" + id).getResults().get(0).get("_version_"));
      }
    }
  }

  private List<Replica> replicas(String collection) {
    return new ArrayList<>(getCollectionState(collection).getSlice(SHARD).getReplicas());
  }

  private Replica follower(String collection) throws Exception {
    Replica leader = leader(collection);
    for (Replica replica : getCollectionState(collection).getSlice(SHARD).getReplicas()) {
      if (replica.getType() == Replica.Type.NRT && !replica.getName().equals(leader.getName())) {
        return replica;
      }
    }
    throw new AssertionError("No NRT follower in " + collection);
  }

  private Replica leader(String collection) throws Exception {
    return cluster.getZkStateReader().getLeaderRetry(collection, SHARD);
  }

  private NamedList<Object> upgradeIndex(Replica replica, String... params) throws Exception {
    ModifiableSolrParams requestParams = new ModifiableSolrParams();
    requestParams.set(
        CoreAdminParams.ACTION, CoreAdminParams.CoreAdminAction.UPGRADEINDEX.toString());
    requestParams.set(CoreAdminParams.CORE, replica.getCoreName());
    for (int i = 0; i < params.length; i += 2) {
      requestParams.set(params[i], params[i + 1]);
    }
    return cluster
        .getReplicaJetty(replica)
        .getSolrClient()
        .request(
            new GenericSolrRequest(
                SolrRequest.METHOD.GET,
                "/admin/cores",
                SolrRequest.SolrRequestType.ADMIN,
                requestParams));
  }

  private void assertAllReplicasUpgraded(String collection) throws Exception {
    for (Replica replica : getCollectionState(collection).getSlice(SHARD).getReplicas()) {
      NamedList<Object> rsp = upgradeIndex(replica, "checkOnly", "true");
      assertEquals(replica.getCoreName(), Boolean.TRUE, rsp.get("indexUpgraded"));
      assertEquals(replica.getCoreName(), NUM_DOCS, numDocs(replica));
    }
  }

  private long numDocs(Replica replica) {
    return query(replica, "*:*").getResults().getNumFound();
  }

  private int inPlaceFieldValue(Replica replica, String id) {
    SolrDocument doc = query(replica, "id:" + id).getResults().get(0);
    return ((Number) doc.getFieldValue(INPLACE_FIELD)).intValue();
  }

  private QueryResponse query(Replica replica, String q) {
    return query(replica, q, 10);
  }

  private QueryResponse query(Replica replica, String q, int rows) {
    JettySolrRunner jetty = cluster.getReplicaJetty(replica);
    try (var client = jetty.newSolrClient(replica.getCoreName())) {
      return client.query(
          new ModifiableSolrParams()
              .add("q", q)
              .set("rows", rows)
              .add("fl", "id,_version_," + INPLACE_FIELD)
              .add("distrib", "false"));
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }
}
