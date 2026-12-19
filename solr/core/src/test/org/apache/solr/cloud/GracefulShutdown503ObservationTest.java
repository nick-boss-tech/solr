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
import java.lang.reflect.Field;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.impl.CloudSolrClient;
import org.apache.solr.client.solrj.impl.HttpSolrClient;
import org.apache.solr.client.solrj.impl.LBSolrClient;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.jetty.HttpListenerFactory.RequestResponseListener;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.QueryRequest;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.params.CommonParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.core.SolrCore;
import org.apache.solr.embedded.JettySolrRunner;
import org.apache.solr.handler.component.SearchHandler;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.response.SolrQueryResponse;
import org.apache.solr.util.TimeOut;
import org.eclipse.jetty.client.Connection;
import org.eclipse.jetty.client.Request;
import org.eclipse.jetty.client.Result;
import org.eclipse.jetty.http.HttpVersion;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.handler.GracefulHandler;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Observe an actual Jetty graceful stop, without replacing its response with a test exception. */
@SuppressSSL
public class GracefulShutdown503ObservationTest extends SolrCloudTestCase {
  private static final String COLLECTION = "shutdown_503";
  private static final String TRACE_HEADER = "X-Solr-Shutdown-Trace";

  @Before
  public void setupCluster() throws Exception {
    configureCluster(2)
        .withJettyConfig(builder -> builder.enableGracefulShutdown(true))
        .addConfig("conf", TEST_COLL1_CONF())
        .configure();
    CollectionAdminRequest.createCollection(COLLECTION, "conf", 2, 2)
        .withProperty("config", "solrconfig-tlog.xml")
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(COLLECTION, 2, 4);
  }

  @After
  public void stopCluster() throws Exception {
    shutdownCluster();
  }

  @Test
  public void testSingleRouteDuringActualGracefulStop() throws Exception {
    observe(false);
  }

  @Test
  public void testSplitUpdateDuringActualGracefulStop() throws Exception {
    observe(true);
  }

