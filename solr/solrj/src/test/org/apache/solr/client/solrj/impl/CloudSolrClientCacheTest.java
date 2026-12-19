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

package org.apache.solr.client.solrj.impl;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketException;
import java.nio.channels.ClosedChannelException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Supplier;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.client.solrj.RequestNotSentException;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.jetty.LBJettySolrClient;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.cloud.ClusterState;
import org.apache.solr.common.cloud.DocCollection;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.common.util.SimpleOrderedMap;
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.apache.solr.common.util.Utils;
import org.apache.solr.util.LogListener;
import org.junit.BeforeClass;

public class CloudSolrClientCacheTest extends SolrTestCaseJ4 {

  @BeforeClass
  public static void beforeClass() {
    assumeWorkingMockito();
  }

  public void testCaching() throws Exception {
    String collName = "gettingstarted";
    Set<String> livenodes = new HashSet<>();
    Map<String, ClusterState.CollectionRef> refs = new HashMap<>();
    Map<String, DocCollection> colls = new HashMap<>();

    class Ref extends ClusterState.CollectionRef {
      private String c;

      public Ref(String c) {
        super(null);
        this.c = c;
      }

      @Override
      public boolean isLazilyLoaded() {
        return true;
      }

      @Override
      public DocCollection get() {
        gets.incrementAndGet();
        return colls.get(c);
      }
    }
    Map<String, Function<?, ?>> responses = new HashMap<>();
    NamedList<Object> okResponse = new NamedList<>();
    okResponse.add("responseHeader", new NamedList<>(Map.of("status", 0)));

    LBJettySolrClient mockLbclient = getMockLbHttpSolrClient(responses);
    AtomicInteger lbhttpRequestCount = new AtomicInteger();
    try (ClusterStateProvider clusterStateProvider = getStateProvider(livenodes, refs);
        CloudSolrClient cloudClient =
            new RandomizingCloudSolrClientBuilder(clusterStateProvider) {
              @Override
              protected LBSolrClient createOrGetLbClient(HttpSolrClient myClient) {
                return mockLbclient;
              }
            }.build()) {
      livenodes.addAll(Set.of("192.168.1.108:7574_solr", "192.168.1.108:8983_solr"));
      byte[] coll1StateBytes = COLL1_STATE.getBytes(UTF_8);
      @SuppressWarnings("unchecked")
      Map<String, Object> stateMap =
          (Map<String, Object>) Utils.fromJSON(coll1StateBytes, 0, coll1StateBytes.length);
      ClusterState cs =
          ClusterState.createFromCollectionMap(1, stateMap, Set.of(), Instant.now(), null);
      refs.put(collName, new Ref(collName));
      colls.put(collName, cs.getCollectionOrNull(collName));
      responses.put(
          "request",
          o -> {
            int i = lbhttpRequestCount.incrementAndGet();
            if (i == 1) {
              return new ConnectException("TEST");
            }
            if (i == 2) {
              return new SocketException("TEST");
            }
            if (i == 3) {
              return new ConnectException("TEST");
            }
            return okResponse;
          });
      UpdateRequest update = new UpdateRequest().add("id", "123", "desc", "Something 0");

      cloudClient.request(update, collName);
      // Async refresh with deduplication means rapid retries can share the same Future.
      // Race: sometimes async completes fast enough for 2 fetches, sometimes only 1.
      int fetchCount = refs.get(collName).getCount();
      assertTrue("Expected 1 or 2 fetches, got " + fetchCount, fetchCount >= 1 && fetchCount <= 2);
    }
  }

  public void testTransientSecondRouteFailureReturnsPartialFailure() throws Exception {
    var lb = mock(LBSolrClient.class);
    var failure = new RequestNotSentException("second route unsent", new IOException());
    when(lb.request(any(LBSolrClient.Req.class)))
        .thenReturn(routeSuccess())
        .thenThrow(failure)
        .thenReturn(routeSuccess());
    try (var client = routedClient(lb, false, true)) {
      var error = expectThrows(SolrServerException.class, () -> client.request(splitUpdate()));
      assertSame(failure, error.getCause());
      verify(lb, times(2)).request(any(LBSolrClient.Req.class));
    }
  }

  public void testAllParallelRoutesUnsentCanRecover() throws Exception {
    var lb = mock(LBSolrClient.class);
    when(lb.request(any(LBSolrClient.Req.class)))
        .thenThrow(new ConnectException("first connection refused"))
        .thenThrow(new RequestNotSentException("second route unsent", new IOException()))
        .thenReturn(routeSuccess());
    try (var client = routedClient(lb, true, true)) {
      assertNotNull(client.request(splitUpdate()));
      verify(lb, times(4)).request(any(LBSolrClient.Req.class));
    }
  }

  public void testLastEndpointUnsentCannotClearEarlierAttempts() throws Exception {
    var lb = mock(LBSolrClient.class);
    var failure = new RequestNotSentException("last endpoint unsent", new IOException());
    when(lb.request(any(LBSolrClient.Req.class)))
        .thenAnswer(
            call -> {
              LBSolrClient.Req route = call.getArgument(0);
              assertEquals(2, route.getEndpoints().size());
              throw failure;
            })
        .thenReturn(routeSuccess());
    try (var client = routedClient(lb, false, false)) {
      var error = expectThrows(SolrServerException.class, () -> client.request(splitUpdate()));
      assertSame(failure, error.getCause());
      verify(lb, times(1)).request(any(LBSolrClient.Req.class));
    }
  }

