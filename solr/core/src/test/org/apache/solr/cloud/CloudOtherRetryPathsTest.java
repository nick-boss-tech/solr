/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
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

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.commons.io.file.PathUtils;
import org.apache.solr.client.solrj.RequestNotSentException;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.impl.CloudSolrClient;
import org.apache.solr.client.solrj.impl.HttpSolrClient;
import org.apache.solr.client.solrj.impl.LBSolrClient;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.JavaBinRequestWriter;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.params.CommonParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.response.SolrQueryResponse;
import org.apache.solr.update.AddUpdateCommand;
import org.apache.solr.update.processor.UpdateRequestProcessor;
import org.apache.solr.update.processor.UpdateRequestProcessorFactory;
import org.apache.solr.util.TimeOut;
import org.junit.BeforeClass;
import org.junit.Test;

/** Paired diagnostics. Faults and controls are logged before safety assertions. */
@SuppressSSL
public class CloudOtherRetryPathsTest extends SolrCloudTestCase {
  private static final String COLLECTION = "other_retry_paths";
  private static final String CHAIN = "retry-diagnostic";
  private static final AtomicInteger IDS = new AtomicInteger();
  private static final AtomicBoolean FAIL_ONCE = new AtomicBoolean();
  private static final AtomicInteger FIRST_PROCESSED = new AtomicInteger();
  private static volatile String faultId;
  private static volatile String firstId;

  @BeforeClass
  public static void setupCluster() throws Exception {
    Path conf = createTempDir("retry-conf");
    PathUtils.copyDirectory(TEST_COLL1_CONF(), conf);
    Path config = conf.resolve("solrconfig-tlog.xml");
    String xml = Files.readString(config, StandardCharsets.UTF_8);
    String chain =
        "<updateRequestProcessorChain name=\"retry-diagnostic\">"
            + "<processor class=\"org.apache.solr.cloud.CloudOtherRetryPathsTest$FaultFactory\"/>"
            + "<processor class=\"solr.DistributedUpdateProcessorFactory\"/>"
            + "<processor class=\"solr.RunUpdateProcessorFactory\"/>"
            + "</updateRequestProcessorChain>";
    if (!xml.contains("</config>")) throw new IllegalStateException("Missing config close tag");
    Files.writeString(config, xml.replace("</config>", chain + "</config>"), StandardCharsets.UTF_8);
    configureCluster(1).addConfig("retry-conf", conf).configure();
    CollectionAdminRequest.createCollection(COLLECTION, "retry-conf", 1, 1)
        .withProperty("config", "solrconfig-tlog.xml")
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(COLLECTION, 1, 1);
  }

  public static class FaultFactory extends UpdateRequestProcessorFactory {
    @Override
    public UpdateRequestProcessor getInstance(
        SolrQueryRequest req, SolrQueryResponse rsp, UpdateRequestProcessor next) {
      return new UpdateRequestProcessor(next) {
        @Override
        public void processAdd(AddUpdateCommand cmd) throws IOException {
          String id = String.valueOf(cmd.solrDoc.getFieldValue("id"));
          if (id.equals(faultId) && FAIL_ONCE.compareAndSet(true, false)) {
            System.out.println("RETRY_SERVER_503 id=" + id + " firstProcessed=" + FIRST_PROCESSED.get());
            throw new SolrException(SolrException.ErrorCode.SERVICE_UNAVAILABLE, "controlled server 503");
          }
          super.processAdd(cmd);
          if (id.equals(firstId)) FIRST_PROCESSED.incrementAndGet();
        }
      };
    }
  }

  @Test
  public void testSingleRoute503AfterFirstSequential() throws Exception {
    runSingleRoute(false, false);
  }

  @Test
  public void testSingleRoute503AfterFirstParallel() throws Exception {
    runSingleRoute(true, false);
  }

  @Test
  public void testSingleRoute503BeforeAnyWriteControl() throws Exception {
    runSingleRoute(false, true);
  }

