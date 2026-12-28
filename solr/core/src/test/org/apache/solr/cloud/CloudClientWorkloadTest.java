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

import com.carrotsearch.randomizedtesting.annotations.TimeoutSuite;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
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
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.eclipse.jetty.client.Request;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Paired Linux diagnostic. Results include the embedded servers and are not CI timing assertions.
 */
@SuppressSSL
@TimeoutSuite(millis = 15 * 60 * 1000)
public class CloudClientWorkloadTest extends SolrCloudTestCase {
  private static final String NAME = "client_load";
  private static final int MAX_CLIENTS = 64;
  private static final List<String> left = new ArrayList<>();
  private static final List<String> right = new ArrayList<>();

  @BeforeClass
  public static void setupWorkload() throws Exception {
    configureCluster(2).addConfig("conf", TEST_COLL1_CONF()).configure();
    CollectionAdminRequest.createCollection(NAME, "conf", 2, 1)
        .withProperty("config", "solrconfig-tlog.xml")
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(NAME, 2, 2);
    var state = getCollectionState(NAME);
    var docs = new ArrayList<SolrInputDocument>();
    // Each worker owns one counter per shard. Only the sentinel participates in queries.
    for (int i = 1; i < 10000 && docs.size() < 2 * MAX_CLIENTS; i++) {
      String id = Integer.toString(i);
      String shard = state.getRouter().getTargetSlice(id, null, null, null, state).getName();
      var ids = shard.equals("shard1") ? left : right;
      if (ids.size() == MAX_CLIENTS) continue;
      ids.add(id);
      var doc = new SolrInputDocument("id", id);
      doc.setField("counter_i", 0);
      docs.add(doc);
    }
    assertEquals(2 * MAX_CLIENTS, docs.size());
    docs.add(new SolrInputDocument("id", "0"));
    cluster.getSolrClient().add(NAME, docs);
    cluster.getSolrClient().commit(NAME);
  }

  private enum Mode {
    READ,
    SINGLE,
    SEQUENTIAL,
    PARALLEL,
    MIXED,
    EXPIRE,
    OUTAGE,
    RESTORED
  }

  @Test
  public void testHttp() throws Exception {
    runProvider(true);
  }

  @Test
  public void testZk() throws Exception {
    runProvider(false);
  }

  private void runProvider(boolean http) throws Exception {
    for (int users : List.of(1, 8, 32, 64)) {
      for (var mode : List.of(Mode.READ, Mode.SINGLE, Mode.SEQUENTIAL, Mode.PARALLEL, Mode.MIXED)) {
        try (var probe = new Probe(http, mode != Mode.SEQUENTIAL)) {
          query(probe.client, NAME, "0");
          window(probe, mode, users, 1500, true);
          window(probe, mode, users, 5000, false);
        }
      }
      try (var probe = new Probe(http, true)) {
        query(probe.client, NAME, "0");
        probe.client.expire();
        window(probe, Mode.EXPIRE, users, 0, false);
        probe.client.expire();
        probe.unavailable = true;
        window(probe, Mode.OUTAGE, users, 0, false);
        probe.unavailable = false;
        probe.client.restore();
        window(probe, Mode.RESTORED, users, 0, false);
        query(probe.client, NAME, "0");
      }
    }
  }

  private static void query(CloudSolrClient client, String name, String id) throws Exception {
    var docs =
        client
            .query(name, new ModifiableSolrParams().set("q", "id:" + id).set("fl", "id"))
            .getResults();
    assertEquals(1, docs.getNumFound());
    assertEquals(id, docs.get(0).getFieldValue("id").toString());
  }

  private static int counter(int worker, boolean second) throws Exception {
    String id = (second ? right : left).get(worker);
    var leader = getCollectionState(NAME).getLeader(second ? "shard2" : "shard1");
    var doc =
        cluster.getSolrClient(leader).getById(id, new ModifiableSolrParams().set("distrib", false));
    assertNotNull(doc);
    var values = doc.getFieldValues("counter_i");
    assertEquals(1, values.size());
    return ((Number) values.iterator().next()).intValue();
  }

  private static SolrInputDocument increment(String id) {
    var doc = new SolrInputDocument("id", id);
    doc.setField("counter_i", Map.of("inc", 1));
    return doc;
  }

  private static class Sample {
    final List<Long> nanos = new ArrayList<>();
    int writes;
    int refusals;
    long end;
  }

