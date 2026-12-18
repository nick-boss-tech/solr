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
package org.apache.solr.client.solrj.jetty;

import static org.apache.solr.core.CoreContainer.ALLOW_PATHS_SYSPROP;

import com.carrotsearch.randomizedtesting.RandomizedTest;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.client.solrj.RequestNotSentException;
import org.apache.solr.client.solrj.impl.HttpJdkSolrClient;
import org.apache.solr.client.solrj.impl.HttpSolrClient;
import org.apache.solr.client.solrj.request.SolrQuery;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.util.EnvUtils;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.util.ExternalPaths;
import org.apache.solr.util.SocketProxy;
import org.apache.solr.util.SolrJettyTestRule;
import org.apache.solr.util.TimeOut;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;

public class HttpJettySolrClientProxyTest extends SolrTestCaseJ4 {

  @ClassRule public static SolrJettyTestRule solrTestRule = new SolrJettyTestRule();

  // TODO add SSL test

  @BeforeClass
  public static void beforeTest() throws Exception {
    RandomizedTest.assumeFalse(sslConfig.isSSLMode());

    EnvUtils.setProperty(
        ALLOW_PATHS_SYSPROP,
        ExternalPaths.SERVER_HOME.toAbsolutePath().toString()); // Needed for configset location
    solrTestRule.enableProxy();
    solrTestRule.startSolr();
    // Actually only need extremely minimal configSet but just use the default
    solrTestRule
        .newCollection()
        .withConfigSet(ExternalPaths.DEFAULT_CONFIGSET) // TODO should be default for empty home
        .create();
  }

  private SocketProxy proxy;

  private String host;

  private String url;

  @Before
  public void before() {
    this.proxy = solrTestRule.getJetty().getProxy();
    this.host = proxy.getUrl().getHost();
    this.url = "http://" + host + ":" + (proxy.getUrl().getPort() + 10) + "/solr";
  }

  @Test
  public void testProxyWithHttp2SolrClient() throws Exception {
    assertNotNull(proxy);
    var builder =
        new HttpJettySolrClient.Builder(url)
            .withProxyConfiguration(host, proxy.getListenPort(), false, false);

    try (HttpJettySolrClient client = builder.build()) {
      testProxy(client);
    }
  }

  @Test
  public void testProbeImmediateProxyCut() throws Exception {
    probeCut(0, 100, true);
  }

  @Test
  public void testProbeDelayedProxyCut() throws Exception {
    probeCut(1, 100, true);
  }

  @Test
  public void testProbeUncutControl() throws Exception {
    probeCut(0, 30, false);
  }

  private void probeCut(int delayMillis, int rounds, boolean cut) throws Exception {
    int errors = 0;
    int notSent = 0;
    int found = 0;
    try (HttpJettySolrClient reader =
        new HttpJettySolrClient.Builder(solrTestRule.getBaseUrl()).build()) {
      for (int i = 0; i < rounds; i++) {
        String id = "retry-map-" + cut + "-" + delayMillis + "-" + i;
        try (HttpJettySolrClient client =
            new HttpJettySolrClient.Builder(proxy.getUrl().toString())
                .useHttp1_1(false)
                .withConnectionTimeout(3, TimeUnit.SECONDS)
                .withIdleTimeout(10, TimeUnit.SECONDS)
                .build()) {
          UpdateRequest warm = new UpdateRequest().add("id", id + "-warm");
          warm.addHeader("X-Solr-Probe-Id", id + "-warm");
          client.request(warm, DEFAULT_TEST_COLLECTION_NAME);
          if (cut) {
            System.out.println("SOLRJ_PROBE event=cut id=" + id + " ns=" + System.nanoTime());
            proxy.close();
            if (delayMillis != 0) {
              Thread.sleep(delayMillis);
            }
          }
          UpdateRequest update = new UpdateRequest().add("id", id);
          update.addHeader("X-Solr-Probe-Id", id);
          try {
            client.request(update, DEFAULT_TEST_COLLECTION_NAME);
            System.out.println("SOLRJ_PROBE event=result id=" + id + " outcome=success");
          } catch (Exception e) {
            errors++;
            boolean unsent = SolrException.hasCause(e, RequestNotSentException.class);
            if (unsent) notSent++;
            System.out.println(
                "SOLRJ_PROBE event=result id="
                    + id
                    + " outcome=error unsent="
                    + unsent
                    + " exception="
                    + e
                    + " ns="
                    + System.nanoTime());
            e.printStackTrace(System.out);
          } finally {
            if (cut) proxy.reopen();
          }
          boolean present = reader.getById(DEFAULT_TEST_COLLECTION_NAME, id) != null;
          if (present) found++;
          System.out.println("SOLRJ_PROBE event=rtg id=" + id + " present=" + present);
        }
      }
    }
    System.out.println(
        "SOLRJ_PROBE event=summary cut="
            + cut
            + " delayMillis="
            + delayMillis
            + " rounds="
            + rounds
            + " errors="
            + errors
            + " notSent="
            + notSent
            + " found="
            + found);
  }

