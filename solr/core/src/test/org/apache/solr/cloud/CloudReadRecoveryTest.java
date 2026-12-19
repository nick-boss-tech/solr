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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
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
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.util.TimeOut;
import org.eclipse.jetty.client.Request;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

/** Run the same reads on the Apache base and the Cloud candidate. */
@SuppressSSL
public class CloudReadRecoveryTest extends SolrCloudTestCase {
  private static final String NAME = "read_primary";
  private static final String OTHER = "read_secondary";

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2).addConfig("conf", TEST_COLL1_CONF()).configure();
  }

  @After
  public void cleanupCollections() throws Exception {
    cluster.deleteAllCollections();
  }

  @Test
  public void testZkWarmAndExpired() throws Exception {
    warmAndExpired(false);
  }

  @Test
  public void testHttpWarmAndExpired() throws Exception {
    warmAndExpired(true);
  }

  private void warmAndExpired(boolean http) throws Exception {
    String core = create(NAME, 0, "1");
    try (var reader = new Reader(http)) {
      reader.query(NAME, Set.of("1"));
      reader.check(1, 1);
      reader.unavailable = true;
      for (int i = 0; i < 4; i++) {
        reader.query(NAME, Set.of("1"));
        assertEquals("1", reader.client.getById(NAME, "1").getFieldValue("id").toString());
      }
      reader.trace("warm");
      reader.check(1, 9);
      assertTrue(reader.data.stream().allMatch(url -> url.startsWith(core)));

      // Expire the entry without sleeping. Keep the data plane and live nodes available.
      reader.client.ttl(0);
      var failure = expectThrows(SolrException.class, () -> reader.query(NAME, Set.of("1")));
      assertEquals(503, failure.code());
      assertTrue(failure.getMessage(), failure.getMessage().contains("injected lookup failure"));
      reader.trace("expired");
      assertEquals(2, reader.lookups.get());
      assertEquals(9, reader.data.size());
      reader.client.ttl(TimeUnit.DAYS.toMillis(1));
      reader.unavailable = false;
      reader.query(NAME, Set.of("1"));
      reader.query(NAME, Set.of("1"));
      reader.trace("restored");
      assertEquals(3, reader.lookups.get());
      assertEquals(11, reader.data.size());
      assertEquals(http ? 2 : 0, reader.collectionRequests());
    }
  }

  @Test
  public void testZkReadAfterAcknowledgedIncrement() throws Exception {
    afterIncrement(false);
  }

  @Test
  public void testHttpReadAfterAcknowledgedIncrement() throws Exception {
    afterIncrement(true);
  }

  private static int counter() throws Exception {
    var leader = cluster.getSolrClient(getCollectionState(NAME).getLeader("shard1"));
    var doc = leader.getById("1", new ModifiableSolrParams().set("distrib", false));
    assertNotNull(doc);
    var values = doc.getFieldValues("counter_i");
    assertEquals(1, values.size());
    return ((Number) values.iterator().next()).intValue();
  }

  private void afterIncrement(boolean http) throws Exception {
    create(NAME, 0, "1");
    assertEquals(0, counter());
    try (var reader = new Reader(http)) {
      reader.query(NAME, Set.of("1"));
      reader.check(1, 1);
      reader.data.clear();
      // Only the version hint and provider failure are synthetic. Send the increment to Solr.
      reader.client.injectHint = true;
      reader.unavailable = true;
      var doc = new SolrInputDocument("id", "1");
      doc.setField("counter_i", Map.of("inc", 1));
      var update = new UpdateRequest().setSendToLeaders(false);
      update.add(doc);
      var response = update.process(reader.client, NAME);
      assertEquals(0, response.getStatus());
      assertFalse(reader.client.injectHint);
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
          "CLOUD_READ mixed provider=%s updates=%d counter=%d readOutcome=%d readSends=%d recovered=true%n",
          http ? "http" : "zk",
          sends,
          effects,
          outcome,
          reads);
      assertEquals(outcome == 200 ? 1 : 0, reads);
      assertEquals("Acknowledged increment applied more than once", 1, effects);
      assertEquals(1, sends);
    }
  }

  @Test
  public void testZkRecreated() throws Exception {
    recreated(false);
  }

  @Test
  public void testHttpRecreated() throws Exception {
    recreated(true);
  }

  private void recreated(boolean http) throws Exception {
    String old = create(NAME, 0, "1");
    try (var reader = new Reader(http)) {
      reader.query(NAME, Set.of("1"));
      reader.check(1, 1);
      assertTrue(reader.data.element().startsWith(old));
      var ref = http ? null : reader.zkRef();
      if (!http) assertTrue(ref.isLazilyLoaded());
      CollectionAdminRequest.deleteCollection(NAME).process(cluster.getSolrClient());
      if (!http) {
        new TimeOut(30, TimeUnit.SECONDS, TimeSource.NANO_TIME)
            .waitFor("reader saw removal", () -> reader.zkRef() == null);
      }
      String current = create(NAME, 1, "2");
      assertNotEquals(old, current);
      if (!http) {
        new TimeOut(30, TimeUnit.SECONDS, TimeSource.NANO_TIME)
            .waitFor("reader saw replacement", () -> reader.zkRef() != null);
        assertNotSame(ref, reader.zkRef());
      }
      reader.data.clear();
      try {
        reader.query(NAME, Set.of("2"));
      } finally {
        reader.trace("recreated");
      }
      // The base may try the old core first. Keep that attempt visible for the paired review.
      var attempts = List.copyOf(reader.data);
      assertTrue(attempts.size() == 1 || attempts.size() == 2);
      if (attempts.size() == 2) assertTrue(attempts.get(0).startsWith(old));
      if (http) assertEquals(2, attempts.size());
      assertTrue(attempts.get(attempts.size() - 1).startsWith(current));
      reader.check(2, attempts.size());
      reader.data.clear();
      assertNull(reader.client.getById(NAME, "1"));
      assertEquals("2", reader.client.getById(NAME, "2").getFieldValue("id").toString());
      reader.query(NAME, Set.of("2"));
      reader.check(2, 3);
      assertTrue(reader.data.stream().allMatch(url -> url.startsWith(current)));
      reader.trace("after-recreation");
    }
  }

  @Test
  public void testZkMultiCollection() throws Exception {
    multiCollection(false);
  }

  @Test
  public void testHttpMultiCollection() throws Exception {
    multiCollection(true);
  }

  private void multiCollection(boolean http) throws Exception {
    create(NAME, 0, "1");
    create(OTHER, 1, "2");
    try (var reader = new Reader(http)) {
      reader.query(NAME + "," + OTHER, Set.of("1", "2"));
      reader.check(2, 1);
      reader.unavailable = true;
      reader.query(OTHER + "," + NAME, Set.of("1", "2"));
      reader.query(NAME, Set.of("1"));
      reader.query(OTHER, Set.of("2"));
      reader.trace("multiple");
      reader.check(2, 4);
    }
  }

  @Test
  public void testZkConcurrentColdReads() throws Exception {
    concurrentColdReads(false);
  }

  @Test
  public void testHttpConcurrentColdReads() throws Exception {
    concurrentColdReads(true);
  }

  private void concurrentColdReads(boolean http) throws Exception {
    create(NAME, 0, "1");
    try (var reader = new Reader(http)) {
      int count = 6;
      var pool = ExecutorUtil.newMDCAwareCachedThreadPool("parallel-queries");
      var ready = new CountDownLatch(count);
      var start = new CountDownLatch(1);
      List<Future<Void>> futures = new ArrayList<>();
      try {
        for (int i = 0; i < count; i++) {
          futures.add(
              pool.submit(
                  () -> {
                    ready.countDown();
                    assertTrue(start.await(30, TimeUnit.SECONDS));
                    reader.query(NAME, Set.of("1"));
                    return null;
                  }));
        }
        assertTrue(ready.await(30, TimeUnit.SECONDS));
        start.countDown();
        for (var future : futures) future.get(60, TimeUnit.SECONDS);
      } finally {
        start.countDown();
        ExecutorUtil.shutdownAndAwaitTermination(pool);
        reader.trace("concurrent");
      }
      reader.check(1, count);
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
    boolean injectHint;

    @Override
    protected NamedList<Object> sendRequest(SolrRequest<?> request, List<String> collections)
        throws SolrServerException, IOException {
      var response = super.sendRequest(request, collections);
      if (injectHint && request instanceof UpdateRequest) {
        injectHint = false;
        assertNull(response.get(STATE_VERSION));
        response.add(STATE_VERSION, Map.of(NAME, Integer.MAX_VALUE));
      }
      return response;
    }

    ReadClient(CloudSolrClient.Builder builder) {
      super(builder);
    }

    void ttl(long millis) {
      collectionStateCache.timeToLiveMs = millis;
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

    ClusterState.CollectionRef zkRef() {
      return zk.getClusterState().getCollectionRef(NAME);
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
          .filter(
              url ->
                  url.contains("action=CLUSTERSTATUS")
                      && (url.contains("collection=" + NAME)
                          || url.contains("collection=" + OTHER)))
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