  private static void window(Probe probe, Mode mode, int users, int millis, boolean warm)
      throws Exception {
    boolean writes =
        mode == Mode.SINGLE
            || mode == Mode.SEQUENTIAL
            || mode == Mode.PARALLEL
            || mode == Mode.MIXED;
    boolean split = mode == Mode.SEQUENTIAL || mode == Mode.PARALLEL;
    int[] initial = new int[2 * users];
    if (writes)
      for (int i = 0; i < users; i++) {
        initial[i] = counter(i, false);
        if (split) initial[users + i] = counter(i, true);
      }
    var pool =
        ExecutorUtil.newMDCAwareFixedThreadPool(
            users, new SolrNamedThreadFactory("cloud-workload"));
    var ready = new CountDownLatch(users);
    var start = new CountDownLatch(1);
    long[] deadline = new long[1];
    List<Future<Sample>> results = new ArrayList<>();
    try {
      for (int i = 0; i < users; i++) {
        int worker = i;
        results.add(
            pool.submit(
                () -> {
                  var sample = new Sample();
                  ready.countDown();
                  assertTrue(start.await(60, TimeUnit.SECONDS));
                  do {
                    long begin = System.nanoTime();
                    if (writes && (mode != Mode.MIXED || (worker + sample.nanos.size()) % 5 == 0)) {
                      var update = new UpdateRequest().add(increment(left.get(worker)));
                      if (split) update.add(increment(right.get(worker)));
                      assertEquals(0, update.process(probe.client, NAME).getStatus());
                      sample.writes++;
                    } else if (mode == Mode.OUTAGE) {
                      var failure =
                          expectThrows(SolrException.class, () -> query(probe.client, NAME, "0"));
                      assertEquals(503, failure.code());
                      assertTrue(failure.getMessage().contains("workload lookup failure"));
                      sample.refusals++;
                    } else {
                      query(probe.client, NAME, "0");
                    }
                    sample.end = System.nanoTime();
                    sample.nanos.add(sample.end - begin);
                  } while (millis > 0
                      && sample.end - deadline[0] < 0
                      && !Thread.currentThread().isInterrupted());
                  return sample;
                }));
      }
      assertTrue(ready.await(60, TimeUnit.SECONDS));
      long sends = probe.sends.sum(), lookups = probe.lookups.sum();
      var before = Usage.read();
      long begin = System.nanoTime();
      deadline[0] = begin + TimeUnit.MILLISECONDS.toNanos(millis);
      start.countDown();
      var samples = new ArrayList<Sample>();
      for (var task : results) samples.add(task.get(90, TimeUnit.SECONDS));
      var after = Usage.read();
      long end = begin;
      long dispatched = probe.sends.sum() - sends, loads = probe.lookups.sum() - lookups;
      List<Long> times = new ArrayList<>();
      int updates = 0, refusals = 0;
      for (int i = 0; i < users; i++) {
        Sample s = samples.get(i);
        times.addAll(s.nanos);
        end = Math.max(end, s.end);
        updates += s.writes;
        refusals += s.refusals;
        if (writes) {
          assertEquals("single or first shard effects", initial[i] + s.writes, counter(i, false));
          if (split)
            assertEquals("second shard effects", initial[i + users] + s.writes, counter(i, true));
        }
      }
      Collections.sort(times);
      double sec = (end - begin) / 1e9;
      long effects = updates * (split ? 2L : 1L);
      System.out.printf(
          Locale.ROOT,
          "CLOUD_LOAD provider=%s mode=%s users=%d warm=%s seconds=%.6f attempts=%d failures=%d writes=%d effects=%d successfulOpsSec=%.2f docsSec=%.2f p50us=%d p95us=%d p99us=%d lookups=%d sends=%d excessSends=%d cpuNs=%d allocBytes=%d gcMs=%d%n",
          probe.provider,
          mode,
          users,
          warm,
          sec,
          times.size(),
          refusals,
          updates,
          effects,
          (times.size() - refusals) / sec,
          effects / sec,
          percentile(times, 50),
          percentile(times, 95),
          percentile(times, 99),
          loads,
          dispatched,
          dispatched - (times.size() - refusals + (split ? updates : 0)),
          delta(before.cpu, after.cpu),
          delta(before.allocated, after.allocated),
          delta(before.gc, after.gc));
      if (mode == Mode.OUTAGE) assertEquals(0, dispatched);
    } finally {
      start.countDown();
      pool.shutdownNow();
      assertTrue(pool.awaitTermination(60, TimeUnit.SECONDS));
    }
  }

