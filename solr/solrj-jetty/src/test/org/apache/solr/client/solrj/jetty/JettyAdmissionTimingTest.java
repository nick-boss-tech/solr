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
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;

/** One serial warm/target pair at a time. No LB or Cloud retry can mask the first failure. */
@TimeoutSuite(millis = 12 * 60 * 1000)
public class JettyAdmissionTimingTest extends SolrTestCase {
  private static final String COLLECTION = "admission";
  private static final int WAIT_SECONDS = 10;
  private static final String MODE = EnvUtils.getProperty("admission.mode", "baseline");
  private static final boolean BASE = MODE.equals("baseline");
  private static final boolean FORCED = MODE.equals("forced");
  private static final boolean DETAIL = FORCED || MODE.equals("detail");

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
    long begin;
    long commit;
    Runnable atCommit;

    @Override
    public void onQueued(Request request) {
      request.onRequestCommit(
          r -> {
            if (DETAIL) commit = System.nanoTime();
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
      if (DETAIL) begin = System.nanoTime();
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
  public void testAdmission() throws Exception {
    System.out.println(
        "ADMISSION_VM mode=" + MODE + " runtime=" + Runtime.version() + " cpus="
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
      for (String kind :
          FORCED
              ? List.of("uncut", "eofFirst", "gap", "commitCut")
              : List.of("uncut", "immediate", "delayed")) {
        int rounds = FORCED ? 5 : kind.equals("immediate") ? 200 : kind.equals("uncut") ? 20 : 50;
        for (int round = 0; round < rounds; round++) {
          String id = MODE + "-" + kind + "-" + round;
          Trace warm = warm(client, proxy, active, id);
          trial(id, kind, warm, proxy, client, reader, active);
        }
      }
      assertNull(EnvUtils.getProperty("admission.agent.error"));
      System.out.println("ADMISSION_COMPLETE mode=" + MODE);
    } finally {
      proxy.close();
    }
  }

  private static Trace warm(
      HttpJettySolrClient client, SocketProxy proxy, AtomicReference<Trace> active, String id)
      throws Exception {
    for (int i = 1; ; i++) {
      Trace warm = new Trace();
      active.set(warm);
      try {
        client.request(add(id + "-warm-" + i), COLLECTION);
      } catch (Exception e) {
        if (Thread.currentThread().isInterrupted()) throw e;
        warm.await();
        System.out.println("ADMISSION_WARM_FAILURE id=" + id + " try=" + i + " error=" + e);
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
    assertNull(EnvUtils.getProperty("admission.agent.error"));
    int warmId = -1;
    if (!BASE) {
      warmId = HTTP2Session.class.getField("probeId").getInt(session);
      assertTrue("missing warm reservation", warmId > 0);
      HTTP2Session.class.getField("probeId").setInt(session, -1);
      if (DETAIL) {
        for (String n : List.of("Read", "Check", "Exit", "Write", "Written")) {
          HTTP2Session.class.getField("probe" + n).setLong(session, 0);
        }
      }
    }
    Trace target = new Trace();
    active.set(target);
    UpdateRequest update = add(id);
    CountDownLatch arrived = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    CountDownLatch settled = new CountDownLatch(1);
    AtomicReference<String> problem = new AtomicReference<>();
    boolean gap = kind.equals("gap");
    boolean eof = kind.equals("eofFirst");
    boolean commitCut = kind.equals("commitCut");
    boolean uncut = kind.equals("uncut");
    boolean delay = kind.equals("delayed");
    if (gap) {
      Runnable hold =
          () -> {
            arrived.countDown();
            try {
              if (!release.await(WAIT_SECONDS, TimeUnit.SECONDS)) problem.set("barrier timeout");
            } catch (InterruptedException e) {
              Thread.currentThread().interrupt();
              problem.set("reader interrupted");
            } finally {
              settled.countDown();
            }
          };
      HTTP2Session.class.getField("probeBefore").set(session, hold);
      target.atCommit = release::countDown;
    }
    if (eof) {
      HTTP2Session.class.getField("probeAfter").set(session, (Runnable) arrived::countDown);
    }
    if (commitCut) {
      proxy.pause();
      List<SocketProxy.Bridge> paused;
      synchronized (proxy.connections) {
        paused = List.copyOf(proxy.connections);
      }
      target.atCommit =
          () -> {
            proxy.close();
            paused.forEach(SocketProxy.Bridge::goOn);
            arrived.countDown();
          };
    }

    Exception failure = null;
    long invoked = 0;
    try {
      if (!uncut && !commitCut) proxy.close();
      if (gap || eof) {
        assertTrue("shutdown hook absent", arrived.await(WAIT_SECONDS, TimeUnit.SECONDS));
        assertTrue(session.getEndPoint().isInputShutdown());
        assertEquals(eof, session.isClosed());
      }
      if (delay) TimeUnit.MILLISECONDS.sleep(1); // Explicit comparison arm only.
      if (DETAIL) invoked = System.nanoTime();
      try {
        client.request(update, COLLECTION);
      } catch (Exception e) {
        if (Thread.currentThread().isInterrupted()) throw e;
        failure = e;
      }
    } finally {
      release.countDown();
      if (commitCut && arrived.getCount() != 0) proxy.goOn();
    }
    target.await();
    if (gap) assertTrue(settled.await(WAIT_SECONDS, TimeUnit.SECONDS));
    assertNull(problem.get());
    boolean reused = target.begins == 1 && target.connection == warm.connection;
    int stream = BASE ? -1 : HTTP2Session.class.getField("probeId").getInt(session);
    boolean input =
        !BASE && stream >= 0 && HTTP2Session.class.getField("probeInput").getBoolean(session);
    boolean admitted = !BASE && reused && stream == warmId + 2;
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
    StringBuilder times = new StringBuilder();
    if (DETAIL) {
      times.append(" invoke=").append(invoked).append(" begin=").append(target.begin);
      times.append(" commit=").append(target.commit);
      for (String n : List.of("Read", "Check", "Exit", "Write", "Written")) {
        times
            .append(" ")
            .append(n)
            .append("=")
            .append(HTTP2Session.class.getField("probe" + n).getLong(session));
      }
    }
    boolean present = reader.getById(COLLECTION, id) != null;
    System.out.println(
        "ADMISSION id=" + id + " kind=" + kind + " warm=" + warmId + " stream=" + stream
            + " begins=" + target.begins + " reused=" + reused + " admitted=" + admitted
            + " input=" + input + " commits=" + target.commits + " responses=" + target.responses
            + " marker=" + marker + " closed=" + closed + " shutdown=" + shutdown
            + " refused=" + refused + " present=" + present + " success=" + (failure == null)
            + times);
    if (failure != null && !refused && !marker) failure.printStackTrace(System.out);
    if (!BASE && reused && target.commits > 0) {
      assertTrue("committed on warm connection without unique next stream ID", admitted);
    }
    if (uncut) {
      assertNull(failure);
      assertTrue(present);
      assertTrue(reused);
      assertEquals(1, target.commits);
      assertFalse(input);
      if (!BASE) assertTrue(admitted);
      if (DETAIL) assertTrue(HTTP2Session.class.getField("probeWrite").getLong(session) != 0);
    } else {
      assertNotNull("cut missed", failure);
      assertFalse("cut reached the node", present);
      if (commitCut) {
        assertEquals(0L, arrived.getCount());
        assertTrue(admitted);
        assertEquals(1, target.commits);
        assertFalse(input);
      }
      if (gap) {
        assertTrue("forced positive control missed", input && admitted);
      }
      if (eof) {
        assertFalse(admitted);
        assertEquals(0, target.commits);
      }
      proxy.reopen();
    }
  }
}
