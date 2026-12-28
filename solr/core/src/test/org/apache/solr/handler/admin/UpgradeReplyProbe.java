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
package org.apache.solr.handler.admin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.solr.client.api.model.AsyncJerseyResponse;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.request.CollectionsApi;
import org.apache.solr.client.solrj.response.json.JacksonDataBindResponseParser;
import org.apache.solr.cloud.MiniSolrCloudCluster;
import org.apache.solr.cloud.api.collections.DistributedCollectionConfigSetCommandRunner;
import org.apache.solr.cloud.api.collections.OverseerCollectionMessageHandler;
import org.apache.solr.common.params.CoreAdminParams;
import org.apache.solr.common.util.EnvUtils;
import org.apache.solr.embedded.JettySolrRunner;
import org.apache.solr.handler.component.TrackingShardHandlerFactory;
import org.apache.solr.handler.component.TrackingShardHandlerFactory.ShardRequestAndParams;
import org.apache.solr.servlet.SolrRequestParsers;
import org.apache.solr.util.LogListener;
import org.apache.solr.util.TestInjection;
import org.eclipse.jetty.ee10.servlet.ServletContextRequest;

/** Observe one isolated upgrade at HTTP ingress, command dispatch and shard submission. */
public class UpgradeReplyProbe implements AutoCloseable {
  enum Reply {
    BEFORE_DISPATCH,
    DELIVER,
    CONFLICT,
    TIMEOUT,
    DROP
  }

  private static final AtomicReference<UpgradeReplyProbe> ACTIVE = new AtomicReference<>();