  private void observe(boolean split) throws Exception {
    var state = getCollectionState(COLLECTION);
    Replica leader = state.getLeader("shard1");
    assertNotNull(leader);
    Replica follower =
        state.getSlice("shard1").getReplicas().stream()
            .filter(replica -> !replica.getName().equals(leader.getName()))
            .findFirst()
            .orElseThrow();
    assertNotEquals(leader.getNodeName(), follower.getNodeName());
    JettySolrRunner stoppingNode = cluster.getReplicaJetty(follower);
    Server server = serverOf(stoppingNode);
    assertTrue(
        "Expected the production-style graceful handler",
        server.getHandler() instanceof GracefulHandler);
    GracefulHandler graceful = (GracefulHandler) server.getHandler();
    assertFalse(graceful.isShutdown());

    CountDownLatch entered = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    try (SolrCore core = stoppingNode.getCoreContainer().getCore(follower.getCoreName())) {
      assertNotNull(core);
      BlockingSearchHandler handler = new BlockingSearchHandler(entered, release);
      handler.inform(core);
      core.registerRequestHandler("/shutdown_hold", handler);
    }

    Map<String, String> ids = new HashMap<>();
    for (int i = 0; i < 200 && ids.size() < 2; i++) {
      String id = Integer.toString(970001 + i);
      String shard = state.getRouter().getTargetSlice(id, null, null, null, state).getName();
      ids.putIfAbsent(shard, id);
    }
    assertEquals("Need one ID on each shard", 2, ids.size());
    Map<String, Replica> survivors = new HashMap<>();
    for (String shard : ids.keySet()) {
      Replica survivor =
          state.getSlice(shard).getReplicas().stream()
              .filter(replica -> replica.getNodeName().equals(leader.getNodeName()))
              .findFirst()
              .orElseThrow();
      survivors.put(shard, survivor);
    }
    Trace warm = new Trace("warm");
    Trace target = new Trace("target");
    Map<String, Trace> traces = Map.of(warm.id, warm, target.id, target);
    AtomicReference<DirectedLb> selectedLb = new AtomicReference<>();
    ExecutorService executor = ExecutorUtil.newMDCAwareCachedThreadPool("shutdown-observer");
    Future<?> held = null;
    Future<?> stopped = null;
    try (HttpJettySolrClient reader = new HttpJettySolrClient.Builder(leader.getBaseUrl()).build();
        HttpJettySolrClient blocker =
            new HttpJettySolrClient.Builder(follower.getBaseUrl()).useHttp1_1(true).build();
        HttpJettySolrClient writer =
            new HttpJettySolrClient.Builder(follower.getBaseUrl())
                .useHttp1_1(true)
                .withConnectionTimeout(5, TimeUnit.SECONDS)
                .withIdleTimeout(10, TimeUnit.SECONDS)
                .withListenerFactories(List.of(() -> new Listener(traces)))
                .build();
        CloudSolrClient cloud = cloudClient(writer, follower, selectedLb)) {
      try {
        for (var entry : ids.entrySet()) {
          SolrInputDocument initial = new SolrInputDocument("id", entry.getValue());
          initial.addField("counter_i", 0);
          cluster.getSolrClient().add(COLLECTION, initial);
          assertEquals(0, counter(reader, survivors.get(entry.getKey()), entry.getValue()));
        }

        QueryRequest warmRequest = new QueryRequest(new ModifiableSolrParams().set("q", "*:*"));
        warmRequest.addHeader(TRACE_HEADER, warm.id);
        writer.request(warmRequest, follower.getCoreName());
        assertTrue("Warm request did not complete", warm.complete.await(5, TimeUnit.SECONDS));
        assertEquals(HttpVersion.HTTP_1_1, warm.version.get());
        assertNotNull("Warm request did not expose a connection", warm.connection.get());

        QueryRequest holdRequest =
            new QueryRequest("/shutdown_hold", new ModifiableSolrParams().set("q", "*:*"));
        held = executor.submit(() -> blocker.request(holdRequest, follower.getCoreName()));
        assertTrue("Blocking request did not enter handler", entered.await(15, TimeUnit.SECONDS));
        assertTrue("The blocking search must still be in flight", !held.isDone());

        stopped =
            executor.submit(
                () -> {
                  System.out.println("SHUTDOWN_503_STOP_STARTED ns=" + System.nanoTime());
                  stoppingNode.stop();
                  System.out.println("SHUTDOWN_503_STOP_DONE ns=" + System.nanoTime());
                  return null;
                });
        new TimeOut(8, TimeUnit.SECONDS, TimeSource.NANO_TIME)
            .waitFor(
                "Jetty did not enter graceful stop",
                () -> server.isStopping() && graceful.isShutdown());
        assertFalse("The node stop must still be waiting for the held request", stopped.isDone());
        System.out.println(
            "SHUTDOWN_503_STOPPING ns="
                + System.nanoTime()
                + " serverStopping="
                + server.isStopping()
                + " handlerShutdown="
                + graceful.isShutdown());

        UpdateRequest update = new UpdateRequest();
        for (var entry : ids.entrySet()) {
          if (split || entry.getKey().equals("shard1")) {
            SolrInputDocument increment = new SolrInputDocument("id", entry.getValue());
            increment.addField("counter_i", Map.of("inc", 1));
            update.add(increment);
          }
        }
        update.addHeader(TRACE_HEADER, target.id);
        Exception failure = null;
        try {
          cloud.request(update, COLLECTION);
        } catch (Exception e) {
          failure = e;
        }
        boolean completed = target.complete.await(5, TimeUnit.SECONDS);
        Map<String, Integer> observed = new HashMap<>();
        for (var entry : ids.entrySet()) {
          observed.put(
              entry.getKey(), counter(reader, survivors.get(entry.getKey()), entry.getValue()));
        }
        DirectedLb lb = selectedLb.get();
        System.out.println(
            "SHUTDOWN_503_OBSERVATION"
                + " split="
                + split
                + " leader="
                + leader.getCoreUrl()
                + " target="
                + follower.getCoreUrl()
                + " serverStopping="
                + server.isStopping()
                + " handlerShutdown="
                + graceful.isShutdown()
                + " stopFinished="
                + stopped.isDone()
                + " warm="
                + warm
                + " target="
                + target
                + " reused="
                + (warm.connection.get() != null
                    && warm.connection.get() == target.connection.get())
                + " listenerComplete="
                + completed
                + " callerFailure="
                + failure
                + " directSurvivorCounters="
                + observed
                + " selectedRoutes="
                + (lb == null ? null : lb.attempts.get()));
        if (failure != null) failure.printStackTrace(System.out);

        assertTrue("Target listener did not complete", completed);
        assertTrue(
            "The server must still be stopping when the result is observed", server.isStopping());
        assertTrue("The graceful handler must be rejecting new work", graceful.isShutdown());
        assertFalse("Stop must still wait for the held request", stopped.isDone());
        assertNotNull("The routed update must use the controlled load balancer", lb);
        assertEquals("Expected an actual HTTP 503 response", 503, target.status.get());
        assertEquals("Expected HTTP/1.1", HttpVersion.HTTP_1_1, target.version.get());
        assertEquals(URI.create(follower.getBaseUrl()).getPort(), target.uri.getPort());
        if (split) {
          assertNotNull("The candidate must report the first route 503", failure);
          assertEquals("No route may have been retried", 1, lb.attempts.get());
          assertEquals(1, target.queues.get());
          assertTrue(
              "Neither shard should have applied the update",
              observed.values().stream().allMatch(value -> value == 0));
        } else {
          assertNull("A single routed update should recover via the live replica", failure);
          assertEquals("The Cloud client should make two route attempts", 2, lb.attempts.get());
          assertEquals(2, target.queues.get());
          assertEquals(List.of(503, 200), List.copyOf(target.statuses));
          assertEquals(
              URI.create(leader.getBaseUrl()).getPort(), List.copyOf(target.urls).get(1).getPort());
          assertEquals(Integer.valueOf(1), observed.get("shard1"));
          assertEquals(Integer.valueOf(0), observed.get("shard2"));
        }
      } finally {
        // Release the held request before closing its client or waiting for the server to stop.
        release.countDown();
        if (held != null) {
          try {
            held.get(20, TimeUnit.SECONDS);
          } catch (Exception e) {
            System.out.println("SHUTDOWN_503_HELD_FAILURE " + e);
          }
        }
        if (stopped != null) stopped.get(30, TimeUnit.SECONDS);
      }
    } finally {
      release.countDown();
      ExecutorUtil.shutdownAndAwaitTermination(executor);
    }
  }