  public void testInterruptDoesNotReplayOutstandingRoutes() throws Exception {
    var lb = mock(LBSolrClient.class);
    var started = new CountDownLatch(2);
    var finish = new CountDownLatch(1);
    var applied = new CountDownLatch(2);
    when(lb.request(any(LBSolrClient.Req.class)))
        .thenAnswer(
            call -> {
              started.countDown();
              assertTrue("Timed out waiting to release routes", finish.await(30, TimeUnit.SECONDS));
              applied.countDown();
              return routeSuccess();
            });
    var sender = new AtomicReference<Thread>();
    var executor =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("sender"));
    try (var client = routedClient(lb, true, true)) {
      try {
        var update = splitUpdate();
        var result =
            executor.submit(
                () -> {
                  sender.set(Thread.currentThread());
                  var failure =
                      expectThrows(SolrServerException.class, () -> client.request(update));
                  assertTrue(failure.getCause() instanceof InterruptedException);
                  return Thread.currentThread().isInterrupted();
                });
        assertTrue("Both routes must be in flight", started.await(30, TimeUnit.SECONDS));
        sender.get().interrupt();
        assertTrue("Expected interrupt flag", result.get(10, TimeUnit.SECONDS));
        assertEquals("Caller failed before either write finished", 2, applied.getCount());
        finish.countDown();
        assertTrue("Both writes can still finish", applied.await(30, TimeUnit.SECONDS));
      } finally {
        finish.countDown();
      }
    } finally {
      ExecutorUtil.shutdownAndAwaitTermination(executor);
    }
    verify(lb, times(2)).request(any(LBSolrClient.Req.class));
  }

  public void testParallelLostResponseBlocksReplayWithEitherPrimaryCause() throws Exception {
    // Assign the faults by shard. Changing callback timing alone need not change Future order.
    Set<Throwable> primary = new HashSet<>();
    var lost = new ClosedChannelException();
    var unsent = new RequestNotSentException("unsent", new IOException());
    for (String lostShard : List.of("shard1", "shard2")) {
      var lb = mock(LBSolrClient.class);
      when(lb.request(any(LBSolrClient.Req.class)))
          .thenAnswer(
              call -> {
                LBSolrClient.Req route = call.getArgument(0);
                throw route.getEndpoints().get(0).getCore().contains(lostShard) ? lost : unsent;
              });
      try (var client = routedClient(lb, true, true)) {
        var error =
            expectThrows(CloudSolrClient.RouteException.class, () -> client.request(splitUpdate()));
        var failures = error.getThrowables();
        assertEquals(2, failures.size());
        assertEquals(Set.of(lost, unsent), Set.of(failures.getVal(0), failures.getVal(1)));
        assertSame(failures.getVal(0), error.getCause());
        primary.add(error.getCause());
        verify(lb, times(2)).request(any(LBSolrClient.Req.class));
      }
    }
    assertEquals(Set.of(lost, unsent), primary);
  }

  public void testParallelStaleRouteRefreshesRegardlessOfPrimaryCause() throws Exception {
    // Swap the failing shards. Future collection order can differ from callback order.
    Set<Integer> primaryCodes = new HashSet<>();
    for (String staleShard : List.of("shard1", "shard2")) {
      var lb = mock(LBSolrClient.class);
      var stale = new SolrException(SolrException.ErrorCode.INVALID_STATE, "stale");
      var rejected = new SolrException(SolrException.ErrorCode.BAD_REQUEST, "rejected");
      when(lb.request(any(LBSolrClient.Req.class)))
          .thenAnswer(
              call -> {
                LBSolrClient.Req route = call.getArgument(0);
                throw route.getEndpoints().get(0).getCore().contains(staleShard) ? stale : rejected;
              });
      var refreshed = new CountDownLatch(1);
      var collection = loadCollection("gettingstarted", 1);
      var ref = new TestCollectionRef(() -> collection, new AtomicInteger(), refreshed, null, 2);
      try (var client = routedClient(lb, true, true, ref)) {
        var error =
            expectThrows(CloudSolrClient.RouteException.class, () -> client.request(splitUpdate()));
        assertEquals(2, error.getThrowables().size());
        assertEquals(
            Set.of(stale, rejected),
            Set.of(error.getThrowables().getVal(0), error.getThrowables().getVal(1)));
        primaryCodes.add(error.code());
        assertTrue("Expected state refresh", refreshed.await(30, TimeUnit.SECONDS));
        verify(lb, times(2)).request(any(LBSolrClient.Req.class));
      }
    }
    assertEquals("Expected both primary causes", 2, primaryCodes.size());
  }

  public void testFirstRoute503StopsSplitUpdateButSingleRouteRecovers() throws Exception {
    var lb = mock(LBSolrClient.class);
    var unavailable = new SolrException(SolrException.ErrorCode.SERVICE_UNAVAILABLE, "shutdown");
    when(lb.request(any(LBSolrClient.Req.class)))
        .thenThrow(unavailable)
        .thenThrow(unavailable)
        .thenReturn(routeSuccess());
    try (var client = routedClient(lb, false, true)) {
      assertSame(
          unavailable, expectThrows(SolrException.class, () -> client.request(splitUpdate())));
      verify(lb, times(1)).request(any(LBSolrClient.Req.class));
      assertNotNull(client.request(new UpdateRequest().add("id", "1")));
      verify(lb, times(3)).request(any(LBSolrClient.Req.class));
    }
  }

  private static LBSolrClient.Rsp routeSuccess() {
    var rsp = new LBSolrClient.Rsp();
    rsp.rsp = new NamedList<>();
    rsp.rsp.add("responseHeader", new NamedList<>(Map.of("status", 0)));
    return rsp;
  }

  private CloudSolrClient routedClient(LBSolrClient lb, boolean parallel, boolean leadersOnly)
      throws Exception {
    return routedClient(
        lb,
        parallel,
        leadersOnly,
        new ClusterState.CollectionRef(loadCollection("gettingstarted", 1)));
  }

  private CloudSolrClient routedClient(
      LBSolrClient lb, boolean parallel, boolean leadersOnly, ClusterState.CollectionRef ref) {
    return routedClient(lb, parallel, leadersOnly, Map.of("gettingstarted", ref));
  }

  private CloudSolrClient routedClient(
      LBSolrClient lb,
      boolean parallel,
      boolean leadersOnly,
      Map<String, ClusterState.CollectionRef> refs) {
    String name = "gettingstarted";
    var provider =
        getStateProvider(Set.of("192.168.1.108:8983_solr", "192.168.1.108:7574_solr"), refs);
    var builder =
        new CloudSolrClient.Builder(provider) {
          @Override
          protected LBSolrClient createOrGetLbClient(HttpSolrClient client) {
            return lb;
          }
        };
    if (leadersOnly) {
      builder.sendDirectUpdatesToShardLeadersOnly();
    } else {
      builder.sendDirectUpdatesToAnyShardReplica();
    }
    return builder
        .withDefaultCollection(name)
        .sendUpdatesOnlyToShardLeaders()
        .withParallelUpdates(parallel)
        .build();
  }

  private UpdateRequest splitUpdate() throws Exception {
    var collection = loadCollection("gettingstarted", 1);
    var update = new UpdateRequest();
    Set<String> shards = new HashSet<>();
    for (int i = 0; i < 100 && shards.size() < 2; i++) {
      String id = Integer.toString(i);
      if (shards.add(
          collection.getRouter().getTargetSlice(id, null, null, null, collection).getName())) {
        update.add("id", id);
      }
    }
    assertEquals(2, shards.size());
    return update;
  }

  public void testMissingCollectionIsCheckedOncePerRequest() throws Exception {
    String collection = "gettingstarted";
    Map<String, ClusterState.CollectionRef> refs = new HashMap<>();
    try (ClusterStateProvider provider = spy(getStateProvider(Set.of(), refs));
        RecordingCloudSolrClient client = new RecordingCloudSolrClient(provider, 2)) {
      SolrException error =
          expectThrows(
              SolrException.class, () -> client.request(new DummyRequest(collection), collection));
      assertEquals(SolrException.ErrorCode.BAD_REQUEST.code, error.code());
      verify(provider, times(1)).getState(collection);

      refs.put(collection, new ClusterState.CollectionRef(loadCollection(collection, 1)));
      assertNotNull(client.request(new DummyRequest(collection), collection));
      verify(provider, times(2)).getState(collection);
    }
  }

  public void testStaleStateRetrySkipsStateVersionBeforeWait() throws Exception {
    String collName = "gettingstarted";
    Set<String> liveNodes = new HashSet<>(Set.of("192.168.1.108:8983_solr"));
    AtomicInteger refGets = new AtomicInteger();
    AtomicReference<DocCollection> currentDoc = new AtomicReference<>(loadCollection(collName, 1));
    Map<String, ClusterState.CollectionRef> refs =
        Map.of(collName, new TestCollectionRef(currentDoc::get, refGets, null, null, -1));
    try (ClusterStateProvider provider = getStateProvider(liveNodes, refs);
        RecordingCloudSolrClient client = new RecordingCloudSolrClient(provider, 3)) {
      client.enqueue(
          (req, cols) -> {
            throw new SolrException(SolrException.ErrorCode.INVALID_STATE, "stale");
          });
      client.enqueue((req, cols) -> null);

      DummyRequest request = new DummyRequest(collName);
      NamedList<Object> resp = client.request(request, collName);
      assertNotNull(resp);

      List<String> history = client.getStateVersionHistory();
      assertEquals(2, history.size());
      assertTrue(history.get(0).startsWith(collName + ":"));
      assertNull("Second attempt should skip _stateVer_", history.get(1));
      assertTrue("Expected refresh to be triggered", refGets.get() >= 1);
    }
  }

  public void testStaleStateVersionsParsedAsLong() throws Exception {
    String collName = "gettingstarted";
    Set<String> liveNodes = new HashSet<>(Set.of("192.168.1.108:8983_solr"));
    AtomicInteger refGets = new AtomicInteger();
    AtomicReference<DocCollection> currentDoc = new AtomicReference<>(loadCollection(collName, 1));
    Map<String, ClusterState.CollectionRef> refs =
        Map.of(collName, new TestCollectionRef(currentDoc::get, refGets, null, null, -1));
    try (ClusterStateProvider provider = getStateProvider(liveNodes, refs);
        RecordingCloudSolrClient client = new RecordingCloudSolrClient(provider, 3)) {
      // a JSON response parser reads the stale state versions as Longs
      NamedList<Object> staleResponse = new NamedList<>();
      staleResponse.add("responseHeader", new NamedList<>(Map.of("status", 0)));
      staleResponse.add(CloudSolrClient.STATE_VERSION, Map.of(collName, 2L));
      client.enqueue((req, cols) -> staleResponse);

      NamedList<Object> resp = client.request(new DummyRequest(collName), collName);
      assertNull(resp.get(CloudSolrClient.STATE_VERSION));
    }
  }

  public void testDirectUpdatesToLeadersSkipStateVersionBeforeWait() throws Exception {
    String collName = "gettingstarted";
    Set<String> liveNodes = new HashSet<>(Set.of("192.168.1.108:8983_solr"));
    AtomicInteger refGets = new AtomicInteger();
    AtomicReference<DocCollection> currentDoc = new AtomicReference<>(loadCollection(collName, 1));
    Map<String, ClusterState.CollectionRef> refs =
        Map.of(collName, new TestCollectionRef(currentDoc::get, refGets, null, null, -1));
    try (ClusterStateProvider provider = getStateProvider(liveNodes, refs);
        RecordingCloudSolrClient client =
            new RecordingCloudSolrClient(provider, true, true, true, 3)) {
      client.enqueue(
          (req, cols) -> {
            throw new SolrException(SolrException.ErrorCode.INVALID_STATE, "stale");
          });
      client.enqueue((req, cols) -> null);

      DummyUpdateRequest request = new DummyUpdateRequest(collName);
      NamedList<Object> resp = client.request(request, collName);
      assertNotNull(resp);

      List<String> history = client.getStateVersionHistory();
      assertEquals(2, history.size());
      assertTrue(history.get(0).startsWith(collName + ":"));
      assertNull(history.get(1));
      assertTrue(refGets.get() >= 1);
    }
  }

  public void testStaleStateRetryWaitsAfterSkipFailure() throws Exception {
    String collName = "gettingstarted";
    AtomicReference<DocCollection> currentDoc = new AtomicReference<>(loadCollection(collName, 1));

    // Track when refresh is triggered to ensure the async refresh mechanism is used
    AtomicInteger refGets = new AtomicInteger();
    TestCollectionRef ref = new TestCollectionRef(currentDoc::get, refGets, null, null, -1);
    Map<String, ClusterState.CollectionRef> refs = Map.of(collName, ref);
    Set<String> liveNodes = new HashSet<>(Set.of("192.168.1.108:8983_solr"));

    try (ClusterStateProvider provider = getStateProvider(liveNodes, refs);
        RecordingCloudSolrClient client = new RecordingCloudSolrClient(provider, 2)) {
      // First attempt: returns stale error, triggers skipStateVersion retry
      client.enqueue(
          (req, cols) -> {
            throw new SolrException(SolrException.ErrorCode.INVALID_STATE, "stale-first");
          });
      // Second attempt (skipStateVersion retry): also returns stale error
      client.enqueue(
          (req, cols) -> {
            throw new SolrException(SolrException.ErrorCode.INVALID_STATE, "stale-second");
          });
      // Third attempt (after waiting for refresh): succeeds
      client.enqueue((req, cols) -> null);

      DummyRequest request = new DummyRequest(collName);
      NamedList<Object> resp = client.request(request, collName);
      assertNotNull(resp);

      // Verify the retry sequence:
      // 1. First attempt with state version
      // 2. skipStateVersion retry without state version
      // 3. Final retry with refreshed state version
      List<String> history = client.getStateVersionHistory();
      assertEquals("Should have 3 attempts", 3, history.size());
      assertTrue(
          "First attempt should have state param", history.get(0).startsWith(collName + ":"));
      assertNull("skipStateVersion attempt should NOT have state param", history.get(1));
      assertTrue(
          "Final attempt should have state param after refresh",
          history.get(2).startsWith(collName + ":"));

      // Verify refresh was triggered (at least initial load + refresh after stale errors)
      assertTrue("Refresh should have been called", refGets.get() >= 2);
    }
  }

  public void testStateRefreshThreadsConfiguredViaBuilder() throws Exception {
    String collName = "gettingstarted";
    AtomicReference<DocCollection> currentDoc = new AtomicReference<>(loadCollection(collName, 1));
    Map<String, ClusterState.CollectionRef> refs =
        Map.of(
            collName, new TestCollectionRef(currentDoc::get, new AtomicInteger(), null, null, -1));
    Set<String> liveNodes = new HashSet<>(Set.of("192.168.1.108:8983_solr"));

    try (ClusterStateProvider provider = getStateProvider(liveNodes, refs);
        RecordingCloudSolrClient client = new RecordingCloudSolrClient(provider, 7)) {
      assertEquals(7, client.getStateRefreshParallelism());
    }
  }

  public void testRemovedCollectionDoesNotSendToCachedRoutes() throws Exception {
    String name = "gettingstarted";
    var refs = new ConcurrentHashMap<String, ClusterState.CollectionRef>();
    refs.put(
        name,
        new ClusterState.CollectionRef(loadCollection(name, 1)) {
          @Override
          public boolean isKnownStale() {
            return refs.get(name) != this;
          }
        });
    try (var provider = getStateProvider(Set.of(), refs);
        var client = new RecordingCloudSolrClient(provider, 1)) {
      client.request(splitUpdate(), name);
      refs.remove(name);
      var error = expectThrows(SolrException.class, () -> client.request(splitUpdate(), name));
      assertEquals(SolrException.ErrorCode.BAD_REQUEST.code, error.code());
      assertEquals("Only the warm-up should be sent", 1, client.getStateVersionHistory().size());
    }
  }

  public void testRecreationDuringRefreshWithSameVersion() throws Exception {
    String name = "gettingstarted";
    var old = loadCollection(name, 1);
    var current = loadCollection(name, 1);
    var replacement = new ClusterState.CollectionRef(current);
    var refs = new ConcurrentHashMap<String, ClusterState.CollectionRef>();
    var started = new CountDownLatch(1);
    var finish = new CountDownLatch(1);
    var reads = new AtomicInteger();
    var original =
        new TestCollectionRef(() -> old, reads, started, finish, 2) {
          @Override
          public boolean isKnownStale() {
            return refs.get(name) != this;
          }
        };
    refs.put(name, original);
    try (var provider = getStateProvider(Set.of(), refs);
        var client = new RecordingCloudSolrClient(provider, 1)) {
      assertSame(old, client.getDocCollection(name, null));
      assertSame(old, client.getDocCollection(name, null));
      assertEquals("A cache hit must not load the reference", 1, reads.get());
      var executor =
          ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("refresh"));
      try {
        // Force a refresh, then replace the collection while the old read is in flight.
        var pending = executor.submit(() -> client.getDocCollection(name, 2));
        assertTrue("Refresh did not start", started.await(30, TimeUnit.SECONDS));
        refs.put(name, replacement);
        finish.countDown();
        assertSame("Old state returned by refresh", current, pending.get(30, TimeUnit.SECONDS));
        assertSame("Old state survived in the cache", current, client.getDocCollection(name, null));
        assertEquals("Load the replacement only once", 1, replacement.getCount());
      } finally {
        finish.countDown();
        ExecutorUtil.shutdownAndAwaitTermination(executor);
      }
    }
  }

  public void testConcurrentRefreshIsDeduplicated() throws Exception {
    String collName = "gettingstarted";
    AtomicReference<DocCollection> currentDoc = new AtomicReference<>(loadCollection(collName, 1));
    AtomicInteger refGets = new AtomicInteger();
    CountDownLatch refreshStarted = new CountDownLatch(1);
    CountDownLatch releaseRefresh = new CountDownLatch(1);
    Map<String, ClusterState.CollectionRef> refs =
        Map.of(
            collName,
            new TestCollectionRef(currentDoc::get, refGets, refreshStarted, releaseRefresh, 1));
    Set<String> liveNodes = new HashSet<>(Set.of("192.168.1.108:8983_solr"));

    try (ClusterStateProvider provider = getStateProvider(liveNodes, refs);
        RecordingCloudSolrClient client = new RecordingCloudSolrClient(provider, 2)) {
      AtomicInteger sendCount = new AtomicInteger();
      client.setDefaultInvocation(
          (req, cols) -> {
            if (sendCount.incrementAndGet() <= 2) {
              throw new SolrException(SolrException.ErrorCode.INVALID_STATE, "stale");
            }
            return null;
          });

      DummyRequest request = new DummyRequest(collName);
      ExecutorService executor =
          ExecutorUtil.newMDCAwareFixedThreadPool(
              2, new SolrNamedThreadFactory("CloudSolrClientCacheTest-parallel"));
      try {
        Future<NamedList<Object>> first = executor.submit(() -> client.request(request, collName));
        Future<NamedList<Object>> second = executor.submit(() -> client.request(request, collName));

        assertTrue(
            "Refresh should start within timeout", refreshStarted.await(30, TimeUnit.SECONDS));
        assertEquals("Only one refresh should be in flight", 1, refGets.get());
        releaseRefresh.countDown();

        NamedList<Object> firstResp = first.get(30, TimeUnit.SECONDS);
        NamedList<Object> secondResp = second.get(30, TimeUnit.SECONDS);

        assertNotNull(firstResp);
        assertNotNull(secondResp);
      } finally {
        ExecutorUtil.shutdownAndAwaitTermination(executor);
      }
    }
  }

  public void testFailedRefreshAfterReplacementStopsWrite() throws Exception {
    assertReplacementStopsWrite(false);
  }

  public void testFailedRefreshDuringReplacementStopsWrite() throws Exception {
    assertReplacementStopsWrite(true);
  }

  private void assertReplacementStopsWrite(boolean duringRead) throws Exception {
    String name = "gettingstarted";
    var refs = new ConcurrentHashMap<String, ClusterState.CollectionRef>();
    var old = loadCollection(name, 1);
    var current = loadCollection(name, 1, COLL1_STATE.replace("_replica", "_new"));
    var down = new AtomicBoolean();
    var failure = new SolrException(SolrException.ErrorCode.SERVER_ERROR, "state unavailable");
    var replacement =
        new ClusterState.CollectionRef(current) {
          @Override
          public DocCollection get() {
            if (down.get()) {
              throw failure;
            }
            return super.get();
          }
        };
    var original =
        new ClusterState.CollectionRef(old) {
          @Override
          public boolean isKnownStale() {
            return refs.get(name) != this;
          }

          @Override
          public DocCollection get() {
            if (down.get()) {
              // Deliver the replacement after the refresh selected this source, before it fails.
              refs.put(name, replacement);
              throw failure;
            }
            return super.get();
          }
        };
    refs.put(name, original);
    var targets = new ConcurrentLinkedQueue<String>();
    var lb = mock(LBSolrClient.class);
    when(lb.request(any(LBSolrClient.Req.class)))
        .thenAnswer(
            call -> {
              LBSolrClient.Req route = call.getArgument(0);
              targets.add(route.getEndpoints().get(0).getCore());
              return routeSuccess();
            });
    try (var client = routedClient(lb, true, true, refs)) {
      client.request(splitUpdate());
      assertEquals(2, targets.size());
      var oldTargets = Set.copyOf(targets);
      assertEquals(Set.of(name + "_shard1_replica1", name + "_shard2_replica1"), oldTargets);
      targets.clear();
      var loaded = client.collectionStateCache.peek(name);
      long ttl = client.collectionStateCache.timeToLiveMs;
      down.set(true);
      if (duringRead) {
        client.collectionStateCache.timeToLiveMs = 0;
      } else {
        refs.put(name, replacement);
      }
      SolrException error = null;
      try {
        client.request(splitUpdate());
      } catch (SolrException e) {
        error = e;
      }
      assertSame(replacement, refs.get(name));
      var attempted = List.copyOf(targets);
      var kept = client.collectionStateCache.peek(name);
      boolean renewed = kept != null && kept != loaded && kept.cached == old;
      targets.clear();
      down.set(false);
      client.collectionStateCache.timeToLiveMs = ttl;
      client.request(splitUpdate());
      System.out.println(
          "FALLBACK_WRITE duringRead="
              + duringRead
              + " old="
              + oldTargets
              + " attempted="
              + attempted
              + " renewed="
              + renewed
              + " error="
              + error
              + " recovered="
              + targets);
      assertEquals(2, targets.size());
      assertEquals(Set.of(name + "_shard1_new1", name + "_shard2_new1"), Set.copyOf(targets));
      assertTrue("Dispatched to replaced cores " + attempted, attempted.isEmpty());
      assertSame("Preserve the failed refresh", failure, error);
      assertFalse("A replaced source must not be renewed", renewed);
    }
  }

  public void testUnchangedSourceCanServeAfterFailedRefresh() throws Exception {
    String name = "gettingstarted";
    var collection = loadCollection(name, 1);
    var reads = new AtomicInteger();
    var ref =
        new TestCollectionRef(
            () -> {
              if (reads.get() > 1) {
                throw new SolrException(SolrException.ErrorCode.SERVER_ERROR, "state unavailable");
              }
              return collection;
            },
            reads,
            null,
            null,
            -1);
    try (var provider = getStateProvider(Set.of(), Map.of(name, ref));
        var client = new RecordingCloudSolrClient(provider, 1)) {
      assertSame(collection, client.getDocCollection(name, null));
      long ttl = client.collectionStateCache.timeToLiveMs;
      client.collectionStateCache.timeToLiveMs = 0;
      assertSame(collection, client.getDocCollection(name, null));
      client.collectionStateCache.timeToLiveMs = ttl;
      assertSame(collection, client.getDocCollection(name, null));
      assertEquals("One load and one failed refresh", 2, reads.get());
    }
  }

  public void testInvalidatedEntryCannotBeReturnedAfterFailedRefresh() throws Exception {
    assertBlockedRefresh(DuringRefresh.INVALIDATE);
  }

  public void testInterruptedRefreshDoesNotFallBack() throws Exception {
    assertBlockedRefresh(DuringRefresh.INTERRUPT);
  }

  public void testSameStateRenewedByAnotherWaiterCanBeUsed() throws Exception {
    assertBlockedRefresh(DuringRefresh.RENEW);
  }

  private enum DuringRefresh {
    INVALIDATE,
    INTERRUPT,
    RENEW
  }

  private void assertBlockedRefresh(DuringRefresh action) throws Exception {
    String name = "gettingstarted";
    var old = loadCollection(name, 1);
    var reads = new AtomicInteger();
    var started = new CountDownLatch(1);
    var finish = new CountDownLatch(1);
    var failure = new SolrException(SolrException.ErrorCode.SERVER_ERROR, "state unavailable");
    var ref =
        new TestCollectionRef(
            () -> {
              if (reads.get() > 1) {
                throw failure;
              }
              return old;
            },
            reads,
            started,
            finish,
            2);
    try (var provider = getStateProvider(Set.of(), Map.of(name, ref));
        var client = new RecordingCloudSolrClient(provider, 1)) {
      assertSame(old, client.getDocCollection(name, null));
      var loaded = client.collectionStateCache.peek(name);
      var caller = new AtomicReference<Thread>();
      var executor =
          ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("caller"));
      try {
        Future<DocCollection> waiting =
            executor.submit(
                () -> {
                  caller.set(Thread.currentThread());
                  try {
                    return client.getDocCollection(name, 2);
                  } catch (SolrException e) {
                    if (action == DuringRefresh.INTERRUPT) {
                      assertTrue(e.getCause() instanceof InterruptedException);
                      assertTrue(Thread.currentThread().isInterrupted());
                    } else {
                      assertSame(failure, e);
                    }
                    return null;
                  }
                });
        assertTrue("Refresh did not start", started.await(30, TimeUnit.SECONDS));
        if (action == DuringRefresh.INTERRUPT) {
          caller.get().interrupt();
        } else {
          if (action == DuringRefresh.INVALIDATE) {
            assertTrue(client.collectionStateCache.remove(name, loaded));
          } else {
            // Simulate another waiter renewing the same state before this caller resumes.
            var renewed = client.new ExpiringCachedDocCollection(old, ref);
            assertTrue(client.collectionStateCache.replace(name, loaded, renewed));
          }
          finish.countDown();
        }
        var result = waiting.get(30, TimeUnit.SECONDS);
        if (action == DuringRefresh.RENEW) {
          assertSame(old, result);
        } else {
          assertNull("Fallback returned a value to the waiter", result);
        }
        if (action == DuringRefresh.INVALIDATE) {
          assertNull(client.collectionStateCache.peek(name));
        }
      } finally {
        finish.countDown();
        ExecutorUtil.shutdownAndAwaitTermination(executor);
      }
    }
  }

  public void testRoutesOnLastKnownStateWhenRefreshFails() throws Exception {
    String collName = "gettingstarted";
    AtomicBoolean clusterStateDown = new AtomicBoolean();
    AtomicReference<DocCollection> currentDoc = new AtomicReference<>(loadCollection(collName, 1));
    AtomicInteger refGets = new AtomicInteger();
    Supplier<DocCollection> supplier =
        () -> {
          if (clusterStateDown.get()) {
            throw new RuntimeException("cluster state unavailable");
          }
          return currentDoc.get();
        };
    Map<String, ClusterState.CollectionRef> refs =
        Map.of(collName, new TestCollectionRef(supplier, refGets, null, null, -1));
    Set<String> liveNodes = new HashSet<>(Set.of("192.168.1.108:8983_solr"));

    try (LogListener warnings =
            LogListener.warn(CloudSolrClient.class).substring("Using the last known state");
        ClusterStateProvider provider = getStateProvider(liveNodes, refs);
        RecordingCloudSolrClient client = new RecordingCloudSolrClient(provider, 2)) {
      assertNotNull(client.request(new DummyRequest(collName), collName));
      CloudSolrClient.ExpiringCachedDocCollection loaded =
          client.collectionStateCache.peek(collName);

      client.collectionStateCache.timeToLiveMs = 0;
      clusterStateDown.set(true);
      int refGetsBefore = refGets.get();
      long failingRequestStart = System.nanoTime();
      assertNotNull(client.request(new DummyRequest(collName), collName));
      assertTrue("Expected a refresh attempt", refGets.get() > refGetsBefore);
      assertEquals(collName + ":1", client.getStateVersionHistory().get(1));

      CloudSolrClient.ExpiringCachedDocCollection kept = client.collectionStateCache.peek(collName);
      assertSame(loaded.cached, kept.cached);
      assertTrue(
          "The last known state should be re-stamped",
          kept.cachedAtNano - failingRequestStart >= 0);

      clusterStateDown.set(false);
      currentDoc.set(loadCollection(collName, 2));
      assertNotNull(client.request(new DummyRequest(collName), collName));
      assertEquals(collName + ":2", client.getStateVersionHistory().get(2));
      assertTrue("Expected the fallback to be logged", warnings.getCount() > 0);
      warnings.clearQueue();
    }
  }

  public void testAliasRoutesOnLastKnownStateWhenRefreshFails() throws Exception {
    String collName = "gettingstarted";
    String alias = "gettingstartedAlias";
    try (LogListener warnings =
            LogListener.warn(CloudSolrClient.class).substring("Using the last known state");
        FakeHttpClusterStateProvider provider = new FakeHttpClusterStateProvider(collName, alias);
        RecordingCloudSolrClient client = new RecordingCloudSolrClient(provider, 2)) {
      assertNotNull(client.request(new DummyRequest(alias), alias));
      assertEquals(collName + ":1", client.getStateVersionHistory().get(0));

      client.collectionStateCache.timeToLiveMs = 0;
      provider.clusterDown = true;
      assertNotNull(client.request(new DummyRequest(alias), alias));
      assertEquals(collName + ":1", client.getStateVersionHistory().get(1));
      assertTrue("Expected the fallback to be logged", warnings.getCount() > 0);
      warnings.clearQueue();
    }
  }

  public void testRefreshFailureWithoutCachedStateThrows() throws Exception {
    String collName = "gettingstarted";
    Supplier<DocCollection> failing =
        () -> {
          throw new RuntimeException("cluster state unavailable");
        };
    Map<String, ClusterState.CollectionRef> refs =
        Map.of(collName, new TestCollectionRef(failing, new AtomicInteger(), null, null, -1));
    Set<String> liveNodes = new HashSet<>(Set.of("192.168.1.108:8983_solr"));

    try (ClusterStateProvider provider = getStateProvider(liveNodes, refs);
        RecordingCloudSolrClient client = new RecordingCloudSolrClient(provider, 2)) {
      expectThrows(SolrException.class, () -> client.request(new DummyRequest(collName), collName));
    }
  }

  @SuppressWarnings({"unchecked"})
  private LBJettySolrClient getMockLbHttpSolrClient(Map<String, Function<?, ?>> responses)
      throws Exception {
    var mockLbclient = mock(LBJettySolrClient.class);

    when(mockLbclient.request(any(LBSolrClient.Req.class)))
        .then(
            invocationOnMock -> {
              LBSolrClient.Req req = invocationOnMock.getArgument(0);
              Function<?, ?> f = responses.get("request");
              if (f == null) return null;
              Object res = f.apply(null);
              if (res instanceof Exception) throw (Throwable) res;
              LBSolrClient.Rsp rsp = new LBSolrClient.Rsp();
              rsp.rsp = (NamedList<Object>) res;
              rsp.server = req.endpoints.get(0).toString();
              return rsp;
            });
    return mockLbclient;
  }

  private ClusterStateProvider getStateProvider(
      Set<String> livenodes, Map<String, ClusterState.CollectionRef> colls) {
    return new DelegatingClusterStateProvider(null) {
      @Override
      public ClusterState.CollectionRef getState(String collection) {
        return colls.get(collection);
      }

      @Override
      public Set<String> getLiveNodes() {
        return livenodes;
      }

      @Override
      public List<String> resolveAlias(String collection) {
        return List.of(collection);
      }

      @Override
      public <T> T getClusterProperty(String propertyName, T def) {
        return def;
      }
    };
  }

  private DocCollection loadCollection(String collection, int version) throws Exception {
    return loadCollection(collection, version, COLL1_STATE);
  }

  private DocCollection loadCollection(String collection, int version, String json)
      throws Exception {
    byte[] coll1StateBytes = json.getBytes(UTF_8);
    @SuppressWarnings("unchecked")
    Map<String, Object> stateMap =
        (Map<String, Object>) Utils.fromJSON(coll1StateBytes, 0, coll1StateBytes.length);
    ClusterState state =
        ClusterState.createFromCollectionMap(version, stateMap, Set.of(), Instant.now(), null);
    return state.getCollectionOrNull(collection);
  }

  /**
   * An HTTP cluster state provider that answers CLUSTERSTATUS and LISTALIASES for one collection
   * and one alias, or fails every request while the cluster is down.
   */
  private static class FakeHttpClusterStateProvider extends BaseHttpClusterStateProvider {
    private static final String NODE = "127.0.0.1:8983_solr";
    private final String collection;
    private final String alias;
    volatile boolean clusterDown;

    FakeHttpClusterStateProvider(String collection, String alias) {
      this.collection = collection;
      this.alias = alias;
      initConfiguredNodes(List.of("http://127.0.0.1:8983/solr"));
    }

    @Override
    public int getCacheTimeout() {
      return 3600;
    }

    @Override
    protected SolrClient getSolrClient(String baseUrl) {
      return new SolrClient() {
        @Override
        public NamedList<Object> request(SolrRequest<?> request, String coll)
            throws SolrServerException {
          return respond(request);
        }

        @Override
        public void close() {}
      };
    }

    @SuppressWarnings("unchecked")
    private NamedList<Object> respond(SolrRequest<?> request) throws SolrServerException {
      if (clusterDown) {
        throw new SolrServerException("cluster state unavailable");
      }
      NamedList<Object> rsp = new NamedList<>();
      if ("LISTALIASES".equals(request.getParams().get("action"))) {
        rsp.add("aliases", Map.of(alias, collection));
        return rsp;
      }
      SimpleOrderedMap<Object> cluster = new SimpleOrderedMap<>();
      cluster.add("live_nodes", List.of(NODE));
      Map<String, Object> collections = new HashMap<>();
      if (collection.equals(request.getParams().get("collection"))) {
        byte[] stateBytes = COLL1_STATE.getBytes(UTF_8);
        Map<String, Object> stateMap =
            (Map<String, Object>) Utils.fromJSON(stateBytes, 0, stateBytes.length);
        Map<String, Object> collState = (Map<String, Object>) stateMap.get(collection);
        collState.put("znodeVersion", 1);
        collections.put(collection, collState);
      }
      cluster.add("collections", collections);
      rsp.add("cluster", cluster);
      return rsp;
    }
  }

  private static class RecordingCloudSolrClient extends CloudSolrClient implements AutoCloseable {
    private final ClusterStateProvider provider;
    private final ConcurrentLinkedQueue<Invocation> invocations = new ConcurrentLinkedQueue<>();
    private volatile Invocation defaultInvocation;
    private final List<String> stateHistory = Collections.synchronizedList(new ArrayList<>());
    private final NamedList<Object> okResponse;

    RecordingCloudSolrClient(ClusterStateProvider provider, int refreshThreads) {
      this(provider, true, true, false, refreshThreads);
    }

    RecordingCloudSolrClient(
        ClusterStateProvider provider,
        boolean updatesToLeaders,
        boolean parallelUpdates,
        boolean directUpdatesToLeadersOnly,
        int refreshThreads) {
      super(updatesToLeaders, parallelUpdates, directUpdatesToLeadersOnly, refreshThreads);
      this.provider = provider;
      NamedList<Object> header = new NamedList<>();
      header.add("status", 0);
      okResponse = new NamedList<>();
      okResponse.add("responseHeader", header);
    }

    void enqueue(Invocation invocation) {
      invocations.add(invocation);
    }

    void setDefaultInvocation(Invocation invocation) {
      this.defaultInvocation = invocation;
    }

    List<String> getStateVersionHistory() {
      synchronized (stateHistory) {
        return new ArrayList<>(stateHistory);
      }
    }

    @Override
    protected NamedList<Object> sendRequest(SolrRequest<?> request, List<String> inputCollections)
        throws SolrServerException, IOException {
      String stateParam =
          request.getParams() == null ? null : request.getParams().get(STATE_VERSION);
      stateHistory.add(stateParam);
      Invocation invocation = invocations.poll();
      if (invocation == null) {
        invocation = defaultInvocation;
      }
      if (invocation == null) {
        return okResponse;
      }
      try {
        NamedList<Object> rsp = invocation.invoke(request, inputCollections);
        return rsp == null ? okResponse : rsp;
      } catch (SolrServerException | IOException | SolrException e) {
        throw e;
      } catch (Exception e) {
        throw new SolrServerException(e);
      }
    }

    @Override
    protected LBSolrClient getLbClient() {
      throw new UnsupportedOperationException("LB client not used in test harness");
    }

    @Override
    public ClusterStateProvider getClusterStateProvider() {
      return provider;
    }

    @Override
    public HttpSolrClient getHttpClient() {
      throw new UnsupportedOperationException();
    }

    @FunctionalInterface
    interface Invocation {
      NamedList<Object> invoke(SolrRequest<?> request, List<String> inputCollections)
          throws Exception;
    }
  }

  private static class DummyRequest extends SolrRequest<NamedList<Object>> {
    private final ModifiableSolrParams params = new ModifiableSolrParams();
    private final String collection;

    DummyRequest(String collection) {
      super(METHOD.GET, "/dummy", SolrRequestType.UNSPECIFIED);
      this.collection = collection;
    }

    @Override
    public ModifiableSolrParams getParams() {
      return params;
    }

    @Override
    protected NamedList<Object> createResponse(NamedList<Object> namedList) {
      return namedList;
    }

    @Override
    public boolean requiresCollection() {
      return true;
    }

    @Override
    public String getCollection() {
      return collection;
    }

    @Override
    public SolrRequestType getRequestType() {
      return SolrRequestType.UNSPECIFIED;
    }
  }

  private static class DummyUpdateRequest extends DummyRequest {
    DummyUpdateRequest(String collection) {
      super(collection);
    }

    @Override
    public SolrRequestType getRequestType() {
      return SolrRequestType.UPDATE;
    }
  }

  private static class TestCollectionRef extends ClusterState.CollectionRef {
    private final Supplier<DocCollection> supplier;
    private final AtomicInteger counter;
    private final CountDownLatch phaseOneReady; // Signals COUNT=phaseOneCount reached
    private final CountDownLatch phaseOneProceed; // Test signals OK to proceed
    private final CountDownLatch phaseTwoStarted; // Signals COUNT=phaseTwoCount blocked
    private final CountDownLatch phaseTwoProceed; // Test signals OK to complete
    private final int phaseOneCount;
    private final int phaseTwoCount;
    private final AtomicBoolean phaseOneTriggered = new AtomicBoolean(false);
    private final AtomicBoolean phaseTwoTriggered = new AtomicBoolean(false);

    // Two-phase constructor for precise control over async refresh ordering
    TestCollectionRef(
        Supplier<DocCollection> supplier,
        AtomicInteger counter,
        CountDownLatch phaseOneReady,
        CountDownLatch phaseOneProceed,
        CountDownLatch phaseTwoStarted,
        CountDownLatch phaseTwoProceed,
        int phaseOneCount,
        int phaseTwoCount) {
      super(null);
      this.supplier = supplier;
      this.counter = counter;
      this.phaseOneReady = phaseOneReady;
      this.phaseOneProceed = phaseOneProceed;
      this.phaseTwoStarted = phaseTwoStarted;
      this.phaseTwoProceed = phaseTwoProceed;
      this.phaseOneCount = phaseOneCount;
      this.phaseTwoCount = phaseTwoCount;
    }

    // Backward-compatible single-block constructor for existing tests
    TestCollectionRef(
        Supplier<DocCollection> supplier,
        AtomicInteger counter,
        CountDownLatch startLatch,
        CountDownLatch waitLatch,
        int blockAtCount) {
      this(supplier, counter, null, null, startLatch, waitLatch, -1, blockAtCount);
    }

    @Override
    public boolean isLazilyLoaded() {
      return true;
    }

    @Override
    public DocCollection get() {
      int count = counter.incrementAndGet();

      // Phase 1: Sync point to control async refresh completion timing
      if (phaseOneCount > 0
          && count == phaseOneCount
          && phaseOneTriggered.compareAndSet(false, true)) {
        if (phaseOneReady != null) {
          phaseOneReady.countDown();
        }
        if (phaseOneProceed != null) {
          try {
            phaseOneProceed.await();
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
          }
        }
      }

      // Phase 2: Block for test verification
      if (phaseTwoCount > 0
          && count == phaseTwoCount
          && phaseTwoTriggered.compareAndSet(false, true)) {
        if (phaseTwoStarted != null) {
          phaseTwoStarted.countDown();
        }
        if (phaseTwoProceed != null) {
          try {
            phaseTwoProceed.await();
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
          }
        }
      }

      return supplier.get();
    }
  }

  private static final String COLL1_STATE =
      "{'gettingstarted':{\n"
          + "    'replicationFactor':'2',\n"
          + "    'router':{'name':'compositeId'},\n"
          + "    'shards':{\n"
          + "      'shard1':{\n"
          + "        'range':'80000000-ffffffff',\n"
          + "        'state':'active',\n"
          + "        'replicas':{\n"
          + "          'core_node2':{\n"
          + "            'core':'gettingstarted_shard1_replica1',\n"
          + "            'base_url':'http://192.168.1.108:8983/solr',\n"
          + "            'node_name':'192.168.1.108:8983_solr',\n"
          + "            'state':'active',\n"
          + "            'leader':'true'},\n"
          + "          'core_node4':{\n"
          + "            'core':'gettingstarted_shard1_replica2',\n"
          + "            'base_url':'http://192.168.1.108:7574/solr',\n"
          + "            'node_name':'192.168.1.108:7574_solr',\n"
          + "            'state':'active'}}},\n"
          + "      'shard2':{\n"
          + "        'range':'0-7fffffff',\n"
          + "        'state':'active',\n"
          + "        'replicas':{\n"
          + "          'core_node1':{\n"
          + "            'core':'gettingstarted_shard2_replica1',\n"
          + "            'base_url':'http://192.168.1.108:8983/solr',\n"
          + "            'node_name':'192.168.1.108:8983_solr',\n"
          + "            'state':'active',\n"
          + "            'leader':'true'},\n"
          + "          'core_node3':{\n"
          + "            'core':'gettingstarted_shard2_replica2',\n"
          + "            'base_url':'http://192.168.1.108:7574/solr',\n"
          + "            'node_name':'192.168.1.108:7574_solr',\n"
          + "            'state':'active'}}}}}}";
}