  /** Record the actual receiving connector, including requests with an unexpected async ID. */
  public static class Ingress implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
        throws IOException, ServletException {
      var probe = ACTIVE.get();
      var httpRequest = (HttpServletRequest) request;
      if (probe != null
          && probe.uncertainCore != null
          && httpRequest.getRequestURI().endsWith("/admin/cores")) {
        String query = httpRequest.getQueryString();
        String contentType = httpRequest.getContentType();
        if ("POST".equals(httpRequest.getMethod())
            && contentType != null
            && contentType
                .toLowerCase(Locale.ROOT)
                .startsWith("application/x-www-form-urlencoded")) {
          byte[] body = httpRequest.getInputStream().readAllBytes();
          httpRequest = new ReplayableFormRequest(httpRequest, body);
          String form = new String(body, StandardCharsets.UTF_8);
          query = query == null || query.isEmpty() ? form : query + "&" + form;
        }
        String childId = probe.childSubmissionId(query);
        if (childId != null) {
          probe.failChildSubmission(httpRequest, (HttpServletResponse) response, chain, childId);
          return;
        }
      }
      if (probe != null && probe.record(httpRequest)) {
        probe.intercept(httpRequest, (HttpServletResponse) response, chain);
        return;
      }
      chain.doFilter(httpRequest, response);
    }
  }

  private static final class ReplayableFormRequest extends HttpServletRequestWrapper {
    private final byte[] body;

    ReplayableFormRequest(HttpServletRequest request, byte[] body) {
      super(request);
      this.body = body;
    }

    @Override
    public ServletInputStream getInputStream() {
      var input = new ByteArrayInputStream(body);
      return new ServletInputStream() {
        @Override
        public int read() {
          return input.read();
        }

        @Override
        public boolean isFinished() {
          return input.available() == 0;
        }

        @Override
        public boolean isReady() {
          return true;
        }

        @Override
        public void setReadListener(ReadListener listener) {
          throw new UnsupportedOperationException(
              "Asynchronous reads are not used by this fixture");
        }
      };
    }

    @Override
    public BufferedReader getReader() {
      return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
    }
  }

  private final MiniSolrCloudCluster cluster;
  private final JettySolrRunner sender;
  private final JettySolrRunner reader;
  private final String collection;
  private final String id;
  private final ConcurrentLinkedQueue<ShardRequestAndParams> children =
      new ConcurrentLinkedQueue<>();
  private final ConcurrentLinkedQueue<String> unexpected = new ConcurrentLinkedQueue<>();
  private final ConcurrentLinkedQueue<String> executions = new ConcurrentLinkedQueue<>();
  private final AtomicInteger posts = new AtomicInteger();
  private final AtomicInteger forwarded = new AtomicInteger();
  private final AtomicInteger drops = new AtomicInteger();
  private volatile Reply reply;
  private final AtomicInteger reads = new AtomicInteger();
  private final AtomicInteger deletes = new AtomicInteger();
  private final LogListener dispatches;
  private final CountDownLatch accepted = new CountDownLatch(1);
  private final CountDownLatch releaseReply = new CountDownLatch(1);
  private volatile boolean holdReply;
  private volatile String uncertainCore;
  private volatile CountDownLatch childStarted;
  private final AtomicInteger uncertainReplies = new AtomicInteger();
  private final AtomicReference<String> uncertainChildId = new AtomicReference<>();

  UpgradeReplyProbe(MiniSolrCloudCluster cluster, String collection, String id) {
    this.cluster = cluster;
    this.collection = collection;
    this.id = id;
    sender = cluster.getJettySolrRunner(0);
    reader = cluster.getJettySolrRunner(1);
    assertTrue(sender.getLocalPort() != reader.getLocalPort());
    boolean distributed =
        sender.getCoreContainer().getZkController().getDistributedCommandRunner().isPresent();
    assertEquals(
        !EnvUtils.getPropertyAsBool("solr.cloud.overseer.enabled", !distributed), distributed);
    assertEquals(
        distributed,
        reader.getCoreContainer().getZkController().getDistributedCommandRunner().isPresent());
    // Both dispatchers log immediately before looking up the command and calling it.
    dispatches =
        distributed
            ? LogListener.debug(DistributedCollectionConfigSetCommandRunner.class)
                .regex("(?i)Lock acquired[.] Calling: UPGRADEINDEX,")
            : LogListener.debug(OverseerCollectionMessageHandler.class)
                .regex("(?i)processMessage : upgradeindex ");
    TrackingShardHandlerFactory.setTrackingQueue(cluster, children);
    assertTrue(ACTIVE.compareAndSet(null, this));
    TestInjection.upgradeCommandStarted =
        (name, requestId) -> {
          if (collection.equals(name)) executions.add(String.valueOf(requestId));
        };
  }

  private boolean record(HttpServletRequest request) {
    String path = request.getRequestURI();
    String method = request.getMethod();
    int port = request.getLocalPort();
    if (path.endsWith("/collections/" + collection + "/upgrade-index")
        && method.equals("POST")
        && port == sender.getLocalPort()) {
      posts.incrementAndGet();
      return true;
    } else if (path.endsWith("/cluster/commands/" + id)
        && port == reader.getLocalPort()
        && method.equals("GET")) {
      reads.incrementAndGet();
    } else if (path.endsWith("/cluster/commands/" + id)
        && port == reader.getLocalPort()
        && method.equals("DELETE")) {
      deletes.incrementAndGet();
    } else if (path.contains("/cluster/commands")
        || path.endsWith("/upgrade-index")
        || path.endsWith("/admin/collections")) {
      unexpected.add(method + " " + path + " on " + port);
    }
    return false;
  }

  private static HttpJettySolrClient connect(JettySolrRunner node, int requestTimeoutSeconds) {
    return new HttpJettySolrClient.Builder(node.getBaseUrl().toString())
        .withConnectionTimeout(5, TimeUnit.SECONDS)
        .withRequestTimeout(requestTimeoutSeconds, TimeUnit.SECONDS)
        .build();
  }

  void holdAcceptedReply() {
    holdReply = true;
  }

  void awaitAcceptedReply() throws InterruptedException {
    assertTrue("No accepted reply", accepted.await(60, TimeUnit.SECONDS));
  }

  void releaseAcceptedReply() {
    releaseReply.countDown();
  }

  void failChildReplyAfterStart(String core, CountDownLatch started) {
    uncertainCore = core;
    childStarted = started;
  }

  String uncertainChildId() {
    return uncertainChildId.get();
  }

  private String childSubmissionId(String query) {
    var params = SolrRequestParsers.parseQueryString(query);
    String childId = params.get("async");
    return "UPGRADEINDEX".equalsIgnoreCase(params.get("action"))
            && uncertainCore.equals(params.get("core"))
            && childId != null
            && childId.startsWith(id)
        ? childId
        : null;
  }

  private void failChildSubmission(
      ServletRequest request, HttpServletResponse response, FilterChain chain, String childId)
      throws IOException, ServletException {
    uncertainChildId.set(childId);
    var buffered = new BufferedReply(response);
    chain.doFilter(request, buffered);
    buffered.flushBuffer();
    if (response.isCommitted() || response.getStatus() != 200) {
      throw new ServletException("Expected an uncommitted child acceptance");
    }
    try {
      if (!childStarted.await(60, TimeUnit.SECONDS)) {
        throw new ServletException("Child did not start");
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new ServletException("Interrupted waiting for child", e);
    }
    uncertainReplies.incrementAndGet();
    response.sendError(500, "injected loss of child acceptance");
  }

  HttpJettySolrClient newObserver() {
    return newObserver(reader);
  }

  static HttpJettySolrClient newObserver(JettySolrRunner node) {
    return new HttpJettySolrClient.Builder(node.getBaseUrl().toString())
        .withConnectionTimeout(5, TimeUnit.SECONDS)
        .withRequestTimeout(5, TimeUnit.SECONDS)
        .build();
  }

  // Hold back the real JSON response. Closing a dedicated connection must never interrupt
  // status reads or the collection coordinator's own shard traffic.
  private void intercept(ServletRequest request, HttpServletResponse response, FilterChain chain)
      throws IOException, ServletException {
    Reply mode = reply;
    var connection =
        ServletContextRequest.getServletContextRequest(request)
            .getConnectionMetaData()
            .getConnection();
    if (mode == Reply.BEFORE_DISPATCH) {
      drops.incrementAndGet();
      connection.getEndPoint().close();
      return;
    }
    forwarded.incrementAndGet();
    if (mode == Reply.CONFLICT) {
      chain.doFilter(request, response);
      return;
    }
    var buffered = new BufferedReply(response);
    chain.doFilter(request, buffered);
    buffered.flushBuffer();
    byte[] bytes = buffered.body.toByteArray();
    if (response.isCommitted() || response.getStatus() != 200) {
      throw new ServletException("Expected an uncommitted successful response for " + id);
    }
    var parser = new JacksonDataBindResponseParser<AsyncJerseyResponse>(AsyncJerseyResponse.class);
    var ack =
        (AsyncJerseyResponse)
            parser.processResponse(new ByteArrayInputStream(bytes), null).get("response");
    if (ack.error != null || ack.responseHeader.status != 0 || !id.equals(ack.requestId)) {
      throw new ServletException("Unexpected acceptance response for " + id);
    }
    if (holdReply) {
      accepted.countDown();
      try {
        if (!releaseReply.await(60, TimeUnit.SECONDS)) {
          throw new ServletException("Timed out waiting to release acceptance reply");
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new ServletException("Interrupted waiting to release acceptance reply", e);
      }
    }
    if (mode == Reply.DROP || mode == Reply.TIMEOUT) {
      drops.incrementAndGet();
      connection.getEndPoint().close();
    } else {
      response.getOutputStream().write(bytes);
    }
  }

  private static final class BufferedReply extends HttpServletResponseWrapper {
    final ByteArrayOutputStream body = new ByteArrayOutputStream();
    private final PrintWriter writer = new PrintWriter(body, false, StandardCharsets.UTF_8);
    private final ServletOutputStream stream =
        new ServletOutputStream() {
          @Override
          public void write(int b) {
            body.write(b);
          }

          @Override
          public boolean isReady() {
            return true;
          }

          @Override
          public void setWriteListener(WriteListener listener) {
            throw new UnsupportedOperationException("Synchronous responses only");
          }
        };

    BufferedReply(HttpServletResponse response) {
      super(response);
    }

    @Override
    public PrintWriter getWriter() {
      return writer;
    }

    @Override
    public ServletOutputStream getOutputStream() {
      return stream;
    }

    @Override
    public void flushBuffer() {
      writer.flush();
    }
  }

  void submit(Reply mode) throws Exception {
    reply = mode;
    var request = new CollectionsApi.UpgradeCollectionIndex(collection);
    request.setAsync(id);
    if (mode == Reply.TIMEOUT) {
      // Keep the real acknowledgment buffered until the client's deadline expires.
      holdAcceptedReply();
      try (var client = connect(sender, 5)) {
        try {
          request.process(client);
          throw new AssertionError("Received a held acceptance");
        } catch (SolrServerException e) {
          assertTrue(e.toString(), e.getCause() instanceof TimeoutException);
          assertEquals("No buffered acknowledgment before timeout", 0, accepted.getCount());
        }
      } finally {
        releaseAcceptedReply();
      }
      return;
    }
    try (var client = connect(sender, holdReply ? 75 : 15)) {
      if (mode == Reply.DELIVER || mode == Reply.CONFLICT) {
        assertEquals(id, request.process(client).requestId);
        assertEquals(0, drops.get());
      } else {
        try {
          request.process(client);
          throw new AssertionError("Unexpected delivery for " + mode);
        } catch (SolrServerException | IOException failure) {
          assertTrue(
              failure.toString(),
              failure instanceof IOException || failure.getCause() instanceof IOException);
          assertEquals(failure.toString(), 1, drops.get());
        }
      }
    }
  }

  void assertTraffic(int expectedPosts, int expectedReads, int expectedDeletes) {
    assertEquals(List.of(), List.copyOf(unexpected));
    assertEquals(expectedPosts, posts.get());
    assertEquals(reply == Reply.BEFORE_DISPATCH ? 0 : expectedPosts, forwarded.get());
    assertEquals(expectedReads, reads.get());
    assertEquals(expectedDeletes, deletes.get());
  }

  void assertNoDispatch() {
    assertTrue(executions.toString(), executions.isEmpty());
    assertEquals(0, dispatches.getCount());
    assertTrue(children.isEmpty());
  }

  Map<String, String> assertDispatches(List<String> expectedWriters) {
    return assertDispatches(expectedWriters, expectedWriters);
  }

  Map<String, String> assertDispatches(List<String> expectedWriters, List<String> expectedChecked) {
    assertEquals(List.of(id), List.copyOf(executions));
    assertEquals(1, dispatches.getCount());
    var message = dispatches.pollMessage();
    assertNotNull(message);
    assertTrue(message, message.contains(collection));
    var upgrades =
        children.stream()
            .map(child -> child.params)
            .filter(params -> "UPGRADEINDEX".equalsIgnoreCase(params.get(CoreAdminParams.ACTION)))
            .toList();
    var enabled = new ArrayList<String>();
    var writes = new ArrayList<String>();
    var childIds = new HashMap<String, String>();
    var disabled = new ArrayList<String>();
    var checked = new ArrayList<String>();
    for (var params : upgrades) {
      String core = params.get(CoreAdminParams.CORE);
      String policy = params.get("latestVersionMergePolicy");
      if ("enable".equals(policy)) enabled.add(core);
      else if ("disable".equals(policy)) disabled.add(core);
      else if (params.getBool("checkOnly", false)) checked.add(core);
      else {
        assertTrue(params.toString(), params.get("async", "").startsWith(id));
        childIds.put(core, params.get("async"));
        writes.add(core);
      }
    }
    assertEquals(expectedWriters, enabled);
    assertEquals(expectedWriters, writes);
    assertEquals(expectedWriters, disabled);
    if (expectedChecked.isEmpty()) {
      assertTrue(checked.isEmpty());
    } else {
      assertTrue(checked.containsAll(expectedChecked));
      assertTrue(expectedChecked.containsAll(checked));
      if (expectedWriters.equals(expectedChecked)) {
        for (String writer : expectedWriters) {
          assertEquals(
              Collections.frequency(checked, writer) * expectedWriters.size(), checked.size());
        }
      }
    }
    return childIds;
  }

  String assertDeferredDispatches(List<String> expectedWriters, String attempted) {
    assertEquals(1, uncertainReplies.get());
    assertEquals(List.of(id), List.copyOf(executions));
    assertEquals(1, dispatches.getCount());
    var message = dispatches.pollMessage();
    assertNotNull(message);
    assertTrue(message, message.contains(collection));
    var enabled = new ArrayList<String>();
    var disabled = new ArrayList<String>();
    var checked = new ArrayList<String>();
    var writes = new ArrayList<String>();
    String childId = null;
    for (var child : children) {
      var params = child.params;
      if (!"UPGRADEINDEX".equalsIgnoreCase(params.get(CoreAdminParams.ACTION))) continue;
      String core = params.get(CoreAdminParams.CORE);
      String policy = params.get("latestVersionMergePolicy");
      if ("enable".equals(policy)) enabled.add(core);
      else if ("disable".equals(policy)) disabled.add(core);
      else if (params.getBool("checkOnly", false)) checked.add(core);
      else {
        writes.add(core);
        childId = params.get("async");
      }
    }
    assertEquals(expectedWriters, enabled);
    assertEquals(List.of(attempted), writes);
    assertTrue(disabled.isEmpty());
    assertTrue(checked.containsAll(expectedWriters));
    assertTrue(expectedWriters.containsAll(checked));
    assertNotNull(childId);
    assertTrue(childId.startsWith(id));
    return childId;
  }

  @Override
  public void close() {
    releaseAcceptedReply();
    TestInjection.upgradeCommandStarted = null;
    ACTIVE.compareAndSet(this, null);
    TrackingShardHandlerFactory.setTrackingQueue(cluster, null);
    dispatches.close();
  }
}