  private static Server serverOf(JettySolrRunner runner) throws Exception {
    // JettySolrRunner has no public server accessor. Inspect lifecycle state without changing it.
    Field field = JettySolrRunner.class.getDeclaredField("server");
    field.setAccessible(true);
    return (Server) field.get(runner);
  }

  private static CloudSolrClient cloudClient(
      HttpJettySolrClient writer, Replica stoppingReplica, AtomicReference<DirectedLb> reference) {
    return new CloudSolrClient.Builder(cluster.getZkServer().getZkAddress()) {
      @Override
      protected LBSolrClient createOrGetLbClient(HttpSolrClient http) {
        DirectedLb lb = new DirectedLb(super.createOrGetLbClient(http), stoppingReplica);
        reference.set(lb);
        return lb;
      }
    }.withDefaultCollection(COLLECTION)
        .withHttpClient(writer)
        .withParallelUpdates(false)
        .sendUpdatesOnlyToShardLeaders()
        .sendDirectUpdatesToAnyShardReplica()
        .build();
  }

  /** Selects an eligible endpoint; all failures and responses come from the real delegate. */
  private static final class DirectedLb extends LBSolrClient {
    private final LBSolrClient delegate;
    private final int stoppingPort;
    final AtomicInteger attempts = new AtomicInteger();

    DirectedLb(LBSolrClient delegate, Replica stoppingReplica) {
      super(List.of());
      this.delegate = delegate;
      this.stoppingPort = URI.create(stoppingReplica.getBaseUrl()).getPort();
    }

