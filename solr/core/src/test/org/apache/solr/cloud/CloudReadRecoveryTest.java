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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.impl.CloudHttp2SolrClient;
import org.apache.solr.client.solrj.impl.CloudSolrClient;
import org.apache.solr.client.solrj.impl.DelegatingClusterStateProvider;
import org.apache.solr.client.solrj.impl.HttpClusterStateProvider;
import org.apache.solr.client.solrj.impl.ZkClientClusterStateProvider;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.jetty.HttpListenerFactory.RequestResponseListener;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.cloud.ClusterState;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.NamedList;
import org.eclipse.jetty.client.Request;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

/** Test a real update followed by an injected collection-state refresh failure. */
@SuppressSSL
public class CloudReadRecoveryTest extends SolrCloudTestCase {
  private static final String NAME = "read_primary";

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2).addConfig("conf", TEST_COLL1_CONF()).configure();
  }

  @After
  public void cleanupCollections() throws Exception {
    cluster.deleteAllCollections();
  }

  @Test
  public void testZkReadAfterAcknowledgedIncrement() throws Exception {
    afterIncrement(false, false, false);
  }

  @Test
  public void testHttpReadAfterAcknowledgedIncrement() throws Exception {
    afterIncrement(true, false, false);
  }

  @Test
  public void testZkInvalidatedCache() throws Exception {
    afterIncrement(false, true, false);
  }

  @Test
  public void testHttpInvalidatedCache() throws Exception {
    afterIncrement(true, true, false);
  }

  @Test
  public void testZkServerHintAfterInvalidation() throws Exception {
    afterIncrement(false, true, true);
  }

  @Test
  public void testHttpServerHintAfterInvalidation() throws Exception {
    afterIncrement(true, true, true);
  }

  private static int counter() throws Exception {
    var leader = cluster.getSolrClient(getCollectionState(NAME).getLeader("shard1"));
    var doc = leader.getById("1", new ModifiableSolrParams().set("distrib", false));
    assertNotNull(doc);
    var values = doc.getFieldValues("counter_i");
    assertEquals(1, values.size());
    return ((Number) values.iterator().next()).intValue();
  }

  private void afterIncrement(boolean http, boolean invalidate, boolean serverHint)
      throws Exception {
    create(NAME, 0, "1");
    assertEquals(0, counter());
    try (var reader = new Reader(http)) {
      reader.query(NAME, Set.of("1"));
      reader.check(1, 1);
      reader.data.clear();
      if (serverHint) {
        // Change the state version without moving the leader or changing the client's routes.
        int version = reader.client.cachedVersion();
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
                30,
                TimeUnit.SECONDS,
                (nodes, state) ->
                    state != null
                        && state.getZNodeVersion() > version
                        && Integer.valueOf(2).equals(state.getReplicationFactor()));
        reader.client.expectedClientVersion = version;
      }
      reader.client.inspectUpdate = true;
      reader.client.invalidate = invalidate;
      reader.failOnce = invalidate;
      reader.unavailable = true;
      var doc = new SolrInputDocument("id", "1");
      doc.setField("counter_i", Map.of("inc", 1));
      var update = new UpdateRequest().setSendToLeaders(false);
      update.add(doc);
      var response = update.process(reader.client, NAME);
      assertEquals(0, response.getStatus());
      assertFalse(reader.client.inspectUpdate);
      assertTrue(reader.lookups.get() >= 2);
      int sends = reader.data.size();
      int effects = counter();
      reader.trace("acknowledged");
      reader.data.clear();
      int outcome = 200;
      try {
        reader.query(NAME, Set.of("1"));
      } catch (SolrException failure) {
        assertEquals(503, failure.code());
        assertTrue(failure.getMessage(), failure.getMessage().contains("injected lookup failure"));
        outcome = failure.code();
      }
      int reads = reader.data.size();
      reader.trace("read-during-failure");
      reader.unavailable = false;
      reader.data.clear();
      reader.query(NAME, Set.of("1"));
      assertEquals(1, reader.data.size());
      assertEquals(effects, counter());
      System.out.printf(
          Locale.ROOT,
          "CLOUD_READ mixed provider=%s invalidated=%s serverHint=%s updates=%d counter=%d readOutcome=%d readSends=%d recovered=true%n",
          http ? "http" : "zk",
          invalidate,
          serverHint,
          sends,
          effects,
          outcome,
          reads);
      assertEquals("Acknowledged increment applied more than once", 1, effects);
      assertEquals(1, sends);
      assertEquals(200, outcome);
      assertEquals(1, reads);
    }
  }

  private static String create(String name, int node, String id) throws Exception {
    CollectionAdminRequest.createCollection(name, "conf", 1, 1)
        .setCreateNodeSet(cluster.getJettySolrRunner(node).getNodeName())
        .withProperty("config", "solrconfig-tlog.xml")
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(name, 1, 1);
    var leader = getCollectionState(name).getLeader("shard1");
    var direct = cluster.getSolrClient(leader);
    var seed = new SolrInputDocument("id", id);
    seed.setField("counter_i", 0);
    direct.add(seed);
    direct.commit();
    return leader.getCoreUrl();
  }

  private static class ReadClient extends CloudHttp2SolrClient {
    boolean inspectUpdate;
    boolean invalidate;
    Integer expectedClientVersion;

    int cachedVersion() {
      return getDocCollection(NAME, null).getZNodeVersion();
    }

    @Override
    protected NamedList<Object> sendRequest(SolrRequest<?> request, List<String> collections)
        throws SolrServerException, IOException {
      var response = super.sendRequest(request, collections);
      if (inspectUpdate && request instanceof UpdateRequest) {
        inspectUpdate = false;
        if (expectedClientVersion == null) {
          assertNull(response.get(STATE_VERSION));
          response.add(STATE_VERSION, Map.of(NAME, Integer.MAX_VALUE));
        } else {
          Object hint = response.get(STATE_VERSION);
          String sent = request.getParams().get(STATE_VERSION);
          System.out.printf(Locale.ROOT, "CLOUD_READ sent=%s serverHint=%s%n", sent, hint);
          assertEquals(NAME + ":" + expectedClientVersion, sent);
          assertEquals(STATE_VERSION, response.getName(response.size() - 1));
          assertTrue(
              "Expected Solr to return a version hint: " + response, hint instanceof Map<?, ?>);
          var version = (Number) ((Map<?, ?>) hint).get(NAME);
          assertTrue(version.intValue() > expectedClientVersion);
        }
        if (invalidate) {
          // Model another request removing the stale entry before the caller consumes the hint.
          assertNotNull(collectionStateCache.remove(NAME));
        }
      }
      return response;
    }

    ReadClient(CloudSolrClient.Builder builder) {
      super(builder);
    }
  }

  private static RequestResponseListener listen(ConcurrentLinkedQueue<String> requests) {
    return new RequestResponseListener() {
      @Override
      public void onQueued(Request request) {
        requests.add(request.getURI().toString());
      }
    };
  }

  private static class Reader implements AutoCloseable {
    final ConcurrentLinkedQueue<String> data = new ConcurrentLinkedQueue<>();
    final ConcurrentLinkedQueue<String> status = new ConcurrentLinkedQueue<>();
    final AtomicInteger lookups = new AtomicInteger();
    final HttpJettySolrClient httpClient;
    final ZkClientClusterStateProvider zk;
    final ReadClient client;
    volatile boolean unavailable;
    volatile boolean failOnce;

    Reader(boolean http) throws Exception {
      httpClient =
          http
              ? new HttpJettySolrClient.Builder()
                  .withListenerFactories(List.of(() -> listen(status)))
                  .build()
              : null;
      zk = http ? null : new ZkClientClusterStateProvider(cluster.getZkServer().getZkAddress());
      try {
        var provider =
            new DelegatingClusterStateProvider(
                http
                    ? new HttpClusterStateProvider<>(
                        List.of(cluster.getJettySolrRunner(0).getBaseUrl().toString()), httpClient)
                    : zk) {
              @Override
              public ClusterState.CollectionRef getState(String collection) {
                lookups.incrementAndGet();
                if (unavailable) {
                  // Allow a retry to fetch state so the leader counter can expose a second send.
                  if (failOnce) unavailable = false;
                  throw new SolrException(
                      SolrException.ErrorCode.SERVICE_UNAVAILABLE, "injected lookup failure");
                }
                return super.getState(collection);
              }
            };
        client =
            new ReadClient(
                new CloudSolrClient.Builder(provider)
                    .withHttpClientBuilder(
                        new HttpJettySolrClient.Builder()
                            .withListenerFactories(List.of(() -> listen(data))))
                    .withCollectionCacheTtl(1, TimeUnit.DAYS));
      } catch (Exception | Error failure) {
        if (httpClient != null) httpClient.close();
        if (zk != null) zk.close();
        throw failure;
      }
    }

    void query(String collection, Set<String> expected) throws Exception {
      var docs =
          client
              .query(collection, new ModifiableSolrParams().set("q", "*:*").set("fl", "id"))
              .getResults();
      assertEquals(expected.size(), docs.getNumFound());
      assertEquals(expected.size(), docs.size());
      assertEquals(
          expected,
          docs.stream().map(doc -> doc.getFieldValue("id").toString()).collect(Collectors.toSet()));
    }

    long collectionRequests() {
      return status.stream()
          .filter(url -> url.contains("action=CLUSTERSTATUS") && url.contains("collection=" + NAME))
          .count();
    }

    void check(int states, int sends) {
      assertEquals(lookups.toString(), states, lookups.get());
      assertEquals(data.toString(), sends, data.size());
      assertEquals(status.toString(), zk == null ? states : 0, collectionRequests());
    }

    void trace(String phase) {
      System.out.printf(
          Locale.ROOT,
          "CLOUD_READ %s %s lookups=%d collectionRequests=%d sends=%d targets=%s%n",
          zk == null ? "http" : "zk",
          phase,
          lookups.get(),
          collectionRequests(),
          data.size(),
          data);
    }

    @Override
    public void close() {
      try {
        client.close();
      } finally {
        if (httpClient != null) httpClient.close();
      }
    }
  }
}
