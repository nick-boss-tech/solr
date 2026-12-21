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

import com.carrotsearch.randomizedtesting.annotations.TimeoutSuite;
import java.net.ConnectException;
import java.net.URI;
import java.nio.channels.ClosedChannelException;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.solr.SolrTestCase;
import org.apache.solr.client.solrj.RequestNotSentException;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.util.EnvUtils;
import org.apache.solr.util.ExternalPaths;
import org.apache.solr.util.SocketProxy;
import org.apache.solr.util.SolrJettyTestRule;
import org.eclipse.jetty.client.Connection;
import org.eclipse.jetty.client.Request;
import org.eclipse.jetty.client.Result;
import org.eclipse.jetty.http.HttpVersion;
import org.eclipse.jetty.http2.HTTP2Session;
import org.eclipse.jetty.http2.client.transport.internal.HttpConnectionOverHTTP2;
import org.eclipse.jetty.io.EndPoint;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;

/** One serial warm/target pair at a time. No LB or Cloud retry can mask the first failure. */
@TimeoutSuite(millis = 12 * 60 * 1000)
public class JettyHeadersTimingTest extends SolrTestCase {
  private static final String COLLECTION = "admission";
  private static final int WAIT_SECONDS = 10;
  private static final String MODE = EnvUtils.getProperty("headers.mode", "control");
  private static final boolean BASE = MODE.equals("baseline");
  private static final boolean CONTROL = MODE.equals("control");
  private static final boolean SHAM = MODE.equals("sham");

  @ClassRule public static final SolrJettyTestRule solr = new SolrJettyTestRule();

  @BeforeClass
  public static void setupNode() throws Exception {
    EnvUtils.setProperty(
        ALLOW_PATHS_SYSPROP, ExternalPaths.SERVER_HOME.toAbsolutePath().toString());
    solr.startSolr(createTempDir());
    solr.newCollection(COLLECTION).withConfigSet(ExternalPaths.DEFAULT_CONFIGSET).create();
  }

  private static final class Trace extends HttpListenerFactory.RequestResponseListener {
    final CountDownLatch done = new CountDownLatch(1);
    Connection connection;
    HttpVersion version;
    int begins;
    int commits;
    int responses;
    final Connection expected;
    final EndPoint endpoint;
    int headers;
    int headersAtCommit;
    Connection atHeaders;
    Boolean input;
    boolean readStarted;
    Runnable atCommit;

    Trace(Connection expected, EndPoint endpoint) {
      this.expected = expected;
      this.endpoint = endpoint;
    }

    @Override
    public void onQueued(Request request) {
      // Install only on measured targets. No extra callback in the baseline.
      if (expected != null && !BASE) {
        request.onRequestHeaders(
            r -> {
              Connection selected = r.getConnection();
              if (selected == expected) {
                readStarted = true;
                input = !SHAM && endpoint.isInputShutdown();
              }
              atHeaders = selected;
              headers++;
            });
      }
      request.onRequestCommit(
          r -> {
            headersAtCommit = headers;
            commits++;
            if (atCommit != null) atCommit.run();
          });
      request.onResponseBegin(
          r -> {
            responses++;
            version = r.getVersion();
          });
    }

    @Override
    public void onBegin(Request request) {
      connection = request.getConnection();
      begins++;
    }

    @Override
    public void onComplete(Result result) {
      done.countDown();
    }

    void await() throws InterruptedException {
      assertTrue("missing Jetty completion", done.await(WAIT_SECONDS, TimeUnit.SECONDS));
    }
  }

  private static UpdateRequest add(String id) {
    SolrInputDocument doc = new SolrInputDocument();
    doc.addField("id", id);
    return new UpdateRequest().add(doc);
  }

  @Test
  public void testHeadersTiming() throws Exception {
    System.out.println(
        "HEADERS_VM mode=" + MODE + " runtime=" + Runtime.version() + " cpus="
            + Runtime.getRuntime().availableProcessors());
    SocketProxy proxy = new SocketProxy(false);
    proxy.open(URI.create(solr.getBaseUrl()));
    AtomicReference<Trace> active = new AtomicReference<>();
    try (HttpJettySolrClient reader = new HttpJettySolrClient.Builder(solr.getBaseUrl()).build();
        HttpJettySolrClient client =
            new HttpJettySolrClient.Builder(proxy.getUrl().toString())
                .useHttp1_1(false)
                .withConnectionTimeout(3, TimeUnit.SECONDS)
                .withRequestTimeout(20, TimeUnit.SECONDS)
                .addListenerFactory(active::get)
                .build()) {
      assertTrue("unknown mode", CONTROL || BASE || SHAM || MODE.equals("sample"));
      for (String kind :
          CONTROL ? List.of("uncut", "commitCut") : List.of("uncut", "immediate", "delayed")) {
        int rounds =
            switch (kind) {
              case "immediate" -> 200;
              case "delayed" -> 50;
              default -> CONTROL ? 5 : 20;
            };
        for (int round = 0; round < rounds; round++) {
          String id = MODE + "-" + kind + "-" + round;
          Trace warm = warm(client, proxy, active, id);
          trial(id, kind, warm, proxy, client, reader, active);
        }
      }
      System.out.println("HEADERS_COMPLETE mode=" + MODE);
    } finally {
      proxy.close();
    }
  }