  private void runSingleRoute(boolean parallel, boolean failFirst) throws Exception {
    Replica leader = leader();
    String a = id("single-a");
    String b = id("single-b");
    try (HttpJettySolrClient reader = direct(leader)) {
      seed(reader, leader, a);
      seed(reader, leader, b);
      firstId = a;
      faultId = failFirst ? a : b;
      FIRST_PROCESSED.set(0);
      FAIL_ONCE.set(true);
      Audit audit = new Audit(Mode.PASS, null, leader);
      try (CloudSolrClient cloud = client(audit, parallel)) {
        UpdateRequest request = new UpdateRequest();
        request.setParam("update.chain", CHAIN);
        request.add(increment(a));
        request.add(increment(b));
        Throwable error = null;
        try {
          cloud.request(request, COLLECTION);
        } catch (Exception e) {
          error = e;
        }
        int valueA = counter(reader, leader, a);
        int valueB = counter(reader, leader, b);
        System.out.println(
            "RETRY_SINGLE parallel=" + parallel + " failFirst=" + failFirst
                + " attempts=" + audit.attempts.get() + " firstProcessed=" + FIRST_PROCESSED.get()
                + " errors=" + audit.errors + " caller=" + error
                + " firstCounter=" + valueA + " secondCounter=" + valueB);
        if (error != null) error.printStackTrace(System.out);
        assertFalse("The server fault must be reached", FAIL_ONCE.get());
        assertTrue("A server error must reach the LB", !audit.errors.isEmpty());
        assertEquals("A single logical increment must not be repeated", 1, valueA);
        assertEquals("The second increment must complete", 1, valueB);
        assertNull("Expected recovery after the transient fault", error);
      } finally {
        FAIL_ONCE.set(false);
        faultId = null;
        firstId = null;
      }
    }
  }

  @Test
  public void testSocketAfterApplyDirect() throws Exception {
    runSocket(false);
  }

  @Test
  public void testSocketAfterApplyGeneral() throws Exception {
    runSocket(true);
  }

  private void runSocket(boolean general) throws Exception {
    Replica leader = leader();
    String id = id("socket");
    ExecutorService executor =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("retry-socket"));
    Future<?> future = null;
    try (HttpJettySolrClient reader = direct(leader);
        ResponseGateProxy proxy = new ResponseGateProxy(URI.create(leader.getBaseUrl()))) {
      seed(reader, leader, id);
      proxy.holdResponses();
      Audit audit = new Audit(Mode.PROXY_FIRST, proxy, leader);
      try (CloudSolrClient cloud = client(audit, false)) {
        UpdateRequest request = new UpdateRequest().add(increment(id));
        request.setSendToLeaders(!general);
        future = executor.submit(() -> cloud.request(request, COLLECTION));
        new TimeOut(20, TimeUnit.SECONDS, TimeSource.NANO_TIME)
            .waitFor(
                "The increment was not applied while its response was held",
                () -> {
                  try {
                    return counter(reader, leader, id) == 1;
                  } catch (Exception e) {
                    throw new RuntimeException(e);
                  }
                });
        assertFalse("The first response must still be held", future.isDone());
        proxy.cutNetwork();
        Throwable caller = null;
        try {
          future.get(30, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
          caller = e;
        }
        int value = counter(reader, leader, id);
        System.out.println(
            "RETRY_SOCKET general=" + general + " accepted=" + proxy.accepted.get()
                + " attempts=" + audit.attempts.get() + " errors=" + audit.errors
                + " caller=" + caller + " counter=" + value);
        for (Throwable failure : audit.errors) failure.printStackTrace(System.out);
        if (caller != null) caller.printStackTrace(System.out);
        assertEquals("Expected a connection to the proxy", 1, proxy.accepted.get());
        assertTrue("A transport failure must reach the LB", !audit.errors.isEmpty());
        assertTrue(
            "Inconclusive: transport did not expose a SocketException",
            audit.errors.stream().anyMatch(e -> SolrException.hasCause(e, SocketException.class)));
        assertEquals("A single logical increment must not be repeated", 1, value);
      }
    } finally {
      if (future != null) future.cancel(true);
      executor.shutdownNow();
      assertTrue("Request thread did not terminate", executor.awaitTermination(15, TimeUnit.SECONDS));
    }
  }

  @Test
  public void testIteratorConsumedBeforeRetry() throws Exception {
    runBody(Mode.CONSUME_THEN_503, true);
  }

  @Test
  public void testMaterializedBodyRetryControl() throws Exception {
    runBody(Mode.CONSUME_THEN_503, false);
  }

  @Test
  public void testIteratorUnsentBeforeSerializationControl() throws Exception {
    runBody(Mode.UNSENT_FIRST, true);
  }

