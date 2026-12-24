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

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.JavaBinCodec;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.ee10.servlet.ServletContextRequest;
import org.eclipse.jetty.ee10.servlet.ServletHolder;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;

/** A single-purpose HTTP/1 proxy which buffers a complete CREATE response before dropping it. */
final class CreateReplyProxy implements AutoCloseable {
  enum Fault {
    DELIVER,
    DROP_SUCCESS,
    DROP_BEFORE_FORWARD
  }

  private final Server server;
  private final ServerConnector connector;
  private final ExecutorService executor =
      ExecutorUtil.newMDCAwareSingleThreadExecutor(
          new SolrNamedThreadFactory("create-reply-proxy"));
  private final HttpClient upstream =
      HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(5))
          .version(HttpClient.Version.HTTP_1_1)
          .build();
  private final URI target;
  private final String id;
  private final String collection;
  private final Fault fault;
  final AtomicInteger attempts = new AtomicInteger();
  final AtomicInteger forwarded = new AtomicInteger();
  final AtomicInteger droppedSuccess = new AtomicInteger();
  final AtomicReference<Throwable> failure = new AtomicReference<>();
  private boolean stopped;

  CreateReplyProxy(URI target, String id, String collection, Fault fault) throws Exception {
    this.target = target;
    this.id = id;
    this.collection = collection;
    this.fault = fault;
    server = new Server();
    server.setStopTimeout(TimeUnit.SECONDS.toMillis(20));
    connector = new ServerConnector(server);
    connector.setHost("127.0.0.1");
    connector.setPort(0);
    server.addConnector(connector);
    var context = new ServletContextHandler("/", ServletContextHandler.NO_SESSIONS);
    context.addServlet(
        new ServletHolder(
            new HttpServlet() {
              @Override
              protected void service(HttpServletRequest request, HttpServletResponse response) {
                try {
                  executor.submit(() -> handle(request, response)).get();
                } catch (InterruptedException e) {
                  Thread.currentThread().interrupt();
                  failure.compareAndSet(null, e);
                  closeConnection(request);
                } catch (ExecutionException | RuntimeException e) {
                  failure.compareAndSet(null, e);
                  closeConnection(request);
                }
              }
            }),
        "/*");
    server.setHandler(context);
    try {
      server.start();
    } catch (Exception e) {
      executor.shutdownNow();
      upstream.shutdownNow();
      try {
        server.stop();
      } catch (Exception stop) {
        e.addSuppressed(stop);
      }
      throw e;
    }
  }

  String baseUrl() {
    return "http://127.0.0.1:" + connector.getLocalPort() + target.getPath();
  }

  private static void closeConnection(HttpServletRequest request) {
    ServletContextRequest.getServletContextRequest(request)
        .getConnectionMetaData()
        .getConnection()
        .getEndPoint()
        .close();
  }

  private void handle(HttpServletRequest exchange, HttpServletResponse downstream) {
    attempts.incrementAndGet();
    try {
      if (!exchange.getRequestURI().equals(target.getPath() + "/admin/collections")) {
        throw new AssertionError("unexpected proxy path: " + exchange.getRequestURI());
      }
      byte[] body = exchange.getInputStream().readAllBytes();
      if (fault == Fault.DROP_BEFORE_FORWARD) {
        closeConnection(exchange);
        return;
      }
      String query = exchange.getQueryString();
      URI destination =
          URI.create(target + "/admin/collections" + (query == null ? "" : "?" + query));
      HttpRequest.Builder request =
          HttpRequest.newBuilder(destination).timeout(Duration.ofSeconds(15));
      request.header("X-Test-Create-Collection", collection);
      String contentType = exchange.getHeader("Content-Type");
      if (contentType != null) request.header("Content-Type", contentType);
      String accept = exchange.getHeader("Accept");
      if (accept != null) request.header("Accept", accept);
      request.method(exchange.getMethod(), HttpRequest.BodyPublishers.ofByteArray(body));
      forwarded.incrementAndGet();
      HttpResponse<byte[]> response =
          upstream.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
      if (fault == Fault.DROP_SUCCESS) {
        if (response.statusCode() != 200)
          throw new AssertionError("upstream HTTP " + response.statusCode());
        try (JavaBinCodec codec = new JavaBinCodec()) {
          Object decoded = codec.unmarshal(new ByteArrayInputStream(response.body()));
          if (!(decoded instanceof NamedList<?> values))
            throw new AssertionError("not a NamedList: " + decoded);
          if (!id.equals(values.get("requestid")) || values.get("error") != null) {
            throw new AssertionError("not the matching successful acceptance: " + values);
          }
          Object header = values.get("responseHeader");
          if (!(header instanceof NamedList<?> h) || !Integer.valueOf(0).equals(h.get("status"))) {
            throw new AssertionError("not a successful response header: " + header);
          }
        }
        droppedSuccess.incrementAndGet();
        closeConnection(exchange);
        return;
      }
      response
          .headers()
          .firstValue("content-type")
          .ifPresent(v -> downstream.setHeader("Content-Type", v));
      downstream.setStatus(response.statusCode());
      downstream.setContentLength(response.body().length);
      downstream.getOutputStream().write(response.body());
    } catch (Throwable t) {
      if (t instanceof InterruptedException) Thread.currentThread().interrupt();
      failure.compareAndSet(null, t);
      closeConnection(exchange);
    }
  }

  @Override
  public void close() {
    Throwable primary = null;
    try {
      finish();
    } catch (RuntimeException | Error e) {
      primary = e;
      throw e;
    } finally {
      try {
        closeUpstream();
      } catch (RuntimeException | Error e) {
        if (primary == null) throw e;
        primary.addSuppressed(e);
      }
    }
  }

  private void closeUpstream() {
    upstream.shutdownNow();
    boolean interrupted = Thread.interrupted();
    try {
      if (!upstream.awaitTermination(Duration.ofSeconds(5))) {
        throw new AssertionError("proxy HTTP client did not terminate");
      }
    } catch (InterruptedException e) {
      interrupted = true;
      throw new AssertionError("interrupted while closing proxy HTTP client", e);
    } finally {
      if (interrupted) Thread.currentThread().interrupt();
    }
  }

  /** Stop accepting, wait for handlers, then inspect counts only after the sender has closed. */
  void finish() {
    if (stopped) return;
    stopped = true;
    try {
      server.stop();
    } catch (Exception e) {
      executor.shutdownNow();
      if (e instanceof InterruptedException) Thread.currentThread().interrupt();
      throw new AssertionError("proxy server did not stop", e);
    } catch (Error e) {
      executor.shutdownNow();
      throw e;
    }
    executor.shutdown();
    awaitDrain(executor);
    if (failure.get() != null) throw new AssertionError("proxy failed", failure.get());
  }

  static void awaitDrain(ExecutorService executor) {
    try {
      if (!executor.awaitTermination(20, TimeUnit.SECONDS)) {
        executor.shutdownNow();
        throw new AssertionError("proxy did not drain");
      }
    } catch (InterruptedException e) {
      executor.shutdownNow();
      Thread.currentThread().interrupt();
      throw new AssertionError("interrupted while draining proxy", e);
    }
  }
}