  private static Trace warm(
      HttpJettySolrClient client, SocketProxy proxy, AtomicReference<Trace> active, String id)
      throws Exception {
    for (int i = 1; ; i++) {
      Trace warm = new Trace(null, null);
      active.set(warm);
      try {
        client.request(add(id + "-warm-" + i), COLLECTION);
      } catch (Exception e) {
        if (Thread.currentThread().isInterrupted()) throw e;
        warm.await();
        System.out.println("HEADERS_WARM_FAILURE id=" + id + " try=" + i + " error=" + e);
        if (i >= 3 || warm.commits != 0 || !SolrException.hasCause(e, ConnectException.class)) {
          throw e;
        }
        proxy.close();
        proxy.reopen();
        continue;
      }
      warm.await();
      assertEquals(HttpVersion.HTTP_2, warm.version);
      assertEquals(1, warm.begins);
      assertEquals(1, warm.commits);
      return warm;
    }
  }

  private static void trial(
      String id,
      String kind,
      Trace warm,
      SocketProxy proxy,
      HttpJettySolrClient client,
      HttpJettySolrClient reader,
      AtomicReference<Trace> active)
      throws Exception {
    HTTP2Session session = (HTTP2Session) ((HttpConnectionOverHTTP2) warm.connection).getSession();
    // Diagnostic only. The generic client Connection does not expose the input flag.
    EndPoint endpoint = session.getEndPoint();
    Trace target = new Trace(warm.connection, endpoint);
    active.set(target);
    UpdateRequest update = add(id);
    boolean uncut = kind.equals("uncut");
    boolean commitCut = kind.equals("commitCut");
    CountDownLatch cut = new CountDownLatch(1);
    List<SocketProxy.Bridge> paused;
    if (commitCut) {
      proxy.pause();
      synchronized (proxy.connections) {
        paused = List.copyOf(proxy.connections);
      }
      assertFalse("no warmed bridge", paused.isEmpty());
      target.atCommit =
          () -> {
            proxy.close();
            paused.forEach(SocketProxy.Bridge::goOn);
            cut.countDown();
          };
    } else {
      paused = List.of();
    }

    Exception failure = null;
    boolean delayed = kind.equals("delayed");
    try {
      if (!uncut && !commitCut) proxy.close();
      if (delayed) TimeUnit.MILLISECONDS.sleep(1);
      try {
        client.request(update, COLLECTION);
      } catch (Exception e) {
        if (Thread.currentThread().isInterrupted()) throw e;
        failure = e;
      }
      target.await();
    } finally {
      if (commitCut && cut.getCount() != 0) {
        proxy.close();
        paused.forEach(SocketProxy.Bridge::goOn);
      }
    }

    boolean reused = target.begins == 1 && target.connection == warm.connection;
    boolean sameHeaders = target.headers == 1 && target.atHeaders == warm.connection;
    boolean eligible = reused && sameHeaders;
    if (target.readStarted) assertNotNull("headers observer failed", target.input);
    // A missing or misattributed observation is never reported as a clear flag.
    String input =
        !eligible ? "absent" : SHAM ? "sham" : Boolean.TRUE.equals(target.input) ? "shut" : "open";
    boolean marker = SolrException.hasCause(failure, RequestNotSentException.class);
    boolean closed = SolrException.hasCause(failure, ClosedChannelException.class);
    boolean refused = SolrException.hasCause(failure, ConnectException.class);
    boolean shutdown = false;
    for (Throwable t = failure; t != null; t = t.getCause()) {
      for (StackTraceElement frame : t.getStackTrace()) {
        if (frame.getClassName().equals("org.eclipse.jetty.http2.HTTP2Session$StreamsState")
            && frame.getMethodName().equals("onShutdown")) shutdown = true;
      }
    }
    StringBuilder causes = new StringBuilder();
    for (Throwable t = failure; t != null; t = t.getCause()) {
      if (!causes.isEmpty()) causes.append(',');
      causes.append(t.getClass().getName());
    }
    boolean present = reader.getById(COLLECTION, id) != null;
    System.out.println(
        "HEADERS id=" + id + " kind=" + kind + " begins=" + target.begins
            + " reused=" + reused + " headers=" + target.headers + " sameHeaders=" + sameHeaders
            + " input=" + input + " commits=" + target.commits
            + " headersAtCommit=" + target.headersAtCommit + " responses=" + target.responses
            + " marker=" + marker + " closed=" + closed + " shutdown=" + shutdown
            + " refused=" + refused + " present=" + present + " success=" + (failure == null)
            + " causes=" + (causes.isEmpty() ? "none" : causes)
            + " cutAtCommit=" + (cut.getCount() == 0));
    if (failure != null && (!marker || Boolean.TRUE.equals(target.input))) {
      failure.printStackTrace(System.out);
    }
    if (eligible) {
      assertNotNull("missing endpoint observation", target.input);
      if (SHAM) assertFalse(target.input);
    }
    if (!BASE && reused && target.commits > 0) {
      assertTrue("missing matching headers callback", sameHeaders);
      assertEquals(1, target.headersAtCommit);
    }
    if (uncut || commitCut) {
      assertTrue(reused);
      assertEquals(1, target.commits);
      if (!BASE) assertEquals(Boolean.FALSE, target.input);
    }
    if (uncut) {
      assertNull(failure);
      assertTrue(present);
      assertEquals(HttpVersion.HTTP_2, target.version);
    } else {
      assertNotNull("cut missed", failure);
      assertFalse("cut reached the node", present);
      if (commitCut) {
        assertEquals("commit hook failed", 0L, cut.getCount());
        // Check that this endpoint eventually shows shutdown, outside the observation window.
        for (int i = 0; i < 100 && !endpoint.isInputShutdown(); i++) {
          TimeUnit.MILLISECONDS.sleep(10);
        }
        assertTrue("shutdown never observed after cut", endpoint.isInputShutdown());
        System.out.println("HEADERS_AFTER_CUT id=" + id + " input=shut");
      }
      proxy.reopen();
    }
  }
}
