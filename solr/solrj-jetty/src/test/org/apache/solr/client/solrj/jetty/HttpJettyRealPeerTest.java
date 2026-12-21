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
import static org.apache.solr.core.CoreContainer.ALLOW_PATHS_SYSPROP;

import com.carrotsearch.randomizedtesting.annotations.ParametersFactory;
import com.carrotsearch.randomizedtesting.annotations.TimeoutSuite;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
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
import org.apache.solr.client.solrj.request.ContentWriterUpdateRequest;
import org.apache.solr.client.solrj.request.QueryRequest;
import org.apache.solr.client.solrj.request.SolrQuery;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.client.solrj.request.XMLRequestWriter;
import org.apache.solr.client.solrj.response.XMLResponseParser;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.util.EnvUtils;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.util.ExternalPaths;
import org.apache.solr.util.SolrJettyTestRule;
import org.eclipse.jetty.client.Request;
import org.eclipse.jetty.client.Result;
import org.eclipse.jetty.client.RetryableRequestException;
import org.eclipse.jetty.http.HttpVersion;
import org.eclipse.jetty.http2.ErrorCode;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;

/** Controlled h2c peer with a real Solr counter behind the application boundary. */
@TimeoutSuite(millis = 10 * 60 * 1000)
public class HttpJettyRealPeerTest extends SolrTestCase {
  private static final String COLLECTION = "realpeer";
  private static final String FIELD = "counter_i";
  private static final int CLIENT_TIMEOUT_SECONDS = 20;
  private static final int HARNESS_TIMEOUT_SECONDS = 45;

  @ClassRule public static final SolrJettyTestRule solr = new SolrJettyTestRule();

  @BeforeClass
  public static void setupNode() throws Exception {
    EnvUtils.setProperty(
        ALLOW_PATHS_SYSPROP, ExternalPaths.SERVER_HOME.toAbsolutePath().toString());
    solr.startSolr(createTempDir());
    solr.newCollection(COLLECTION).withConfigSet(ExternalPaths.DEFAULT_CONFIGSET).create();
  }

  public enum Call {
    DIRECT,
    DIRECT_ASYNC,
    LB_SYNC,
    LB_ASYNC;

    boolean routed() {
      return this == LB_SYNC || this == LB_ASYNC;
    }
  }

  public enum Mode {
    ACCEPT,
    EXCLUDED_GOAWAY,
    IN_RANGE_GOAWAY,
    IN_RANGE_EOF,
    REFUSED_STREAM,
    CONNECT_REFUSED,
    UNAPPLIED_EOF,
    APPLIED_EOF
  }

  @ParametersFactory
  public static Iterable<Object[]> cases() {
    List<Object[]> rows = new ArrayList<>();
    for (Call call : Call.values()) {
      for (Mode mode : Mode.values()) {
        rows.add(new Object[] {mode, call, false});
        if (call.routed() && (mode == Mode.EXCLUDED_GOAWAY || mode == Mode.REFUSED_STREAM)) {
          rows.add(new Object[] {mode, call, true});
        }
      }
    }
    return rows;
  }

  private final Mode mode;
  private final Call call;
  private final boolean iterator;
  private final String id;

  public HttpJettyRealPeerTest(Mode mode, Call call, boolean iterator) {
    this.mode = mode;
    this.call = call;
    this.iterator = iterator;
    id = mode + "-" + call + (iterator ? "-iterator" : "-materialized");
  }

  private UpdateRequest update() {
    SolrInputDocument doc = new SolrInputDocument();
    doc.addField("id", id);
    doc.addField(FIELD, Map.of("inc", 1));
    var request = new UpdateRequest();
    if (iterator) {
      request.setDocIterator(List.of(doc).iterator());
    } else {
      request.add(doc);
    }
    return request;
  }

  private static byte[] serialize(UpdateRequest request) throws IOException {
    var out = new ByteArrayOutputStream();
    new XMLRequestWriter().write(request, out);
    return out.toByteArray();
  }

  private static int counter(HttpJettySolrClient backend, String id) throws Exception {
    var doc = backend.getById(COLLECTION, id);
    assertNotNull("real-time get for " + id, doc);
    return Integer.parseInt(doc.getFieldValue(FIELD).toString());
  }