  private void runBody(Mode mode, boolean iterator) throws Exception {
    Replica leader = leader();
    String a = id("body-a");
    String b = id("body-b");
    List<SolrInputDocument> docs = List.of(new SolrInputDocument("id", a), new SolrInputDocument("id", b));
    CountingIterator counting = new CountingIterator(docs.iterator());
    Audit audit = new Audit(mode, null, leader);
    try (HttpJettySolrClient reader = direct(leader);
        CloudSolrClient cloud = client(audit, false)) {
      Throwable error = null;
      try {
        if (iterator) {
          cloud.add(COLLECTION, counting);
        } else {
          UpdateRequest request = new UpdateRequest();
          request.add(docs);
          request.setSendToLeaders(false);
          cloud.request(request, COLLECTION);
        }
      } catch (Exception e) {
        error = e;
      }
      SolrDocument actualA = get(reader, leader, a);
      SolrDocument actualB = get(reader, leader, b);
      System.out.println(
          "RETRY_BODY mode=" + mode + " iterator=" + iterator + " attempts=" + audit.attempts.get()
              + " firstBytes=" + audit.firstBytes + " iteratorIds=" + counting.consumed
              + " errors=" + audit.errors + " caller=" + error
              + " serverA=" + actualA + " serverB=" + actualB);
      if (error != null) error.printStackTrace(System.out);
      assertTrue("The injected failure must reach Cloud", !audit.errors.isEmpty());
      assertTrue("The retry must make another attempt", audit.attempts.get() >= 2);
      assertNotNull("First document missing after retry", actualA);
      assertNotNull("Second document missing after retry", actualB);
      assertNull("The retry should report success", error);
    }
  }

  private static class CountingIterator implements Iterator<SolrInputDocument> {
    final Iterator<SolrInputDocument> delegate;
    final List<Object> consumed = new ArrayList<>();

    CountingIterator(Iterator<SolrInputDocument> delegate) {
      this.delegate = delegate;
    }

    @Override
    public boolean hasNext() {
      return delegate.hasNext();
    }

    @Override
    public SolrInputDocument next() {
      SolrInputDocument doc = delegate.next();
      consumed.add(doc.getFieldValue("id"));
      return doc;
    }
  }

  private enum Mode { PASS, PROXY_FIRST, CONSUME_THEN_503, UNSENT_FIRST }

  private static class Audit {
    final Mode mode;
    final ResponseGateProxy proxy;
    final Replica leader;
    final AtomicInteger attempts = new AtomicInteger();
    final List<Throwable> errors = new java.util.concurrent.CopyOnWriteArrayList<>();
    volatile int firstBytes;

    Audit(Mode mode, ResponseGateProxy proxy, Replica leader) {
      this.mode = mode;
      this.proxy = proxy;
      this.leader = leader;
    }
  }

  private CloudSolrClient client(Audit audit, boolean parallel) {
    return new CloudSolrClient.Builder(cluster.getZkServer().getZkAddress()) {
      @Override
      protected LBSolrClient createOrGetLbClient(HttpSolrClient http) {
        return new AuditLb(super.createOrGetLbClient(http), audit);
      }
    }.withDefaultCollection(COLLECTION)
        .withHttpClientBuilder(new HttpJettySolrClient.Builder())
        .sendUpdatesOnlyToShardLeaders()
        .sendDirectUpdatesToShardLeadersOnly()
        .withParallelUpdates(parallel)
        .build();
  }

  private static class AuditLb extends LBSolrClient {
    final LBSolrClient delegate;
    final Audit audit;

    AuditLb(LBSolrClient delegate, Audit audit) {
      super(List.of());
      this.delegate = delegate;
      this.audit = audit;
    }

