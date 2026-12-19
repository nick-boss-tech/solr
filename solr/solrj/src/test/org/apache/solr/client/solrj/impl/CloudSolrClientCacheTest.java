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
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Supplier;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.client.solrj.RequestNotSentException;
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
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.apache.solr.common.util.Utils;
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

  public void testRejectedOptionalRefreshPreservesRoutedFailure() throws Exception {
    assertOptionalRefreshFailure(true);
  }

  public void testAsyncOptionalRefreshFailurePreservesRoutedFailure() throws Exception {
    assertOptionalRefreshFailure(false);
  }

  public void testRejectedOptionalRefreshPreservesSequentialFailure() throws Exception {
    var lb = mock(LBSolrClient.class);
    var failure = new SolrException(SolrException.ErrorCode.SERVICE_UNAVAILABLE, "route failed");
    when(lb.request(any(LBSolrClient.Req.class))).thenThrow(failure);
    var rejection = new RejectedExecutionException("refresh rejected");
    try (var client = spy(routedClient(lb, false, true))) {
      assertNotNull(client.getDocCollection("gettingstarted", null));
      clearInvocations(client);
      doThrow(rejection).when(client).triggerCollectionRefresh("gettingstarted");
      assertSame(failure, expectThrows(SolrException.class, () -> client.request(splitUpdate())));
      assertArrayEquals(new Throwable[] {rejection}, failure.getSuppressed());
      verify(client, times(1)).triggerCollectionRefresh("gettingstarted");
      verify(lb, times(1)).request(any(LBSolrClient.Req.class));
    }
  }

  private void assertOptionalRefreshFailure(boolean rejectSubmission) throws Exception {
    for (var code :
        List.of(
            SolrException.ErrorCode.INVALID_STATE, SolrException.ErrorCode.SERVICE_UNAVAILABLE)) {
      var lb = mock(LBSolrClient.class);
      var first = new SolrException(code, "first route");
      var second = new SolrException(code, "second route");
      when(lb.request(any(LBSolrClient.Req.class)))
          .thenAnswer(
              call -> {
                LBSolrClient.Req route = call.getArgument(0);
                throw route.getEndpoints().get(0).getCore().contains("shard1") ? first : second;
              });
      var rejection = new RejectedExecutionException("refresh rejected");
      var pending = new CompletableFuture<DocCollection>();
      try (var client = spy(routedClient(lb, true, true))) {
        assertNotNull(client.getDocCollection("gettingstarted", null));
        clearInvocations(client);
        if (rejectSubmission) {
          doThrow(rejection).when(client).triggerCollectionRefresh("gettingstarted");
        } else {
          doReturn(pending).when(client).triggerCollectionRefresh("gettingstarted");
        }
        var error =
            expectThrows(CloudSolrClient.RouteException.class, () -> client.request(splitUpdate()));
        assertEquals(2, error.getRoutes().size());
        assertEquals(2, error.getThrowables().size());
        assertEquals(
            Set.of(first, second),
            Set.of(error.getThrowables().getVal(0), error.getThrowables().getVal(1)));
        assertSame(error.getThrowables().getVal(0), error.getCause());
        assertEquals(
            error.getRoutes().keySet(),
            Set.of(error.getThrowables().getName(0), error.getThrowables().getName(1)));
        if (rejectSubmission) {
          assertArrayEquals(new Throwable[] {rejection}, error.getSuppressed());
        } else {
          assertTrue(pending.completeExceptionally(new IOException("refresh failed")));
          assertEquals(0, error.getSuppressed().length);
        }
        verify(client, times(1)).triggerCollectionRefresh("gettingstarted");
        verify(lb, times(2)).request(any(LBSolrClient.Req.class));
      }
    }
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
    String name = "gettingstarted";
    var provider =
        getStateProvider(
            Set.of("192.168.1.108:8983_solr", "192.168.1.108:7574_solr"), Map.of(name, ref));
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

  public void testRefreshUsesNewRoutesWithoutWatcherAtSameVersion() throws Exception {
    String name = "gettingstarted";
    // Ordinary HTTP references cannot report invalidation. Older servers can also omit the
    // creation time, so neither field distinguishes these two generations.
    var old = loadCollectionWithCoreTag(name, 1, "old", Instant.EPOCH);
    var current = loadCollectionWithCoreTag(name, 1, "new", Instant.EPOCH);
    var original = new ClusterState.CollectionRef(old);
    var replacement = new ClusterState.CollectionRef(current);
    var refs = new ConcurrentHashMap<String, ClusterState.CollectionRef>();
    refs.put(name, original);
    try (var provider = getStateProvider(Set.of(), refs);
        var client = new RecordingCloudSolrClient(provider, 1)) {
      assertSame(old, client.getDocCollection(name, null));
      long cachedAt = client.collectionStateCache.peek(name).cachedAtNano;
      refs.put(name, replacement);
      assertSame(
          "A warm hit does not consult the provider", old, client.getDocCollection(name, null));
      assertEquals(0, replacement.getCount());

      // A higher state hint forces a fetch even though the new collection starts at version 1.
      var refreshed = client.getDocCollection(name, 2);
      assertNotEquals(
          old.getLeader("shard1").getCoreName(), refreshed.getLeader("shard1").getCoreName());
      assertSame(current, refreshed);
      assertSame(current, client.getDocCollection(name, null));
      assertEquals(1, original.getCount());
      assertEquals(1, replacement.getCount());
      var entry = client.collectionStateCache.peek(name);
      assertEquals("Refresh must not extend the cache lifetime", cachedAt, entry.cachedAtNano);
      assertFalse(entry.markMaybeStaleIfOutsideBackoff(Long.MAX_VALUE));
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

  public void testSecondRecreationDuringRefreshDoesNotPublishKnownStaleState() throws Exception {
    String name = "gettingstarted";
    var first = loadCollectionWithCoreTag(name, 1, "first");
    var second = loadCollectionWithCoreTag(name, 1, "second");
    var third = loadCollectionWithCoreTag(name, 1, "third");
    assertEquals(first.getZNodeVersion(), second.getZNodeVersion());
    assertEquals(second.getZNodeVersion(), third.getZNodeVersion());
    assertNotEquals(
        first.getSlice("shard1").getLeader().getCoreName(),
        second.getSlice("shard1").getLeader().getCoreName());
    assertNotEquals(
        second.getSlice("shard1").getLeader().getCoreName(),
        third.getSlice("shard1").getLeader().getCoreName());

    var refs = new ConcurrentHashMap<String, ClusterState.CollectionRef>();
    var selections = new ConcurrentLinkedQueue<String>();
    var firstStarted = new CountDownLatch(1);
    var firstFinish = new CountDownLatch(1);
    var secondStarted = new CountDownLatch(1);
    var secondFinish = new CountDownLatch(1);

    // Simulate the provider having observed each replacement at a controlled boundary.
    class ObservedRef extends ClusterState.CollectionRef {
      final String label;
      final DocCollection state;
      final int blockOnRead;
      final CountDownLatch started;
      final CountDownLatch finish;
      final AtomicInteger reads = new AtomicInteger();

      ObservedRef(
          String label,
          DocCollection state,
          int blockOnRead,
          CountDownLatch started,
          CountDownLatch finish) {
        super(null);
        this.label = label;
        this.state = state;
        this.blockOnRead = blockOnRead;
        this.started = started;
        this.finish = finish;
      }

      @Override
      public DocCollection get() {
        selections.add(label);
        if (reads.incrementAndGet() == blockOnRead) {
          started.countDown();
          try {
            assertTrue("Timed out waiting to release " + label, finish.await(30, TimeUnit.SECONDS));
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
          }
        }
        return state;
      }

      @Override
      public boolean isLazilyLoaded() {
        return true;
      }

      @Override
      public boolean isKnownStale() {
        return refs.get(name) != this;
      }
    }

    var firstRef = new ObservedRef("A", first, 2, firstStarted, firstFinish);
    var secondRef = new ObservedRef("B", second, 1, secondStarted, secondFinish);
    var thirdRef = new ObservedRef("C", third, -1, null, null);
    refs.put(name, firstRef);
    try (var provider = getStateProvider(Set.of(), refs);
        var client = new RecordingCloudSolrClient(provider, 1)) {
      assertSame(first, client.getDocCollection(name, null));
      assertSame(first, client.getDocCollection(name, null));
      assertEquals("A cache hit must not load the reference", 1, firstRef.reads.get());
      var executor =
          ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("refresh-twice"));
      try {
        var pending = executor.submit(() -> client.getDocCollection(name, 2));
        assertTrue("First refresh did not start", firstStarted.await(30, TimeUnit.SECONDS));
        refs.put(name, secondRef);
        assertTrue("The first reference must know it was replaced", firstRef.isKnownStale());
        firstFinish.countDown();
        assertTrue("Replacement reread did not start", secondStarted.await(30, TimeUnit.SECONDS));
        refs.put(name, thirdRef);
        assertTrue("The second reference must know it was replaced", secondRef.isKnownStale());
        secondFinish.countDown();

        DocCollection returned = null;
        Throwable failure = null;
        try {
          returned = pending.get(30, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
          failure = e.getCause();
        }
        var entryBeforeNextLookup = client.collectionStateCache.peek(name);
        var cachedBeforeNextLookup =
            entryBeforeNextLookup == null ? null : entryBeforeNextLookup.cached;
        System.out.println(
            "REPEATED_REFRESH selections="
                + selections
                + " returned="
                + stateLabel(returned, first, second, third)
                + " cached="
                + stateLabel(cachedBeforeNextLookup, first, second, third)
                + " failure="
                + failure);
        var observedSelections = new ArrayList<>(selections);
        assertTrue("Unexpected reads: " + observedSelections, observedSelections.size() >= 3);
        assertEquals(List.of("A", "A", "B"), observedSelections.subList(0, 3));
        assertTrue(
            "Unexpected extra reads: " + observedSelections,
            observedSelections.size() == 3
                || (observedSelections.size() == 4 && observedSelections.get(3).equals("C")));
        if (failure == null) {
          assertSame("Waiter received known obsolete state", third, returned);
        } else {
          assertTrue(
              "Expected a bounded state error: " + failure, failure instanceof SolrException);
          assertEquals(
              SolrException.ErrorCode.SERVICE_UNAVAILABLE.code, ((SolrException) failure).code());
        }
        assertTrue(
            "Known obsolete state was left in the cache",
            cachedBeforeNextLookup == null || cachedBeforeNextLookup == third);
        assertSame("A later lookup must recover", third, client.getDocCollection(name, null));
        assertSame(third, client.getDocCollection(name, null));
        assertEquals("Stable state should be read once", 1, thirdRef.reads.get());
      } finally {
        firstFinish.countDown();
        secondFinish.countDown();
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

  public void testSuccessfulGenericUpdateSurvivesPostResponseRefresh503() throws Exception {
    String name = "gettingstarted";
    var refs = replacingReferences(name);
    var originalRef = refs.get(name);
    var header = new NamedList<Object>(Map.of("status", 0));
    var response = new NamedList<Object>();
    response.add("responseHeader", header);
    response.add("result", "accepted");
    response.add(CloudSolrClient.STATE_VERSION, Map.of(name, 2L));
    var lb = getMockLbHttpSolrClient(Map.of("request", ignored -> response));
    var nodes = Set.of("192.168.1.108:7574_solr", "192.168.1.108:8983_solr");
    try (var provider = getStateProvider(nodes, refs);
        CloudSolrClient client =
            new RandomizingCloudSolrClientBuilder(provider) {
              @Override
              protected LBSolrClient createOrGetLbClient(HttpSolrClient myClient) {
                return lb;
              }
            }.build()) {
      var update =
          new UpdateRequest()
              .add(sdoc("id", "1", "counter_i", Map.of("inc", 1)))
              .setSendToLeaders(false);
      var actual = client.request(update, name);
      assertSame(response, actual);
      assertSame(header, actual.get("responseHeader"));
      assertEquals("accepted", actual.get("result"));
      assertNull(actual.get(CloudSolrClient.STATE_VERSION));
      verify(lb, times(1)).request(any(LBSolrClient.Req.class));
      assertEquals(name + ":1", update.getParams().get(CloudSolrClient.STATE_VERSION));
      assertNotSame(originalRef, refs.get(name));
      assertNull(client.collectionStateCache.peek(name));
      assertSame(refs.get(name).get(), client.getDocCollection(name, null));
    }
  }

  public void testInterruptedPostResponseRefreshPreservesUpdateResponseAndInterrupt()
      throws Exception {
    String name = "gettingstarted";
    var state = loadCollection(name, 1);
    var started = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    var reads = new AtomicInteger();
    var ref = new TestCollectionRef(() -> state, reads, started, release, 2);
    var response = new NamedList<Object>();
    response.add("result", "accepted");
    response.add(CloudSolrClient.STATE_VERSION, Map.of(name, 2L));
    try (var provider = getStateProvider(Set.of(), Map.of(name, ref));
        var client = new RecordingCloudSolrClient(provider, 1)) {
      assertSame(state, client.getDocCollection(name, null));
      client.enqueue((req, cols) -> response);
      var worker = new AtomicReference<Thread>();
      var executor =
          ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("hint-wait"));
      try {
        var pending =
            executor.submit(
                () -> {
                  worker.set(Thread.currentThread());
                  var result = client.request(new DummyUpdateRequest(name), name);
                  return result == response && Thread.currentThread().isInterrupted();
                });
        assertTrue(started.await(30, TimeUnit.SECONDS));
        worker.get().interrupt();
        assertTrue(pending.get(30, TimeUnit.SECONDS));
        assertEquals("accepted", response.get("result"));
        assertNull(response.get(CloudSolrClient.STATE_VERSION));
        assertEquals(1, client.getStateVersionHistory().size());
        assertNull(client.collectionStateCache.peek(name));
      } finally {
        release.countDown();
        ExecutorUtil.shutdownAndAwaitTermination(executor);
      }
    }
  }

  public void testPostResponseRefresh503StillRetriesRead() throws Exception {
    String name = "gettingstarted";
    var refs = replacingReferences(name);
    try (var provider = getStateProvider(Set.of(), refs);
        var client = new RecordingCloudSolrClient(provider, 1)) {
      var response = new NamedList<Object>();
      response.add(CloudSolrClient.STATE_VERSION, Map.of(name, 2L));
      client.enqueue((req, cols) -> response);
      client.enqueue((req, cols) -> null);
      assertNotNull(client.request(new DummyRequest(name), name));
      assertEquals(2, client.getStateVersionHistory().size());
    }
  }

  public void testServer503StillRetriesGenericUpdate() throws Exception {
    String name = "gettingstarted";
    var refs = Map.of(name, new ClusterState.CollectionRef(loadCollection(name, 1)));
    var sends = new AtomicInteger();
    var responses = new HashMap<String, Function<?, ?>>();
    responses.put(
        "request",
        ignored -> {
          if (sends.incrementAndGet() == 1) {
            return new SolrException(SolrException.ErrorCode.SERVICE_UNAVAILABLE, "server 503");
          }
          return new NamedList<Object>(Map.of("result", "accepted"));
        });
    var lb = getMockLbHttpSolrClient(responses);
    var nodes = Set.of("192.168.1.108:7574_solr", "192.168.1.108:8983_solr");
    try (var provider = getStateProvider(nodes, refs);
        CloudSolrClient client =
            new RandomizingCloudSolrClientBuilder(provider) {
              @Override
              protected LBSolrClient createOrGetLbClient(HttpSolrClient myClient) {
                return lb;
              }
            }.build()) {
      var update = new UpdateRequest().add("id", "1").setSendToLeaders(false);
      assertEquals("accepted", client.request(update, name).get("result"));
      assertEquals(2, sends.get());
    }
  }

  private Map<String, ClusterState.CollectionRef> replacingReferences(String name)
      throws Exception {
    var state = loadCollection(name, 1);
    var refs = new ConcurrentHashMap<String, ClusterState.CollectionRef>();
    class ReplacingRef extends ClusterState.CollectionRef {
      final int replaceOnRead;
      final AtomicInteger reads = new AtomicInteger();
      ClusterState.CollectionRef replacement;

      ReplacingRef(int replaceOnRead) {
        super(null);
        this.replaceOnRead = replaceOnRead;
      }

      @Override
      public DocCollection get() {
        if (reads.incrementAndGet() == replaceOnRead) refs.put(name, replacement);
        return state;
      }

      @Override
      public boolean isKnownStale() {
        return refs.get(name) != this;
      }
    }
    var first = new ReplacingRef(2);
    var second = new ReplacingRef(1);
    var third = new ClusterState.CollectionRef(loadCollectionWithCoreTag(name, 1, "third"));
    first.replacement = second;
    second.replacement = third;
    refs.put(name, first);
    return refs;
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
    return loadCollectionWithCoreTag(collection, version, null);
  }

  private DocCollection loadCollectionWithCoreTag(String collection, int version, String tag)
      throws Exception {
    return loadCollectionWithCoreTag(collection, version, tag, Instant.now());
  }

  private DocCollection loadCollectionWithCoreTag(
      String collection, int version, String tag, Instant creationTime) throws Exception {
    String stateJson =
        tag == null ? COLL1_STATE : COLL1_STATE.replace("_replica", "_" + tag + "_replica");
    byte[] coll1StateBytes = stateJson.getBytes(UTF_8);
    @SuppressWarnings("unchecked")
    Map<String, Object> stateMap =
        (Map<String, Object>) Utils.fromJSON(coll1StateBytes, 0, coll1StateBytes.length);
    ClusterState state =
        ClusterState.createFromCollectionMap(version, stateMap, Set.of(), creationTime, null);
    return state.getCollectionOrNull(collection);
  }

  private static String stateLabel(
      DocCollection actual, DocCollection first, DocCollection second, DocCollection third) {
    if (actual == first) return "A";
    if (actual == second) return "B";
    if (actual == third) return "C";
    return actual == null ? "none" : "other";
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
