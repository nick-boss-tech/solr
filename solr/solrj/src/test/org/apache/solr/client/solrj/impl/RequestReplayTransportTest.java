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

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.solrj.RequestNotSentException;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.JavaBinRequestWriter;
import org.apache.solr.client.solrj.request.JavaBinUpdateRequestCodec;
import org.apache.solr.client.solrj.request.RequestWriter.ContentWriter;
import org.apache.solr.client.solrj.request.SolrQuery;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.util.SocketProxy;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Observes retries of materialized and one-shot update bodies after distinct failure boundaries.
 */
@SuppressSSL
public class RequestReplayTransportTest extends SolrCloudTestCase {
  private static final String COLLECTION = "iteratorreplay";
  private static final String HEADER = "X-Replay-Control";
  private static final List<String> arrivals = new CopyOnWriteArrayList<>();
  private static final AtomicBoolean dropHandled = new AtomicBoolean();
  private static final AtomicBoolean responseCommitted = new AtomicBoolean();
  private static volatile SocketProxy dropProxy;

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2)
        .withJettyConfig(builder -> builder.withFilter(ObserveRequests.class, "/*"))
        .addConfig("conf", getFile("solrj/solr/configsets/ml/conf"))
        .configure();
    CollectionAdminRequest.createCollection(COLLECTION, "conf", 1, 2)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(COLLECTION, 1, 2);
    assertNotEquals(url(0), url(1));
  }

  private static String url(int node) {
    return cluster.getJettySolrRunner(node).getBaseUrl().toString();
  }

  /**
   * Count actual requests at the server and drop the proxy after the selected response is built.
   */
  public static class ObserveRequests implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
        throws IOException, ServletException {
      HttpServletRequest http = (HttpServletRequest) request;
      String tag = http.getHeader(HEADER);
      boolean update =
          "POST".equals(http.getMethod())
              && http.getRequestURI().endsWith("/" + COLLECTION + "/update")
              && tag != null;
      boolean drop = update && tag.equals("drop-1");
      if (update) arrivals.add(tag + "@" + http.getLocalPort());
      if (drop) response.setBufferSize(65536);
      try {
        chain.doFilter(request, response);
      } finally {
        if (drop && dropHandled.compareAndSet(false, true)) {
          responseCommitted.set(response.isCommitted());
          SocketProxy proxy = dropProxy;
          if (proxy != null) proxy.close();
        }
      }
    }
  }

  private enum Boundary {
    NONE,
    BEFORE,
    AFTER,
    AFTER_UNSENT
  }

  private static class CountingDocs implements Iterator<SolrInputDocument> {
    private final Iterator<SolrInputDocument> docs;
    final List<String> consumed = new CopyOnWriteArrayList<>();

    CountingDocs(List<SolrInputDocument> docs) {
      this.docs = docs.iterator();
    }

    @Override
    public boolean hasNext() {
      return docs.hasNext();
    }

    @Override
    public SolrInputDocument next() {
      SolrInputDocument doc = docs.next();
      consumed.add(String.valueOf(doc.getFieldValue("id")));
      return doc;
    }
  }

  /** Buffer and decode exactly what the standard JavaBin writer produced on each invocation. */
  private static class ObservedWriter extends JavaBinRequestWriter {
    final AtomicInteger attempt = new AtomicInteger();
    final List<String> bodies = new CopyOnWriteArrayList<>();

    @Override
    public boolean isRequestBodyRepeatable(SolrRequest<?> request) {
      return request.isRequestBodyRepeatable();
    }

    @Override
    public ContentWriter getContentWriter(SolrRequest<?> request) {
      ContentWriter actual = super.getContentWriter(request);
      if (actual == null) return null;
      int writerAttempt = attempt.get();
      return new ContentWriter() {
        @Override
        public void write(OutputStream output) throws IOException {
          ByteArrayOutputStream bytes = new ByteArrayOutputStream();
          actual.write(bytes);
          byte[] encoded = bytes.toByteArray();
          List<String> ids = new ArrayList<>();
          new JavaBinUpdateRequestCodec()
              .unmarshal(
                  new ByteArrayInputStream(encoded),
                  (doc, update, commitWithin, overwrite) ->
                      ids.add(String.valueOf(doc.getFieldValue("id"))));
          bodies.add(writerAttempt + ":" + ids + ":bytes=" + encoded.length);
          output.write(encoded);
        }

        @Override
        public String getContentType() {
          return actual.getContentType();
        }
      };
    }
  }

  private static class OneShotWriter extends ObservedWriter {
    private final AtomicBoolean written = new AtomicBoolean();

    @Override
    public boolean isRequestBodyRepeatable(SolrRequest<?> request) {
      return false;
    }

    @Override
    public ContentWriter getContentWriter(SolrRequest<?> request) {
      ContentWriter actual = super.getContentWriter(request);
      if (actual == null) return null;
      int writerAttempt = attempt.get();
      return new ContentWriter() {
        @Override
        public void write(OutputStream output) throws IOException {
          if (written.compareAndSet(false, true)) {
            actual.write(output);
          } else {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            new JavaBinUpdateRequestCodec().marshal(new UpdateRequest(), bytes);
            bodies.add(writerAttempt + ":[]:bytes=" + bytes.size());
            bytes.writeTo(output);
          }
        }

        @Override
        public String getContentType() {
          return actual.getContentType();
        }
      };
    }
  }

  private static class ObservedClient extends HttpJdkSolrClient {
    final ObservedWriter writer;
    final String label;
    final Boundary boundary;
    final List<String> targets = new ArrayList<>();

    ObservedClient(ObservedWriter writer, String label, Boundary boundary) {
      super(
          url(0),
          new HttpJdkSolrClient.Builder(url(0))
              .useHttp1_1(true)
              .withRequestWriter(writer)
              .withRequestTimeout(30, TimeUnit.SECONDS));
      this.writer = writer;
      this.label = label;
      this.boundary = boundary;
    }

    // This also compiles on the comparison parent, before the client capability was added.
    @SuppressWarnings("MissingOverride")
    public boolean isRequestBodyRepeatable(SolrRequest<?> request) {
      return request.isRequestBodyRepeatable() && writer.isRequestBodyRepeatable(request);
    }

    @Override
    public NamedList<Object> requestWithBaseUrl(
        String baseUrl, SolrRequest<?> request, String collection)
        throws SolrServerException, IOException {
      targets.add(baseUrl);
      int attempt = targets.size();
      writer.attempt.set(attempt);
      request.addHeader(HEADER, label + "-" + attempt);
      if (attempt == 1 && boundary != Boundary.NONE) {
        if (boundary == Boundary.AFTER || boundary == Boundary.AFTER_UNSENT) {
          ContentWriter content = writer.getContentWriter(request);
          if (content == null) throw new IOException("No content writer for control");
          content.write(new ByteArrayOutputStream());
        }
        // Neither branch calls the transport for attempt one; the injected exception is identical.
        if (boundary == Boundary.AFTER_UNSENT) {
          throw new SolrServerException(
              "injected before dispatch", new RequestNotSentException("unsent", null));
        }
        throw new IOException("injected before dispatch");
      }
      return super.requestWithBaseUrl(baseUrl, request, collection);
    }
  }

  private static class MismatchedClientLB extends LBSolrClient {
    private final SolrClient actual;

    MismatchedClientLB(HttpSolrClient configured, SolrClient actual, Endpoint... endpoints) {
      super(new LBSolrClient.Builder<>(configured, endpoints));
      this.actual = actual;
    }

    @Override
    protected SolrClient getClient(Endpoint endpoint) {
      return actual;
    }
  }

  private static String observe(
      String label, boolean iterator, Boundary boundary, String first, boolean allowReplay)
      throws Exception {
    return observe(label, iterator, boundary, first, allowReplay, false);
  }

  private static String observe(
      String label,
      boolean iterator,
      Boundary boundary,
      String first,
      boolean allowReplay,
      boolean mismatchedWriter)
      throws Exception {
    return observe(label, iterator, boundary, first, allowReplay, mismatchedWriter, false);
  }

  private static String observe(
      String label,
      boolean iterator,
      Boundary boundary,
      String first,
      boolean allowReplay,
      boolean mismatchedWriter,
      boolean useReq)
      throws Exception {
    List<SolrInputDocument> docs =
        List.of(sdoc("id", label + "A"), sdoc("id", label + "B"), sdoc("id", label + "C"));
    CountingDocs counting = new CountingDocs(docs);
    UpdateRequest update = new UpdateRequest();
    update.setRetryOnAmbiguousFailure(allowReplay);
    if (iterator) update.setDocIterator(counting);
    else update.add(docs);
    ObservedWriter writer = mismatchedWriter ? new OneShotWriter() : new ObservedWriter();
    try (var reference =
            mismatchedWriter
                ? new HttpJdkSolrClient.Builder(url(0)).useHttp1_1(true).build()
                : null;
        var http = new ObservedClient(writer, label, boundary);
        var lb =
            mismatchedWriter
                ? new MismatchedClientLB(
                    reference,
                    http,
                    new LBSolrClient.Endpoint(first),
                    new LBSolrClient.Endpoint(url(1)))
                : new LBSolrClient.Builder<>(
                        http, new LBSolrClient.Endpoint(first), new LBSolrClient.Endpoint(url(1)))
                    .setAliveCheckInterval(10, TimeUnit.MINUTES)
                    .build()) {
      String outcome;
      try {
        if (useReq) {
          lb.request(
              new LBSolrClient.Req(
                  update,
                  List.of(
                      new LBSolrClient.Endpoint(first, COLLECTION),
                      new LBSolrClient.Endpoint(url(1), COLLECTION))));
          outcome = "status=0";
        } else {
          outcome = "status=" + update.process(lb, COLLECTION).getStatus();
        }
      } catch (IOException | SolrServerException | RuntimeException e) {
        Throwable cause = e;
        while (cause.getCause() != null) cause = cause.getCause();
        outcome = e.getClass().getSimpleName() + "/" + cause.getClass().getSimpleName();
      }
      var down = List.copyOf(lb.zombieServers.keySet());
      var seen = arrivals.stream().filter(s -> s.startsWith(label + "-")).toList();
      var verifier = cluster.getSolrClient();
      verifier.commit(COLLECTION);
      var ids =
          verifier.query(COLLECTION, new SolrQuery("id:" + label + "*")).getResults().stream()
              .map(doc -> String.valueOf(doc.getFieldValue("id")))
              .sorted()
              .toList();
      String classification =
          !outcome.equals("status=0")
              ? "explicit_error"
              : ids.equals(List.of(label + "A", label + "B", label + "C"))
                  ? "full_recovery"
                  : "silent_incomplete";
      String row =
          "REPLAY_CONTROL "
              + label
              + " boundary="
              + boundary
              + " iterator="
              + iterator
              + " targets="
              + http.targets
              + " consumed="
              + counting.consumed
              + " bodies="
              + writer.bodies
              + " arrivals="
              + seen
              + " down="
              + down
              + " caller="
              + outcome
              + " ids="
              + ids
              + " classification="
              + classification
              + " dropHandled="
              + dropHandled.get()
              + " responseCommitted="
              + responseCommitted.get();
      System.err.println(row);
      if (boundary != Boundary.NONE) {
        assertTrue(row, seen.stream().noneMatch(s -> s.startsWith(label + "-1@")));
        assertEquals(row, first, http.targets.get(0));
        assertTrue(row, http.targets.size() <= 2);
        if (http.targets.size() == 2) assertEquals(row, url(1), http.targets.get(1));
        if (boundary == Boundary.BEFORE) {
          assertTrue(row, writer.bodies.stream().noneMatch(body -> body.startsWith("1:")));
        } else {
          assertTrue(
              row,
              writer.bodies.stream()
                  .anyMatch(
                      body ->
                          body.startsWith("1:[" + label + "A, " + label + "B, " + label + "C]")));
        }
        if (iterator || mismatchedWriter) {
          assertEquals(row, 1, http.targets.size());
          assertTrue(row, ids.isEmpty());
          assertTrue(row, seen.isEmpty());
          assertTrue(row, writer.bodies.stream().noneMatch(body -> body.startsWith("2:")));
        } else {
          assertEquals(row, 2, http.targets.size());
          assertEquals(row, List.of(label + "A", label + "B", label + "C"), ids);
          assertTrue(row, seen.stream().anyMatch(s -> s.startsWith(label + "-2@")));
          assertTrue(
              row,
              writer.bodies.stream()
                  .anyMatch(
                      body ->
                          body.startsWith("2:[" + label + "A, " + label + "B, " + label + "C]")));
        }
      }
      if (label.equals("refused")) {
        assertEquals(row, 2, http.targets.size());
        assertEquals(row, List.of(label + "A", label + "B", label + "C"), ids);
      }
      if (boundary == Boundary.NONE && !label.equals("refused") && !label.equals("drop")) {
        assertEquals(row, "status=0", outcome);
        assertEquals(row, List.of(label + "A", label + "B", label + "C"), ids);
        assertEquals(row, List.of(first), http.targets);
        assertTrue(row, down.isEmpty());
        assertTrue(
            row,
            writer.bodies.stream()
                .anyMatch(
                    body -> body.startsWith("1:[" + label + "A, " + label + "B, " + label + "C]")));
        if (iterator) {
          assertEquals(row, List.of(label + "A", label + "B", label + "C"), counting.consumed);
        }
      }
      return outcome;
    }
  }

  @Test
  public void testMaterializedBefore() throws Exception {
    assertEquals("status=0", observe("matbefore", false, Boundary.BEFORE, url(0), true));
  }

  @Test
  public void testIteratorBefore() throws Exception {
    assertNotEquals("status=0", observe("iterbefore", true, Boundary.BEFORE, url(0), true));
  }

  @Test
  public void testMaterializedAfter() throws Exception {
    assertEquals("status=0", observe("matafter", false, Boundary.AFTER, url(0), true));
  }

  @Test
  public void testIteratorAfter() throws Exception {
    assertNotEquals("status=0", observe("iterafter", true, Boundary.AFTER, url(0), true));
  }

  @Test
  public void testCustomEndpointWriterMismatchStops() throws Exception {
    assertNotEquals("status=0", observe("customwriter", false, Boundary.AFTER, url(0), true, true));
  }

  @Test
  public void testCustomEndpointWriterMismatchReqStops() throws Exception {
    assertNotEquals(
        "status=0", observe("customreq", false, Boundary.AFTER_UNSENT, url(0), true, true, true));
  }

  @Test
  public void testMaterializedControl() throws Exception {
    observe("matcontrol", false, Boundary.NONE, url(0), false);
  }

  @Test
  public void testIteratorControl() throws Exception {
    observe("itercontrol", true, Boundary.NONE, url(0), false);
  }

  @Test
  public void testConnectionRefused() throws Exception {
    int port;
    try (ServerSocket socket = new ServerSocket(0)) {
      port = socket.getLocalPort();
    }
    try (Socket probe = new Socket()) {
      probe.connect(new InetSocketAddress("127.0.0.1", port), 2000);
      fail("The selected port accepted a connection");
    } catch (ConnectException expected) {
      // Confirm an actual refusal immediately before the request.
    }
    assertEquals(
        "status=0",
        observe("refused", false, Boundary.NONE, "http://127.0.0.1:" + port + "/solr", false));
  }

  @Test
  public void testDroppedResponse() throws Exception {
    SocketProxy proxy = new SocketProxy();
    proxy.open(URI.create(url(0)));
    dropHandled.set(false);
    responseCommitted.set(false);
    dropProxy = proxy;
    try {
      String outcome = observe("drop", false, Boundary.NONE, proxy.getUrl().toString(), false);
      assertTrue("The selected first request never reached the drop filter", dropHandled.get());
      assertNotEquals("The lost response must be reported", "status=0", outcome);
      assertTrue(arrivals.stream().noneMatch(row -> row.startsWith("drop-2@")));
    } finally {
      dropProxy = null;
      if (!dropHandled.get()) proxy.close();
    }
  }
}
