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

import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.util.concurrent.TimeUnit.SECONDS;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.solr.SolrTestCase;
import org.apache.solr.client.solrj.RequestNotSentException;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.impl.LBSolrClient.Endpoint;
import org.apache.solr.client.solrj.impl.LBSolrClient.Req;
import org.apache.solr.client.solrj.request.QueryRequest;
import org.apache.solr.client.solrj.request.SolrQuery;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.client.solrj.request.XMLRequestWriter;
import org.apache.solr.client.solrj.response.XMLResponseParser;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.util.ExecutorUtil;
import org.eclipse.jetty.client.Request;
import org.eclipse.jetty.client.Result;
import org.eclipse.jetty.client.RetryableRequestException;
import org.eclipse.jetty.http.HttpVersion;
import org.eclipse.jetty.http2.ErrorCode;

/** Exercises explicit HTTP/2 stream outcomes on a loopback peer with counted applications. */
public class HttpJettyProtocolOutcomeTest extends SolrTestCase {
  private static final String COLLECTION = "probe";
  private static final String UPDATE_ID = "protocol-outcome-update";
  private static final int CLIENT_TIMEOUT_SECONDS = 10;
  private static final int HARNESS_TIMEOUT_SECONDS = 20;

  public void testDirectExcludedGoAway() throws Exception {
    observe(Mode.EXCLUDED_GOAWAY, Call.DIRECT, true, 0);
  }

  public void testDirectAsyncExcludedGoAway() throws Exception {
    observe(Mode.EXCLUDED_GOAWAY, Call.DIRECT_ASYNC, true, 0);
  }

  public void testSyncLoadBalancerExcludedGoAway() throws Exception {
    observe(Mode.EXCLUDED_GOAWAY, Call.LB_SYNC, true, 0);
  }

  public void testAsyncLoadBalancerExcludedGoAway() throws Exception {
    observe(Mode.EXCLUDED_GOAWAY, Call.LB_ASYNC, true, 0);
  }

  public void testInRangeGoAwayStillReceivesResponse() throws Exception {
    observe(Mode.IN_RANGE_GOAWAY, Call.DIRECT, false, 1);
  }

  public void testEofAfterApplication() throws Exception {
    observe(Mode.APPLIED_EOF, Call.LB_SYNC, false, 1);
  }

  public void testEofAfterApplicationAsync() throws Exception {
    observe(Mode.APPLIED_EOF, Call.LB_ASYNC, false, 1);
  }

  public void testRefusedStreamSignal() throws Exception {
    observe(Mode.REFUSED_STREAM, Call.DIRECT, false, 0);
  }

  public void testAlternateEndpointCanApplyBody() throws Exception {
    Trace trace = new Trace();
    try (Peer alternate = new Peer("alternate", Mode.ACCEPT, trace);
        var client = client(alternate, trace);
        var lb = new LBJettySolrClient.Builder(client, alternate.endpoint()).build()) {
      assertEquals(
          alternate.endpoint().getUrl(),
          lb.request(new Req(update(), List.of(alternate.endpoint()))).getServer());
      assertEquals(1, alternate.updateStreams.get());
      assertEquals(1, alternate.applications.get());
      assertEquals(1, trace.bodyWrites.get());
    }
  }

  private enum Call {
    DIRECT,
    DIRECT_ASYNC,
    LB_SYNC,
    LB_ASYNC
  }

  private enum Mode {
    EXCLUDED_GOAWAY,
    IN_RANGE_GOAWAY,
    APPLIED_EOF,
    REFUSED_STREAM,
    ACCEPT
  }

