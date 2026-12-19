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
import java.nio.channels.ClosedChannelException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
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
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.cloud.ClusterState;
import org.apache.solr.common.cloud.DocCollection;
import org.apache.solr.common.params.CommonParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.util.TimeOut;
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
    Map<String, String> idsByShard = new HashMap<>();
    for (int i = 0; i < 100 && idsByShard.size() < 2; i++) {
      // The collection1 test schema copies id to numeric fields.
      String id = Integer.toString(1000 + i);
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
      if (failureType == Failure.UNSENT_ONCE && failure == null) {
        // A successful recovery must complete B without incrementing A again.
        assertEquals("A completed shard must be incremented only once", 1, counter(success));
        assertEquals(1, wrapper.successfulAttempts.get());
        assertEquals(1, counter(failed));
        assertEquals("One unsent attempt and one retry", 2, wrapper.failedAttempts.get());
        return;
      }
      assertNotNull("Expected the injected route failure", failure);
      boolean unsent = failureType == Failure.UNSENT || failureType == Failure.UNSENT_ONCE;
      if (unsent) {
        assertTrue(SolrException.hasCause(failure, RequestNotSentException.class));
      }
      if (parallel) {
        assertTrue(failure instanceof CloudSolrClient.RouteException);
      } else if (unsent) {
        assertTrue(failure instanceof SolrServerException);
      } else {
        assertTrue(failure instanceof SolrException);
      }
      if (failureType == Failure.APPLIED_LOSS_FIRST || failureType == Failure.UNSENT_FIRST) {
        CloudSolrClient.RouteException routeError = (CloudSolrClient.RouteException) failure;
        assertEquals(
            "Both route failures should be available to the caller",
            2,
            routeError.getThrowables().size());
        Throwable first = routeError.getThrowables().getVal(0);
        Throwable second = routeError.getThrowables().getVal(1);
        assertTrue(
            List.of(first, second).stream()
                .anyMatch(error -> SolrException.hasCause(error, ClosedChannelException.class)));
        assertTrue(
            List.of(first, second).stream()
                .anyMatch(error -> SolrException.hasCause(error, RequestNotSentException.class)));
        // The order in which the futures are collected can differ from completion order.
        System.out.printf(
            Locale.ROOT,
            "ROUTE_THROWABLES primary=%s secondary=%s%n",
            first.getClass().getName(),
            second.getClass().getName());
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