    @Override
    public Rsp request(Req request) throws SolrServerException, IOException {
      if (!(request.getRequest() instanceof UpdateRequest)) return delegate.request(request);
      int attempt = audit.attempts.incrementAndGet();
      System.out.println("RETRY_LB attempt=" + attempt + " mode=" + audit.mode
          + " endpoints=" + request.getEndpoints());
      try {
        if (attempt == 1 && audit.mode == Mode.CONSUME_THEN_503) {
          ByteArrayOutputStream bytes = new ByteArrayOutputStream();
          new JavaBinRequestWriter().write(request.getRequest(), bytes);
          audit.firstBytes = bytes.size();
          throw new SolrException(SolrException.ErrorCode.SERVICE_UNAVAILABLE, "503 after serialization, before dispatch");
        }
        if (attempt == 1 && audit.mode == Mode.UNSENT_FIRST) {
          throw new SolrServerException("controlled unsent",
              new RequestNotSentException("not dispatched", new IOException("controlled")));
        }
        if (attempt == 1 && audit.mode == Mode.PROXY_FIRST) {
          Endpoint endpoint = new Endpoint(audit.proxy.url(), audit.leader.getCoreName());
          return delegate.request(new Req(request.getRequest(), List.of(endpoint)));
        }
        return delegate.request(request);
      } catch (SolrServerException | IOException | RuntimeException e) {
        audit.errors.add(e);
        throw e;
      }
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

  private static String id(String prefix) {
    return prefix + "-" + IDS.incrementAndGet();
  }

  private static Replica leader() {
    return getCollectionState(COLLECTION).getLeader("shard1");
  }

  private static HttpJettySolrClient direct(Replica leader) {
    return new HttpJettySolrClient.Builder(leader.getBaseUrl()).build();
  }

  private static SolrInputDocument increment(String id) {
    SolrInputDocument doc = new SolrInputDocument("id", id);
    doc.addField("counter_i", Map.of("inc", 1));
    return doc;
  }

  private static void seed(HttpJettySolrClient reader, Replica leader, String id) throws Exception {
    SolrInputDocument doc = new SolrInputDocument("id", id);
    doc.addField("counter_i", 0);
    reader.add(leader.getCoreName(), doc);
    assertEquals(0, counter(reader, leader, id));
  }

  private static SolrDocument get(HttpJettySolrClient reader, Replica leader, String id)
      throws Exception {
    return reader.getById(
        leader.getCoreName(), id, new ModifiableSolrParams().set(CommonParams.DISTRIB, false));
  }

  private static int counter(HttpJettySolrClient reader, Replica leader, String id)
      throws Exception {
    SolrDocument doc = get(reader, leader, id);
    assertNotNull(doc);
    Object value = doc.getFieldValue("counter_i");
    assertTrue("Counter must be numeric: " + value, value instanceof Number);
    return ((Number) value).intValue();
  }

  private static final class ResponseGateProxy implements Closeable {
    private final URI target;
    private final ServerSocket server;
    private final ExecutorService workers =
        ExecutorUtil.newMDCAwareCachedThreadPool("failover-proxy");
    private final List<Socket> sockets = new ArrayList<>();
    private final AtomicReference<CountDownLatch> responseGate =
        new AtomicReference<>(new CountDownLatch(0));
    final AtomicInteger accepted = new AtomicInteger();
    private volatile boolean closed;

    ResponseGateProxy(URI target) throws IOException {
      this.target = target;
      server = new ServerSocket();
      server.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0));
      workers.submit(this::accept);
    }

    String url() {
      return "http://127.0.0.1:" + server.getLocalPort() + target.getPath();
    }

    void holdResponses() {
      responseGate.set(new CountDownLatch(1));
    }

    private void accept() {
      while (!closed) {
        Socket inbound = null;
        Socket outbound = null;
        try {
          inbound = server.accept();
          outbound = new Socket();
          outbound.connect(new InetSocketAddress(target.getHost(), target.getPort()), 3000);
          synchronized (sockets) {
            if (closed) {
              inbound.close();
              outbound.close();
              return;
            }
            sockets.add(inbound);
            sockets.add(outbound);
            accepted.incrementAndGet();
          }
          Socket input = inbound;
          Socket output = outbound;
          workers.submit(() -> pump(input, output, false));
          workers.submit(() -> pump(output, input, true));
        } catch (IOException e) {
          closeQuietly(inbound);
          closeQuietly(outbound);
          if (!closed) System.out.println("DELIVERY_PROXY accept_failure=" + e);
        }
      }
    }

    private void pump(Socket source, Socket destination, boolean response) {
      try {
        InputStream in = source.getInputStream();
        OutputStream out = destination.getOutputStream();
        byte[] bytes = new byte[8192];
        int count;
        while ((count = in.read(bytes)) != -1) {
          if (response) responseGate.get().await();
          out.write(bytes, 0, count);
        }
      } catch (IOException e) {
        if (!closed)
          System.out.println("DELIVERY_PROXY pump_failure response=" + response + " error=" + e);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      } finally {
        closeQuietly(source);
        closeQuietly(destination);
      }
    }

    @Override
    public void close() throws IOException {
      cutNetwork();
    }

    /** Stop listening and sever established connections while the test is still running. */
    void cutNetwork() throws IOException {
      if (closed) return;
      closed = true;
      server.close();
      synchronized (sockets) {
        for (Socket socket : sockets) {
          try {
            socket.setSoLinger(true, 0);
          } catch (IOException ignored) {
          }
          closeQuietly(socket);
        }
      }
      responseGate.get().countDown();
      workers.shutdownNow();
      try {
        if (!workers.awaitTermination(10, TimeUnit.SECONDS)) {
          throw new IOException("proxy worker threads did not terminate");
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IOException("interrupted while closing proxy", e);
      }
    }

    private static void closeQuietly(Socket socket) {
      if (socket != null) {
        try {
          socket.close();
        } catch (IOException ignored) {
        }
      }
    }
  }
}