  private void observe(Mode mode, Call call, boolean typedRejection, int applied) throws Exception {
    Trace trace = new Trace();
    try (Peer primary = new Peer("primary", mode, trace);
        Peer alternate = new Peer("alternate", Mode.ACCEPT, trace);
        var client = client(primary, trace);
        var lb =
            new LBJettySolrClient.Builder(client, primary.endpoint(), alternate.endpoint())
                .build()) {
      client.request(new QueryRequest(new SolrQuery("*:*")), COLLECTION);
      assertEquals(
          "warm request must negotiate HTTP/2", HttpVersion.HTTP_2, trace.warmVersion.get());
      var request = update();
      var routed = new Req(request, List.of(primary.endpoint(), alternate.endpoint()));
      Throwable failure = null;
      try {
        switch (call) {
          case DIRECT -> client.request(request, COLLECTION);
          case DIRECT_ASYNC ->
              client.requestAsync(request, COLLECTION).get(HARNESS_TIMEOUT_SECONDS, SECONDS);
          case LB_SYNC -> lb.request(routed);
          case LB_ASYNC -> lb.requestAsync(routed).get(HARNESS_TIMEOUT_SECONDS, SECONDS);
        }
      } catch (SolrServerException | ExecutionException | IOException exception) {
        failure = exception;
      }
      event(
          "outcome mode="
              + mode
              + " entry="
              + call
              + " begins="
              + trace.begins.get()
              + " commits="
              + trace.commits.get()
              + " bodyWrites="
              + trace.bodyWrites.get()
              + " primaryStreams="
              + primary.updateStreams.get()
              + " alternateStreams="
              + alternate.updateStreams.get()
              + " primaryBodyBytes="
              + primary.updateBytes.get()
              + " alternateBodyBytes="
              + alternate.updateBytes.get()
              + " primaryApplications="
              + primary.applications.get()
              + " alternateApplications="
              + alternate.applications.get()
              + " failure="
              + failure);
      if (failure != null) {
        failure.printStackTrace(System.out);
      }
      primary.assertHealthy();
      alternate.assertHealthy();

      assertEquals("first-peer applications", applied, primary.applications.get());
      assertEquals(
          "each row must exercise the warm pooled connection", 1, primary.connections.get());
      assertEquals("request stream must reach first peer", 1, primary.updateStreams.get());
      assertTrue("first peer must receive the update body", primary.updateBytes.get() > 0);
      assertEquals("no additional update attempt", 1, trace.begins.get());
      assertEquals("production writer ran once", 1, trace.bodyWrites.get());
      assertEquals("alternate peer update streams", 0, alternate.updateStreams.get());
      assertEquals("alternate peer applications", 0, alternate.applications.get());
      if (mode == Mode.IN_RANGE_GOAWAY) {
        assertNull("an in-range stream can still return a successful response", failure);
      } else {
        assertNotNull("fault must be visible to the caller", failure);
        assertFalse("setup timeout", SolrException.hasCause(failure, TimeoutException.class));
        assertFalse(
            "request headers and body reached the peer",
            SolrException.hasCause(failure, RequestNotSentException.class));
        assertEquals(
            "Jetty typed protocol rejection",
            typedRejection,
            SolrException.hasCause(failure, RetryableRequestException.class));
      }
    }
  }

  private static UpdateRequest update() {
    SolrInputDocument document = new SolrInputDocument();
    document.addField("id", UPDATE_ID);
    document.addField("counter_i", Map.of("inc", 1));
    return new UpdateRequest().add(document);
  }

  private static HttpJettySolrClient client(Peer peer, Trace trace) {
    return new HttpJettySolrClient.Builder(peer.url())
        .useHttp1_1(false)
        .withConnectionTimeout(CLIENT_TIMEOUT_SECONDS, SECONDS)
        .withIdleTimeout(CLIENT_TIMEOUT_SECONDS, SECONDS)
        .withRequestTimeout(CLIENT_TIMEOUT_SECONDS, SECONDS)
        .withResponseParser(new XMLResponseParser())
        .withRequestWriter(
            new XMLRequestWriter() {
              @Override
              public ContentWriter getContentWriter(SolrRequest<?> request) {
                ContentWriter writer = super.getContentWriter(request);
                if (writer == null) {
                  return null;
                }
                return new ContentWriter() {
                  @Override
                  public void write(OutputStream output) throws IOException {
                    trace.bodyWrites.incrementAndGet();
                    writer.write(output);
                  }

                  @Override
                  public String getContentType() {
                    return writer.getContentType();
                  }
                };
              }
            })
        .addListenerFactory(trace::listener)
        .build();
  }

  private static void event(String message) {
    System.out.println("PROTOCOL_EVENT nanoTime=" + System.nanoTime() + " " + message);
  }

  private static final class Trace {
    private final AtomicInteger begins = new AtomicInteger();
    private final AtomicInteger commits = new AtomicInteger();
    private final AtomicInteger bodyWrites = new AtomicInteger();
    private final AtomicReference<HttpVersion> warmVersion = new AtomicReference<>();
    private final CountDownLatch committed = new CountDownLatch(1);

    private HttpListenerFactory.RequestResponseListener listener() {
      return new HttpListenerFactory.RequestResponseListener() {
        @Override
        public void onQueued(Request request) {
          event("queued " + request.getMethod() + " " + request.getURI());
          if ("GET".equals(request.getMethod())) {
            request.onResponseBegin(response -> warmVersion.set(response.getVersion()));
          }
          if ("POST".equals(request.getMethod())) {
            request.onRequestCommit(
                committedRequest -> {
                  commits.incrementAndGet();
                  event("commit " + committedRequest.getURI());
                  committed.countDown();
                });
          }
        }

        @Override
        public void onBegin(Request request) {
          if ("POST".equals(request.getMethod())) {
            begins.incrementAndGet();
          }
          event("begin " + request.getMethod() + " " + request.getURI());
        }

        @Override
        public void onComplete(Result result) {
          event("complete " + result);
        }
      };
    }
  }