  private static long percentile(List<Long> sorted, int p) {
    return sorted.get((int) Math.ceil(sorted.size() * p / 100.0) - 1) / 1000;
  }

  private static long delta(long a, long b) {
    return a < 0 || b < 0 ? -1 : b - a;
  }

  private record Usage(long cpu, long allocated, long gc) {
    static Usage read() {
      long cpu = -1, allocated = -1, gc = -1;
      try {
        if (ManagementFactory.getOperatingSystemMXBean()
            instanceof com.sun.management.OperatingSystemMXBean os) cpu = os.getProcessCpuTime();
        if (ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean threads
            && threads.isThreadAllocatedMemorySupported()
            && threads.isThreadAllocatedMemoryEnabled())
          allocated = threads.getTotalThreadAllocatedBytes();
        gc =
            ManagementFactory.getGarbageCollectorMXBeans().stream()
                .mapToLong(b -> b.getCollectionTime())
                .filter(t -> t >= 0)
                .reduce(Long::sum)
                .orElse(-1);
      } catch (SecurityException | UnsupportedOperationException e) {
        // Keep inaccessible counters unavailable. Do not relax the security settings.
      }
      return new Usage(cpu, allocated, gc);
    }
  }

  @Test
  public void testRecreation() throws Exception {
    for (boolean http : List.of(true, false)) {
      String name = http ? "load_http" : "load_zk";
      create(name, 0, "1");
      try (var probe = new Probe(http, true)) {
        query(probe.client, name, "1");
        CollectionAdminRequest.deleteCollection(name).process(cluster.getSolrClient());
        create(name, 1, "2");
        long begin = System.nanoTime(), sends = probe.sends.sum(), lookups = probe.lookups.sum();
        query(probe.client, name, "2");
        System.out.printf(
            Locale.ROOT,
            "CLOUD_RECREATED provider=%s firstCorrectUs=%d sends=%d lookups=%d%n",
            probe.provider,
            (System.nanoTime() - begin) / 1000,
            probe.sends.sum() - sends,
            probe.lookups.sum() - lookups);
        query(probe.client, name, "2");
      }
    }
  }

  private static void create(String name, int node, String id) throws Exception {
    CollectionAdminRequest.createCollection(name, "conf", 1, 1)
        .setCreateNodeSet(cluster.getJettySolrRunner(node).getNodeName())
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(name, 1, 1);
    var leader = cluster.getSolrClient(getCollectionState(name).getLeader("shard1"));
    leader.add(new SolrInputDocument("id", id));
    leader.commit();
  }

  private static class Client extends CloudHttp2SolrClient {
    Client(CloudSolrClient.Builder builder) {
      super(builder);
    }

    void expire() {
      collectionStateCache.timeToLiveMs = 0;
    }

    void restore() {
      collectionStateCache.timeToLiveMs = TimeUnit.DAYS.toMillis(1);
    }
  }

  private static class Probe implements AutoCloseable {
    final LongAdder sends = new LongAdder(), lookups = new LongAdder();
    final String provider;
    final Client client;
    final HttpJettySolrClient status;
    volatile boolean unavailable;

    Probe(boolean http, boolean parallel) throws Exception {
      provider = http ? "http" : "zk";
      status = http ? new HttpJettySolrClient.Builder().build() : null;
      try {
        var delegate =
            new DelegatingClusterStateProvider(
                http
                    ? new HttpClusterStateProvider<>(
                        List.of(cluster.getJettySolrRunner(0).getBaseUrl().toString()), status)
                    : new ZkClientClusterStateProvider(cluster.getZkServer().getZkAddress())) {
              @Override
              public ClusterState.CollectionRef getState(String collection) {
                lookups.increment();
                if (unavailable)
                  throw new SolrException(
                      SolrException.ErrorCode.SERVICE_UNAVAILABLE, "workload lookup failure");
                return super.getState(collection);
              }
            };
        client =
            new Client(
                new CloudSolrClient.Builder(delegate)
                    .withParallelUpdates(parallel)
                    .withCollectionCacheTtl(1, TimeUnit.DAYS)
                    .withHttpClientBuilder(
                        new HttpJettySolrClient.Builder()
                            .addListenerFactory(
                                () ->
                                    new RequestResponseListener() {
                                      @Override
                                      public void onQueued(Request request) {
                                        sends.increment();
                                      }
                                    })));
      } catch (Exception | Error e) {
        if (status != null) status.close();
        throw e;
      }
    }

    @Override
    public void close() {
      try {
        client.close();
      } finally {
        if (status != null) status.close();
      }
    }
  }
}
