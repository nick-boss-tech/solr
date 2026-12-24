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
package org.apache.solr.handler.admin.api;

import com.carrotsearch.randomizedtesting.annotations.Name;
import com.carrotsearch.randomizedtesting.annotations.ParametersFactory;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.api.model.GetClusterCommandStatusResponse;
import org.apache.solr.client.api.model.GetClusterCommandStatusResponse.CommandStatus;
import org.apache.solr.client.api.model.GetClusterCommandStatusResponse.CommandStatus.RequestState;
import org.apache.solr.client.solrj.RemoteSolrException;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.request.ClusterApi;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.cloud.api.collections.CreateCollectionCmd;
import org.apache.solr.embedded.JettySolrRunner;
import org.apache.solr.util.LogListener;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Observes asynchronous CREATE from separate ingress nodes after its acceptance reply is lost. */
@SuppressSSL
public class AsyncCreateObservationTest extends SolrCloudTestCase {
  private static final Logger log = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  @ParametersFactory
  public static Iterable<Object[]> parameters() {
    return List.of(new Object[] {true}, new Object[] {false});
  }

  private final boolean overseer;

  public AsyncCreateObservationTest(@Name("overseer") boolean overseer) {
    this.overseer = overseer;
  }

  @Before
  public void setUpCluster() throws Exception {
    configureCluster(2)
        .withOverseer(overseer)
        .withJettyConfig(b -> b.withFilter(ArrivalFilter.class, "/*"))
        .addConfig("conf", configset("cloud-minimal"))
        .configure();
    for (JettySolrRunner node : cluster.getJettySolrRunners()) {
      assertEquals(
          !overseer,
          node.getCoreContainer().getZkController().getDistributedCommandRunner().isPresent());
    }
  }

  @After
  public void tearDownCluster() throws Exception {
    shutdownCluster();
    ArrivalFilter.arrivals.clear();
  }

  @Test
  public void testDeliveredControl() throws Exception {
    observe(CreateReplyProxy.Fault.DELIVER);
  }

  @Test
  public void testLostSuccessfulResponse() throws Exception {
    observe(CreateReplyProxy.Fault.DROP_SUCCESS);
  }

  @Test
  public void testLossBeforeForwarding() throws Exception {
    observe(CreateReplyProxy.Fault.DROP_BEFORE_FORWARD);
  }

  @Test
  public void testPollGuardsRejectFailureAndDeadline() throws Exception {
    GetClusterCommandStatusResponse failed = new GetClusterCommandStatusResponse();
    failed.status = new CommandStatus();
    failed.status.state = RequestState.FAILED;
    expectThrows(AssertionError.class, () -> requirePendingOrCompleted(failed));
    try (SolrClient observer = directClient(cluster.getJettySolrRunners().get(1))) {
      expectThrows(AssertionError.class, () -> awaitCompleted("unused", observer, 0));
    }
  }

  @Test
  public void testDuplicateAttemptFailsSingleAttemptAssertion() throws Exception {
    JettySolrRunner first = cluster.getJettySolrRunners().get(0);
    JettySolrRunner second = cluster.getJettySolrRunners().get(1);
    String collection = "async_observation_duplicate";
    String id = UUID.randomUUID().toString();
    try (CreateReplyProxy proxy =
            new CreateReplyProxy(
                first.getBaseUrl().toURI(), id, collection, CreateReplyProxy.Fault.DELIVER);
        SolrClient observer = directClient(second);
        SolrClient cleanup = directClient(first);
        LogListener starts =
            LogListener.info(CreateCollectionCmd.class)
                .regex("^" + Pattern.quote("Create collection " + collection) + "$")) {
      try (SolrClient sender = proxyClient(proxy)) {
        assertEquals(
            id,
            CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
                .processAsync(id, sender));
        awaitCompleted(id, observer);
        expectThrows(
            RemoteSolrException.class,
            () ->
                CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
                    .processAsync(id, sender));
      }
      proxy.finish();
      assertEquals(2, proxy.attempts.get());
      assertEquals(2, ArrivalFilter.count(collection, first.getBaseUrl().getPort()));
      assertEquals(1, starts.getCount());
      if (log.isInfoEnabled()) {
        log.info(
            "mode={} duplicate id={} attempts={} arrivals={} starts={}",
            overseer,
            id,
            proxy.attempts.get(),
            ArrivalFilter.count(collection, first.getBaseUrl().getPort()),
            starts.getCount());
      }
      starts.clearQueue();
      expectThrows(AssertionError.class, () -> assertSingleAttempt(proxy.attempts.get()));
      new ClusterApi.DeleteClusterCommandStatus(id).process(cleanup);
    }
  }

