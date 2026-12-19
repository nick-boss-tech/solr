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

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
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
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.jetty.HttpListenerFactory.RequestResponseListener;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.cloud.DocCollection;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.params.CommonParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.util.TimeOut;
import org.eclipse.jetty.client.Request;
import org.eclipse.jetty.client.Result;
import org.junit.BeforeClass;
import org.junit.Test;

/** Paired delivery controls using the real synchronous load balancer and two live replicas. */
@SuppressSSL
public class ReplicaFailoverSafetyTest extends SolrCloudTestCase {
  private static final String COLLECTION = "replica_failover";
  private static final String SPLIT_COLLECTION = "split_unavailable";
  private static final AtomicInteger NEXT_ID = new AtomicInteger(810000);

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2).addConfig("conf", TEST_COLL1_CONF()).configure();
    CollectionAdminRequest.createCollection(COLLECTION, "conf", 1, 2)
        .withProperty("config", "solrconfig-tlog.xml")
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(COLLECTION, 1, 2);
    CollectionAdminRequest.createCollection(SPLIT_COLLECTION, "conf", 2, 1)
        .withProperty("config", "solrconfig-tlog.xml")
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(SPLIT_COLLECTION, 2, 2);
  }

  @Test
  public void testRefusedFirstEndpointRecoversAtAlternate() throws Exception {
    checkRefusal(true);
  }

  @Test
  public void testRefusalWithOneAttemptDoesNotReachAlternate() throws Exception {
    checkRefusal(false);
  }

  private void checkRefusal(boolean allowAlternate) throws Exception {
    Replica leader = leader();
    Replica follower = follower(leader);
    String id = nextId();
    try (HttpJettySolrClient reader = direct(leader);
        ResponseGateProxy proxy = new ResponseGateProxy(URI.create(leader.getBaseUrl()))) {
      seed(reader, leader, id);
      LBSolrClient.Endpoint first = new LBSolrClient.Endpoint(proxy.url(), leader.getCoreName());
      LBSolrClient.Endpoint alternate =
          new LBSolrClient.Endpoint(follower.getBaseUrl(), follower.getCoreName());
      Traffic traffic = new Traffic();
      proxy.cutNetwork();
      try (HttpJettySolrClient http = observedClient(traffic);
          LBSolrClient lb = new LBSolrClient.Builder<>(http).build()) {
        LBSolrClient.Req req =
            new LBSolrClient.Req(increment(id), List.of(first, alternate), allowAlternate ? 2 : 1);
        Exception failure = null;
        LBSolrClient.Rsp response = null;
        try {
          response = lb.request(req);
        } catch (Exception e) {
          failure = e;
        }
        int observed = counter(reader, leader, id);
        List<Attempt> attempts = List.copyOf(traffic.attempts);
        assertFalse("No first HTTP attempt was observed", attempts.isEmpty());
        assertTrue(
            "First HTTP attempt did not complete",
            attempts.get(0).completed.await(10, TimeUnit.SECONDS));
        System.out.println(
            "FAILOVER_REFUSAL alternate="
                + allowAlternate
                + " attempts="
                + attempts
                + " response="
                + (response == null ? null : response.getServer())
                + " failure="
                + failure
                + " leaderCounter="
                + observed);
        if (failure != null) failure.printStackTrace(System.out);
        assertEquals(allowAlternate ? 2 : 1, attempts.size());
        assertEquals(URI.create(first.getBaseUrl()).getPort(), attempts.get(0).uri.getPort());
        assertEquals(
            "A refused fresh connection cannot commit request headers",
            0,
            attempts.get(0).commits.get());
        assertTrue(
            "Expected a refused connection or unsent marker",
            attempts.get(0).failure != null
                && (SolrException.hasCause(attempts.get(0).failure, ConnectException.class)
                    || SolrException.hasCause(
                        attempts.get(0).failure, RequestNotSentException.class)));
        if (allowAlternate) {
          assertNull("The alternate replica should accept the update", failure);
          assertNotNull(response);
          assertEquals(alternate.getUrl(), response.getServer());
          assertEquals(URI.create(alternate.getBaseUrl()).getPort(), attempts.get(1).uri.getPort());
          assertEquals(1, observed);
        } else {
          assertNotNull("Disabling the alternate must expose the refusal", failure);
          assertNull(response);
          assertEquals(0, observed);
        }
      }
    }
  }

  @Test
  public void testAppliedUpdateWithLostResponseIsNotReplayed() throws Exception {
    Replica leader = leader();
    Replica follower = follower(leader);
    String id = nextId();
    ExecutorService executor =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(
            new SolrNamedThreadFactory("failover-request"));
    Future<?> request = null;
    try (HttpJettySolrClient reader = direct(leader);
        ResponseGateProxy proxy = new ResponseGateProxy(URI.create(leader.getBaseUrl()))) {
      seed(reader, leader, id);
      LBSolrClient.Endpoint first = new LBSolrClient.Endpoint(proxy.url(), leader.getCoreName());
      LBSolrClient.Endpoint alternate =
          new LBSolrClient.Endpoint(follower.getBaseUrl(), follower.getCoreName());
      Traffic traffic = new Traffic();
      try (HttpJettySolrClient http = observedClient(traffic);
          LBSolrClient lb = new LBSolrClient.Builder<>(http).build()) {
        lb.request(new LBSolrClient.Req(new UpdateRequest().add("id", nextId()), List.of(first)));
        assertEquals("Expected one established connection", 1, proxy.accepted.get());
        traffic.attempts.clear();
        proxy.holdResponses();
        request =
            executor.submit(
                () -> lb.request(new LBSolrClient.Req(increment(id), List.of(first, alternate))));
        new TimeOut(20, TimeUnit.SECONDS, TimeSource.NANO_TIME)
            .waitFor(
                "The update was not applied while its response was held",
                () -> {
                  try {
                    return counter(reader, leader, id) == 1;
                  } catch (Exception e) {
                    throw new RuntimeException(e);
                  }
                });
        assertFalse("The caller must still be waiting for the held response", request.isDone());
        assertEquals("Target must reuse the warmed connection", 1, proxy.accepted.get());
        assertEquals(1, traffic.attempts.size());
        Attempt firstAttempt = traffic.attempts.peek();
        assertNotNull(firstAttempt);
        assertTrue(
            "The applied request must have committed headers", firstAttempt.commits.get() > 0);
        proxy.cutNetwork();
        Future<?> submitted = request;
        ExecutionException failure =
            expectThrows(ExecutionException.class, () -> submitted.get(15, TimeUnit.SECONDS));
        int observed = counter(reader, leader, id);
        List<Attempt> attempts = List.copyOf(traffic.attempts);
        System.out.println(
            "FAILOVER_LOSS attempts="
                + attempts
                + " failure="
                + failure
                + " leaderCounter="
                + observed);
        failure.printStackTrace(System.out);
        assertFalse(
            "An applied update cannot be described as unsent",
            SolrException.hasCause(failure, RequestNotSentException.class));
        assertEquals("No automatic attempt may reach the alternate", 1, attempts.size());
        assertEquals(URI.create(first.getBaseUrl()).getPort(), attempts.get(0).uri.getPort());
        assertEquals("Read before any caller retry", 1, observed);
      }
    } finally {
      if (request != null) request.cancel(true);
      executor.shutdownNow();
      assertTrue("Request thread must terminate", executor.awaitTermination(15, TimeUnit.SECONDS));
    }
  }

  @Test
  public void testAnyReplicaSelectionWithoutPreference() throws Exception {
    Replica leader = leader();
    Replica follower = follower(leader);
    Traffic traffic = new Traffic();
    try (HttpJettySolrClient reader = direct(leader);
        CloudSolrClient client =
            new CloudSolrClient.Builder(cluster.getZkServer().getZkAddress())
                .withDefaultCollection(COLLECTION)
                .withParallelUpdates(false)
                .sendUpdatesToAnyReplica()
                .sendDirectUpdatesToAnyShardReplica()
                .withHttpClientBuilder(
                    new HttpJettySolrClient.Builder()
                        .withListenerFactories(List.of(traffic::newListener)))
                .build()) {
      List<Integer> selected = new ArrayList<>();
      for (int i = 0; i < 10; i++) {
        String id = nextId();
        seed(reader, leader, id);
        traffic.attempts.clear();
        client.request(increment(id), COLLECTION);
        assertEquals(1, counter(reader, leader, id));
        assertEquals("Healthy update must issue one request", 1, traffic.attempts.size());
        int port = traffic.attempts.peek().uri.getPort();
        assertTrue(
            "Selected endpoint must belong to this shard",
            port == URI.create(leader.getBaseUrl()).getPort()
                || port == URI.create(follower.getBaseUrl()).getPort());
        selected.add(port);
      }
      // Both replicas are eligible. No claim that ten random choices must visit both.
      System.out.println("FAILOVER_RANDOMIZED firstPorts=" + selected);
    }
  }

  /**
   * A one-shot, pre-send 503 at the Cloud/LB boundary exposes the availability cost of the guard.
   * This is a controlled SolrException, not an actual server shutdown.
   */
  @Test
  public void testFirstRouteUnavailableStopsBeforeEitherShard() throws Exception {
    var collection = getCollectionState(SPLIT_COLLECTION);
    Map<String, String> ids = new HashMap<>();
    for (int i = 0; i < 100 && ids.size() < 2; i++) {
      String id = nextId();
      String shard =
          collection.getRouter().getTargetSlice(id, null, null, null, collection).getName();
      ids.putIfAbsent(shard, id);
    }
    assertEquals(2, ids.size());
    UpdateRequest update = new UpdateRequest();
    for (var entry : ids.entrySet()) {
      Replica shardLeader = collection.getLeader(entry.getKey());
      try (HttpJettySolrClient reader = direct(shardLeader)) {
        seed(reader, shardLeader, entry.getValue());
      }
      update.add(increment(entry.getValue()).getDocuments().get(0));
    }
    AtomicReference<FirstUnavailableLb> wrapper = new AtomicReference<>();
    try (CloudSolrClient client =
        new CloudSolrClient.Builder(cluster.getZkServer().getZkAddress()) {
          @Override
          protected LBSolrClient createOrGetLbClient(HttpSolrClient http) {
            FirstUnavailableLb lb = new FirstUnavailableLb(super.createOrGetLbClient(http));
            wrapper.set(lb);
            return lb;
          }
        }.withDefaultCollection(SPLIT_COLLECTION)
            .withHttpClientBuilder(new HttpJettySolrClient.Builder())
            .sendUpdatesOnlyToShardLeaders()
            .sendDirectUpdatesToShardLeadersOnly()
            .withParallelUpdates(false)
            .build()) {
      Exception failure = null;
      try {
        client.request(update, SPLIT_COLLECTION);
      } catch (Exception e) {
        failure = e;
      }
      Map<String, Integer> observed = new HashMap<>();
      for (var entry : ids.entrySet()) {
        Replica shardLeader = collection.getLeader(entry.getKey());
        try (HttpJettySolrClient reader = direct(shardLeader)) {
          observed.put(entry.getKey(), counter(reader, shardLeader, entry.getValue()));
        }
      }
      System.out.println(
          "FAILOVER_503 attempts="
              + wrapper.get().attempts
              + " counters="
              + observed
              + " callerFailure="
              + failure);
      if (failure != null) failure.printStackTrace(System.out);
      assertNotNull("The candidate should stop the split update", failure);
      assertTrue("Expected the controlled 503", failure instanceof SolrException);
      assertEquals(503, ((SolrException) failure).code());
      assertEquals("No route was sent to a server", 1, wrapper.get().attempts.get());
      assertTrue(
          "No shard should have applied the update",
          observed.values().stream().allMatch(value -> value == 0));
    }
  }

  @Test
  public void testInterruptedParallelWriteMayFinishWithoutReplay() throws Exception {
    assertParallelWriteWhileRoutesAreHeld(true);
  }

  @Test
  public void testParallelWriteWithHeldRoutesCompletesNormally() throws Exception {
    assertParallelWriteWhileRoutesAreHeld(false);
  }

  private void assertParallelWriteWhileRoutesAreHeld(boolean interruptCaller) throws Exception {
    DocCollection collection = getCollectionState(SPLIT_COLLECTION);
    Map<String, String> originalIds = idsForSplitCollection(collection);
    Map<String, String> followUpIds = idsForSplitCollection(collection);
    for (String shard : List.of("shard1", "shard2")) {
      Replica leader = collection.getLeader(shard);
      assertNotNull(leader);
      try (HttpJettySolrClient reader = direct(leader)) {
        seed(reader, leader, originalIds.get(shard));
        seed(reader, leader, followUpIds.get(shard));
      }
    }

    String appliedCore = collection.getLeader("shard1").getCoreName();
    String pendingCore = collection.getLeader("shard2").getCoreName();
    Traffic traffic = new Traffic();
    AtomicReference<InterruptedRoutesLb> wrapper = new AtomicReference<>();
    AtomicReference<Thread> caller = new AtomicReference<>();
    ExecutorService executor =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("cloud-caller"));
    try (CloudSolrClient client =
        new CloudSolrClient.Builder(cluster.getZkServer().getZkAddress()) {
          @Override
          protected LBSolrClient createOrGetLbClient(HttpSolrClient http) {
            var lb =
                new InterruptedRoutesLb(super.createOrGetLbClient(http), appliedCore, pendingCore);
            wrapper.set(lb);
            return lb;
          }
        }.withDefaultCollection(SPLIT_COLLECTION)
            .withHttpClientBuilder(
                new HttpJettySolrClient.Builder()
                    .withConnectionTimeout(10, TimeUnit.SECONDS)
                    .withIdleTimeout(30, TimeUnit.SECONDS)
                    .withListenerFactories(List.of(traffic::newListener)))
            .sendUpdatesOnlyToShardLeaders()
            .sendDirectUpdatesToShardLeadersOnly()
            .withParallelUpdates(true)
            .build()) {
      InterruptedRoutesLb lb = wrapper.get();
      assertNotNull(lb);
      Future<CallerOutcome> result = null;
      try {
        result =
            executor.submit(
                () -> {
                  caller.set(Thread.currentThread());
                  try {
                    client.request(splitIncrements(originalIds), SPLIT_COLLECTION);
                    return new CallerOutcome(null, Thread.currentThread().isInterrupted());
                  } catch (Exception e) {
                    return new CallerOutcome(e, Thread.currentThread().isInterrupted());
                  }
                });
        assertTrue("Applied reply was not held", lb.appliedReplyHeld.await(30, TimeUnit.SECONDS));
        assertTrue("Other route was not held", lb.pendingBeforeSend.await(30, TimeUnit.SECONDS));
        assertFalse("Caller must still be waiting", result.isDone());
        Map<String, Integer> before = splitCounters(collection, originalIds);
        assertEquals(Map.of("shard1", 1, "shard2", 0), before);
        List<Attempt> beforeAttempts = List.copyOf(traffic.attempts);
        assertEquals("Only the applied route may have reached HTTP", 1, beforeAttempts.size());
        assertTrue(
            "Applied HTTP attempt did not complete",
            beforeAttempts.get(0).completed.await(10, TimeUnit.SECONDS));
        assertTrue(beforeAttempts.get(0).uri.getPath().contains("/" + appliedCore + "/update"));
        assertEquals(2, lb.routes.size());
        assertEquals(Set.of(appliedCore, pendingCore), Set.copyOf(lb.routes));

        CallerOutcome outcome = null;
        if (interruptCaller) {
          caller.get().interrupt();
          outcome = result.get(15, TimeUnit.SECONDS);
          assertNotNull("Interrupted caller must fail", outcome.failure);
          assertTrue(
              "Expected SolrServerException: " + outcome.failure,
              outcome.failure instanceof SolrServerException);
          assertTrue(
              "Expected an InterruptedException in the caller failure",
              SolrException.hasCause(outcome.failure, InterruptedException.class));
          assertTrue("Caller must retain its interrupt status", outcome.interrupted);
          assertEquals("Neither held route has returned", 2, lb.originalRoutesDone.getCount());
          assertEquals(before, splitCounters(collection, originalIds));
          assertEquals("No additional HTTP send before release", 1, traffic.attempts.size());
        }
        System.out.println(
            "FAILOVER_INTERRUPT phase=before-release interrupted="
                + interruptCaller
                + " routes="
                + lb.routes
                + " endpoints="
                + lb.routeEndpoints
                + " http="
                + beforeAttempts
                + " counters="
                + before
                + " callerFailure="
                + (outcome == null ? null : outcome.failure)
                + " callerInterruptFlag="
                + (outcome == null ? null : outcome.interrupted));
        if (outcome != null && outcome.failure != null) outcome.failure.printStackTrace(System.out);

        lb.releaseRoutes();
        assertTrue(
            "Original routes did not finish", lb.originalRoutesDone.await(30, TimeUnit.SECONDS));
        if (!interruptCaller) {
          outcome = result.get(15, TimeUnit.SECONDS);
          assertNull("Uninterrupted caller should succeed", outcome.failure);
          assertFalse(outcome.interrupted);
        }
        assertTrue("Original route failures: " + lb.failures, lb.failures.isEmpty());
        Map<String, Integer> after = splitCounters(collection, originalIds);
        List<Attempt> afterAttempts = List.copyOf(traffic.attempts);
        for (Attempt attempt : afterAttempts) {
          assertTrue("HTTP attempt did not finish", attempt.completed.await(10, TimeUnit.SECONDS));
        }
        System.out.println(
            "FAILOVER_INTERRUPT phase=after-release interrupted="
                + interruptCaller
                + " routes="
                + lb.routes
                + " endpoints="
                + lb.routeEndpoints
                + " http="
                + afterAttempts
                + " counters="
                + after);
        assertEquals(Map.of("shard1", 1, "shard2", 1), after);
        assertEquals("No original shard may be replayed", 2, lb.routes.size());
        assertEquals(
            "No hidden HTTP attempt may replay an original route", 2, afterAttempts.size());
        assertTrue(
            "The held route must reach HTTP after release: " + afterAttempts,
            afterAttempts.stream()
                .anyMatch(
                    attempt -> attempt.uri.getPath().contains("/" + pendingCore + "/update")));

        client.request(splitIncrements(followUpIds), SPLIT_COLLECTION);
        Map<String, Integer> followUp = splitCounters(collection, followUpIds);
        System.out.println(
            "FAILOVER_INTERRUPT phase=follow-up routes="
                + lb.routes
                + " endpoints="
                + lb.routeEndpoints
                + " http="
                + traffic.attempts
                + " counters="
                + followUp);
        assertEquals(Map.of("shard1", 1, "shard2", 1), followUp);
        assertEquals("Follow-up should submit one route per shard", 4, lb.routes.size());
        assertEquals(
            "Follow-up should send one HTTP request per shard", 4, traffic.attempts.size());
        assertEquals(
            "The original write must remain applied once",
            after,
            splitCounters(collection, originalIds));
      } finally {
        lb.releaseRoutes();
        if (result != null && !result.isDone()) result.cancel(true);
      }
    } finally {
      executor.shutdownNow();
      assertTrue("Caller thread must terminate", executor.awaitTermination(15, TimeUnit.SECONDS));
    }
  }

  private static Map<String, String> idsForSplitCollection(DocCollection collection) {
    Map<String, String> ids = new HashMap<>();
    for (int i = 0; i < 100 && ids.size() < 2; i++) {
      String id = nextId();
      String shard =
          collection.getRouter().getTargetSlice(id, null, null, null, collection).getName();
      ids.putIfAbsent(shard, id);
    }
    assertEquals("Expected IDs on both shards", 2, ids.size());
    return ids;
  }

  private static UpdateRequest splitIncrements(Map<String, String> ids) {
    UpdateRequest request = new UpdateRequest();
    for (String id : ids.values()) {
      request.add(increment(id).getDocuments().get(0));
    }
    return request;
  }

  private static Map<String, Integer> splitCounters(
      DocCollection collection, Map<String, String> ids) throws Exception {
    Map<String, Integer> values = new HashMap<>();
    for (var entry : ids.entrySet()) {
      Replica leader = collection.getLeader(entry.getKey());
      try (HttpJettySolrClient reader = direct(leader)) {
        values.put(entry.getKey(), counter(reader, leader, entry.getValue()));
      }
    }
    return values;
  }

  private static final class CallerOutcome {
    final Exception failure;
    final boolean interrupted;

    CallerOutcome(Exception failure, boolean interrupted) {
      this.failure = failure;
      this.interrupted = interrupted;
    }
  }

  /** Holds a real response at the LB boundary and the other submitted route before its send. */
  private static final class InterruptedRoutesLb extends LBSolrClient {
    private final LBSolrClient delegate;
    private final String appliedCore;
    private final String pendingCore;
    private final AtomicBoolean appliedGated = new AtomicBoolean();
    private final AtomicBoolean pendingGated = new AtomicBoolean();
    private final CountDownLatch release = new CountDownLatch(1);
    final CountDownLatch appliedReplyHeld = new CountDownLatch(1);
    final CountDownLatch pendingBeforeSend = new CountDownLatch(1);
    final CountDownLatch originalRoutesDone = new CountDownLatch(2);
    final Queue<String> routes = new ConcurrentLinkedQueue<>();
    final Queue<String> routeEndpoints = new ConcurrentLinkedQueue<>();
    final Queue<Throwable> failures = new ConcurrentLinkedQueue<>();

    InterruptedRoutesLb(LBSolrClient delegate, String appliedCore, String pendingCore) {
      super(List.of());
      this.delegate = delegate;
      this.appliedCore = appliedCore;
      this.pendingCore = pendingCore;
    }

    @Override
    public Rsp request(Req req) throws SolrServerException, IOException {
      String core = req.getEndpoints().get(0).getCore();
      routes.add(core);
      routeEndpoints.add(req.getEndpoints().toString());
      boolean holdApplied = appliedCore.equals(core) && appliedGated.compareAndSet(false, true);
      boolean holdPending = pendingCore.equals(core) && pendingGated.compareAndSet(false, true);
      try {
        if (holdPending) {
          pendingBeforeSend.countDown();
          awaitRelease();
        }
        Rsp response = delegate.request(req);
        if (holdApplied) {
          appliedReplyHeld.countDown();
          awaitRelease();
        }
        return response;
      } catch (SolrServerException | IOException | RuntimeException e) {
        if (holdApplied || holdPending) failures.add(e);
        throw e;
      } finally {
        if (holdApplied || holdPending) originalRoutesDone.countDown();
      }
    }

    private void awaitRelease() throws IOException {
      try {
        if (!release.await(60, TimeUnit.SECONDS)) throw new IOException("Route gate timed out");
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IOException("Route worker interrupted", e);
      }
    }

    void releaseRoutes() {
      release.countDown();
    }

    @Override
    protected HttpSolrClient getClient(Endpoint endpoint) {
      throw new UnsupportedOperationException();
    }

    @Override
    public void close() {
      releaseRoutes();
      try {
        delegate.close();
      } finally {
        super.close();
      }
    }
  }

  private static final class FirstUnavailableLb extends LBSolrClient {
    private final LBSolrClient delegate;
    private final AtomicInteger attempts = new AtomicInteger();

    FirstUnavailableLb(LBSolrClient delegate) {
      super(List.of());
      this.delegate = delegate;
    }

    @Override
    public Rsp request(Req req) throws SolrServerException, IOException {
      int attempt = attempts.incrementAndGet();
      System.out.println(
          "FAILOVER_503_ROUTE attempt=" + attempt + " endpoints=" + req.getEndpoints());
      if (attempt == 1) {
        throw new SolrException(
            SolrException.ErrorCode.SERVICE_UNAVAILABLE, "controlled pre-send 503");
      }
      return delegate.request(req);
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

  private static Replica leader() {
    Replica replica = getCollectionState(COLLECTION).getLeader("shard1");
    assertNotNull(replica);
    return replica;
  }

  private static Replica follower(Replica leader) {
    return getCollectionState(COLLECTION).getSlice("shard1").getReplicas().stream()
        .filter(replica -> !replica.getName().equals(leader.getName()))
        .findFirst()
        .orElseThrow();
  }

  private static String nextId() {
    return Integer.toString(NEXT_ID.getAndIncrement());
  }

  private static HttpJettySolrClient direct(Replica replica) {
    return new HttpJettySolrClient.Builder(replica.getBaseUrl()).build();
  }

  private static HttpJettySolrClient observedClient(Traffic traffic) {
    return new HttpJettySolrClient.Builder()
        .withConnectionTimeout(10, TimeUnit.SECONDS)
        .withIdleTimeout(30, TimeUnit.SECONDS)
        .withListenerFactories(List.of(traffic::newListener))
        .build();
  }

  private static void seed(HttpJettySolrClient reader, Replica leader, String id) throws Exception {
    SolrInputDocument doc = new SolrInputDocument("id", id);
    doc.addField("counter_i", 0);
    reader.add(leader.getCoreName(), doc);
    assertEquals(0, counter(reader, leader, id));
  }

  private static UpdateRequest increment(String id) {
    SolrInputDocument doc = new SolrInputDocument("id", id);
    doc.addField("counter_i", Map.of("inc", 1));
    return new UpdateRequest().add(doc);
  }

  private static int counter(HttpJettySolrClient reader, Replica leader, String id)
      throws Exception {
    SolrDocument doc =
        reader.getById(
            leader.getCoreName(), id, new ModifiableSolrParams().set(CommonParams.DISTRIB, false));
    assertNotNull(doc);
    var values = doc.getFieldValues("counter_i");
    assertNotNull(values);
    assertEquals("Expected one counter value", 1, values.size());
    Object value = values.iterator().next();
    assertTrue("Expected a numeric counter: " + value, value instanceof Number);
    return ((Number) value).intValue();
  }

  private static final class Attempt {
    final URI uri;
    final AtomicInteger commits = new AtomicInteger();
    final CountDownLatch completed = new CountDownLatch(1);
    volatile Throwable failure;

    Attempt(URI uri) {
      this.uri = uri;
    }

    @Override
    public String toString() {
      return uri + " commits=" + commits.get() + " failure=" + failure;
    }
  }

  private static final class Traffic {
    final Queue<Attempt> attempts = new ConcurrentLinkedQueue<>();

    RequestResponseListener newListener() {
      return new RequestResponseListener() {
        private Attempt attempt;

        @Override
        public void onQueued(Request request) {
          if (!request.getURI().getPath().endsWith("/update")) return;
          attempt = new Attempt(request.getURI());
          attempts.add(attempt);
          request.onRequestCommit(r -> attempt.commits.incrementAndGet());
        }

        @Override
        public void onComplete(Result result) {
          if (attempt != null) {
            attempt.failure = result.getFailure();
            System.out.println("FAILOVER_ATTEMPT " + attempt);
            attempt.completed.countDown();
          }
        }
      };
    }
  }

  /** TCP gate that forwards requests but holds all response bytes, including on new connections. */
  private static final class ResponseGateProxy implements Closeable {
    private final URI target;
    private final ServerSocket server;
    private final ExecutorService workers =
        ExecutorUtil.newMDCAwareCachedThreadPool("failover-proxy");
    private final List<Socket> sockets = new ArrayList<>();
    private final AtomicReference<CountDownLatch> responseGate =
        new AtomicReference<>(new CountDownLatch(0));
    final AtomicInteger accepted = new AtomicInteger();
    private volatile boolean closed;

    ResponseGateProxy(URI target) throws IOException {
      this.target = target;
      server = new ServerSocket();
      server.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0));
      workers.submit(this::accept);
    }

    String url() {
      return "http://127.0.0.1:" + server.getLocalPort() + target.getPath();
    }

    void holdResponses() {
      responseGate.set(new CountDownLatch(1));
    }

    private void accept() {
      while (!closed) {
        Socket inbound = null;
        Socket outbound = null;
        try {
          inbound = server.accept();
          outbound = new Socket();
          outbound.connect(new InetSocketAddress(target.getHost(), target.getPort()), 3000);
          synchronized (sockets) {
            if (closed) {
              inbound.close();
              outbound.close();
              return;
            }
            sockets.add(inbound);
            sockets.add(outbound);
            accepted.incrementAndGet();
          }
          Socket input = inbound;
          Socket output = outbound;
          workers.submit(() -> pump(input, output, false));
          workers.submit(() -> pump(output, input, true));
        } catch (IOException e) {
          closeQuietly(inbound);
          closeQuietly(outbound);
          if (!closed) System.out.println("DELIVERY_PROXY accept_failure=" + e);
        }
      }
    }

    private void pump(Socket source, Socket destination, boolean response) {
      try {
        InputStream in = source.getInputStream();
        OutputStream out = destination.getOutputStream();
        byte[] bytes = new byte[8192];
        int count;
        while ((count = in.read(bytes)) != -1) {
          if (response) responseGate.get().await();
          out.write(bytes, 0, count);
        }
      } catch (IOException e) {
        if (!closed)
          System.out.println("DELIVERY_PROXY pump_failure response=" + response + " error=" + e);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      } finally {
        closeQuietly(source);
        closeQuietly(destination);
      }
    }

    @Override
    public void close() throws IOException {
      cutNetwork();
    }

    /** Stop listening and sever established connections while the test is still running. */
    void cutNetwork() throws IOException {
      if (closed) return;
      closed = true;
      server.close();
      synchronized (sockets) {
        for (Socket socket : sockets) closeQuietly(socket);
      }
      responseGate.get().countDown();
      workers.shutdownNow();
      try {
        if (!workers.awaitTermination(10, TimeUnit.SECONDS)) {
          throw new IOException("proxy worker threads did not terminate");
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IOException("interrupted while closing proxy", e);
      }
    }

    private static void closeQuietly(Socket socket) {
      if (socket != null) {
        try {
          socket.close();
        } catch (IOException ignored) {
        }
      }
    }
  }
}
