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

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.impl.CloudHttp2SolrClient;
import org.apache.solr.client.solrj.impl.CloudSolrClient;
import org.apache.solr.client.solrj.impl.ZkClientClusterStateProvider;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.QueryRequest;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.cloud.DocCollection;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.util.SocketProxy;
import org.apache.solr.util.TimeOut;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

/** Compare the caller's result with the leader's data across real state-provider failures. */
@SuppressSSL
public class CloudUpdateOutageTest extends SolrCloudTestCase {
  private static final String NAME = "outage_primary";
  private static final String MISSING = "/no-such-outage-handler";
  private static final int BARRIER_SECONDS = 30;
  private static volatile Traffic active;

  private enum Scenario {
    HEALTHY,
    WARM,
    MISSING_ENTRY,
    RESTORE_BEFORE_RETRY;

    boolean race() {
      return this == MISSING_ENTRY || this == RESTORE_BEFORE_RETRY;
    }
  }

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2)
        .withJettyConfig(b -> b.withFilter(StateFilter.class, "/*"))
        .addConfig("conf", TEST_COLL1_CONF())
        .configure();
  }

  @After
  public void cleanupCollections() throws Exception {
    active = null;
    cluster.deleteAllCollections();
  }

  @Test
  public void testHttpHealthy() throws Exception {
    exercise(true, Scenario.HEALTHY);
  }

  @Test
  public void testZkHealthy() throws Exception {
    exercise(false, Scenario.HEALTHY);
  }

  @Test
  public void testHttpWarm() throws Exception {
    exercise(true, Scenario.WARM);
  }

  @Test
  public void testZkWarm() throws Exception {
    exercise(false, Scenario.WARM);
  }

  @Test
  public void testHttpMissingEntry() throws Exception {
    exercise(true, Scenario.MISSING_ENTRY);
  }

  @Test
  public void testZkMissingEntry() throws Exception {
    exercise(false, Scenario.MISSING_ENTRY);
  }

  @Test
  public void testHttpRestoreBeforeRetry() throws Exception {
    exercise(true, Scenario.RESTORE_BEFORE_RETRY);
  }

  @Test
  public void testZkRestoreBeforeRetry() throws Exception {
    exercise(false, Scenario.RESTORE_BEFORE_RETRY);
  }

  private static int leaderValue() throws Exception {
    var direct = cluster.getSolrClient(getCollectionState(NAME).getLeader("shard1"));
    var doc = direct.getById("1", new ModifiableSolrParams().set("distrib", false));
    assertNotNull(doc);
    return ((Number) doc.getFirstValue("counter_i")).intValue();
  }

  private void exercise(boolean http, Scenario scenario) throws Exception {
    CollectionAdminRequest.createCollection(NAME, "conf", 1, 1)
        .setCreateNodeSet(cluster.getJettySolrRunner(0).getNodeName())
        .withProperty("config", "solrconfig-tlog.xml")
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(NAME, 1, 1);
    var direct = cluster.getSolrClient(getCollectionState(NAME).getLeader("shard1"));
    var seed = new SolrInputDocument("id", "1");
    seed.setField("counter_i", 0);
    direct.add(seed);
    direct.commit();
    assertEquals(0, leaderValue());

    Traffic traffic = new Traffic(http, scenario);
    SocketProxy proxy = http ? null : new SocketProxy();
    try {
      String address = cluster.getJettySolrRunner(0).getBaseUrl().toString();
      if (proxy != null) {
        proxy.open(URI.create("tcp://" + cluster.getZkServer().getZkAddress()));
        address = proxy.getUrl().getAuthority() + proxy.getUrl().getPath();
      }
      var builder =
          new CloudSolrClient.Builder(address)
              .withHttpClientBuilder(new HttpJettySolrClient.Builder())
              .withZkConnectTimeout(2, TimeUnit.SECONDS)
              .withCollectionCacheTtl(1, TimeUnit.DAYS);
      try (var client = new Probe(builder, traffic, proxy);
          var worker =
              ExecutorUtil.newMDCAwareSingleThreadExecutor(
                  new SolrNamedThreadFactory("outage-query"))) {
        client.worker = worker;
        traffic.log("provider=%s", client.getClusterStateProvider().getClass().getName());
        assertEquals(0, client.read());
        client.sentVersion = client.version();
        advanceVersion(client.sentVersion);
        active = traffic;
        try {
          measure(client, traffic);
        } finally {
          active = null;
          client.restore();
        }
      }
    } finally {
      if (proxy != null) proxy.close();
    }
  }

  private static void advanceVersion(int previous) throws Exception {
    CollectionAdminRequest.modifyCollection(NAME, null)
        .setAttribute("replicationFactor", 2)
        .process(cluster.getSolrClient());
    cluster
        .getJettySolrRunner(0)
        .getCoreContainer()
        .getZkController()
        .getZkStateReader()
        .waitForState(
            NAME,
            BARRIER_SECONDS,
            TimeUnit.SECONDS,
            (nodes, state) ->
                state != null
                    && state.getZNodeVersion() > previous
                    && Integer.valueOf(2).equals(state.getReplicationFactor()));
  }

  private static void measure(Probe client, Traffic t) throws Exception {
    var doc = new SolrInputDocument("id", "1");
    doc.setField("counter_i", Map.of("inc", 1));
    var update = new UpdateRequest().setSendToLeaders(false);
    update.add(doc);
    boolean returned = false;
    boolean original = false;
    long start = System.nanoTime();
    try {
      var response = update.process(client, NAME);
      assertEquals(0, response.getStatus());
      returned = true;
      original = response.getResponse() == client.firstReply;
    } catch (RuntimeException | SolrServerException | IOException e) {
      t.failure("update", e);
    }
    long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
    int applied = leaderValue();
    t.log(
        "outcome returned=%s original=%s elapsedMs=%d attempts=%d wire=%d leader=%d blocked=%s",
        returned, original, elapsed, client.attempts, t.updates.get(), applied, t.blockedNodes);
    assertNotNull("No acknowledged update", client.firstReply);
    assertTrue("No lookup of the response hint", client.checkedHint);
    if (client.other != null) client.other.get(BARRIER_SECONDS * 4, TimeUnit.SECONDS);
    if (t.http && t.scenario != Scenario.HEALTHY) {
      assertEquals("Both nodes must reject state requests", 2, t.blockedNodes.size());
    }
    try {
      int value = client.read();
      t.log("nextRead outage=%s value=%d", client.down, value);
      assertEquals(applied, value);
    } catch (RuntimeException | SolrServerException | IOException e) {
      if (!client.down) throw e;
      t.failure("nextRead", e);
      if (!(e instanceof SolrException)) throw e;
    }
    client.restore();
    assertEquals(applied, client.read());
    var query = client.query(NAME, new ModifiableSolrParams().set("q", "id:1"));
    assertEquals(1L, query.getResults().getNumFound());
    assertEquals(applied, leaderValue());
    int current = client.version();
    t.log("recovered version=%d leader=%d", current, applied);
    assertTrue("No refresh after recovery", current >= client.hint);
    assertEquals("Unexpected leader effect", 1, applied);
    assertEquals("Unexpected update requests at Jetty", 1, t.updates.get());
    assertTrue("Caller lost the first update response", returned && original);
  }

  /** Observe the stock client's transitions without changing the lookup, hint or cache. */
  private static final class Probe extends CloudHttp2SolrClient {
    final Traffic traffic;
    final SocketProxy proxy;
    final CountDownLatch removed = new CountDownLatch(1);
    ExecutorService worker;
    Future<?> other;
    NamedList<Object> firstReply;
    int sentVersion;
    int hint;
    int attempts;
    volatile boolean checkedHint;
    boolean down;

    Probe(CloudSolrClient.Builder builder, Traffic traffic, SocketProxy proxy) {
      super(builder);
      this.traffic = traffic;
      this.proxy = proxy;
    }

    int read() throws SolrServerException, IOException {
      var doc = getById(NAME, "1");
      assertNotNull(doc);
      return ((Number) doc.getFirstValue("counter_i")).intValue();
    }

    int version() {
      return getDocCollection(NAME, null).getZNodeVersion();
    }

    @Override
    protected NamedList<Object> requestWithRetryOnStaleState(
        SolrRequest<?> request,
        int retryCount,
        List<String> collections,
        boolean skipVersion,
        Map<String, CompletableFuture<DocCollection>> pending,
        boolean waited)
        throws SolrServerException, IOException {
      if (request instanceof UpdateRequest) {
        attempts++;
        traffic.log("update retry=%d cached=%s", retryCount, !collectionStateCache.isEmpty());
      }
      return super.requestWithRetryOnStaleState(
          request, retryCount, collections, skipVersion, pending, waited);
    }

    @Override
    protected NamedList<Object> sendRequest(SolrRequest<?> request, List<String> collections)
        throws SolrServerException, IOException {
      NamedList<Object> reply;
      try {
        reply = super.sendRequest(request, collections);
      } catch (RuntimeException | SolrServerException | IOException e) {
        if (MISSING.equals(request.getPath())) {
          traffic.failure("missingHandler", e);
          Throwable root = SolrException.getRootCause(e);
          assertTrue("No 404 from Solr", root instanceof SolrException se && se.code() == 404);
          traffic.saw404 = true;
        }
        throw e;
      }
      if (!(request instanceof UpdateRequest) || firstReply != null) return reply;

      firstReply = reply;
      String sent = request.getParams().get(STATE_VERSION);
      Object versions = reply.get(STATE_VERSION);
      traffic.log("received sent=%s reply=%s", sent, reply);
      assertEquals(0, reply._get(List.of("responseHeader", "status"), null));
      assertEquals(NAME + ":" + sentVersion, sent);
      assertEquals(STATE_VERSION, reply.getName(reply.size() - 1));
      assertTrue("No version hint", versions instanceof Map<?, ?>);
      hint = ((Number) ((Map<?, ?>) versions).get(NAME)).intValue();
      assertTrue(hint > sentVersion);
      assertEquals(1, collectionStateCache.size());

      if (traffic.scenario == Scenario.HEALTHY) return reply;
      down = true;
      if (proxy == null) {
        traffic.reject = true;
      } else {
        proxy.close();
        awaitConnection(false);
      }
      traffic.log("outage started");
      if (traffic.scenario.race()) {
        other = worker.submit(this::requestMissingHandler);
        try {
          assertTrue(
              "No cache miss after the 404", removed.await(BARRIER_SECONDS, TimeUnit.SECONDS));
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          throw new AssertionError(e);
        }
      }
      return reply;
    }

    private void requestMissingHandler() {
      try {
        new QueryRequest(MISSING, new ModifiableSolrParams().set("q", "*:*")).process(this, NAME);
        fail("Unexpected handler");
      } catch (RuntimeException | SolrServerException | IOException e) {
        traffic.failure("competingQuery", e);
        assertTrue("Missing server 404", traffic.saw404);
        assertEquals("No real cache miss", 0L, removed.getCount());
      }
    }

    @Override
    protected DocCollection getDocCollection(String collection, Integer expected) {
      if (!NAME.equals(collection)) return super.getDocCollection(collection, expected);
      boolean cached = !collectionStateCache.isEmpty();
      if (traffic.saw404 && !cached && removed.getCount() > 0) {
        traffic.log("cache absent during retry of competing query");
        removed.countDown();
      }
      boolean firstHint = expected != null && expected > 0 && expected == hint && !checkedHint;
      if (firstHint) {
        checkedHint = true;
        traffic.log("hint lookup version=%d cached=%s", expected, cached);
        assertEquals("Unexpected cache state at hint", !traffic.scenario.race(), cached);
      }
      try {
        DocCollection state = super.getDocCollection(collection, expected);
        if (firstHint) {
          int version = state.getZNodeVersion();
          traffic.log("hint lookup returned version=%d", version);
          if (traffic.scenario == Scenario.HEALTHY) {
            assertTrue(version >= hint);
          } else {
            assertTrue("Lookup bypassed outage", cached && version == sentVersion);
          }
        }
        return state;
      } catch (SolrException e) {
        traffic.failure(firstHint ? "hint" : "otherLookup", e);
        if (firstHint && traffic.scenario == Scenario.HEALTHY) throw new AssertionError(e);
        throw e;
      } finally {
        // Give a retry a working route if the classifier decides to send again.
        if (firstHint && traffic.scenario == Scenario.RESTORE_BEFORE_RETRY) restore();
      }
    }

    private void awaitConnection(boolean connected) {
      var zk = ZkClientClusterStateProvider.from(this).getZkStateReader().getZkClient();
      try {
        new TimeOut(BARRIER_SECONDS, TimeUnit.SECONDS, TimeSource.NANO_TIME)
            .waitFor("ZooKeeper connected=" + connected, () -> zk.isConnected() == connected);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new AssertionError(e);
      } catch (TimeoutException e) {
        throw new AssertionError(e);
      }
      traffic.log("zk connected=%s", connected);
    }

    void restore() {
      if (!down) return;
      traffic.reject = false;
      down = false;
      if (proxy != null) {
        proxy.reopen();
        awaitConnection(true);
      }
      traffic.log("outage ended");
    }
  }

  private static final class Traffic {
    final boolean http;
    final Scenario scenario;
    final AtomicInteger updates = new AtomicInteger();
    final Set<Integer> blockedNodes = ConcurrentHashMap.newKeySet();
    volatile boolean reject;
    volatile boolean saw404;

    Traffic(boolean http, Scenario scenario) {
      this.http = http;
      this.scenario = scenario;
    }

    void log(String format, Object... args) {
      System.out.printf(
          Locale.ROOT,
          "UPDATE_OUTAGE %s %s %s%n",
          http ? "http" : "zk",
          scenario,
          String.format(Locale.ROOT, format, args));
    }

    void failure(String where, Throwable error) {
      StringBuilder causes = new StringBuilder();
      for (Throwable cause = error; cause != null; cause = cause.getCause()) {
        if (!causes.isEmpty()) causes.append(" -> ");
        causes.append(cause);
        if (cause instanceof SolrException solr) causes.append(" code=").append(solr.code());
      }
      log("%s failure=%s", where, causes);
    }
  }

  /** Observe actual requests on both nodes. Reject only collection-specific state traffic. */
  public static final class StateFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
        throws IOException, ServletException {
      Traffic t = active;
      if (t == null) {
        chain.doFilter(request, response);
        return;
      }
      var req = (HttpServletRequest) request;
      var rsp = (HttpServletResponse) response;
      String path = req.getRequestURI();
      int port = req.getLocalPort();
      if (t.reject
          && path.endsWith("/admin/collections")
          && "CLUSTERSTATUS".equals(req.getParameter("action"))
          && NAME.equals(req.getParameter("collection"))) {
        t.blockedNodes.add(port);
        t.log("node=%d CLUSTERSTATUS=503", port);
        rsp.setStatus(503);
        rsp.setContentLength(0);
        return;
      }
      boolean update = path.endsWith("/update") || path.contains("/update/");
      if (update) t.updates.incrementAndGet();
      chain.doFilter(request, response);
      if (update || path.endsWith(MISSING) || path.endsWith("/get") || path.endsWith("/select")) {
        t.log("node=%d path=%s status=%d", port, path, rsp.getStatus());
      }
    }
  }
}