  @Test
  public void testProbeReplaySemanticsWithInterveningWrites() throws Exception {
    String id = "retry-map-semantics";
    try (HttpJettySolrClient client =
        new HttpJettySolrClient.Builder(solrTestRule.getBaseUrl()).build()) {
      client.add(DEFAULT_TEST_COLLECTION_NAME, new SolrInputDocument("id", id, "counter_i", 0));
      UpdateRequest increment = new UpdateRequest().add(atomic(id, "inc", 1));
      client.request(increment, DEFAULT_TEST_COLLECTION_NAME);
      client.request(increment, DEFAULT_TEST_COLLECTION_NAME);
      int afterInc = counter(client, id);
      assertEquals(2, afterInc);

      UpdateRequest setThree = new UpdateRequest().add(atomic(id, "set", 3));
      client.request(setThree, DEFAULT_TEST_COLLECTION_NAME);
      client.request(new UpdateRequest().add(atomic(id, "set", 7)), DEFAULT_TEST_COLLECTION_NAME);
      client.request(setThree, DEFAULT_TEST_COLLECTION_NAME);
      int afterSetReplay = counter(client, id);
      assertEquals(3, afterSetReplay);

      client.deleteById(DEFAULT_TEST_COLLECTION_NAME, id);
      client.add(DEFAULT_TEST_COLLECTION_NAME, new SolrInputDocument("id", id, "counter_i", 9));
      client.deleteById(DEFAULT_TEST_COLLECTION_NAME, id);
      boolean presentAfterDeleteReplay = client.getById(DEFAULT_TEST_COLLECTION_NAME, id) != null;
      assertFalse(presentAfterDeleteReplay);
      System.out.println(
          "SOLRJ_REPLAY_PROBE increment="
              + afterInc
              + " setAfterInterveningWrite="
              + afterSetReplay
              + " recreatedDocAfterDeleteReplay="
              + presentAfterDeleteReplay);
    }
  }

  @Test
  public void testProbeVersionedIncrementReplay() throws Exception {
    String id = "retry-map-versioned";
    try (HttpJettySolrClient client =
        new HttpJettySolrClient.Builder(solrTestRule.getBaseUrl()).build()) {
      client.add(DEFAULT_TEST_COLLECTION_NAME, new SolrInputDocument("id", id, "counter_i", 0));
      SolrDocument before = client.getById(DEFAULT_TEST_COLLECTION_NAME, id);
      Object version = before.getFieldValue("_version_");
      assertTrue(version instanceof Number);
      SolrInputDocument doc = atomic(id, "inc", 1);
      doc.setField("_version_", version);
      UpdateRequest request = new UpdateRequest().add(doc);
      client.request(request, DEFAULT_TEST_COLLECTION_NAME);
      SolrException conflict =
          expectThrows(
              SolrException.class, () -> client.request(request, DEFAULT_TEST_COLLECTION_NAME));
      assertEquals(409, conflict.code());
      int finalCounter = counter(client, id);
      assertEquals(1, finalCounter);
      System.out.println(
          "SOLRJ_REPLAY_PROBE versionedReplayStatus="
              + conflict.code()
              + " finalCounter="
              + finalCounter);
    }
  }

  @Test
  public void testProbeExistenceVersionIncrementReplay() throws Exception {
    String id = "retry-map-version-exists";
    try (HttpJettySolrClient client =
        new HttpJettySolrClient.Builder(solrTestRule.getBaseUrl()).build()) {
      client.add(DEFAULT_TEST_COLLECTION_NAME, new SolrInputDocument("id", id, "counter_i", 0));
      SolrInputDocument doc = atomic(id, "inc", 1);
      doc.setField("_version_", 1L);
      UpdateRequest request = new UpdateRequest().add(doc);
      client.request(request, DEFAULT_TEST_COLLECTION_NAME);
      client.request(request, DEFAULT_TEST_COLLECTION_NAME);
      int finalCounter = counter(client, id);
      System.out.println(
          "SOLRJ_VERSION_PROBE condition=exists version=1 attempts=2 counter=" + finalCounter);
      assertEquals(2, finalCounter);
    }
  }

