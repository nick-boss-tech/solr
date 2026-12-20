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
import com.carrotsearch.randomizedtesting.annotations.TimeoutSuite;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.nio.channels.ClosedChannelException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.client.solrj.RequestNotSentException;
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
import org.eclipse.jetty.client.Connection;
import org.eclipse.jetty.client.Request;
import org.eclipse.jetty.client.Result;
import org.eclipse.jetty.http.HttpVersion;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;

/** Controlled endpoint outcomes; this does not exercise CloudSolrClient retry routing. */
@TimeoutSuite(millis = 12 * 60 * 1000)
public class HttpJettyDeliveryObservationTest extends SolrTestCaseJ4 {
  private static final String PROBE_HEADER = "X-Solr-Delivery-Probe";
  private static final int MAX_WARM_ATTEMPTS = 3;
  @ClassRule public static SolrJettyTestRule solr = new SolrJettyTestRule();

  @BeforeClass
  public static void setup() throws Exception {
    RandomizedTest.assumeFalse(sslConfig.isSSLMode());
    EnvUtils.setProperty(
        ALLOW_PATHS_SYSPROP, ExternalPaths.SERVER_HOME.toAbsolutePath().toString());
    solr.startSolr();
    solr.newCollection().withConfigSet(ExternalPaths.DEFAULT_CONFIGSET).create();
  }

  @Test
  public void testUncutIncrementControl() throws Exception {
    String id = "delivery-uncut";
    Trace target = new Trace("uncut-target");
    try (HttpJettySolrClient reader = directClient();
        ResponseGateProxy proxy = new ResponseGateProxy(URI.create(solr.getBaseUrl()));
        HttpJettySolrClient client = observedClient(proxy.url(), Map.of(target.id, target))) {
      seedCounter(reader, id);
      client.request(
          tagged(new UpdateRequest().add(increment(id)), target), DEFAULT_TEST_COLLECTION_NAME);
      assertTrue("Jetty did not report completion", target.completed.await(10, TimeUnit.SECONDS));
      int observed = counter(reader, id);
      target.event("success counter=" + observed);
      target.dump();
      assertEquals(
          "control must negotiate HTTP/2", HttpVersion.HTTP_2, target.responseVersion.get());
      assertEquals(1, observed);
    }
  }