  @Test
  public void testPeer() throws Exception {
    // Generate the expected bytes from an independent request. Never pre-consume the tested
    // iterator.
    Trace trace = new Trace(id, serialize(update()));
    try (var backend =
            new HttpJettySolrClient.Builder(solr.getBaseUrl())
                .withRequestWriter(new XMLRequestWriter())
                .build();
        Peer primary = new Peer("primary", mode, trace, backend);
        Peer alternate = new Peer("alternate", Mode.ACCEPT, trace, backend);
        var client = client(primary, trace);
        var lb =
            new LBJettySolrClient.Builder(client, primary.endpoint(), alternate.endpoint())
                .build()) {
      var initial = new SolrInputDocument();
      initial.addField("id", id);
      initial.addField(FIELD, 0);
      backend.request(new UpdateRequest().add(initial), COLLECTION);
      assertEquals(0, counter(backend, id));
      trace.event("baseline value=0");

      boolean refused = mode == Mode.CONNECT_REFUSED;
      if (refused) {
        // Hold a bound, non-listening TCP port for the entire case. No close/rebind race.
        try (var probe = new Socket()) {
          expectThrows(
              ConnectException.class,
              () -> probe.connect(primary.reserved.getLocalSocketAddress(), 3000));
        }
        trace.event("refusalConfirmed port=" + primary.reserved.getLocalPort());
      } else {
        client.request(new QueryRequest(new SolrQuery("*:*")), COLLECTION);
        assertEquals(
            "warm request must negotiate HTTP/2", HttpVersion.HTTP_2, trace.warmVersion.get());
      }
      UpdateRequest request = update();
      var routed = new Req(request, List.of(primary.endpoint(), alternate.endpoint()));
      Throwable failure = null;
      String server = "none";
      try {
        switch (call) {
          case DIRECT -> client.request(request, COLLECTION);
          case DIRECT_ASYNC ->
              client.requestAsync(request, COLLECTION).get(HARNESS_TIMEOUT_SECONDS, SECONDS);
          case LB_SYNC -> server = lb.request(routed).getServer();
          case LB_ASYNC ->
              server = lb.requestAsync(routed).get(HARNESS_TIMEOUT_SECONDS, SECONDS).getServer();
        }
      } catch (SolrServerException | ExecutionException | IOException | SolrException exception) {
        failure = exception;
        failure.printStackTrace(System.out);
      }
      trace.event("returned server=" + server + " cause=" + chain(failure));
      trace.awaitCompletions();
      primary.assertHealthy();
      alternate.assertHealthy();
      int value = counter(backend, id);
      // A local serialization probe only. Do not send another request to test replayability.
      byte[] again = serialize(request);
      boolean repeatable = Arrays.equals(trace.expected, again);
      boolean marker =
          failure != null && SolrException.hasCause(failure, RequestNotSentException.class);
      boolean typed =
          failure != null && SolrException.hasCause(failure, RetryableRequestException.class);
      System.out.println(
          "PEER_RESULT id="
              + id
              + " warm="
              + (refused ? "none" : "h2")
              + " success="
              + (failure == null)
              + " server="
              + server
              + " cause="
              + chain(failure)
              + " marker="
              + marker
              + " typed="
              + typed
              + " attempts="
              + trace.attempts.size()
              + " begins="
              + trace.begins.get()
              + " commits="
              + trace.commits.get()
              + " responses="
              + trace.responses.get()
              + " writes="
              + trace.bodyWrites.get()
              + " expectedBytes="
              + trace.expected.length
              + " againBytes="
              + again.length
              + " repeatable="
              + repeatable
              + primary.summary()
              + alternate.summary()
              + " counter="
              + value);

      assertEquals("body replayability", !iterator, repeatable);
      if (iterator) {
        assertFalse(request.getDocIterator().hasNext());
        assertEquals("consumed XML iterator", 0, again.length);
      }
      if (failure != null) {
        assertFalse("harness timeout", SolrException.hasCause(failure, TimeoutException.class));
        assertFalse(
            "socket timeout", SolrException.hasCause(failure, SocketTimeoutException.class));
      }
      if (refused) {
        assertEquals(0, primary.connections.get());
        assertEquals(0, primary.updateStreams.get());
        assertEquals(0, primary.applications.get());
        assertTrue("first attempt must fail", trace.attempts.get(0).failed);
        assertEquals("primary port", primary.reserved.getLocalPort(), trace.attempts.get(0).port);
        if (call == Call.LB_SYNC) {
          assertNull("sync refusal must fail over", failure);
        }
        // A failing async body write can win the race with the connect exception.
        boolean recovered = failure == null;
        int delivered = recovered ? 1 : 0;
        assertEquals(1 + delivered, trace.attempts.size());
        if (recovered) {
          assertTrue("only an LB can recover", call.routed());
          assertEquals(alternate.endpoint().getUrl(), server);
          assertEquals(alternate.listener.getLocalPort(), trace.attempts.get(1).port);
        }
        assertEquals(delivered, trace.commits.get());
        assertEquals(delivered, trace.responses.get());
        assertEquals(delivered, alternate.connections.get());
        assertEquals(delivered, alternate.updateStreams.get());
        assertEquals(delivered * trace.expected.length, alternate.updateBytes.get());
        assertEquals(delivered, alternate.applications.get());
        assertEquals(delivered, value);
      } else {
        assertEquals(1, primary.connections.get());
        assertEquals(1, primary.updateStreams.get());
        assertEquals(1, trace.attempts.size());
        assertEquals(1, trace.begins.get());
        assertEquals(1, trace.commits.get());
        assertEquals(1, trace.bodyWrites.get());
        assertEquals(trace.expected.length, primary.updateBytes.get());
        assertEquals(0, alternate.updateStreams.get());
        assertEquals(0, alternate.applications.get());
        assertFalse("complete update DATA reached the peer", marker);
        boolean response = mode == Mode.ACCEPT || mode == Mode.IN_RANGE_GOAWAY;
        boolean applied = response || mode == Mode.APPLIED_EOF || mode == Mode.IN_RANGE_EOF;
        assertEquals(response, failure == null);
        assertEquals(response ? 1 : 0, trace.responses.get());
        assertEquals(applied ? 1 : 0, primary.applications.get());
        assertEquals(applied ? 1 : 0, value);
        if (response && call.routed()) {
          assertEquals(primary.endpoint().getUrl(), server);
        }
        if (mode == Mode.EXCLUDED_GOAWAY) {
          assertTrue("Jetty excluded-stream signal", typed);
        }
        if (applied) {
          assertFalse("in-range or applied stream must not be classified as excluded", typed);
        }
      }
    }
  }