  @Test
  public void testProbeNoConstraintIncrementReplay() throws Exception {
    String id = "retry-map-version-zero";
    try (HttpJettySolrClient client =
        new HttpJettySolrClient.Builder(solrTestRule.getBaseUrl()).build()) {
      client.add(DEFAULT_TEST_COLLECTION_NAME, new SolrInputDocument("id", id, "counter_i", 0));
      SolrInputDocument doc = atomic(id, "inc", 1);
      doc.setField("_version_", 0L);
      UpdateRequest request = new UpdateRequest().add(doc);
      client.request(request, DEFAULT_TEST_COLLECTION_NAME);
      client.request(request, DEFAULT_TEST_COLLECTION_NAME);
      int finalCounter = counter(client, id);
      System.out.println(
          "SOLRJ_VERSION_PROBE condition=unconditional version=0 attempts=2 counter="
              + finalCounter);
      assertEquals(2, finalCounter);
    }
  }

  @Test
  public void testProbeCreateIfAbsentVersionReplay() throws Exception {
    String id = "retry-map-version-absent";
    try (HttpJettySolrClient client =
        new HttpJettySolrClient.Builder(solrTestRule.getBaseUrl()).build()) {
      client.deleteById(DEFAULT_TEST_COLLECTION_NAME, id);
      SolrInputDocument doc = new SolrInputDocument("id", id, "counter_i", 3);
      doc.setField("_version_", -1L);
      UpdateRequest request = new UpdateRequest().add(doc);
      client.request(request, DEFAULT_TEST_COLLECTION_NAME);
      SolrException conflict =
          expectThrows(
              SolrException.class, () -> client.request(request, DEFAULT_TEST_COLLECTION_NAME));
      int finalCounter = counter(client, id);
      System.out.println(
          "SOLRJ_VERSION_PROBE condition=absent version=-1 attempts=2 status="
              + conflict.code()
              + " counter="
              + finalCounter);
      assertEquals(409, conflict.code());
      assertEquals(3, finalCounter);
    }
  }

  @Test
  public void testProbeExactVersionWithSuppressedConflict() throws Exception {
    String id = "retry-map-version-suppressed";
    try (HttpJettySolrClient client =
        new HttpJettySolrClient.Builder(solrTestRule.getBaseUrl()).build()) {
      client.add(DEFAULT_TEST_COLLECTION_NAME, new SolrInputDocument("id", id, "counter_i", 0));
      Object version = client.getById(DEFAULT_TEST_COLLECTION_NAME, id).getFieldValue("_version_");
      assertTrue(version instanceof Number);
      SolrInputDocument doc = atomic(id, "inc", 1);
      doc.setField("_version_", version);
      UpdateRequest request = new UpdateRequest().add(doc);
      request.setParam("failOnVersionConflicts", "false");
      client.request(request, DEFAULT_TEST_COLLECTION_NAME);
      Object replayResponse = client.request(request, DEFAULT_TEST_COLLECTION_NAME);
      int finalCounter = counter(client, id);
      System.out.println(
          "SOLRJ_VERSION_PROBE condition=exact suppressed=true response="
              + replayResponse
              + " counter="
              + finalCounter);
      assertEquals(1, finalCounter);
    }
  }