  @Test
  public void testAppliedIncrementThenResponseLost() throws Exception {
    String id = "delivery-applied";
    Trace warm = new Trace("applied-warm");
    Trace target = new Trace("applied-target");
    Map<String, Trace> traces = Map.of(warm.id, warm, target.id, target);
    ExecutorService executor =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("delivery-update"));
    Future<?> result = null;
    try (HttpJettySolrClient reader = directClient();
        ResponseGateProxy proxy = new ResponseGateProxy(URI.create(solr.getBaseUrl()));
        HttpJettySolrClient client = observedClient(proxy.url(), traces)) {
      seedCounter(reader, id);
      client.request(
          tagged(new UpdateRequest().add("id", id + "-warm"), warm), DEFAULT_TEST_COLLECTION_NAME);
      assertTrue("warm request did not complete", warm.completed.await(10, TimeUnit.SECONDS));
      assertEquals(
          "warm request must negotiate HTTP/2", HttpVersion.HTTP_2, warm.responseVersion.get());
      assertEquals("expected one warm connection", 1, proxy.accepted.get());

      proxy.holdResponses();
      UpdateRequest increment = tagged(new UpdateRequest().add(increment(id)), target);
      target.event("invoke");
      result = executor.submit(() -> client.request(increment, DEFAULT_TEST_COLLECTION_NAME));
      new TimeOut(20, TimeUnit.SECONDS, TimeSource.NANO_TIME)
          .waitFor(
              "server did not apply the update while responses were held",
              () -> {
                try {
                  return counter(reader, id) == 1;
                } catch (Exception e) {
                  throw new RuntimeException(e);
                }
              });
      target.event("rtg_before_cut counter=1");
      assertEquals("update should reuse the warmed connection", 1, proxy.accepted.get());
      assertFalse("the update response escaped the response gate", result.isDone());
      assertTrue("target never committed request headers", target.commits.get() > 0);
      assertEquals("response headers were not held", 0, target.responseBegins.get());

      target.event("cut_proxy");
      proxy.cutNetwork();
      Future<?> request = result;
      ExecutionException failure =
          expectThrows(ExecutionException.class, () -> request.get(15, TimeUnit.SECONDS));
      assertTrue("Jetty did not report completion", target.completed.await(10, TimeUnit.SECONDS));
      boolean unsent = SolrException.hasCause(failure, RequestNotSentException.class);
      int beforeReplay = counter(reader, id);
      target.event("failure unsent=" + unsent + " beforeReplay=" + beforeReplay);
      failure.printStackTrace(System.out);
      target.dump();
      assertEquals("server effect must remain visible before any replay", 1, beforeReplay);
      assertFalse("an applied update must not be classified as unsent", unsent);

      // This is a deliberate second application through a direct client, not an automatic retry.
      reader.request(new UpdateRequest().add(increment(id)), DEFAULT_TEST_COLLECTION_NAME);
      int afterReplay = counter(reader, id);
      target.event("manual_replay counter=" + afterReplay);
      assertEquals("the explicit second increment demonstrates replay impact", 2, afterReplay);
    } finally {
      if (result != null) result.cancel(true);
      executor.shutdownNow();
      assertTrue(
          "update thread did not terminate", executor.awaitTermination(15, TimeUnit.SECONDS));
    }
  }

  @Test
  public void testFreshConnectionRefusedBeforeSend() throws Exception {
    String id = "delivery-refused";
    Trace warm = new Trace("refused-warm");
    Trace target = new Trace("refused-target");
    Map<String, Trace> traces = Map.of(warm.id, warm, target.id, target);
    try (HttpJettySolrClient reader = directClient();
        ResponseGateProxy proxy = new ResponseGateProxy(URI.create(solr.getBaseUrl()))) {
      seedCounter(reader, id);
      String proxyUrl = proxy.url();
      try (HttpJettySolrClient warmClient = observedClient(proxyUrl, traces)) {
        warmClient.request(
            tagged(new UpdateRequest().add("id", id + "-warm"), warm),
            DEFAULT_TEST_COLLECTION_NAME);
        assertTrue("warm request did not complete", warm.completed.await(10, TimeUnit.SECONDS));
        assertEquals(
            "warm request must negotiate HTTP/2", HttpVersion.HTTP_2, warm.responseVersion.get());
      }
      proxy.cutNetwork();
      // A new client has no pooled connection, and the proxy's listening socket is closed.
      try (HttpJettySolrClient fresh = observedClient(proxyUrl, traces)) {
        target.event("invoke_after_listener_closed");
        Exception failure =
            expectThrows(
                Exception.class,
                () ->
                    fresh.request(
                        tagged(new UpdateRequest().add(increment(id)), target),
                        DEFAULT_TEST_COLLECTION_NAME));
        assertTrue("Jetty did not report completion", target.completed.await(10, TimeUnit.SECONDS));
        boolean unsent = SolrException.hasCause(failure, RequestNotSentException.class);
        boolean refused = SolrException.hasCause(failure, ConnectException.class);
        int observed = counter(reader, id);
        target.event(
            "failure unsent=" + unsent + " connectException=" + refused + " counter=" + observed);
        failure.printStackTrace(System.out);
        target.dump();
        assertTrue("expected connection refusal or an unsent marker", refused || unsent);
        assertEquals("no request headers should be committed", 0, target.commits.get());
        assertEquals("server must not see the target increment", 0, observed);
      }
    }
  }

  @Test
  public void testAbruptProxyCloseSampling() throws Exception {
    sampleProxyClosures("immediate", 200, true, 0);
    sampleProxyClosures("delay-1ms", 200, true, 1);
    sampleProxyClosures("uncut", 30, false, 0);
  }

  @Test
  public void testAbruptProxyCloseUnderLoad() throws Exception {
    AtomicBoolean stop = new AtomicBoolean();
    AtomicInteger completed = new AtomicInteger();
    CountDownLatch started = new CountDownLatch(4);
    var workers =
        ExecutorUtil.newMDCAwareFixedThreadPool(4, new SolrNamedThreadFactory("delivery-load"));
    List<Future<Void>> pending = new ArrayList<>();
    try (var reader = directClient()) {
      try {
        for (int i = 0; i < 4; i++) {
          pending.add(
              workers.submit(
                  () -> {
                    boolean first = true;
                    while (!stop.get()) {
                      reader.getById(DEFAULT_TEST_COLLECTION_NAME, "load-miss");
                      completed.incrementAndGet();
                      if (first) {
                        started.countDown();
                        first = false;
                      }
                    }
                    return null;
                  }));
        }
        assertTrue("Background load did not start", started.await(30, TimeUnit.SECONDS));
        sampleProxyClosures("loaded-immediate", 200, true, 0);
        sampleProxyClosures("loaded-delay-1ms", 200, true, 1);
        sampleProxyClosures("loaded-uncut", 30, false, 0);
      } finally {
        stop.set(true);
        try {
          for (var task : pending) task.get(30, TimeUnit.SECONDS);
        } finally {
          workers.shutdownNow();
          System.out.println("DELIVERY_BACKGROUND completed=" + completed.get());
          assertTrue(workers.awaitTermination(30, TimeUnit.SECONDS));
        }
      }
    }
  }

  @Test
  public void testProxyCloseSmoke() throws Exception {
    sampleProxyClosures("smoke-immediate", 4, true, 0);
    sampleProxyClosures("smoke-delay-1ms", 4, true, 1);
    sampleProxyClosures("smoke-uncut", 2, false, 0);
  }

  @Test
  public void testRefusedWarmupIsNotATarget() throws Exception {
    SocketProxy proxy = new SocketProxy();
    proxy.open(URI.create(solr.getBaseUrl()));
    proxy.close(); // Force the first setup request to hit a closed listener.
    SampleCounts counts = new SampleCounts();
    sampleProxyClosures("setup-refusal", 1, false, 0, proxy, counts);
    assertEquals(1, counts.warmFailures);
    assertEquals(2, counts.warmAttempts);
    assertEquals(1, counts.attempted);
    assertEquals(1, counts.completed);
  }

  @Test
  public void testPersistentWarmupRefusalStopsBeforeTarget() throws Exception {
    SocketProxy proxy =
        new SocketProxy() {
          @Override
          public void reopen() {
            // Simulate a reopen that returns without restoring the listener.
          }
        };
    proxy.open(URI.create(solr.getBaseUrl()));
    proxy.close();
    SampleCounts counts = new SampleCounts();
    Exception failure =
        expectThrows(
            Exception.class,
            () -> sampleProxyClosures("setup-exhausted", 1, false, 0, proxy, counts));
    assertTrue(SolrException.hasCause(failure, ConnectException.class));
    assertEquals(MAX_WARM_ATTEMPTS, counts.warmFailures);
    assertEquals(MAX_WARM_ATTEMPTS, counts.warmAttempts);
    assertEquals(0, counts.attempted);
    assertEquals(0, counts.completed);
  }

  private static final class SampleCounts {
    int warmAttempts;
    int warmFailures;
    int attempted;
    int completed;
    int callbacks;
    int unsentButPresent;
  }

  private static void sampleProxyClosures(String mode, int rounds, boolean cut, long delayMillis)
      throws Exception {
    SocketProxy proxy = new SocketProxy();
    proxy.open(URI.create(solr.getBaseUrl()));
    sampleProxyClosures(mode, rounds, cut, delayMillis, proxy, new SampleCounts());
  }

  private static void sampleProxyClosures(
      String mode,
      int rounds,
      boolean cut,
      long delayMillis,
      SocketProxy proxy,
      SampleCounts counts)
      throws Exception {
    String prefix =
        "delivery-sample-" + mode + "-" + Long.toUnsignedString(random().nextLong(), 16);
    TimeOut samplingDeadline = new TimeOut(3, TimeUnit.MINUTES, TimeSource.NANO_TIME);
    Map<String, Trace> traces = new ConcurrentHashMap<>();
    Map<String, Integer> outcomes = new TreeMap<>();
    try (HttpJettySolrClient reader =
            new HttpJettySolrClient.Builder(solr.getBaseUrl())
                .withRequestTimeout(30, TimeUnit.SECONDS)
                .build();
        HttpJettySolrClient client = observedClient(proxy.getUrl().toString(), traces)) {
      for (int round = 0; round < rounds; round++) {
        String id = prefix + "-" + round;
        Trace warm = warmUp(id, proxy, client, traces, counts, samplingDeadline);
        Trace target = new Trace(id, true);
        traces.put(target.id, target);
        Exception failure = null;
        try {
          UpdateRequest update = tagged(addDocument(id), target);
          if (cut) {
            target.event("cut_proxy");
            proxy.close();
          }
          long closedAt = System.nanoTime();
          long invokedAt = closedAt;
          long returnedAt;
          try {
            // The one-millisecond pause is the intentional difference in Saric's second arm.
            if (delayMillis > 0) Thread.sleep(delayMillis);
            invokedAt = System.nanoTime();
            client.request(update, DEFAULT_TEST_COLLECTION_NAME);
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw e;
          } catch (Exception e) {
            failure = e;
          } finally {
            returnedAt = System.nanoTime();
            if (cut) proxy.reopen();
          }
          counts.attempted++;
          target.event(
              "timing invoke_ns="
                  + invokedAt
                  + " close_to_invoke_ns="
                  + (invokedAt - closedAt)
                  + " return_ns="
                  + returnedAt);
          if (cut) recordReopen(proxy, target);
          boolean present = reader.getById(DEFAULT_TEST_COLLECTION_NAME, id) != null;
          target.event("direct_rtg present=" + present);
          if (present && SolrException.hasCause(failure, RequestNotSentException.class)) {
            counts.unsentButPresent++;
          }
          boolean completed = target.completed.await(10, TimeUnit.SECONDS);
          if (completed) counts.callbacks++;
          target.event(
              "callbackComplete="
                  + completed
                  + " reusedWarmConnection="
                  + target.reused(warm)
                  + " proxyBridges="
                  + bridgeCount(proxy));
          String outcome = sampleOutcome(failure, present, completed);
          outcomes.merge(outcome, 1, Integer::sum);
          target.event("sample_outcome " + outcome);
          counts.completed++;
          if (!cut) {
            assertNull("uncut update failed", failure);
            assertTrue("uncut update missing on direct RTG", present);
            assertTrue("missing completion callback in uncut control", completed);
          }
        } finally {
          if (failure != null) failure.printStackTrace(System.out);
          warm.dump();
          target.dump();
          traces.remove(warm.id);
          traces.remove(target.id);
        }
      }
      assertEquals("A request marked unsent was visible by direct RTG", 0, counts.unsentButPresent);
      assertEquals("Unexpected number of target submissions", rounds, counts.attempted);
      assertEquals("Missing target observations", rounds, counts.completed);
      assertEquals("Missing target completion callbacks", rounds, counts.callbacks);
    } finally {
      proxy.close();
      System.out.println(
          "DELIVERY_SAMPLE_SUMMARY mode="
              + mode
              + " planned="
              + rounds
              + " warmAttempts="
              + counts.warmAttempts
              + " warmFailures="
              + counts.warmFailures
              + " targetAttempts="
              + counts.attempted
              + " targetCallbacks="
              + counts.callbacks
              + " targetsNotStarted="
              + (rounds - counts.attempted)
              + " incompleteObservations="
              + (counts.attempted - counts.completed)
              + " unsentButPresent="
              + counts.unsentButPresent
              + " observed="
              + counts.completed
              + " outcomes="
              + outcomes);
    }
  }

  private static int bridgeCount(SocketProxy proxy) {
    synchronized (proxy.connections) {
      return proxy.connections.size();
    }
  }

  private static void recordReopen(SocketProxy proxy, Trace trace) throws InterruptedException {
    // SocketProxy.reopen can swallow bind failures. A reset latch is only a lifecycle signal.
    trace.event(
        "reopen_return port="
            + proxy.getListenPort()
            + " closedLatch="
            + proxy.waitUntilClosed(0)
            + " proxyBridges="
            + bridgeCount(proxy));
  }

  private static Trace warmUp(
      String id,
      SocketProxy proxy,
      HttpJettySolrClient client,
      Map<String, Trace> traces,
      SampleCounts counts,
      TimeOut deadline)
      throws Exception {
    for (int attempt = 1; ; attempt++) {
      assertFalse("Deadline before warm-up for " + id, deadline.hasTimedOut());
      Trace warm = new Trace(id + "-warm-" + attempt, true);
      traces.put(warm.id, warm);
      counts.warmAttempts++;
      boolean ready = false;
      try {
        warm.event(
            "warm_invoke port=" + proxy.getListenPort() + " proxyBridges=" + bridgeCount(proxy));
        client.request(tagged(addDocument(warm.id), warm), DEFAULT_TEST_COLLECTION_NAME);
        assertTrue("warm request did not complete", warm.completed.await(10, TimeUnit.SECONDS));
        assertEquals(
            "warm request must negotiate HTTP/2", HttpVersion.HTTP_2, warm.responseVersion.get());
        assertFalse("Deadline after warm-up for " + id, deadline.hasTimedOut());
        warm.event("warm_ready proxyBridges=" + bridgeCount(proxy));
        ready = true;
        return warm;
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw e;
      } catch (Exception e) {
        warm.event("warm_failure targetNotStarted=true error=" + e);
        e.printStackTrace(System.out);
        if (Thread.currentThread().isInterrupted()
            || !SolrException.hasCause(e, ConnectException.class)
            || deadline.hasTimedOut()) {
          throw e;
        }
        boolean finished = warm.completed.await(10, TimeUnit.SECONDS);
        warm.event("warm_failed_callbackComplete=" + finished);
        if (!finished
            || warm.commits.get() != 0
            || attempt >= MAX_WARM_ATTEMPTS
            || deadline.hasTimedOut()) throw e;
        // A new setup ID on the same client. Never resubmit a measured target.
        proxy.close();
        proxy.reopen();
        recordReopen(proxy, warm);
      } finally {
        if (!ready) {
          counts.warmFailures++;
          warm.event("warm_aborted targetNotStarted=true");
          warm.dump();
          traces.remove(warm.id);
        }
      }
    }
  }

  private static UpdateRequest addDocument(String id) {
    SolrInputDocument doc = new SolrInputDocument();
    doc.addField("id", id);
    return new UpdateRequest().add(doc);
  }

  private static String sampleOutcome(Exception failure, boolean present, boolean completed) {
    boolean onShutdown = false;
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      for (StackTraceElement frame : cause.getStackTrace()) {
        onShutdown |=
            frame.getClassName().equals("org.eclipse.jetty.http2.HTTP2Session$StreamsState")
                && frame.getMethodName().equals("onShutdown");
      }
    }
    return "result="
        + (failure == null ? "success" : failure.getClass().getSimpleName())
        + " unsent="
        + SolrException.hasCause(failure, RequestNotSentException.class)
        + " refused="
        + SolrException.hasCause(failure, ConnectException.class)
        + " closedChannel="
        + SolrException.hasCause(failure, ClosedChannelException.class)
        + " onShutdown="
        + onShutdown
        + " timeout="
        + (SolrException.hasCause(failure, TimeoutException.class)
            || SolrException.hasCause(failure, SocketTimeoutException.class))
        + " callbackComplete="
        + completed
        + " rtgPresent="
        + present;
  }

  private static HttpJettySolrClient directClient() {
    return new HttpJettySolrClient.Builder(solr.getBaseUrl()).build();
  }

  private static HttpJettySolrClient observedClient(String url, Map<String, Trace> traces) {
    return new HttpJettySolrClient.Builder(url)
        .useHttp1_1(false)
        .withConnectionTimeout(3, TimeUnit.SECONDS)
        .withIdleTimeout(30, TimeUnit.SECONDS)
        .addListenerFactory(() -> new TraceListener(traces))
        .build();
  }

  private static UpdateRequest tagged(UpdateRequest request, Trace trace) {
    request.addHeader(PROBE_HEADER, trace.id);
    return request;
  }

  private static void seedCounter(HttpJettySolrClient client, String id) throws Exception {
    SolrInputDocument doc = new SolrInputDocument("id", id);
    doc.addField("counter_i", 0);
    client.add(DEFAULT_TEST_COLLECTION_NAME, doc);
    assertEquals(0, counter(client, id));
  }

  private static SolrInputDocument increment(String id) {
    SolrInputDocument doc = new SolrInputDocument("id", id);
    doc.addField("counter_i", Map.of("inc", 1));
    return doc;
  }

  private static int counter(HttpJettySolrClient client, String id) throws Exception {
    SolrDocument doc = client.getById(DEFAULT_TEST_COLLECTION_NAME, id);
    assertNotNull(doc);
    var values = doc.getFieldValues("counter_i");
    assertNotNull(values);
    assertEquals("expected one counter value", 1, values.size());
    Object value = values.iterator().next();
    assertTrue("expected numeric counter, got " + value, value instanceof Number);
    return ((Number) value).intValue();
  }

  private static final class Trace {
    final String id;
    final boolean bufferEvents;
    final List<String> events = Collections.synchronizedList(new ArrayList<>());
    final AtomicInteger queues = new AtomicInteger();
    final AtomicInteger begins = new AtomicInteger();
    final AtomicInteger commits = new AtomicInteger();
    final AtomicInteger responseBegins = new AtomicInteger();
    final AtomicReference<HttpVersion> responseVersion = new AtomicReference<>();
    final AtomicReference<Connection> connection = new AtomicReference<>();
    final CountDownLatch completed = new CountDownLatch(1);

    Trace(String id) {
      this(id, false);
    }

    Trace(String id, boolean bufferEvents) {
      this.id = id;
      this.bufferEvents = bufferEvents;
    }

    String reused(Trace warm) {
      Connection first = warm.connection.get();
      Connection current = connection.get();
      return first == null || current == null || begins.get() != 1 || warm.begins.get() != 1
          ? "unknown"
          : Boolean.toString(first == current);
    }

    void event(String event) {
      String line = "DELIVERY_EVENT id=" + id + " ns=" + System.nanoTime() + " " + event;
      events.add(line);
      if (!bufferEvents) System.out.println(line);
    }

    void dump() {
      event(
          "summary queued="
              + queues.get()
              + " begin="
              + begins.get()
              + " commit="
              + commits.get()
              + " responseBegin="
              + responseBegins.get()
              + " responseVersion="
              + responseVersion.get());
      if (bufferEvents) {
        synchronized (events) {
          events.forEach(System.out::println);
        }
      }
    }
  }

  private static final class TraceListener extends HttpListenerFactory.RequestResponseListener {
    private final Map<String, Trace> traces;
    private volatile Trace trace;

    TraceListener(Map<String, Trace> traces) {
      this.traces = traces;
    }

    @Override
    public void onQueued(Request request) {
      trace = traces.get(request.getHeaders().get(PROBE_HEADER));
      if (trace == null) return;
      trace.event("listener_installed");
      request.onRequestQueued(
          r -> {
            trace.queues.incrementAndGet();
            trace.event("queued");
          });
      request.onRequestCommit(
          r -> {
            trace.commits.incrementAndGet();
            trace.event("commit requestVersion=" + r.getVersion());
          });
      request.onRequestSuccess(r -> trace.event("request_success"));
      request.onRequestFailure((r, failure) -> trace.event("request_failure=" + failure));
      request.onResponseBegin(
          response -> {
            trace.responseBegins.incrementAndGet();
            trace.responseVersion.set(response.getVersion());
            trace.event(
                "response_begin version="
                    + response.getVersion()
                    + " status="
                    + response.getStatus());
          });
    }

    @Override
    public void onBegin(Request request) {
      if (trace != null) {
        trace.begins.incrementAndGet();
        trace.connection.set(request.getConnection());
        trace.event("begin requestVersion=" + request.getVersion());
      }
    }

    @Override
    public void onComplete(Result result) {
      if (trace != null) {
        trace.event(
            "complete requestFailure="
                + result.getRequestFailure()
                + " responseFailure="
                + result.getResponseFailure());
        trace.completed.countDown();
      }
    }
  }

  /** TCP gate that forwards requests but holds all response bytes, including on new connections. */
  private static final class ResponseGateProxy implements Closeable {
    private final URI target;
    private final ServerSocket server;
    private final ExecutorService workers =
        ExecutorUtil.newMDCAwareCachedThreadPool("delivery-proxy");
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
        for (Socket socket : sockets) closeQuietly(socket);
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
