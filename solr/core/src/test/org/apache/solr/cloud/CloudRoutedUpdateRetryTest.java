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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.cloud.DocCollection;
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

  private void assertCompletedShardIsNotRetried(boolean parallel, Failure failureType)
      throws Exception {
    CloudSolrClient ordinaryClient = cluster.getSolrClient();
    ordinaryClient.deleteByQuery(COLLECTION, "*:*");
    ordinaryClient.commit(COLLECTION);
    DocCollection collection = getCollectionState(COLLECTION);
    Map<String, String> idsByShard = new HashMap<>();
    for (int i = 0; i < 100 && idsByShard.size() < 2; i++) {
      // The collection1 test schema copies id to numeric fields.
      String id = Integer.toString(1000 + i);
      String shard =
          collection.getRouter().getTargetSlice(id, null, null, null, collection).getName();
      idsByShard.putIfAbsent(shard, id);
    }
    assertEquals("Expected ids routed to two shards", 2, idsByShard.size());
    for (String id : idsByShard.values()) {
      SolrInputDocument initial = new SolrInputDocument("id", id);
      initial.addField("counter_i", 0);
      ordinaryClient.add(COLLECTION, initial);
    }
    ordinaryClient.commit(COLLECTION);

    AtomicReference<FailOneRouteClient> lbClient = new AtomicReference<>();
    try (CloudSolrClient client = newClient(lbClient, failureType, parallel)) {
      UpdateRequest update = new UpdateRequest();
      for (String id : idsByShard.values()) {
        SolrInputDocument doc = new SolrInputDocument("id", id);
        doc.addField("counter_i", Map.of("inc", 1));
        update.add(doc);
      }

      Exception failure = null;
      try {
        client.request(update, COLLECTION);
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
          "ROUTE_OBSERVATION parallel=" + parallel + " failure=" + failureType
              + " shards=" + idsByShard + " appliedId=" + wrapper.successfulId.get()
              + " failedId=" + wrapper.failedId.get() + " appliedCounter=" + counter(success)
              + " failedCounter=" + counter(failed) + " appliedAttempts="
              + wrapper.successfulAttempts.get() + " failedAttempts=" + wrapper.failedAttempts.get()
              + " exception=" + (failure == null ? "none" : failure.getClass().getName()));
      if (failure != null) {
        failure.printStackTrace(System.out);
      }
      assertNotNull("Expected the injected route failure", failure);
      if (failureType == Failure.UNSENT) {
        assertTrue(SolrException.hasCause(failure, RequestNotSentException.class));
      }
      if (parallel) {
        assertTrue(failure instanceof CloudSolrClient.RouteException);
      } else if (failureType == Failure.UNSENT) {
        assertTrue(failure instanceof SolrServerException);
      } else {
        assertTrue(failure instanceof SolrException);
      }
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
          "SINGLE_OBSERVATION id=" + id + " counter=" + counter(doc)
              + " appliedAttempts=" + lbClient.get().successfulAttempts.get()
              + " failedAttempts=" + lbClient.get().failedAttempts.get());
      assertEquals(1, counter(doc));
      assertEquals(1, lbClient.get().failedAttempts.get());
      assertEquals(1, lbClient.get().successfulAttempts.get());
    }
  }

  @Test
  public void testCommitFailureDoesNotReplayCompletedUpdate() throws Exception {
    CloudSolrClient ordinaryClient = cluster.getSolrClient();
    String id = "2002";
    SolrInputDocument initial = new SolrInputDocument("id", id);
    initial.addField("counter_i", 0);
    ordinaryClient.add(COLLECTION, initial);
    ordinaryClient.commit(COLLECTION);
    AtomicReference<FailOneRouteClient> lbClient = new AtomicReference<>();
    try (CloudSolrClient client = newClient(lbClient, Failure.AFTER_ROUTED, false)) {
      SolrInputDocument increment = new SolrInputDocument("id", id);
      increment.addField("counter_i", Map.of("inc", 1));
      UpdateRequest update = new UpdateRequest();
      update.add(increment);
      update.setAction(UpdateRequest.ACTION.COMMIT, true, true);
      Exception failure = expectThrows(Exception.class, () -> client.request(update, COLLECTION));
      assertTrue(SolrException.hasCause(failure, RequestNotSentException.class));
      SolrDocument doc = ordinaryClient.getById(COLLECTION, id);
      assertNotNull(doc);
      System.out.println(
          "COMMIT_OBSERVATION id=" + id + " counter=" + counter(doc)
              + " appliedAttempts=" + lbClient.get().successfulAttempts.get()
              + " commitAttempts=" + lbClient.get().failedAttempts.get()
              + " exception=" + failure.getClass().getName());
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
    return new CloudSolrClient.Builder(cluster.getZkServer().getZkAddress()) {
      @Override
      protected LBSolrClient createOrGetLbClient(HttpSolrClient httpClient) {
        FailOneRouteClient wrapper =
            new FailOneRouteClient(super.createOrGetLbClient(httpClient), failureType);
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

  private enum Failure {
    UNSENT,
    INVALID_STATE,
    UNAVAILABLE,
    SINGLE_UNSENT,
    AFTER_ROUTED
  }

  private static class FailOneRouteClient extends LBSolrClient {
    private final LBSolrClient delegate;
    private final Failure failureType;
    private final AtomicReference<String> successfulId = new AtomicReference<>();
    private final AtomicReference<String> failedId = new AtomicReference<>();
    private final AtomicInteger successfulAttempts = new AtomicInteger();
    private final AtomicInteger failedAttempts = new AtomicInteger();
    private final CountDownLatch firstSuccess = new CountDownLatch(1);

    private FailOneRouteClient(LBSolrClient delegate, Failure failureType) {
      super(List.of());
      this.delegate = delegate;
      this.failureType = failureType;
    }

    @Override
    public Rsp request(Req route) throws SolrServerException, IOException {
      UpdateRequest update = (UpdateRequest) route.getRequest();
      if (failureType == Failure.AFTER_ROUTED && update.getDocuments() == null) {
        failedAttempts.incrementAndGet();
        throw new SolrServerException(
            "Simulated unsent commit",
            new RequestNotSentException("Request was not sent", new IOException("test failure")));
      }
      if (update.getDocuments() == null || update.getDocuments().size() != 1) {
        throw new IllegalStateException("Expected one document per shard");
      }
      String id = update.getDocuments().get(0).getFieldValue("id").toString();
      if (failureType == Failure.AFTER_ROUTED) {
        successfulAttempts.incrementAndGet();
        return delegate.request(route);
      }
      if (failureType == Failure.SINGLE_UNSENT) {
        if (failedAttempts.compareAndSet(0, 1)) {
          throw new SolrServerException(
              "Simulated unsent route",
              new RequestNotSentException("Request was not sent", new IOException("test failure")));
        }
        successfulAttempts.incrementAndGet();
        return delegate.request(route);
      }
      successfulId.compareAndSet(null, id);
      if (id.equals(successfulId.get())) {
        successfulAttempts.incrementAndGet();
        Rsp response = delegate.request(route);
        firstSuccess.countDown();
        return response;
      }
      try {
        if (!firstSuccess.await(30, TimeUnit.SECONDS)) {
          throw new IllegalStateException("The other shard did not complete");
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new SolrServerException(e);
      }
      failedId.set(id);
      failedAttempts.incrementAndGet();
      if (failureType == Failure.UNSENT) {
        throw new SolrServerException(
            "Simulated exhausted route",
            new RequestNotSentException("Request was not sent", new IOException("test failure")));
      }
      throw new SolrException(
          failureType == Failure.INVALID_STATE
              ? SolrException.ErrorCode.INVALID_STATE
              : SolrException.ErrorCode.SERVICE_UNAVAILABLE,
          "Simulated failed route");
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