  @Test
  public void testProbeAppliedBeforeResponseLoss() throws Exception {
    String id = "retry-map-applied-before-response-loss";
    ExecutorService executor =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("response-loss"));
    boolean proxyClosed = false;
    Future<?> updateFuture = null;
    try (HttpJettySolrClient reader =
            new HttpJettySolrClient.Builder(solrTestRule.getBaseUrl()).build();
        HttpJettySolrClient client =
            new HttpJettySolrClient.Builder(proxy.getUrl().toString())
                .useHttp1_1(false)
                .withIdleTimeout(30, TimeUnit.SECONDS)
                .build()) {
      try {
        reader.add(DEFAULT_TEST_COLLECTION_NAME, new SolrInputDocument("id", id, "counter_i", 0));
        UpdateRequest warm = new UpdateRequest().add("id", id + "-warm");
        warm.addHeader("X-Solr-Probe-Id", id + "-warm");
        client.request(warm, DEFAULT_TEST_COLLECTION_NAME);
        int pausedConnections = proxy.pauseResponsesForEvidence();
        assertTrue("No established proxy connection was paused", pausedConnections > 0);
        UpdateRequest increment = new UpdateRequest().add(atomic(id, "inc", 1));
        increment.addHeader("X-Solr-Probe-Id", id);
        updateFuture =
            executor.submit(() -> client.request(increment, DEFAULT_TEST_COLLECTION_NAME));
        new TimeOut(15, TimeUnit.SECONDS, TimeSource.NANO_TIME)
            .waitFor(
                "server did not apply increment before response cut",
                () -> {
                  try {
                    return counter(reader, id) == 1;
                  } catch (Exception e) {
                    throw new RuntimeException(e);
                  }
                });
        assertFalse("response was not held by proxy", updateFuture.isDone());
        System.out.println(
            "SOLRJ_RESPONSE_PROBE event=applied id=" + id + " counter=1 ns=" + System.nanoTime());
        proxy.close();
        proxyClosed = true;
        Future<?> request = updateFuture;
        ExecutionException failure =
            expectThrows(ExecutionException.class, () -> request.get(10, TimeUnit.SECONDS));
        System.out.println(
            "SOLRJ_RESPONSE_PROBE event=client_failure id=" + id + " cause=" + failure.getCause());
        failure.printStackTrace(System.out);
        int observed = counter(reader, id);
        System.out.println(
            "SOLRJ_RESPONSE_PROBE event=after_failure id=" + id + " counter=" + observed);
        assertEquals(1, observed);
      } finally {
        if (!proxyClosed) {
          proxy.close();
          proxyClosed = true;
        }
      }
    } finally {
      if (!proxyClosed) proxy.close();
      proxy.reopen();
      if (updateFuture != null) updateFuture.cancel(true);
      ExecutorUtil.shutdownAndAwaitTermination(executor);
    }
  }

  private static SolrInputDocument atomic(String id, String operation, int value) {
    SolrInputDocument doc = new SolrInputDocument("id", id);
    doc.addField("counter_i", Map.of(operation, value));
    return doc;
  }

  private static int counter(HttpJettySolrClient client, String id) throws Exception {
    SolrDocument doc = client.getById(DEFAULT_TEST_COLLECTION_NAME, id);
    assertNotNull(doc);
    var values = doc.getFieldValues("counter_i");
    assertNotNull(values);
    assertEquals("Expected exactly one counter value", 1, values.size());
    Object value = values.iterator().next();
    assertTrue("Expected a numeric counter: " + value, value instanceof Number);
    return ((Number) value).intValue();
  }

  @Test
  public void testProxyWithHttpSolrClientJdkImpl() throws Exception {
    assertNotNull(proxy);
    var builder =
        new HttpJdkSolrClient.Builder(url)
            .withProxyConfiguration(host, proxy.getListenPort(), false, false);
    try (HttpJdkSolrClient client = builder.build()) {
      testProxy(client);
    }
    // This is a workaround for java.net.http.HttpClient not implementing closeable/autocloseable
    // until Java 21.
    Thread[] threads = new Thread[Thread.currentThread().getThreadGroup().activeCount()];
    Thread.currentThread().getThreadGroup().enumerate(threads);
    Set<Thread> tSet =
        Arrays.stream(threads)
            .filter(Objects::nonNull)
            .filter(t -> t.getName().startsWith("HttpClient-"))
            .collect(Collectors.toSet());
    for (Thread t : tSet) {
      t.interrupt();
    }
    System.gc();
  }

  /** Set up a simple http proxy and verify a request works */
  public void testProxy(HttpSolrClient client) throws Exception {
    String id = "1234";
    SolrInputDocument doc = new SolrInputDocument();
    doc.addField("id", id);
    client.add(DEFAULT_TEST_COLLECTION_NAME, doc);
    client.commit(DEFAULT_TEST_COLLECTION_NAME);
    assertEquals(
        1,
        client
            .query(DEFAULT_TEST_COLLECTION_NAME, new SolrQuery("id:" + id))
            .getResults()
            .getNumFound());

    client.deleteByQuery(DEFAULT_TEST_COLLECTION_NAME, "*:*");
    client.commit(DEFAULT_TEST_COLLECTION_NAME);
    assertEquals(
        0,
        client
            .query(DEFAULT_TEST_COLLECTION_NAME, new SolrQuery("*:*"))
            .getResults()
            .getNumFound());
  }
}