  /**
   * A minimal h2c peer so the fixture sets the exact last-stream ID without a shutdown race. It
   * only understands frames needed by these requests and applies the expected test increment to a
   * local counter. The application counter is separate from bytes seen at the framing layer.
   */
  private static final class Peer implements Closeable {
    private static final byte[] PREFACE = "PRI * HTTP/2.0\r\n\r\nSM\r\n\r\n".getBytes(US_ASCII);
    private static final byte[] EMPTY = new byte[0];
    private static final byte[] XML_OK =
        "<response><lst name=\"responseHeader\"><int name=\"status\">0</int></lst></response>"
            .getBytes(US_ASCII);
    private static final int DATA = 0;
    private static final int HEADERS = 1;
    private static final int RST_STREAM = 3;
    private static final int SETTINGS = 4;
    private static final int PING = 6;
    private static final int GOAWAY = 7;
    private static final int END_STREAM = 1;
    private static final int END_HEADERS = 4;
    private static final int ACK = 1;

    private final String name;
    private final Mode mode;
    private final Trace trace;
    private final ServerSocket listener;
    private final ExecutorService workers;
    private final Set<Socket> sockets = ConcurrentHashMap.newKeySet();
    private final AtomicReference<Throwable> workerFailure = new AtomicReference<>();
    private final AtomicInteger connections = new AtomicInteger();
    private final AtomicInteger updateStreams = new AtomicInteger();
    private final AtomicInteger updateBytes = new AtomicInteger();
    private final AtomicInteger applications = new AtomicInteger();