  private static String chain(Throwable failure) {
    if (failure == null) return "none";
    List<String> names = new ArrayList<>();
    for (Throwable t = failure; t != null; t = t.getCause()) {
      names.add(t.getClass().getName());
    }
    return String.join(">", names);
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
                    trace.event("writerStart number=" + trace.bodyWrites.incrementAndGet());
                    writer.write(output);
                    trace.event("writerReturned");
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

  private static final class Attempt {
    final int port;
    final CountDownLatch done = new CountDownLatch(1);
    boolean failed;

    Attempt(int port) {
      this.port = port;
    }
  }

  private static final class Trace {
    final String id;
    final byte[] expected;
    final AtomicInteger begins = new AtomicInteger();
    final AtomicInteger commits = new AtomicInteger();
    final AtomicInteger responses = new AtomicInteger();
    final AtomicInteger bodyWrites = new AtomicInteger();
    final AtomicReference<HttpVersion> warmVersion = new AtomicReference<>();
    final CountDownLatch committed = new CountDownLatch(1);
    final List<Attempt> attempts = new CopyOnWriteArrayList<>();
    private int seq;

    Trace(String id, byte[] expected) {
      this.id = id;
      this.expected = expected;
    }

    synchronized void event(String message) {
      System.out.println(
          "PEER_EVENT id=" + id + " seq=" + (++seq) + " ns=" + System.nanoTime() + " " + message);
    }

    void awaitCompletions() throws InterruptedException {
      assertFalse("no POST attempt", attempts.isEmpty());
      for (Attempt attempt : attempts) {
        assertTrue(
            "missing Jetty completion", attempt.done.await(HARNESS_TIMEOUT_SECONDS, SECONDS));
      }
    }

    HttpListenerFactory.RequestResponseListener listener() {
      return new HttpListenerFactory.RequestResponseListener() {
        private Attempt attempt;
        private String tag;

        @Override
        public void onQueued(Request request) {
          if ("GET".equals(request.getMethod())) {
            request.onResponseBegin(
                response -> {
                  warmVersion.set(response.getVersion());
                  event("warmResponse version=" + response.getVersion());
                });
            return;
          }
          attempt = new Attempt(request.getURI().getPort());
          attempts.add(attempt);
          tag = " attempt=" + attempts.size() + " port=" + attempt.port;
          event("attached" + tag);
          request.onRequestQueued(r -> event("queued" + tag));
          request.onRequestHeaders(r -> event("headers" + tag));
          request.onRequestCommit(
              r -> {
                commits.incrementAndGet();
                event("commit" + tag);
                committed.countDown();
              });
          request.onRequestContent(
              (r, bytes) -> event("content" + tag + " bytes=" + bytes.remaining()));
          request.onResponseBegin(
              response -> {
                responses.incrementAndGet();
                event(
                    "response"
                        + tag
                        + " version="
                        + response.getVersion()
                        + " status="
                        + response.getStatus());
              });
        }

        @Override
        public void onBegin(Request request) {
          if (attempt != null) {
            begins.incrementAndGet();
            event("begin" + tag);
          }
        }

        @Override
        public void onComplete(Result result) {
          if (attempt != null) {
            attempt.failed = result.isFailed();
            event("complete" + tag + " cause=" + chain(result.getFailure()));
            attempt.done.countDown();
          }
        }
      };
    }
  }

  /**
   * Small prior-knowledge h2c peer adapted from HttpJettyProtocolOutcomeTest. The wire protocol is
   * controlled here. Solr itself applies the accepted bodies and provides the independent read.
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

    private final HttpJettySolrClient backend;
    private final Socket reserved = new Socket();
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

    private Peer(String name, Mode mode, Trace trace, HttpJettySolrClient backend)
        throws IOException {
      this.backend = backend;
      this.name = name;
      this.mode = mode;
      this.trace = trace;
      listener = new ServerSocket();
      var loopback = new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0);
      workers = ExecutorUtil.newMDCAwareCachedThreadPool("protocol-peer-" + name);
      if (mode == Mode.CONNECT_REFUSED) {
        reserved.bind(loopback);
      } else {
        listener.bind(loopback);
        workers.execute(this::accept);
      }
    }

    private String url() {
      int port = mode == Mode.CONNECT_REFUSED ? reserved.getLocalPort() : listener.getLocalPort();
      return "http://127.0.0.1:" + port + "/solr";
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
        trace.event(
            "preface peer="
                + name
                + " connection="
                + connection
                + " port="
                + listener.getLocalPort());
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
            trace.event(
                "peerHeaders peer=" + name + " connection=" + connection + " stream=" + stream);
            if ((flags & END_STREAM) != 0) {
              assertEquals("one warm request per connection", 0, warmStream);
              warmStream = stream;
              trace.event("warm peer=" + name + " connection=" + connection + " stream=" + stream);
              respond(out, stream);
            } else {
              bodies.put(stream, new ByteArrayOutputStream());
            }
          } else if (type == DATA) {
            assertEquals("fixture expects unpadded DATA", 0, flags & 8);
            ByteArrayOutputStream body = bodies.get(stream);
            assertNotNull("DATA must follow request HEADERS", body);
            trace.event(
                "data peer=" + name + " stream=" + stream + " bytes=" + length + " flags=" + flags);
            body.writeBytes(payload);
            if ((flags & END_STREAM) != 0) {
              bodies.remove(stream);
              if (complete(out, connection, warmStream, stream, body)) {
                return;
              }
            }
          }
        }
      } catch (Exception | AssertionError failure) {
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
        throws Exception {
      if (name.equals("primary")) {
        assertTrue("missing warm stream", warmStream > 0);
        assertEquals("target must reuse the warm session", warmStream + 2, stream);
      }
      assertArrayEquals("exact update body on " + name, trace.expected, body.toByteArray());
      updateStreams.incrementAndGet();
      updateBytes.addAndGet(body.size());
      trace.event(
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
          trace.event("sent REFUSED_STREAM peer=" + name + " stream=" + stream);
        }
        case IN_RANGE_GOAWAY -> {
          apply(stream, body);
          goAway(out, stream);
          respond(out, stream);
        }
        case IN_RANGE_EOF -> {
          apply(stream, body);
          goAway(out, stream);
          trace.event("dropInRange peer=" + name + " stream=" + stream);
          return true;
        }
        case UNAPPLIED_EOF -> {
          trace.event("dropBeforeApplication peer=" + name + " stream=" + stream);
          return true;
        }
        case CONNECT_REFUSED -> throw new AssertionError("non-listening socket accepted a stream");
        case APPLIED_EOF -> {
          apply(stream, body);
          trace.event("closing with no GOAWAY or response peer=" + name + " stream=" + stream);
          return true;
        }
        case ACCEPT -> {
          apply(stream, body);
          respond(out, stream);
        }
      }
      return false;
    }

    private void apply(int stream, ByteArrayOutputStream body) throws Exception {
      // Only this path forwards the observed ASCII XML to the real update handler.
      var update = new ContentWriterUpdateRequest("/update");
      update.addContentWithType(body.toString(US_ASCII), "application/xml");
      backend.request(update, COLLECTION);
      int value = counter(backend, trace.id);
      trace.event("applied peer=" + name + " stream=" + stream + " value=" + value);
      assertEquals("read the increment before replying or closing", 1, value);
      applications.incrementAndGet();
    }

    private String summary() {
      return " "
          + name
          + "Connections="
          + connections.get()
          + " "
          + name
          + "Streams="
          + updateStreams.get()
          + " "
          + name
          + "Bytes="
          + updateBytes.get()
          + " "
          + name
          + "Applied="
          + applications.get();
    }

    private void goAway(DataOutputStream out, int lastStream) throws IOException {
      byte[] payload =
          ByteBuffer.allocate(8).putInt(lastStream).putInt(ErrorCode.NO_ERROR.code).array();
      writeFrame(out, GOAWAY, 0, 0, payload);
      trace.event("sent GOAWAY peer=" + name + " lastStream=" + lastStream);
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
      reserved.close();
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
