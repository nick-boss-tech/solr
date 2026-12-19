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
package org.apache.solr.cloud;

import java.io.IOException;
import java.net.URI;
import java.nio.channels.ClosedChannelException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.solrj.RequestNotSentException;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.impl.CloudSolrClient;
import org.apache.solr.client.solrj.impl.HttpSolrClient;
import org.apache.solr.client.solrj.impl.LBSolrClient;
import org.apache.solr.client.solrj.impl.ZkClientClusterStateProvider;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.jetty.HttpListenerFactory.RequestResponseListener;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.cloud.ClusterState;
import org.apache.solr.common.cloud.DocCollection;
import org.apache.solr.common.cloud.DocRouter;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.params.CommonParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.util.TimeOut;
import org.eclipse.jetty.client.Request;
import org.junit.BeforeClass;
import org.junit.Test;

/** A failed shard must not replay an update already applied by another shard. */
@SuppressSSL
public class CloudRoutedUpdateRetryTest extends SolrCloudTestCase {
  private static final String COLLECTION = "routed_retry";

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2).addConfig("conf", TEST_COLL1_CONF()).configure();
    CollectionAdminRequest.createCollection(COLLECTION, "conf", 2, 1)
        .withProperty("config", "solrconfig-tlog.xml")
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(COLLECTION, 2, 2);
  }

  @Test
  public void testSequentialRoutedUpdateDoesNotReplayCompletedShard() throws Exception {
    assertCompletedShardIsNotRetried(false, Failure.UNSENT);
  }

  @Test
  public void testParallelRoutedUpdateDoesNotReplayCompletedShard() throws Exception {
    assertCompletedShardIsNotRetried(true, Failure.UNSENT);
  }

  @Test
  public void testSequentialTransientFailureDoesNotReplayCompletedShard() throws Exception {
    assertCompletedShardIsNotRetried(false, Failure.UNSENT_ONCE);
  }

  @Test
  public void testParallelTransientFailureDoesNotReplayCompletedShard() throws Exception {
    assertCompletedShardIsNotRetried(true, Failure.UNSENT_ONCE);
  }

  @Test
  public void testSequentialStaleStateDoesNotReplayCompletedShard() throws Exception {
    assertCompletedShardIsNotRetried(false, Failure.INVALID_STATE);
  }

  @Test
  public void testParallelStaleStateDoesNotReplayCompletedShard() throws Exception {
    assertCompletedShardIsNotRetried(true, Failure.INVALID_STATE);
  }

  @Test
  public void testSequentialUnavailableDoesNotReplayCompletedShard() throws Exception {
    assertCompletedShardIsNotRetried(false, Failure.UNAVAILABLE);
  }

  @Test
  public void testParallelUnavailableDoesNotReplayCompletedShard() throws Exception {
    assertCompletedShardIsNotRetried(true, Failure.UNAVAILABLE);
  }

  @Test
  public void testSequentialNotFoundDoesNotReplayCompletedShard() throws Exception {
    assertCompletedShardIsNotRetried(false, Failure.NOT_FOUND);
  }

  @Test
  public void testParallelNotFoundDoesNotReplayCompletedShard() throws Exception {
    assertCompletedShardIsNotRetried(true, Failure.NOT_FOUND);
  }

  @Test
  public void testParallelAppliedResponseLostBeforeUnsentFailure() throws Exception {
    assertCompletedShardIsNotRetried(true, Failure.APPLIED_LOSS_FIRST);
  }

  @Test
  public void testParallelUnsentFailureBeforeAppliedResponseLoss() throws Exception {
    assertCompletedShardIsNotRetried(true, Failure.UNSENT_FIRST);
  }

  @Test
  public void testSequentialFirstRouteUnsentCanRetryBeforeAnyShardApplied() throws Exception {
    Map<String, String> idsByShard = resetTwoShardCounters();
    AtomicReference<FailOneRouteClient> lbClient = new AtomicReference<>();
    try (CloudSolrClient client = newClient(lbClient, Failure.SINGLE_UNSENT, false)) {
      client.request(incrementRequest(idsByShard), COLLECTION);
      for (String id : idsByShard.values()) {
        SolrDocument doc = cluster.getSolrClient().getById(COLLECTION, id);
        assertNotNull(doc);
        assertEquals(1, counter(doc));
      }
      assertEquals(1, lbClient.get().failedAttempts.get());
      assertEquals(2, lbClient.get().successfulAttempts.get());
    }
  }

  private Map<String, String> resetTwoShardCounters() throws Exception {
    CloudSolrClient ordinaryClient = cluster.getSolrClient();
    ordinaryClient.deleteByQuery(COLLECTION, "*:*");
    ordinaryClient.commit(COLLECTION);
    Map<String, String> idsByShard = idsForTwoShards(getCollectionState(COLLECTION));
    for (String id : idsByShard.values()) {
      SolrInputDocument initial = new SolrInputDocument("id", id);
      initial.addField("counter_i", 0);
      ordinaryClient.add(COLLECTION, initial);
    }
    ordinaryClient.commit(COLLECTION);
    return idsByShard;
  }

  private static Map<String, String> idsForTwoShards(DocCollection collection) {
    return idsForTwoShards(collection, 1000);
  }

  private static Map<String, String> idsForTwoShards(DocCollection collection, int firstId) {
    Map<String, String> idsByShard = new HashMap<>();
    for (int i = 0; i < 100 && idsByShard.size() < 2; i++) {
      // The collection1 test schema copies id to numeric fields.
      String id = Integer.toString(firstId + i);
      String shard =
          collection.getRouter().getTargetSlice(id, null, null, null, collection).getName();
      idsByShard.putIfAbsent(shard, id);
    }
    assertEquals("Expected ids routed to two shards", 2, idsByShard.size());
    return idsByShard;
  }

  private static UpdateRequest incrementRequest(Map<String, String> idsByShard) {
    UpdateRequest update = new UpdateRequest();
    for (String id : idsByShard.values()) {
      SolrInputDocument doc = new SolrInputDocument("id", id);
      doc.addField("counter_i", Map.of("inc", 1));
      update.add(doc);
    }
    return update;
  }

  @Test
  public void testParallelNotFoundOnEveryRouteAfterBothWritesApplied() throws Exception {
    var ids = resetTwoShardCounters();
    var lb = new AtomicReference<FailOneRouteClient>();
    try (var client = newClient(lb, Failure.NOT_FOUND_AFTER_WRITE, true)) {
      var error =
          expectThrows(
              CloudSolrClient.RouteException.class,
              () -> client.request(incrementRequest(ids), COLLECTION));
      assertEquals(2, error.getThrowables().size());
      for (var failure : error.getThrowables()) {
        assertEquals(404, ((SolrException) failure.getValue()).code());
      }
      assertEquals("Neither shard may be replayed", 2, lb.get().targets.size());
      var collection = getCollectionState(COLLECTION);
      for (var entry : ids.entrySet()) {
        assertEquals(1, leaderCounter(collection, entry.getKey(), entry.getValue()));
      }
    }
  }

  private static int leaderCounter(DocCollection collection, String shard, String id)
      throws Exception {
    var leader = cluster.getSolrClient(collection.getLeader(shard));
    var doc = leader.getById(id, new ModifiableSolrParams().set(CommonParams.DISTRIB, false));
    assertNotNull(doc);
    return counter(doc);
  }

  @Test
  public void testSequentialUpdateAfterCollectionRecreation() throws Exception {
    assertUpdateAfterRecreation(false);
  }

  @Test
  public void testParallelUpdateAfterCollectionRecreation() throws Exception {
    assertUpdateAfterRecreation(true);
  }

  private void assertUpdateAfterRecreation(boolean parallel) throws Exception {
    String name = "recreated_" + parallel;
    var lb = new AtomicReference<FailOneRouteClient>();
    try (var writer = newClient(lb, Failure.NONE, parallel)) {
      var provider = writer.getClusterStateProvider();
      var oldCollection = createOnNode(name, 0);
      var ids = idsForTwoShards(oldCollection);
      var initial = new UpdateRequest();
      for (String id : ids.values()) {
        initial.add(new SolrInputDocument("id", id, "counter_i", "0"));
      }
      writer.request(initial, name);
      var attempts = lb.get().targets;
      assertEquals(2, attempts.size());
      var oldTargets = List.copyOf(attempts);
      var previous = provider.getClusterState().getCollectionRef(name);
      assertNotNull(previous);
      assertTrue(previous.isLazilyLoaded());
      attempts.clear();

      // A different client manages the collection. Wait for the writer's own watcher without
      // touching its CloudSolrClient cache. Move both shards so even reused core names are stale.
      CollectionAdminRequest.deleteCollection(name).process(cluster.getSolrClient());
      new TimeOut(30, TimeUnit.SECONDS, TimeSource.NANO_TIME)
          .waitFor(
              "Writer saw deletion",
              () -> provider.getClusterState().getCollectionRef(name) == null);
      var current = createOnNode(name, 1);
      new TimeOut(30, TimeUnit.SECONDS, TimeSource.NANO_TIME)
          .waitFor(
              "Writer saw recreation",
              () -> provider.getClusterState().getCollectionRef(name) != null);
      assertNotSame(previous, provider.getClusterState().getCollectionRef(name));
      for (var entry : ids.entrySet()) {
        var leader = current.getLeader(entry.getKey());
        var oldLeader = oldCollection.getLeader(entry.getKey());
        assertNotEquals(oldLeader.getNodeName(), leader.getNodeName());
        var doc = new SolrInputDocument("id", entry.getValue(), "counter_i", "0");
        cluster.getSolrClient(leader).add(doc);
      }

      Exception failure = null;
      try {
        writer.request(incrementRequest(ids), name);
      } catch (Exception e) {
        failure = e;
      }
      Map<String, Integer> counters = new HashMap<>();
      for (var entry : ids.entrySet()) {
        counters.put(entry.getKey(), leaderCounter(current, entry.getKey(), entry.getValue()));
      }
      System.out.println(
          "RECREATED_ROUTES parallel="
              + parallel
              + " old="
              + oldTargets
              + " attempts="
              + attempts
              + " counters="
              + counters
              + " failure="
              + failure);
      if (failure != null) {
        throw failure;
      }
      assertEquals("One dispatch per new leader", 2, attempts.size());
      for (String shard : ids.keySet()) {
        var leader = current.getLeader(shard);
        assertTrue(attempts.contains(leader.getBaseUrl() + "/" + leader.getCoreName()));
        assertEquals(1, counters.get(shard).intValue());
      }
    }
  }

  @Test
  public void testSequentialRecreationAfterRoutesSelected() throws Exception {
    assertRouteChangeAfterSelection(false, false, false);
  }

  @Test
  public void testParallelRecreationAfterRoutesSelected() throws Exception {
    assertRouteChangeAfterSelection(true, false, false);
  }

  @Test
  public void testSequentialRecreationWithMaskedInvalidation() throws Exception {
    assertRouteChangeAfterSelection(false, true, false);
  }

  @Test
  public void testParallelRecreationWithMaskedInvalidation() throws Exception {
    assertRouteChangeAfterSelection(true, true, false);
  }

  @Test
  public void testSequentialLeaderMoveAfterRoutesSelected() throws Exception {
    assertRouteChangeAfterSelection(false, false, true);
  }

  @Test
  public void testParallelLeaderMoveAfterRoutesSelected() throws Exception {
    assertRouteChangeAfterSelection(true, false, true);
  }

  private void assertRouteChangeAfterSelection(boolean parallel, boolean masked, boolean moveOne)
      throws Exception {
    String mode =
        moveOne ? "leader-move" : masked ? "simulated-cache-signal-mask" : "watcher-observed";
    String name =
        "route_window_"
            + (parallel ? "p" : "s")
            + (moveOne ? "_move" : masked ? "_masked" : "_seen");
    record TestCollection(String name) implements AutoCloseable {
      @Override
      public void close() throws IOException, SolrServerException {
        if (CollectionAdminRequest.listCollections(cluster.getSolrClient()).contains(name)) {
          CollectionAdminRequest.deleteCollection(name).process(cluster.getSolrClient());
        }
      }
    }
    try (var collection = new TestCollection(name)) {
      exerciseRouteChangeAfterSelection(collection.name(), mode, parallel, masked, moveOne);
    }
  }

  private void exerciseRouteChangeAfterSelection(
      String name, String mode, boolean parallel, boolean masked, boolean moveOne)
      throws Exception {
    DocCollection oldCollection = createOnNode(name, 0);
    Map<String, String> originalIds = idsForTwoShards(oldCollection, 3100);
    Map<String, String> followUpIds = idsForTwoShards(oldCollection, 4100);
    seedOnLeaders(oldCollection, originalIds);
    seedOnLeaders(oldCollection, followUpIds);
    cluster.getSolrClient().commit(name);

    var provider = new WindowStateProvider(cluster.getZkServer().getZkAddress(), name, masked);
    var lbRef = new AtomicReference<WindowRouteClient>();
    var httpAttempts = new ConcurrentLinkedQueue<String>();
    ExecutorService executor =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("route-window"));
    var update = new PausedRoutesUpdate(originalIds);
    try (CloudSolrClient writer =
        new CloudSolrClient.Builder(provider) {
          @Override
          protected LBSolrClient createOrGetLbClient(HttpSolrClient http) {
            var lb = new WindowRouteClient(super.createOrGetLbClient(http));
            lbRef.set(lb);
            return lb;
          }
        }.withDefaultCollection(name)
            .withHttpClientBuilder(
                new HttpJettySolrClient.Builder()
                    .withListenerFactories(List.of(() -> recordingListener(httpAttempts))))
            .sendUpdatesOnlyToShardLeaders()
            .sendDirectUpdatesToShardLeadersOnly()
            .withParallelUpdates(parallel)
            .build()) {
      assertNotNull(writer.getById(name, originalIds.get("shard1")));
      var originalRef = provider.firstSource.get();
      var visibleRef = provider.firstWrapper.get();
      assertNotNull("Expected a provider reference", originalRef);
      assertNotNull(visibleRef);
      assertTrue("Expected a lazy collection reference", originalRef.isLazilyLoaded());
      WindowRouteClient lb = lbRef.get();
      assertNotNull(lb);
      Future<Exception> pending = null;
      try {
        pending =
            executor.submit(
                () -> {
                  try {
                    writer.request(update, name);
                    return null;
                  } catch (Exception e) {
                    return e;
                  }
                });
        assertTrue("Routes were not selected", update.selected.await(45, TimeUnit.SECONDS));
        assertFalse("No original route should have been sent", pending.isDone());
        assertTrue("No original LB route before release", lb.targets.isEmpty());
        assertTrue("No original HTTP request before release", httpAttempts.isEmpty());
        Set<String> oldTargets = leaderUrls(oldCollection);
        assertEquals(
            "Both routes were chosen from the old state", oldTargets, update.targets.get());
        Map<String, Integer> beforeChange = leaderCounters(oldCollection, originalIds);
        assertEquals(Map.of("shard1", 0, "shard2", 0), beforeChange);

        DocCollection current;
        if (moveOne) {
          Replica oldLeader = oldCollection.getLeader("shard1");
          var move =
              CollectionAdminRequest.moveReplica(
                  name, oldLeader.getName(), cluster.getJettySolrRunner(1).getNodeName());
          move.setInPlaceMove(false);
          move.process(cluster.getSolrClient());
          new TimeOut(60, TimeUnit.SECONDS, TimeSource.NANO_TIME)
              .waitFor(
                  "Moved shard did not acquire its new leader",
                  () -> {
                    var state = getCollectionState(name);
                    var leader = state == null ? null : state.getLeader("shard1");
                    return leader != null && !oldLeader.getNodeName().equals(leader.getNodeName());
                  });
          cluster.waitForActiveCollection(name, 2, 2);
          current = getCollectionState(name);
          assertNotEquals(leaderUrl(oldCollection, "shard1"), leaderUrl(current, "shard1"));
          assertEquals(leaderUrl(oldCollection, "shard2"), leaderUrl(current, "shard2"));
          new TimeOut(60, TimeUnit.SECONDS, TimeSource.NANO_TIME)
              .waitFor(
                  "Writer's provider did not observe the new leader",
                  () -> {
                    var ref = provider.getState(name);
                    var state = ref == null ? null : ref.get();
                    var leader = state == null ? null : state.getLeader("shard1");
                    return leader != null && !oldLeader.getNodeName().equals(leader.getNodeName());
                  });
          assertEquals(
              "The move must preserve the seeded documents",
              beforeChange,
              leaderCounters(current, originalIds));
        } else {
          CollectionAdminRequest.deleteCollection(name).process(cluster.getSolrClient());
          new TimeOut(45, TimeUnit.SECONDS, TimeSource.NANO_TIME)
              .waitFor(
                  "Writer's provider did not observe deletion",
                  () -> provider.getClusterState().getCollectionRef(name) == null);
          assertTrue("The original provider reference should be stale", originalRef.isKnownStale());
          assertEquals(
              "Mask applies only to the simulated delayed signal",
              !masked,
              visibleRef.isKnownStale());
          current = createOnNode(name, 1);
          new TimeOut(45, TimeUnit.SECONDS, TimeSource.NANO_TIME)
              .waitFor(
                  "Writer's provider did not observe recreation",
                  () -> provider.getClusterState().getCollectionRef(name) != null);
          assertNotSame(originalRef, provider.getClusterState().getCollectionRef(name));
          for (String shard : originalIds.keySet()) {
            assertNotEquals(leaderUrl(oldCollection, shard), leaderUrl(current, shard));
          }
          seedOnLeaders(current, originalIds);
          seedOnLeaders(current, followUpIds);
        }

        System.out.println(
            "ROUTE_WINDOW phase=selected mode="
                + mode
                + " parallel="
                + parallel
                + " old="
                + oldTargets
                + " selected="
                + update.targets.get()
                + " current="
                + leaderUrls(current)
                + " providerOldRefStale="
                + originalRef.isKnownStale()
                + " cacheSignalStale="
                + visibleRef.isKnownStale()
                + " oldCountersBeforeChange="
                + beforeChange);
        update.release.countDown();
        Exception failure = pending.get(90, TimeUnit.SECONDS);
        Map<String, Integer> afterOriginal = leaderCounters(current, originalIds);
        List<String> originalTargets = List.copyOf(lb.targets);
        List<String> originalHttp = List.copyOf(httpAttempts);
        System.out.println(
            "ROUTE_WINDOW phase=original mode="
                + mode
                + " parallel="
                + parallel
                + " selected="
                + update.targets.get()
                + " attempts="
                + originalTargets
                + " http="
                + originalHttp
                + " outcomes="
                + lb.outcomes
                + " counters="
                + afterOriginal
                + " failure="
                + failure);
        if (failure != null) failure.printStackTrace(System.out);
        if (failure instanceof CloudSolrClient.RouteException routeFailure) {
          for (var routeError : routeFailure.getThrowables()) {
            System.out.println("ROUTE_WINDOW routeFailure=" + routeError.getKey());
            routeError.getValue().printStackTrace(System.out);
          }
        }
        assertEquals("A whole-batch replay would select routes again", 1, update.selections.get());
        assertTrue("Original must attempt at least one route", !originalTargets.isEmpty());
        assertTrue(
            "No original route may be attempted more than once", originalTargets.size() <= 2);
        assertEquals(originalTargets.size(), new HashSet<>(originalTargets).size());
        assertTrue(
            "Original attempts must use selected endpoints",
            oldTargets.containsAll(originalTargets));
        assertFalse("An original HTTP attempt must be observed", originalHttp.isEmpty());
        assertTrue("HTTP must not silently replay routes", originalHttp.size() <= 2);
        Set<String> httpPaths = new HashSet<>();
        for (String attempt : originalHttp) httpPaths.add(URI.create(attempt).getPath());
        assertEquals(
            "An HTTP route must not be attempted twice", originalHttp.size(), httpPaths.size());
        for (String path : httpPaths) {
          assertTrue(
              "HTTP attempt did not use a selected endpoint: " + path,
              oldTargets.stream()
                  .anyMatch(target -> (URI.create(target).getPath() + "/update").equals(path)));
        }
        for (int value : afterOriginal.values()) {
          assertTrue("No shard may apply an increment twice", value >= 0 && value <= 1);
        }
        if (failure == null) {
          assertEquals(
              "A successful call must apply both increments",
              Map.of("shard1", 1, "shard2", 1),
              afterOriginal);
        } else if (parallel) {
          assertTrue(
              "Expected parallel route details: " + failure,
              failure instanceof CloudSolrClient.RouteException);
          var routeFailure = (CloudSolrClient.RouteException) failure;
          Map<String, String> expectedIds = routeIds(oldCollection, originalIds);
          assertRouteDocuments(routeFailure, expectedIds);
          Set<String> affected =
              moveOne
                  ? Set.of(oldCollection.getLeader("shard1").getCoreUrl())
                  : expectedIds.keySet();
          assertTrue("Expected a failed route", routeFailure.getThrowables().size() > 0);
          for (var routeError : routeFailure.getThrowables()) {
            assertTrue(
                "Unexpected failed route: " + routeError.getKey(),
                affected.contains(routeError.getKey()));
            assertRouteWindowCause(routeError.getValue());
          }
        } else {
          assertRouteWindowCause(failure);
        }
        if (moveOne && parallel) {
          assertEquals(
              "The unchanged shard should apply once", 1, afterOriginal.get("shard2").intValue());
        }

        provider.maskInvalidation.set(false);
        lb.targets.clear();
        lb.outcomes.clear();
        httpAttempts.clear();
        writer.request(incrementRequest(followUpIds), name);
        Map<String, Integer> afterFollowUp = leaderCounters(current, followUpIds);
        System.out.println(
            "ROUTE_WINDOW phase=follow-up attempts="
                + lb.targets
                + " http="
                + httpAttempts
                + " counters="
                + afterFollowUp);
        assertEquals(Map.of("shard1", 1, "shard2", 1), afterFollowUp);
        assertEquals(
            "Follow-up must not replay the original write",
            afterOriginal,
            leaderCounters(current, originalIds));
      } finally {
        update.release.countDown();
        provider.maskInvalidation.set(false);
        if (pending != null && !pending.isDone()) pending.cancel(true);
      }
    } finally {
      update.release.countDown();
      ExecutorUtil.shutdownAndAwaitTermination(executor);
    }
  }

  private static Set<String> leaderUrls(DocCollection collection) {
    Set<String> urls = new HashSet<>();
    for (String shard : List.of("shard1", "shard2")) urls.add(leaderUrl(collection, shard));
    return urls;
  }

  private static String leaderUrl(DocCollection collection, String shard) {
    Replica leader = collection.getLeader(shard);
    assertNotNull(leader);
    return leader.getBaseUrl() + "/" + leader.getCoreName();
  }

  private static void seedOnLeaders(DocCollection collection, Map<String, String> ids)
      throws Exception {
    for (var entry : ids.entrySet()) {
      var leader = cluster.getSolrClient(collection.getLeader(entry.getKey()));
      SolrInputDocument initial = new SolrInputDocument("id", entry.getValue());
      initial.setField("counter_i", 0);
      leader.add(initial);
    }
  }

  private static Map<String, Integer> leaderCounters(
      DocCollection collection, Map<String, String> ids) throws Exception {
    Map<String, Integer> counters = new HashMap<>();
    for (var entry : ids.entrySet()) {
      counters.put(entry.getKey(), leaderCounter(collection, entry.getKey(), entry.getValue()));
    }
    return counters;
  }

  private static RequestResponseListener recordingListener(ConcurrentLinkedQueue<String> attempts) {
    return new RequestResponseListener() {
      @Override
      public void onQueued(Request request) {
        if (request.getURI().getPath().endsWith("/update")) {
          attempts.add(request.getURI().toString());
        }
      }
    };
  }

  private static DocCollection createOnNode(String name, int node) throws Exception {
    CollectionAdminRequest.createCollection(name, "conf", 2, 1)
        .setCreateNodeSet(cluster.getJettySolrRunner(node).getNodeName())
        .withProperty("config", "solrconfig-tlog.xml")
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(name, 2, 2);
    return getCollectionState(name);
  }

  private void assertCompletedShardIsNotRetried(boolean parallel, Failure failureType)
      throws Exception {
    Map<String, String> idsByShard = resetTwoShardCounters();
    CloudSolrClient ordinaryClient = cluster.getSolrClient();
    AtomicReference<FailOneRouteClient> lbClient = new AtomicReference<>();
    try (CloudSolrClient client = newClient(lbClient, failureType, parallel)) {
      Exception failure = null;
      try {
        client.request(incrementRequest(idsByShard), COLLECTION);
      } catch (Exception e) {
        failure = e;
      }

      FailOneRouteClient wrapper = lbClient.get();
      assertNotNull(wrapper.successfulId.get());
      assertNotNull(wrapper.failedId.get());
      assertNotEquals(wrapper.successfulId.get(), wrapper.failedId.get());
      SolrDocument success = ordinaryClient.getById(COLLECTION, wrapper.successfulId.get());
      SolrDocument failed = ordinaryClient.getById(COLLECTION, wrapper.failedId.get());
      assertNotNull(success);
      assertNotNull(failed);
      System.out.println(
          "ROUTE_OBSERVATION parallel="
              + parallel
              + " failure="
              + failureType
              + " shards="
              + idsByShard
              + " appliedId="
              + wrapper.successfulId.get()
              + " failedId="
              + wrapper.failedId.get()
              + " appliedCounter="
              + counter(success)
              + " failedCounter="
              + counter(failed)
              + " appliedAttempts="
              + wrapper.successfulAttempts.get()
              + " failedAttempts="
              + wrapper.failedAttempts.get()
              + " exception="
              + (failure == null ? "none" : failure.getClass().getName()));
      if (failure != null) {
        failure.printStackTrace(System.out);
      }
      assertNotNull("Expected the injected route failure: " + failureType, failure);
      boolean unsent = failureType == Failure.UNSENT || failureType == Failure.UNSENT_ONCE;
      boolean lostResponse =
          failureType == Failure.APPLIED_LOSS_FIRST || failureType == Failure.UNSENT_FIRST;
      Throwable failedRoute = failure;
      if (parallel) {
        assertTrue(
            "Expected route details: " + failure,
            failure instanceof CloudSolrClient.RouteException);
        var routeError = (CloudSolrClient.RouteException) failure;
        var expectedIds = routeIds(getCollectionState(COLLECTION), idsByShard);
        assertRouteDocuments(routeError, expectedIds);
        var errors = routeError.getThrowables();
        assertEquals(lostResponse ? 2 : 1, errors.size());
        assertSame(errors.getVal(0), routeError.getCause());
        for (var route : expectedIds.entrySet()) {
          var cause = errors.get(route.getKey());
          if (route.getValue().equals(wrapper.failedId.get())) {
            assertNotNull("Missing failure for " + route.getKey(), cause);
            failedRoute = cause;
          } else {
            assertEquals(wrapper.successfulId.get(), route.getValue());
            if (lostResponse) {
              assertTrue(cause instanceof ClosedChannelException);
            } else {
              assertNull("The applied route returned normally", cause);
            }
          }
        }
        if (lostResponse) {
          System.out.printf(
              Locale.ROOT,
              "ROUTE_THROWABLES primary=%s secondary=%s%n",
              errors.getVal(0).getClass().getName(),
              errors.getVal(1).getClass().getName());
        }
      } else if (unsent) {
        assertTrue("Expected caller wrapper: " + failure, failure instanceof SolrServerException);
        failedRoute = failure.getCause();
      }
      if (unsent || lostResponse) {
        assertTrue(failedRoute instanceof SolrServerException);
        assertTrue(
            "Only the failed route was unsent",
            failedRoute.getCause() instanceof RequestNotSentException);
      } else {
        assertTrue(
            "Expected the injected Solr error: " + failedRoute,
            failedRoute instanceof SolrException);
        int expectedCode =
            switch (failureType) {
              case INVALID_STATE -> SolrException.ErrorCode.INVALID_STATE.code;
              case NOT_FOUND -> 404;
              default -> 503;
            };
        assertEquals(expectedCode, ((SolrException) failedRoute).code());
      }

      if (failureType == Failure.INVALID_STATE || failureType == Failure.NOT_FOUND) {
        new TimeOut(30, TimeUnit.SECONDS, TimeSource.NANO_TIME)
            .waitFor(
                "State lookup after the first fault",
                () -> wrapper.provider.reads.get() > wrapper.readsAtFirstFault.get());
        System.out.printf(
            Locale.ROOT,
            "ROUTE_STATE_READS fault=%s atFirstFault=%d afterFailure=%d%n",
            failureType,
            wrapper.readsAtFirstFault.get(),
            wrapper.provider.reads.get());
      }

      // A fresh request on this same client must remain usable after the state error.
      SolrDocument followUp = client.getById(COLLECTION, wrapper.successfulId.get());
      assertNotNull(followUp);
      assertEquals(counter(success), counter(followUp));
      System.out.println(
          "ROUTE_FOLLOW_UP id=" + wrapper.successfulId.get() + " counter=" + counter(followUp));

      assertEquals(1, counter(success));
      assertEquals(0, counter(failed));
      assertEquals(
          "The failed route should have been attempted once", 1, wrapper.failedAttempts.get());
      assertEquals(
          "An already applied route must not be replayed", 1, wrapper.successfulAttempts.get());
    }
  }

  private static void assertRouteWindowCause(Throwable failure) {
    boolean expected = SolrException.hasCause(failure, IOException.class);
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof SolrException solr && (solr.code() == 404 || solr.code() == 503)) {
        expected = true;
      }
    }
    assertTrue("Expected stale-route 404, 503 or transport failure: " + failure, expected);
  }

  private static Map<String, String> routeIds(
      DocCollection collection, Map<String, String> idsByShard) {
    // The route map is keyed by core URL. The LB endpoint normalizes its trailing slash.
    Map<String, String> ids = new HashMap<>();
    idsByShard.forEach((shard, id) -> ids.put(collection.getLeader(shard).getCoreUrl(), id));
    return ids;
  }

  private static void assertRouteDocuments(
      CloudSolrClient.RouteException failure, Map<String, String> expectedIds) {
    assertEquals("Planned route keys", expectedIds.keySet(), failure.getRoutes().keySet());
    failure
        .getRoutes()
        .forEach(
            (key, route) -> {
              assertTrue(route.getRequest() instanceof UpdateRequest);
              var docs = ((UpdateRequest) route.getRequest()).getDocuments();
              assertNotNull("Missing documents for " + key, docs);
              assertEquals("Documents for " + key, 1, docs.size());
              assertEquals(
                  "Document on " + key, expectedIds.get(key), docs.get(0).getFieldValue("id"));
            });
  }

  @Test
  public void testSingleShardUnsentRetryStillSucceeds() throws Exception {
    CloudSolrClient ordinaryClient = cluster.getSolrClient();
    String id = "2001";
    SolrInputDocument initial = new SolrInputDocument("id", id);
    initial.addField("counter_i", 0);
    ordinaryClient.add(COLLECTION, initial);
    ordinaryClient.commit(COLLECTION);
    AtomicReference<FailOneRouteClient> lbClient = new AtomicReference<>();
    try (CloudSolrClient client = newClient(lbClient, Failure.SINGLE_UNSENT, false)) {
      SolrInputDocument increment = new SolrInputDocument("id", id);
      increment.addField("counter_i", Map.of("inc", 1));
      client.add(COLLECTION, increment);
      SolrDocument doc = ordinaryClient.getById(COLLECTION, id);
      assertNotNull(doc);
      System.out.println(
          "SINGLE_OBSERVATION id="
              + id
              + " counter="
              + counter(doc)
              + " appliedAttempts="
              + lbClient.get().successfulAttempts.get()
              + " failedAttempts="
              + lbClient.get().failedAttempts.get());
      assertEquals(1, counter(doc));
      assertEquals(1, lbClient.get().failedAttempts.get());
      assertEquals(1, lbClient.get().successfulAttempts.get());
    }
  }

  @Test
  public void testCommitFailureDoesNotReplayCompletedUpdate() throws Exception {
    assertNonRoutableFailureDoesNotReplayCompletedUpdate(Failure.AFTER_ROUTED);
  }

  @Test
  public void testDeleteByQueryFailureDoesNotReplayCompletedUpdate() throws Exception {
    assertNonRoutableFailureDoesNotReplayCompletedUpdate(Failure.AFTER_ROUTED_DBQ);
  }

  private void assertNonRoutableFailureDoesNotReplayCompletedUpdate(Failure failureType)
      throws Exception {
    CloudSolrClient ordinaryClient = cluster.getSolrClient();
    String id = "2002";
    SolrInputDocument initial = new SolrInputDocument("id", id);
    initial.addField("counter_i", 0);
    ordinaryClient.add(COLLECTION, initial);
    ordinaryClient.commit(COLLECTION);
    AtomicReference<FailOneRouteClient> lbClient = new AtomicReference<>();
    try (CloudSolrClient client = newClient(lbClient, failureType, false)) {
      SolrInputDocument increment = new SolrInputDocument("id", id);
      increment.addField("counter_i", Map.of("inc", 1));
      UpdateRequest update = new UpdateRequest();
      update.add(increment);
      if (failureType == Failure.AFTER_ROUTED_DBQ) {
        update.deleteByQuery("id:" + id);
      } else {
        update.setAction(UpdateRequest.ACTION.COMMIT, true, true);
      }
      Exception failure = expectThrows(Exception.class, () -> client.request(update, COLLECTION));
      assertTrue(SolrException.hasCause(failure, RequestNotSentException.class));
      SolrDocument doc = ordinaryClient.getById(COLLECTION, id);
      assertNotNull(doc);
      System.out.println(
          "NON_ROUTABLE_OBSERVATION phase="
              + failureType
              + " id="
              + id
              + " counter="
              + counter(doc)
              + " appliedAttempts="
              + lbClient.get().successfulAttempts.get()
              + " phaseAttempts="
              + lbClient.get().failedAttempts.get()
              + " exception="
              + failure.getClass().getName());
      failure.printStackTrace(System.out);
      assertEquals(1, counter(doc));
      assertEquals(1, lbClient.get().failedAttempts.get());
      assertEquals(1, lbClient.get().successfulAttempts.get());
    }
  }

  private static int counter(SolrDocument doc) {
    var values = doc.getFieldValues("counter_i");
    assertNotNull(values);
    assertEquals("Expected one counter value", 1, values.size());
    Object value = values.iterator().next();
    assertTrue("Expected a numeric counter: " + value, value instanceof Number);
    return ((Number) value).intValue();
  }

  private CloudSolrClient newClient(
      AtomicReference<FailOneRouteClient> lbClient, Failure failureType, boolean parallel) {
    CountingStateProvider provider =
        new CountingStateProvider(cluster.getZkServer().getZkAddress());
    return new CloudSolrClient.Builder(provider) {
      @Override
      protected LBSolrClient createOrGetLbClient(HttpSolrClient httpClient) {
        FailOneRouteClient wrapper =
            new FailOneRouteClient(super.createOrGetLbClient(httpClient), failureType, provider);
        lbClient.set(wrapper);
        return wrapper;
      }
    }.withDefaultCollection(COLLECTION)
        .withHttpClientBuilder(new HttpJettySolrClient.Builder())
        .sendUpdatesOnlyToShardLeaders()
        .sendDirectUpdatesToShardLeadersOnly()
        .withParallelUpdates(parallel)
        .build();
  }

  /** Records a complete route map and pauses before Cloud submits either route. */
  private static class PausedRoutesUpdate extends UpdateRequest {
    final CountDownLatch selected = new CountDownLatch(1);
    final CountDownLatch release = new CountDownLatch(1);
    final AtomicReference<Set<String>> targets = new AtomicReference<>();
    final AtomicInteger selections = new AtomicInteger();

    PausedRoutesUpdate(Map<String, String> ids) {
      for (String id : ids.values()) {
        SolrInputDocument increment = new SolrInputDocument("id", id);
        increment.setField("counter_i", Map.of("inc", 1));
        add(increment);
      }
    }

    @Override
    public Map<String, LBSolrClient.Req> getRoutesToCollection(
        DocRouter router,
        DocCollection collection,
        Map<String, List<String>> urlMap,
        ModifiableSolrParams params,
        String idField) {
      Map<String, LBSolrClient.Req> routes =
          super.getRoutesToCollection(router, collection, urlMap, params, idField);
      if (selections.incrementAndGet() == 1) {
        if (routes == null) throw new IllegalStateException("Expected a routed update");
        Set<String> selectedTargets = new HashSet<>();
        for (var route : routes.values()) selectedTargets.add(route.getEndpoints().get(0).getUrl());
        targets.set(selectedTargets);
        selected.countDown();
        try {
          if (!release.await(300, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Route gate timed out");
          }
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          throw new IllegalStateException("Route gate interrupted", e);
        }
      }
      return routes;
    }
  }

  /** Mask only the cache's stale-reference signal; the real ZooKeeper watcher still runs. */
  private static class WindowStateProvider extends ZkClientClusterStateProvider {
    final String name;
    final AtomicBoolean maskInvalidation;
    final AtomicReference<ClusterState.CollectionRef> firstSource = new AtomicReference<>();
    final AtomicReference<ClusterState.CollectionRef> firstWrapper = new AtomicReference<>();

    WindowStateProvider(String zkHost, String name, boolean masked) {
      super(zkHost);
      this.name = name;
      this.maskInvalidation = new AtomicBoolean(masked);
    }

    @Override
    public ClusterState.CollectionRef getState(String collection) {
      ClusterState.CollectionRef source = super.getState(collection);
      if (source == null || !name.equals(collection)) return source;
      ClusterState.CollectionRef wrapper =
          new ClusterState.CollectionRef(null) {
            @Override
            public DocCollection get() {
              return source.get();
            }

            @Override
            public boolean isLazilyLoaded() {
              return source.isLazilyLoaded();
            }

            @Override
            public boolean isKnownStale() {
              return !maskInvalidation.get() && source.isKnownStale();
            }
          };
      firstSource.compareAndSet(null, source);
      firstWrapper.compareAndSet(null, wrapper);
      return wrapper;
    }
  }

  private static class WindowRouteClient extends LBSolrClient {
    final LBSolrClient delegate;
    final ConcurrentLinkedQueue<String> targets = new ConcurrentLinkedQueue<>();
    final ConcurrentLinkedQueue<String> outcomes = new ConcurrentLinkedQueue<>();

    WindowRouteClient(LBSolrClient delegate) {
      super(List.of());
      this.delegate = delegate;
    }

    @Override
    public Rsp request(Req route) throws SolrServerException, IOException {
      if (!(route.getRequest() instanceof UpdateRequest)) return delegate.request(route);
      String target = route.getEndpoints().get(0).getUrl();
      targets.add(target);
      try {
        Rsp response = delegate.request(route);
        outcomes.add(target + " success");
        return response;
      } catch (SolrServerException | IOException | RuntimeException e) {
        outcomes.add(target + " failure=" + e);
        throw e;
      }
    }

    @Override
    protected HttpSolrClient getClient(Endpoint endpoint) {
      throw new UnsupportedOperationException();
    }

    @Override
    public void close() {
      try {
        delegate.close();
      } finally {
        super.close();
      }
    }
  }

  private static class CountingStateProvider extends ZkClientClusterStateProvider {
    private final AtomicInteger reads = new AtomicInteger();

    private CountingStateProvider(String zkHost) {
      super(zkHost);
    }

    @Override
    public ClusterState.CollectionRef getState(String collection) {
      if (COLLECTION.equals(collection)) {
        reads.incrementAndGet();
      }
      return super.getState(collection);
    }
  }

  private enum Failure {
    NONE,
    NOT_FOUND_AFTER_WRITE,
    UNSENT,
    UNSENT_ONCE,
    INVALID_STATE,
    NOT_FOUND,
    UNAVAILABLE,
    SINGLE_UNSENT,
    APPLIED_LOSS_FIRST,
    UNSENT_FIRST,
    AFTER_ROUTED,
    AFTER_ROUTED_DBQ
  }

  private static class FailOneRouteClient extends LBSolrClient {
    private final ConcurrentLinkedQueue<String> targets = new ConcurrentLinkedQueue<>();
    private final LBSolrClient delegate;
    private final Failure failureType;
    private final CountingStateProvider provider;
    private final AtomicReference<String> successfulId = new AtomicReference<>();
    private final AtomicReference<String> failedId = new AtomicReference<>();
    private final AtomicInteger successfulAttempts = new AtomicInteger();
    private final AtomicInteger failedAttempts = new AtomicInteger();
    private final AtomicInteger readsAtFirstFault = new AtomicInteger(-1);
    private final CountDownLatch firstSuccess = new CountDownLatch(1);
    private final CountDownLatch firstUnsentFailure = new CountDownLatch(1);

    private FailOneRouteClient(
        LBSolrClient delegate, Failure failureType, CountingStateProvider provider) {
      super(List.of());
      this.delegate = delegate;
      this.failureType = failureType;
      this.provider = provider;
    }

    @Override
    public Rsp request(Req route) throws SolrServerException, IOException {
      if (!(route.getRequest() instanceof UpdateRequest)) {
        return delegate.request(route);
      }
      UpdateRequest update = (UpdateRequest) route.getRequest();
      if (failureType == Failure.NONE || failureType == Failure.NOT_FOUND_AFTER_WRITE) {
        targets.add(route.getEndpoints().get(0).getUrl());
        Rsp response = delegate.request(route);
        if (failureType == Failure.NOT_FOUND_AFTER_WRITE) {
          // Model a handler or intermediary replacing a successful response with a generic 404.
          throw new SolrException(SolrException.ErrorCode.NOT_FOUND, "after apply");
        }
        return response;
      }
      boolean nonRoutableFailure =
          failureType == Failure.AFTER_ROUTED || failureType == Failure.AFTER_ROUTED_DBQ;
      if (nonRoutableFailure && update.getDocuments() == null) {
        assertEquals(failureType == Failure.AFTER_ROUTED_DBQ, update.getDeleteQuery() != null);
        record(route, "non-routable-unsent", failedAttempts.incrementAndGet());
        throw unsent("Simulated unsent non-routable phase: " + failureType);
      }
      if (update.getDocuments() == null || update.getDocuments().size() != 1) {
        throw new IllegalStateException("Expected one document per shard");
      }
      String id = update.getDocuments().get(0).getFieldValue("id").toString();
      if (nonRoutableFailure) {
        record(route, "write", successfulAttempts.incrementAndGet());
        return delegate.request(route);
      }
      if (failureType == Failure.SINGLE_UNSENT) {
        if (failedAttempts.compareAndSet(0, 1)) {
          record(route, "unsent", 1);
          throw unsent("Simulated unsent route");
        }
        record(route, "write", successfulAttempts.incrementAndGet());
        return delegate.request(route);
      }
      successfulId.compareAndSet(null, id);
      if (id.equals(successfulId.get())) {
        if (failureType == Failure.UNSENT_FIRST) {
          awaitPhase(firstUnsentFailure, "The other shard did not report its unsent failure");
        }
        int attempt = successfulAttempts.incrementAndGet();
        record(route, "write", attempt);
        Rsp response = delegate.request(route);
        boolean loseResponse =
            failureType == Failure.APPLIED_LOSS_FIRST || failureType == Failure.UNSENT_FIRST;
        record(route, loseResponse ? "applied-response-discarded" : "applied", attempt);
        firstSuccess.countDown();
        if (loseResponse) {
          throw new ClosedChannelException();
        }
        return response;
      }
      if (failureType != Failure.UNSENT_FIRST) {
        awaitPhase(firstSuccess, "The other shard did not complete");
      }
      failedId.set(id);
      readsAtFirstFault.compareAndSet(-1, provider.reads.get());
      int attempt = failedAttempts.incrementAndGet();
      if (failureType == Failure.UNSENT_ONCE && attempt > 1) {
        record(route, "retry-write", attempt);
        Rsp response = delegate.request(route);
        record(route, "retry-applied", attempt);
        return response;
      }
      record(route, failureType.name(), attempt);
      if (failureType == Failure.UNSENT
          || failureType == Failure.UNSENT_ONCE
          || failureType == Failure.APPLIED_LOSS_FIRST
          || failureType == Failure.UNSENT_FIRST) {
        firstUnsentFailure.countDown();
        throw unsent("Simulated unsent attempt on the second route");
      }
      throw new SolrException(
          switch (failureType) {
            case INVALID_STATE -> SolrException.ErrorCode.INVALID_STATE;
            case NOT_FOUND -> SolrException.ErrorCode.NOT_FOUND;
            default -> SolrException.ErrorCode.SERVICE_UNAVAILABLE;
          },
          "Simulated failed route");
    }

    private static void awaitPhase(CountDownLatch phase, String message)
        throws SolrServerException {
      try {
        if (!phase.await(30, TimeUnit.SECONDS)) {
          throw new IllegalStateException(message);
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new SolrServerException(e);
      }
    }

    private static SolrServerException unsent(String message) {
      return new SolrServerException(
          message,
          new RequestNotSentException("Request was not sent", new IOException("test failure")));
    }

    private void record(Req route, String outcome, int attempt) {
      UpdateRequest update = (UpdateRequest) route.getRequest();
      Object id =
          update.getDocuments() == null ? "-" : update.getDocuments().get(0).getFieldValue("id");
      System.out.printf(
          Locale.ROOT,
          "ROUTE_ATTEMPT timeNs=%d fault=%s id=%s endpoints=%s attempt=%d outcome=%s%n",
          System.nanoTime(),
          failureType,
          id,
          route.getEndpoints(),
          attempt,
          outcome);
    }

    @Override
    protected HttpSolrClient getClient(Endpoint endpoint) {
      throw new UnsupportedOperationException();
    }

    @Override
    public void close() {
      try {
        delegate.close();
      } finally {
        super.close();
      }
    }
  }
}
