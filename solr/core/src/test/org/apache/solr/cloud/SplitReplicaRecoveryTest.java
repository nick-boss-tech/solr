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
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.channels.ClosedChannelException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.impl.CloudHttp2SolrClient;
import org.apache.solr.client.solrj.impl.CloudSolrClient;
import org.apache.solr.client.solrj.impl.LBSolrClient;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.cloud.DocCollection;
import org.apache.solr.common.cloud.DocRouter;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.params.CommonParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.CollectionUtil;
import org.apache.solr.common.util.NamedList;
import org.junit.BeforeClass;
import org.junit.Test;

/** Compare endpoint failover and whole-request replay using non-idempotent shard effects. */
@SuppressSSL
public class SplitReplicaRecoveryTest extends SolrCloudTestCase {
  private static final String COLLECTION = "split_recovery";
  private static final AtomicInteger NEXT_ID = new AtomicInteger(910000);

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2).addConfig("conf", TEST_COLL1_CONF()).configure();
    CollectionAdminRequest.createCollection(COLLECTION, "conf", 2, 2)
        .withProperty("config", "solrconfig-tlog.xml")
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(COLLECTION, 2, 4);
  }

  private enum Fault {
    ALTERNATE,
    ALL_REFUSED,
    PARTIAL,
    PRE_SEND_503,
    LOSS_PRIMARY,
    REFUSAL_PRIMARY
  }

  @Test
  public void testSequential() throws Exception {
    compare(false);
  }

  @Test
  public void testDefaultParallel() throws Exception {
    compare(true);
  }

  private static void compare(boolean parallel) throws Exception {
    try (var reader = new HttpJettySolrClient.Builder().build()) {
      for (Fault fault : Fault.values()) {
        if (!parallel && (fault == Fault.LOSS_PRIMARY || fault == Fault.REFUSAL_PRIMARY)) continue;
        new Trial(fault, parallel, reader).run();
      }
    }
  }

  private static final class Trial {
    final Fault fault;
    final boolean parallel;
    final DocCollection collection = getCollectionState(COLLECTION);
    final HttpJettySolrClient reader;
    final Map<String, String> original;
    final Map<String, String> fresh;
    final CountDownLatch applied = new CountDownLatch(1);
    final AtomicInteger active = new AtomicInteger();
    final AtomicInteger refused = new AtomicInteger();
    final AtomicInteger rejected = new AtomicInteger();
    final AtomicInteger lost = new AtomicInteger();
    final AtomicInteger attempts = new AtomicInteger();
    final ConcurrentLinkedQueue<String> firstCores = new ConcurrentLinkedQueue<>();
    final List<String> primary = new ArrayList<>();
    final Map<String, String> shardByCore = new HashMap<>();
    int round;
    String a;
    String b;
    boolean followUp;

    Trial(Fault fault, boolean parallel, HttpJettySolrClient reader) throws Exception {
      this.fault = fault;
      this.parallel = parallel;
      this.reader = reader;
      original = seed();
      fresh = seed();
      for (String shard : original.keySet()) {
        for (Replica replica : collection.getSlice(shard).getReplicas()) {
          shardByCore.put(replica.getCoreName(), shard);
        }
      }
      assertEquals(4, shardByCore.size());
    }

    private Map<String, String> seed() throws Exception {
      Map<String, String> ids = new LinkedHashMap<>();
      for (int i = 0; i < 100 && ids.size() < 2; i++) {
        String id = Integer.toString(NEXT_ID.getAndIncrement());
        String shard =
            collection.getRouter().getTargetSlice(id, null, null, null, collection).getName();
        ids.putIfAbsent(shard, id);
      }
      assertEquals(2, ids.size());
      for (var entry : ids.entrySet()) {
        Replica leader = collection.getLeader(entry.getKey());
        SolrInputDocument doc = new SolrInputDocument("id", entry.getValue());
        doc.addField("counter_i", 0);
        reader.requestWithBaseUrl(leader.getBaseUrl(), c -> c.add(leader.getCoreName(), doc));
        assertEquals(0, counter(entry.getKey(), entry.getValue()));
      }
      return ids;
    }

    private int counter(String shard, String id) throws Exception {
      Replica leader = collection.getLeader(shard);
      assertEquals(
          leader.getCoreUrl(), getCollectionState(COLLECTION).getLeader(shard).getCoreUrl());
      var doc =
          reader.requestWithBaseUrl(
              leader.getBaseUrl(),
              c ->
                  c.getById(
                      leader.getCoreName(),
                      id,
                      new ModifiableSolrParams().set(CommonParams.DISTRIB, false)));
      assertNotNull(id, doc);
      var values = doc.getFieldValues("counter_i");
      assertNotNull(values);
      assertEquals(1, values.size());
      return ((Number) values.iterator().next()).intValue();
    }

    private List<Integer> read(Map<String, String> ids) throws Exception {
      return List.of(counter(a, ids.get(a)), counter(b, ids.get(b)));
    }

    private UpdateRequest increments(Map<String, String> ids) {
      UpdateRequest update = new UpdateRequest();
      for (String id : ids.values()) {
        SolrInputDocument doc = new SolrInputDocument("id", id);
        doc.addField("counter_i", Map.of("inc", 1));
        update.add(doc);
      }
      return update;
    }

    private String label() {
      return "parallel="
          + parallel
          + " fault="
          + fault
          + " followUp="
          + followUp
          + " round="
          + round;
    }

    private static String coreUrl(String url) {
      return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    // Observe the actual route lists without replacing, sorting or restricting them.
    private void routes(Map<String, ? extends LBSolrClient.Req> routes) {
      assertNotNull(routes);
      assertEquals(2, routes.size());
      round++;
      Map<String, String> order = CollectionUtil.newHashMap(routes.size());
      for (var entry : routes.entrySet()) {
        var endpoints = entry.getValue().getEndpoints();
        assertEquals(2, endpoints.size());
        String shard = shardByCore.get(endpoints.get(0).getCore());
        assertEquals(
            coreUrl(collection.getLeader(shard).getCoreUrl()), coreUrl(endpoints.get(0).getUrl()));
        assertEquals(
            collection.getSlice(shard).getReplicas().stream()
                .map(replica -> coreUrl(replica.getCoreUrl()))
                .collect(Collectors.toSet()),
            endpoints.stream()
                .map(endpoint -> coreUrl(endpoint.getUrl()))
                .collect(Collectors.toSet()));
        order.put(entry.getKey(), shard);
        System.out.println(
            "SPLIT_ROUTE "
                + label()
                + " shard="
                + shard
                + " endpoints="
                + endpoints.stream().map(LBSolrClient.Endpoint::getUrl).toList());
      }
      if (a == null) {
        // Cloud visits parallel results in its futures map's order, independent of timing.
        var shards =
            parallel
                ? new ArrayList<>(order.values())
                : routes.keySet().stream().map(order::get).toList();
        boolean swap = fault == Fault.REFUSAL_PRIMARY;
        a = shards.get(swap ? 1 : 0);
        b = shards.get(swap ? 0 : 1);
        assertNotEquals(a, b);
      }
    }

    private CloudSolrClient cloud(HttpJettySolrClient http) {
      var builder =
          new CloudSolrClient.Builder(cluster.getZkServer().getZkAddress())
              .withHttpClient(http)
              .withDefaultCollection(COLLECTION);
      if (!parallel) builder.withParallelUpdates(false);
      return new CloudHttp2SolrClient(builder) {
        @Override
        protected Map<String, ? extends LBSolrClient.Req> createRoutes(
            UpdateRequest update,
            ModifiableSolrParams params,
            DocCollection col,
            DocRouter router,
            Map<String, List<String>> urls,
            String field) {
          var result = super.createRoutes(update, params, col, router, urls, field);
          routes(result);
          return result;
        }

        @Override
        protected RouteException getRouteException(
            SolrException.ErrorCode code,
            NamedList<Throwable> errors,
            Map<String, ? extends LBSolrClient.Req> requests) {
          primary.add(errors.getName(0));
          errors.forEach(
              (url, error) ->
                  System.out.println(
                      "SPLIT_CAUSE " + label() + " route=" + url + " chain=" + chain(error)));
          return super.getRouteException(code, errors, requests);
        }
      };
    }

    private static String chain(Throwable error) {
      List<String> causes = new ArrayList<>();
      for (Throwable t = error; t != null; t = t.getCause()) causes.add(t.toString());
      return causes.toString();
    }

    // Keep the real synchronous LB loop, endpoint identities, zombie tracking and error handling.
    // Change only the transport destination for the first-round refusals.
    private final class ProbeHttp extends HttpJettySolrClient {
      ProbeHttp() {
        super(
            null,
            new HttpJettySolrClient.Builder()
                .withConnectionTimeout(5, TimeUnit.SECONDS)
                .withIdleTimeout(30, TimeUnit.SECONDS));
      }

      @Override
      public NamedList<Object> requestWithBaseUrl(
          String baseUrl, SolrRequest<?> request, String core)
          throws SolrServerException, IOException {
        if (!(request instanceof UpdateRequest update)) {
          return super.requestWithBaseUrl(baseUrl, request, core);
        }
        active.incrementAndGet();
        try {
          String shard = shardByCore.get(core);
          assertNotNull(core, shard);
          assertEquals(1, update.getDocuments().size());
          String id = update.getDocuments().get(0).getFieldValue("id").toString();
          assertEquals((followUp ? fresh : original).get(shard), id);
          boolean leader = collection.getLeader(shard).getCoreName().equals(core);
          String attempt =
              label() + " id=" + id + " shard=" + shard + " endpoint=" + baseUrl + "/" + core;
          System.out.println("SPLIT_ATTEMPT " + attempt + " n=" + attempts.incrementAndGet());
          boolean inject = !followUp && round == 1;
          if (inject) firstCores.add(core);
          if (inject && fault == Fault.PRE_SEND_503) {
            rejected.incrementAndGet();
            throw new SolrException(
                SolrException.ErrorCode.SERVICE_UNAVAILABLE, "Injected before send");
          }
          if (inject
              && shard.equals(b)
              && (fault == Fault.PARTIAL
                  || fault == Fault.LOSS_PRIMARY
                  || fault == Fault.REFUSAL_PRIMARY)) {
            awaitApplication();
            return refuse(request, core);
          }
          if (inject
              && (fault == Fault.ALL_REFUSED
                  || (fault == Fault.ALTERNATE && shard.equals(a) && leader))) {
            return refuse(request, core);
          }
          NamedList<Object> result = super.requestWithBaseUrl(baseUrl, request, core);
          System.out.println("SPLIT_ACK " + attempt);
          if (inject && shard.equals(a)) {
            applied.countDown();
            if (fault == Fault.LOSS_PRIMARY || fault == Fault.REFUSAL_PRIMARY) {
              lost.incrementAndGet();
              throw new SolrServerException(
                  "Discarded successful response", new ClosedChannelException());
            }
          }
          return result;
        } catch (SolrServerException | IOException | RuntimeException e) {
          System.out.println("SPLIT_FAILURE " + label() + " core=" + core + " chain=" + chain(e));
          throw e;
        } finally {
          active.decrementAndGet();
        }
      }

      private void awaitApplication() throws IOException {
        try {
          assertTrue(
              "A did not acknowledge before the B fault", applied.await(30, TimeUnit.SECONDS));
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          throw new IOException(e);
        }
      }

      private NamedList<Object> refuse(SolrRequest<?> request, String core)
          throws IOException, SolrServerException {
        // A bound TCP socket that never listens reserves the port throughout the attempt.
        try (Socket reserved = new Socket()) {
          reserved.bind(new InetSocketAddress("127.0.0.1", 0));
          String target = "http://127.0.0.1:" + reserved.getLocalPort() + "/solr";
          try {
            super.requestWithBaseUrl(target, request, core);
            throw new AssertionError("Unexpected response on " + target);
          } catch (SolrServerException | IOException failure) {
            assertTrue(chain(failure), SolrException.hasCause(failure, ConnectException.class));
            refused.incrementAndGet();
            throw failure;
          }
        }
      }
    }

    void run() throws Exception {
      try (var http = new ProbeHttp();
          var client = cloud(http)) {
        assertEquals(parallel, client.isParallelUpdates());
        Exception error = null;
        try {
          client.request(increments(original), COLLECTION);
        } catch (SolrServerException | IOException | SolrException e) {
          error = e;
        }
        assertNotNull("No direct split", a);
        int outstanding = active.get();
        List<Integer> atReturn = read(original);
        // Both the synchronous path and Future.get loop should be done for these faults.
        assertEquals("Unexpected outstanding transport work", 0, outstanding);
        List<Integer> settled = read(original);
        System.out.println(
            "SPLIT_RESULT "
                + label()
                + " A="
                + a
                + " B="
                + b
                + " ids="
                + original
                + " primary="
                + primary
                + " caller="
                + (error == null ? "OK" : "ERROR")
                + " chain="
                + chain(error)
                + " active="
                + outstanding
                + " atReturn="
                + atReturn
                + " settled="
                + settled
                + " refused="
                + refused
                + " rejected="
                + rejected
                + " lost="
                + lost
                + " attempts="
                + attempts.get());
        assertEquals(atReturn, settled);
        checkOriginal(error, settled);
        int rounds = round;
        int before = attempts.get();
        followUp = true;
        client.request(increments(fresh), COLLECTION);
        assertEquals(rounds + 1, round);
        assertEquals(before + 2, attempts.get());
        assertEquals(0, active.get());
        List<Integer> next = read(fresh);
        assertEquals(List.of(1, 1), next);
        assertEquals(settled, read(original));
        System.out.println(
            "SPLIT_FOLLOWUP "
                + label()
                + " ids="
                + fresh
                + " counters="
                + next
                + " original="
                + settled);
      }
    }

    private void checkOriginal(Exception error, List<Integer> values) {
      int firstRoutes = parallel ? 2 : 1;
      boolean mixed = fault == Fault.LOSS_PRIMARY || fault == Fault.REFUSAL_PRIMARY;
      boolean partial = fault == Fault.PARTIAL || mixed;
      int expectedRefusals =
          switch (fault) {
            case ALTERNATE -> 1;
            case ALL_REFUSED -> 2 * firstRoutes;
            case PARTIAL, LOSS_PRIMARY, REFUSAL_PRIMARY -> 2;
            case PRE_SEND_503 -> 0;
          };
      assertEquals(expectedRefusals, refused.get());
      assertEquals(firstCores.size(), firstCores.stream().distinct().count());
      assertEquals(mixed ? 1 : 0, lost.get());
      assertEquals(fault == Fault.PRE_SEND_503 ? firstRoutes : 0, rejected.get());
      if (mixed) {
        String expected = fault == Fault.LOSS_PRIMARY ? a : b;
        assertEquals(
            List.of(coreUrl(collection.getLeader(expected).getCoreUrl())),
            primary.stream().map(Trial::coreUrl).toList());
      }
      if (fault == Fault.ALTERNATE) {
        assertNull(error);
        assertEquals(1, round);
        assertEquals(3, attempts.get());
        assertEquals(List.of(1, 1), values);
        return;
      }
      // A paired observation accepts either policy, but only with matching attempts and effects.
      int firstAttempts = partial ? 3 : fault == Fault.ALL_REFUSED ? 2 * firstRoutes : firstRoutes;
      if (error == null) {
        assertEquals(2, round);
        assertEquals(firstAttempts + 2, attempts.get());
        assertEquals(List.of(partial ? 2 : 1, 1), values);
      } else {
        assertEquals(1, round);
        assertEquals(firstAttempts, attempts.get());
        assertEquals(List.of(partial ? 1 : 0, 0), values);
        if (fault == Fault.PRE_SEND_503) {
          assertTrue(chain(error), error instanceof SolrException se && se.code() == 503);
        } else if (fault == Fault.LOSS_PRIMARY) {
          assertTrue(chain(error), SolrException.hasCause(error, ClosedChannelException.class));
        } else {
          assertTrue(chain(error), SolrException.hasCause(error, ConnectException.class));
        }
      }
    }
  }
}