  private static void assertSingleAttempt(int count) {
    assertEquals("physical submissions, including retries", 1, count);
  }

  private void observe(CreateReplyProxy.Fault fault) throws Exception {
    JettySolrRunner first = cluster.getJettySolrRunners().get(0);
    JettySolrRunner second = cluster.getJettySolrRunners().get(1);
    assertNotEquals(first.getNodeName(), second.getNodeName());
    String collection = "async_observation_" + fault.name().toLowerCase(java.util.Locale.ROOT);
    String id = UUID.randomUUID().toString();
    try (CreateReplyProxy proxy =
            new CreateReplyProxy(first.getBaseUrl().toURI(), id, collection, fault);
        SolrClient observer = directClient(second);
        SolrClient cleanup = directClient(first);
        LogListener starts =
            LogListener.info(CreateCollectionCmd.class)
                .regex("^" + Pattern.quote("Create collection " + collection) + "$")) {
      assertFalse(
          cluster
              .getSolrClient()
              .getClusterStateProvider()
              .getClusterState()
              .hasCollection(collection));
      try (SolrClient sender = proxyClient(proxy)) {
        if (fault == CreateReplyProxy.Fault.DELIVER) {
          // A caller keeps this freshly generated ID with the cluster and command before
          // submission.
          assertEquals(
              id,
              CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
                  .processAsync(id, sender));
        } else {
          SolrServerException transport =
              expectThrows(
                  SolrServerException.class,
                  () ->
                      CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
                          .processAsync(id, sender));
          assertTrue(
              "expected a connection failure, got " + transport,
              transport.getRootCause() instanceof IOException);
        }
      }
      proxy.finish();
      assertSingleAttempt(proxy.attempts.get());
      if (fault == CreateReplyProxy.Fault.DROP_BEFORE_FORWARD) {
        assertEquals(0, proxy.forwarded.get());
        assertEquals(0, ArrivalFilter.count(collection, first.getBaseUrl().getPort()));
        assertEquals(0, ArrivalFilter.count(collection, second.getBaseUrl().getPort()));
        assertEquals(0, starts.getCount());
        assertEquals(
            RequestState.NOT_FOUND,
            new ClusterApi.GetClusterCommandStatus(id).process(observer).status.state);
        assertTrue(ArrivalFilter.statusCount(id, second.getBaseUrl().getPort()) > 0);
        assertEquals(0, ArrivalFilter.statusCount(id, first.getBaseUrl().getPort()));
        assertFalse(
            cluster
                .getSolrClient()
                .getClusterStateProvider()
                .getClusterState()
                .hasCollection(collection));
        if (log.isInfoEnabled()) {
          log.info(
              "mode={} fault={} id={} sender={} observer={} attempts={} arrivals=0 starts=0"
                  + " status=NOT_FOUND",
              overseer,
              fault,
              id,
              first.getNodeName(),
              second.getNodeName(),
              proxy.attempts.get());
        }
        return;
      }
      assertEquals(1, proxy.forwarded.get());
      assertEquals(
          fault == CreateReplyProxy.Fault.DROP_SUCCESS ? 1 : 0, proxy.droppedSuccess.get());
      assertEquals(1, ArrivalFilter.count(collection, first.getBaseUrl().getPort()));
      assertEquals(0, ArrivalFilter.count(collection, second.getBaseUrl().getPort()));
      GetClusterCommandStatusResponse firstRead = awaitCompleted(id, observer);
      GetClusterCommandStatusResponse secondRead =
          new ClusterApi.GetClusterCommandStatus(id).process(observer);
      assertNull(secondRead.error);
      assertEquals(RequestState.COMPLETED, secondRead.status.state);
      assertEquals(firstRead.status.msg, secondRead.status.msg);
      assertNotNull(firstRead.unknownProperties().get("success"));
      assertEquals(
          firstRead.unknownProperties().get("success"),
          secondRead.unknownProperties().get("success"));
      assertTrue(
          "status reads must reach the observer node",
          ArrivalFilter.statusCount(id, second.getBaseUrl().getPort()) >= 2);
      assertEquals(0, ArrivalFilter.statusCount(id, first.getBaseUrl().getPort()));
      cluster.waitForActiveCollection(collection, 30, TimeUnit.SECONDS, 1, 1);
      // The INFO event occurs after alias refresh, before existing-name validation.
      assertEquals(1, starts.getCount());
      if (log.isInfoEnabled()) {
        log.info(
            "mode={} fault={} id={} sender={} observer={} attempts={} arrivals={} starts={}"
                + " retained=COMPLETED twice",
            overseer,
            fault,
            id,
            first.getNodeName(),
            second.getNodeName(),
            proxy.attempts.get(),
            ArrivalFilter.count(collection, first.getBaseUrl().getPort()),
            starts.getCount());
      }
      starts.clearQueue();
      assertEquals(
          "successfully removed stored response for [" + id + "]",
          new ClusterApi.DeleteClusterCommandStatus(id).process(cleanup).status);
      assertEquals(
          RequestState.NOT_FOUND,
          new ClusterApi.GetClusterCommandStatus(id).process(observer).status.state);
      assertTrue(
          cluster
              .getSolrClient()
              .getClusterStateProvider()
              .getClusterState()
              .hasCollection(collection));
    }
  }