    @Override
    public Rsp request(Req original) throws SolrServerException, IOException {
      int attempt = attempts.incrementAndGet();
      // The first real route is sent to the shutting-down node. If Cloud retries the route,
      // direct its next request to an eligible replica on the other node.
      boolean toStoppingNode = attempt == 1;
      if (attempt > 8) {
        throw new SolrServerException("Unexpected extra route attempt " + attempt);
      }
      if (attempt == 1
          && original.getEndpoints().stream()
              .noneMatch(endpoint -> URI.create(endpoint.getBaseUrl()).getPort() != stoppingPort)) {
        throw new IllegalStateException(
            "No live alternate in the original route: " + original.getEndpoints());
      }
      Endpoint selected =
          original.getEndpoints().stream()
              .filter(
                  endpoint ->
                      (URI.create(endpoint.getBaseUrl()).getPort() == stoppingPort)
                          == toStoppingNode)
              .findFirst()
              .orElseThrow(
                  () ->
                      new IllegalStateException(
                          "Missing eligible endpoint: " + original.getEndpoints()));
      System.out.println(
          "SHUTDOWN_503_ROUTE attempt="
              + attempt
              + " original="
              + original.getEndpoints()
              + " selected="
              + selected.getUrl());
      return delegate.request(new Req(original.getRequest(), List.of(selected)));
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

  private static int counter(HttpJettySolrClient reader, Replica leader, String id)
      throws Exception {
    SolrDocument doc =
        reader.getById(
            leader.getCoreName(), id, new ModifiableSolrParams().set(CommonParams.DISTRIB, false));
    assertNotNull(doc);
    var values = doc.getFieldValues("counter_i");
    assertNotNull(values);
    assertEquals(1, values.size());
    Object value = values.iterator().next();
    assertTrue(value instanceof Number);
    return ((Number) value).intValue();
  }

  private static final class BlockingSearchHandler extends SearchHandler {
    private final CountDownLatch entered;
    private final CountDownLatch release;

    BlockingSearchHandler(CountDownLatch entered, CountDownLatch release) {
      this.entered = entered;
      this.release = release;
      super.init(new NamedList<>());
    }

    @Override
    public void handleRequestBody(SolrQueryRequest req, SolrQueryResponse rsp) throws Exception {
      entered.countDown();
      if (!release.await(30, TimeUnit.SECONDS)) {
        throw new SolrException(SolrException.ErrorCode.SERVER_ERROR, "Held request timed out");
      }
      super.handleRequestBody(req, rsp);
    }
  }

  private static final class Trace {
    final String id;
    final AtomicInteger queues = new AtomicInteger();
    final AtomicInteger commits = new AtomicInteger();
    final AtomicInteger status = new AtomicInteger(-1);
    final AtomicReference<HttpVersion> version = new AtomicReference<>();
    final AtomicReference<Connection> connection = new AtomicReference<>();
    final Queue<URI> urls = new ConcurrentLinkedQueue<>();
    final Queue<Integer> statuses = new ConcurrentLinkedQueue<>();
    final CountDownLatch complete = new CountDownLatch(1);
    volatile URI uri;
    volatile Throwable failure;

    Trace(String id) {
      this.id = id;
    }

    @Override
    public String toString() {
      return "id="
          + id
          + " uri="
          + uri
          + " urls="
          + urls
          + " queues="
          + queues.get()
          + " commits="
          + commits.get()
          + " status="
          + status.get()
          + " statuses="
          + statuses
          + " version="
          + version.get()
          + " connection="
          + connection.get()
          + " failure="
          + failure;
    }
  }

  private static final class Listener extends RequestResponseListener {
    private final Map<String, Trace> traces;
    private Trace trace;

    Listener(Map<String, Trace> traces) {
      this.traces = traces;
    }

    @Override
    public void onQueued(Request request) {
      trace = traces.get(request.getHeaders().get(TRACE_HEADER));
      if (trace == null) return;
      trace.queues.incrementAndGet();
      if (trace.uri == null) trace.uri = request.getURI();
      trace.urls.add(request.getURI());
      request.onRequestCommit(r -> trace.commits.incrementAndGet());
      request.onResponseBegin(
          response -> {
            trace.statuses.add(response.getStatus());
            trace.status.compareAndSet(-1, response.getStatus());
            trace.version.compareAndSet(null, response.getVersion());
          });
    }

    @Override
    public void onBegin(Request request) {
      if (trace != null) trace.connection.compareAndSet(null, request.getConnection());
    }

    @Override
    public void onComplete(Result result) {
      if (trace != null) {
        trace.failure = result.getFailure();
        System.out.println("SHUTDOWN_503_HTTP_COMPLETE ns=" + System.nanoTime() + " " + trace);
        trace.complete.countDown();
      }
    }
  }
}