    private Peer(String name, Mode mode, Trace trace) throws IOException {
      this.name = name;
      this.mode = mode;
      this.trace = trace;
      listener = new ServerSocket();
      listener.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0));
      workers = ExecutorUtil.newMDCAwareCachedThreadPool("protocol-peer-" + name);
      workers.execute(this::accept);
    }

    private String url() {
      return "http://127.0.0.1:" + listener.getLocalPort() + "/solr";
    }

    private Endpoint endpoint() {
      return new Endpoint(url(), COLLECTION);
    }

    private void accept() {
      try {
        while (!listener.isClosed()) {
          Socket socket = listener.accept();
          sockets.add(socket);
          if (listener.isClosed()) {
            sockets.remove(socket);
            socket.close();
            break;
          }
          int connection = connections.incrementAndGet();
          workers.execute(() -> serve(socket, connection));
        }
      } catch (IOException | RuntimeException failure) {
        recordFailure(failure);
      }
    }

    private void serve(Socket socket, int connection) {
      try (socket) {
        var in = new DataInputStream(socket.getInputStream());
        var out = new DataOutputStream(socket.getOutputStream());
        assertArrayEquals("HTTP/2 prior-knowledge preface", PREFACE, in.readNBytes(PREFACE.length));
        event("preface peer=" + name + " connection=" + connection);
        writeFrame(out, SETTINGS, 0, 0, EMPTY);

        Map<Integer, ByteArrayOutputStream> bodies = new HashMap<>();
        int warmStream = 0;
        for (int hi; (hi = in.read()) >= 0; ) {
          int length = (hi << 16) | in.readUnsignedShort();
          int type = in.readUnsignedByte();
          int flags = in.readUnsignedByte();
          int stream = in.readInt() & 0x7fffffff;
          byte[] payload = in.readNBytes(length);
          if (payload.length != length) {
            throw new EOFException("short frame on " + name + " stream " + stream);
          }
          if (type == SETTINGS && (flags & ACK) == 0) {
            writeFrame(out, SETTINGS, ACK, 0, EMPTY);
          } else if (type == PING && (flags & ACK) == 0) {
            writeFrame(out, PING, ACK, 0, payload);
          } else if (type == HEADERS) {
            if ((flags & END_STREAM) != 0) {
              assertEquals("one warm request per connection", 0, warmStream);
              warmStream = stream;
              event("warm peer=" + name + " connection=" + connection + " stream=" + stream);
              respond(out, stream);
            } else {
              bodies.put(stream, new ByteArrayOutputStream());
            }
          } else if (type == DATA) {
            assertEquals("fixture expects unpadded DATA", 0, flags & 8);
            ByteArrayOutputStream body = bodies.get(stream);
            assertNotNull("DATA must follow request HEADERS", body);
            body.writeBytes(payload);
            if ((flags & END_STREAM) != 0) {
              bodies.remove(stream);
              if (complete(out, connection, warmStream, stream, body)) {
                return;
              }
            }
          }
        }
      } catch (IOException | RuntimeException | AssertionError failure) {
        recordFailure(failure);
      } finally {
        sockets.remove(socket);
      }
    }

    private void recordFailure(Throwable failure) {
      if (!listener.isClosed()) {
        workerFailure.compareAndSet(null, failure);
        failure.printStackTrace(System.out);
      }
    }

    private boolean complete(
        DataOutputStream out,
        int connection,
        int warmStream,
        int stream,
        ByteArrayOutputStream body)
        throws IOException {
      assertTrue(
          "POST must carry the expected increment", body.toString(US_ASCII).contains(UPDATE_ID));
      assertTrue(
          "POST must carry an atomic inc", body.toString(US_ASCII).contains("update=\"inc\""));
      updateStreams.incrementAndGet();
      updateBytes.addAndGet(body.size());
      event(
          "body peer="
              + name
              + " connection="
              + connection
              + " stream="
              + stream
              + " warmStream="
              + warmStream
              + " bytes="
              + body.size());
      try {
        assertTrue(
            "fault is injected after Jetty reports request commit",
            trace.committed.await(HARNESS_TIMEOUT_SECONDS, SECONDS));
      } catch (InterruptedException interrupted) {
        Thread.currentThread().interrupt();
        throw new IOException(interrupted);
      }

      switch (mode) {
        case EXCLUDED_GOAWAY -> {
          assertTrue("test target must be above GOAWAY last-stream ID", stream > warmStream);
          goAway(out, warmStream);
        }
        case REFUSED_STREAM -> {
          byte[] code = ByteBuffer.allocate(4).putInt(ErrorCode.REFUSED_STREAM_ERROR.code).array();
          writeFrame(out, RST_STREAM, 0, stream, code);
          event("sent REFUSED_STREAM peer=" + name + " stream=" + stream);
        }
        case IN_RANGE_GOAWAY -> {
          apply(stream);
          goAway(out, stream);
          respond(out, stream);
        }
        case APPLIED_EOF -> {
          apply(stream);
          event("closing with no GOAWAY or response peer=" + name + " stream=" + stream);
          return true;
        }
        case ACCEPT -> {
          apply(stream);
          respond(out, stream);
        }
      }
      return false;
    }

    private void apply(int stream) {
      int value = applications.incrementAndGet();
      event("applied peer=" + name + " stream=" + stream + " value=" + value);
    }

    private void goAway(DataOutputStream out, int lastStream) throws IOException {
      byte[] payload =
          ByteBuffer.allocate(8).putInt(lastStream).putInt(ErrorCode.NO_ERROR.code).array();
      writeFrame(out, GOAWAY, 0, 0, payload);
      event("sent GOAWAY peer=" + name + " lastStream=" + lastStream);
    }

    private static void respond(DataOutputStream out, int stream) throws IOException {
      // HPACK static :status 200 and a literal value for static name index 31 (content-type).
      ByteArrayOutputStream headers = new ByteArrayOutputStream();
      headers.writeBytes(new byte[] {(byte) 0x88, 0x0f, 0x10, 15});
      headers.writeBytes("application/xml".getBytes(US_ASCII));
      writeFrame(out, HEADERS, END_HEADERS, stream, headers.toByteArray());
      writeFrame(out, DATA, END_STREAM, stream, XML_OK);
    }

    private static void writeFrame(
        DataOutputStream out, int type, int flags, int stream, byte[] payload) throws IOException {
      out.writeByte(payload.length >>> 16);
      out.writeShort(payload.length & 0xffff);
      out.writeByte(type);
      out.writeByte(flags);
      out.writeInt(stream);
      out.write(payload);
      out.flush();
    }

    private void assertHealthy() {
      Throwable failure = workerFailure.get();
      if (failure != null) {
        throw new AssertionError("loopback peer " + name + " failed", failure);
      }
    }

    @Override
    public void close() throws IOException {
      listener.close();
      for (Socket socket : sockets) {
        socket.close();
      }
      workers.shutdownNow();
      try {
        assertTrue(
            "peer workers terminated", workers.awaitTermination(HARNESS_TIMEOUT_SECONDS, SECONDS));
      } catch (InterruptedException interrupted) {
        Thread.currentThread().interrupt();
        throw new IOException(interrupted);
      }
      assertHealthy();
    }
  }
}