  /** Counts arrivals before the Solr servlet on each node, not just client method calls. */
  public static class ArrivalFilter implements Filter {
    static final Map<String, AtomicInteger> arrivals = new ConcurrentHashMap<>();

    @Override
    public void doFilter(ServletRequest req, ServletResponse rsp, FilterChain chain)
        throws IOException, ServletException {
      HttpServletRequest request = (HttpServletRequest) req;
      String collection = request.getHeader("X-Test-Create-Collection");
      if (request.getRequestURI().endsWith("/admin/collections") && collection != null) {
        arrivals
            .computeIfAbsent(collection + ":" + request.getLocalPort(), k -> new AtomicInteger())
            .incrementAndGet();
      }
      if ("GET".equals(request.getMethod())
          && request.getRequestURI().contains("/cluster/commands/")) {
        String id = request.getRequestURI().substring(request.getRequestURI().lastIndexOf('/') + 1);
        arrivals
            .computeIfAbsent(
                "status:" + id + ":" + request.getLocalPort(), k -> new AtomicInteger())
            .incrementAndGet();
      }
      chain.doFilter(req, rsp);
    }

    static int count(String collection, int port) {
      AtomicInteger count = arrivals.get(collection + ":" + port);
      return count == null ? 0 : count.get();
    }

    static int statusCount(String id, int port) {
      AtomicInteger count = arrivals.get("status:" + id + ":" + port);
      return count == null ? 0 : count.get();
    }
  }

  private static HttpJettySolrClient directClient(JettySolrRunner node) {
    return new HttpJettySolrClient.Builder(node.getBaseUrl().toString())
        .withConnectionTimeout(5, TimeUnit.SECONDS)
        .withRequestTimeout(5, TimeUnit.SECONDS)
        .build();
  }

  private static HttpJettySolrClient proxyClient(CreateReplyProxy proxy) {
    return new HttpJettySolrClient.Builder(proxy.baseUrl())
        .useHttp1_1(true)
        .withConnectionTimeout(5, TimeUnit.SECONDS)
        .withRequestTimeout(20, TimeUnit.SECONDS)
        .build();
  }

  private static GetClusterCommandStatusResponse awaitCompleted(String id, SolrClient observer)
      throws Exception {
    return awaitCompleted(id, observer, 30);
  }

  private static GetClusterCommandStatusResponse awaitCompleted(
      String id, SolrClient observer, long seconds) throws Exception {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
    // The direct client has a five-second request timeout; never start a read which can
    // outlast the remaining budget.
    while (deadline - System.nanoTime() >= TimeUnit.SECONDS.toNanos(5)) {
      GetClusterCommandStatusResponse response =
          new ClusterApi.GetClusterCommandStatus(id).process(observer);
      requirePendingOrCompleted(response);
      if (response.status.state == RequestState.COMPLETED) return response;
      TimeUnit.MILLISECONDS.sleep(100);
    }
    throw new AssertionError("Timed out waiting for " + id);
  }

  private static void requirePendingOrCompleted(GetClusterCommandStatusResponse response) {
    assertNull(response.error);
    assertNotNull(response.status);
    assertTrue(
        "unexpected status: " + response.status.state,
        response.status.state == RequestState.SUBMITTED
            || response.status.state == RequestState.RUNNING
            || response.status.state == RequestState.COMPLETED);
  }
}
