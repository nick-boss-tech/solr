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

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.solrj.impl.CloudHttp2SolrClient;
import org.apache.solr.client.solrj.impl.CloudSolrClient;
import org.apache.solr.client.solrj.impl.HttpClusterStateProvider;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.jetty.HttpListenerFactory.RequestResponseListener;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.cloud.ClusterState;
import org.apache.solr.common.cloud.DocCollection;
import org.apache.solr.common.params.CommonParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.eclipse.jetty.client.Request;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

/** Observes a warm HTTP client's routes across collection recreation. */
@SuppressSSL
public class CloudHttpRecreationDiagnosticTest extends SolrCloudTestCase {
  private static final String COLLECTION = "http_recreation";

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2).addConfig("conf", TEST_COLL1_CONF()).configure();
  }

  @After
  public void cleanupCollections() throws Exception {
    cluster.deleteAllCollections();
  }

  @Test
  public void testWarmAndColdHttpClientsAfterRecreation() throws Exception {
    var old = createOnNode(0);
    var original = ids(old, 1000);
    var coldIds = ids(old, 2000);
    var recoveryIds = ids(old, 3000);
    seed(old, original);

    try (var warm = new ObservedClient()) {
      assertNotNull(warm.client.getById(COLLECTION, original.get("shard1")));
      DocCollection warmState = warm.provider.last.get();
      assertNotNull(warmState);
      assertEquals(targets(old), targets(warmState));
      int providerBeforeRead = warm.provider.reads.get();
      int statusBeforeRead = statusCount(warm.statusRequests);
      assertTrue(providerBeforeRead > 0);
      assertTrue(statusBeforeRead > 0);
      int dataBeforeRead = warm.dataRequests.size();
      assertNotNull(warm.client.getById(COLLECTION, original.get("shard1")));
      assertEquals(providerBeforeRead, warm.provider.reads.get());
      assertEquals(statusBeforeRead, statusCount(warm.statusRequests));
      assertEquals(dataBeforeRead + 1, warm.dataRequests.size());
      System.out.printf(
          Locale.ROOT,
          "HTTP_RECREATION warmRead providerCalls=%d statusRequests=%d dataRequests=%s%n",
          providerBeforeRead,
          statusBeforeRead,
          warm.dataRequests);

      CollectionAdminRequest.deleteCollection(COLLECTION).process(cluster.getSolrClient());
      var current = createOnNode(1);
      assertTrue(Collections.disjoint(targets(old), targets(current)));
      seed(current, original);
      seed(current, coldIds);
      seed(current, recoveryIds);

      // A cold control verifies the new targets before the stale client's ambiguous operation.
      try (var cold = new ObservedClient()) {
        cold.client.request(increments(coldIds), COLLECTION);
        assertTrue(cold.provider.reads.get() > 0);
        assertTrue(statusCount(cold.statusRequests) > 0);
        assertEquals(targets(current), targets(cold.provider.last.get()));
        assertEquals(targets(current), updateTargets(cold.dataRequests));
        assertEquals(2, updateCount(cold.dataRequests));
        assertEquals(Map.of("shard1", 1, "shard2", 1), counters(current, coldIds));
        cold.trace("cold");
      }

      warm.dataRequests.clear();
      int beforeWriteCalls = warm.provider.reads.get();
      int beforeWriteStatus = statusCount(warm.statusRequests);
      assertEquals(providerBeforeRead, beforeWriteCalls);
      assertEquals(statusBeforeRead, beforeWriteStatus);
      var failure =
          expectThrows(
              CloudSolrClient.RouteException.class,
              () -> warm.client.request(increments(original), COLLECTION));
      var effects = counters(current, original);
      System.out.printf(
          Locale.ROOT,
          "HTTP_RECREATION old=%s new=%s attempts=%s failure=%s counters=%s%n",
          describe(warmState),
          describe(current),
          warm.dataRequests,
          failure,
          effects);
      assertEquals(2, failure.getThrowables().size());
      for (var error : failure.getThrowables()) {
        assertTrue(error.getValue() instanceof SolrException);
        assertEquals(404, ((SolrException) error.getValue()).code());
      }
      assertEquals(targets(old), updateTargets(warm.dataRequests));
      assertEquals(2, updateCount(warm.dataRequests));
      assertEquals(Map.of("shard1", 0, "shard2", 0), effects);

      // A separate batch must recover without resubmitting the original increments.
      warm.dataRequests.clear();
      warm.client.request(increments(recoveryIds), COLLECTION);
      assertEquals(targets(current), updateTargets(warm.dataRequests));
      assertEquals(2, updateCount(warm.dataRequests));
      assertEquals(Map.of("shard1", 1, "shard2", 1), counters(current, recoveryIds));
      assertEquals(effects, counters(current, original));
      assertTrue(warm.provider.reads.get() > beforeWriteCalls);
      assertTrue(statusCount(warm.statusRequests) > beforeWriteStatus);
      assertEquals(targets(current), targets(warm.provider.last.get()));
      warm.trace("recovered");
    }
  }

  @Test
  public void testForcedHttpRefreshAfterRecreation() throws Exception {
    var old = createOnNode(0);
    try (var warm = new ObservedClient()) {
      var cached = warm.client.lookup(null);
      assertEquals(targets(old), targets(cached));
      int before = statusCount(warm.statusRequests);
      CollectionAdminRequest.deleteCollection(COLLECTION).process(cluster.getSolrClient());
      var current = createOnNode(1);
      var ids = ids(current, 4000);
      seed(current, ids);
      assertTrue(Collections.disjoint(targets(old), targets(current)));
      assertSame(cached, warm.client.lookup(null));
      assertEquals(before, statusCount(warm.statusRequests));

      // Force a provider lookup while the old entry is still present. The server may reuse
      // the version, or it may return a different one. Record which case actually occurred.
      var refreshed = warm.client.lookup(cached.getZNodeVersion() + 1);
      int after = statusCount(warm.statusRequests);
      System.out.printf(
          Locale.ROOT,
          "HTTP_RECREATION forced old=%s provider=%s returned=%s collectionRequests=%d%n",
          describe(cached),
          describe(warm.provider.last.get()),
          describe(refreshed),
          after - before);
      assertEquals(before + 1, after);
      assertEquals(targets(current), targets(warm.provider.last.get()));
      assertEquals(targets(current), targets(refreshed));
      warm.client.request(increments(ids), COLLECTION);
      assertEquals(after, statusCount(warm.statusRequests));
      assertEquals(targets(current), updateTargets(warm.dataRequests));
      assertEquals(2, updateCount(warm.dataRequests));
      assertEquals(Map.of("shard1", 1, "shard2", 1), counters(current, ids));
    }
  }

  private static DocCollection createOnNode(int node) throws Exception {
    CollectionAdminRequest.createCollection(COLLECTION, "conf", 2, 1)
        .setCreateNodeSet(cluster.getJettySolrRunner(node).getNodeName())
        .withProperty("config", "solrconfig-tlog.xml")
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(COLLECTION, 2, 2);
    return getCollectionState(COLLECTION);
  }

  private static Map<String, String> ids(DocCollection collection, int start) {
    Map<String, String> ids = new HashMap<>();
    for (int i = start; i < start + 100 && ids.size() < 2; i++) {
      String id = Integer.toString(i);
      String shard =
          collection.getRouter().getTargetSlice(id, null, null, null, collection).getName();
      ids.putIfAbsent(shard, id);
    }
    assertEquals(2, ids.size());
    return ids;
  }

  private static void seed(DocCollection collection, Map<String, String> ids) throws Exception {
    for (var entry : ids.entrySet()) {
      var doc = new SolrInputDocument("id", entry.getValue());
      doc.setField("counter_i", 0);
      cluster.getSolrClient(collection.getLeader(entry.getKey())).add(doc);
    }
  }

  private static UpdateRequest increments(Map<String, String> ids) {
    var request = new UpdateRequest();
    for (String id : ids.values()) {
      var doc = new SolrInputDocument("id", id);
      doc.setField("counter_i", Map.of("inc", 1));
      request.add(doc);
    }
    return request;
  }

  private static Map<String, Integer> counters(DocCollection state, Map<String, String> ids)
      throws Exception {
    Map<String, Integer> result = new HashMap<>();
    for (var entry : ids.entrySet()) {
      var leader = cluster.getSolrClient(state.getLeader(entry.getKey()));
      var doc =
          leader.getById(
              entry.getValue(), new ModifiableSolrParams().set(CommonParams.DISTRIB, false));
      assertNotNull(doc);
      var values = doc.getFieldValues("counter_i");
      assertEquals(1, values.size());
      result.put(entry.getKey(), ((Number) values.iterator().next()).intValue());
    }
    return result;
  }

  private static Set<String> targets(DocCollection state) {
    return state.getSlices().stream()
        .map(
            s -> {
              var leader = state.getLeader(s.getName());
              return leader.getBaseUrl() + "/" + leader.getCoreName();
            })
        .collect(Collectors.toSet());
  }

  private static String describe(DocCollection state) {
    return String.format(
        Locale.ROOT,
        "{version=%d, creation=%s, targets=%s}",
        state.getZNodeVersion(),
        state.getCreationTime(),
        targets(state));
  }

  private static long updateCount(ConcurrentLinkedQueue<String> requests) {
    return requests.stream().filter(s -> s.split("\\?", 2)[0].endsWith("/update")).count();
  }

  private static Set<String> updateTargets(ConcurrentLinkedQueue<String> requests) {
    return requests.stream()
        .map(s -> s.split("\\?", 2)[0])
        .filter(s -> s.endsWith("/update"))
        .map(s -> s.substring(0, s.length() - "/update".length()))
        .collect(Collectors.toSet());
  }

  private static int statusCount(ConcurrentLinkedQueue<String> requests) {
    // The provider polls live nodes in the background, also via CLUSTERSTATUS.
    return (int)
        requests.stream()
            .filter(
                s -> s.contains("action=CLUSTERSTATUS") && s.contains("collection=" + COLLECTION))
            .count();
  }

  private static RequestResponseListener listener(ConcurrentLinkedQueue<String> requests) {
    return new RequestResponseListener() {
      @Override
      public void onQueued(Request request) {
        requests.add(request.getURI().toString());
      }
    };
  }

  private static class CountingProvider extends HttpClusterStateProvider<HttpJettySolrClient> {
    final AtomicInteger reads = new AtomicInteger();
    final AtomicReference<DocCollection> last = new AtomicReference<>();

    CountingProvider(List<String> urls, HttpJettySolrClient http) throws Exception {
      super(urls, http);
    }

    @Override
    public ClusterState.CollectionRef getState(String name) {
      reads.incrementAndGet();
      var ref = super.getState(name);
      if (ref != null) last.set(ref.get());
      return ref;
    }
  }

  private static class InspectableClient extends CloudHttp2SolrClient {
    InspectableClient(CloudSolrClient.Builder builder) {
      super(builder);
    }

    DocCollection lookup(Integer expectedVersion) {
      return getDocCollection(COLLECTION, expectedVersion);
    }
  }

  private static class ObservedClient implements AutoCloseable {
    final ConcurrentLinkedQueue<String> statusRequests = new ConcurrentLinkedQueue<>();
    final ConcurrentLinkedQueue<String> dataRequests = new ConcurrentLinkedQueue<>();
    final HttpJettySolrClient providerHttp;
    final CountingProvider provider;
    final InspectableClient client;

    ObservedClient() throws Exception {
      providerHttp =
          new HttpJettySolrClient.Builder()
              .withListenerFactories(List.of(() -> listener(statusRequests)))
              .build();
      try {
        provider =
            new CountingProvider(
                List.of(cluster.getJettySolrRunner(0).getBaseUrl().toString()), providerHttp);
        client =
            new InspectableClient(
                new CloudSolrClient.Builder(provider)
                    .withHttpClientBuilder(
                        new HttpJettySolrClient.Builder()
                            .withListenerFactories(List.of(() -> listener(dataRequests))))
                    .sendUpdatesOnlyToShardLeaders()
                    .sendDirectUpdatesToShardLeadersOnly()
                    .withParallelUpdates(true)
                    .withCollectionCacheTtl(1, TimeUnit.DAYS));
      } catch (Exception | Error failure) {
        providerHttp.close();
        throw failure;
      }
    }

    void trace(String phase) {
      System.out.printf(
          Locale.ROOT,
          "HTTP_RECREATION %s providerCalls=%d statusRequests=%d state=%s attempts=%s%n",
          phase,
          provider.reads.get(),
          statusCount(statusRequests),
          describe(provider.last.get()),
          dataRequests);
    }

    @Override
    public void close() {
      try {
        client.close();
      } finally {
        providerHttp.close();
      }
    }
  }
}
