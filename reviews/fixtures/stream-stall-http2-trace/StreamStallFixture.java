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
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import org.apache.solr.client.solrj.jetty.ConcurrentUpdateJettySolrClient;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.client.solrj.request.XMLRequestWriter;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.eclipse.jetty.http2.server.HTTP2CServerConnectionFactory;
import org.eclipse.jetty.io.Content;
import org.eclipse.jetty.server.Handler;
import org.eclipse.jetty.server.HttpConfiguration;
import org.eclipse.jetty.server.Request;
import org.eclipse.jetty.server.Response;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.util.Callback;

/** Isolated diagnostic: synthetic updates, an ephemeral loopback HTTP receiver, no Solr server. */
public class StreamStallFixture {
  private static final long STALL_MS = 1000;
  private static final int QUEUE_SIZE = 4;
  private static final long PRODUCER_LIMIT_MS = 14000;
  private static final int MAX_UPDATES = 2048;
  private static final String AUTH_CANARY = "Basic FIXTURE_ONLY_AUTH_SENTINEL_7349";
  private static final String BODY_CANARY = "FIXTURE_ONLY_BODY_SENTINEL_7349";
  private static final String PAYLOAD = BODY_CANARY + "x".repeat(32768);

  private record Sample(long nanos, long bytes, int documents) {}

  private static final class Receiver {
    final boolean blocked;
    final AtomicInteger streams = new AtomicInteger();
    final AtomicInteger completedStreams = new AtomicInteger();
    final AtomicLong bytes = new AtomicLong();
    final AtomicInteger documents = new AtomicInteger();
    final AtomicBoolean sawCanaryHeader = new AtomicBoolean();
    final AtomicBoolean sawCanaryBody = new AtomicBoolean();
    volatile String protocol = "unknown";
    final CountDownLatch opened = new CountDownLatch(1);
    final CountDownLatch release = new CountDownLatch(1);
    final List<Sample> samples = new ArrayList<>();

    Receiver(boolean blocked) { this.blocked = blocked; }

    boolean handle(Request request, Response response, Callback callback) {
      protocol = request.getConnectionMetaData().getProtocol();
      sawCanaryHeader.set(AUTH_CANARY.equals(request.getHeaders().get("Authorization")));
      int stream = streams.incrementAndGet();
      opened.countDown();
      try {
        if (blocked) {
          release.await(20, TimeUnit.SECONDS);
          callback.failed(new IOException("fixture blocked receiver closed"));
          return true;
        }
        String remainder = "";
        try (InputStream input = Content.Source.asInputStream(request)) {
          byte[] buffer = new byte[8192];
          int n;
          while ((n = input.read(buffer)) != -1) {
            long total = bytes.addAndGet(n);
            String chunk = remainder + new String(buffer, 0, n, StandardCharsets.UTF_8);
            if (chunk.contains(BODY_CANARY)) sawCanaryBody.set(true);
            int from = 0, index;
            while ((index = chunk.indexOf("</doc>", from)) >= 0) {
              documents.incrementAndGet();
              from = index + 6;
            }
            remainder = chunk.substring(Math.max(from, chunk.length() - (BODY_CANARY.length() - 1)));
            synchronized (samples) {
              if (stream == 1) samples.add(new Sample(System.nanoTime(), total, documents.get()));
            }
            Thread.sleep(10);
          }
        }
        completedStreams.incrementAndGet();
        response.write(true, ByteBuffer.wrap("{}".getBytes(StandardCharsets.UTF_8)), callback);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        callback.failed(e);
      } catch (IOException e) {
        callback.failed(e);
      }
      return true;
    }
  }

  private static final class ObservedClient extends ConcurrentUpdateJettySolrClient {
    final AtomicInteger completed = new AtomicInteger();
    final AtomicInteger asyncErrors = new AtomicInteger();
    ObservedClient(Builder builder) { super(builder); }
    int queueDepth() { return queue.size(); }
    @Override public void onSuccess(Object metadata, InputStream body) { completed.incrementAndGet(); }
    @Override public void handleError(Throwable error) {
      if (asyncErrors.incrementAndGet() == 1) error.printStackTrace(System.err);
    }
  }

  public static void main(String[] args) throws Exception {
    if (args.length != 1 || !(args[0].equals("progress") || args[0].equals("blocked"))) {
      throw new IllegalArgumentException("expected progress or blocked");
    }
    System.setProperty("solr.cloud.client.stallTime", Long.toString(STALL_MS));
    Receiver receiver = new Receiver(args[0].equals("blocked"));
    Server server = new Server();
    ServerConnector connector = new ServerConnector(server, new HTTP2CServerConnectionFactory(new HttpConfiguration()));
    connector.setHost("127.0.0.1");
    connector.setPort(0);
    server.addConnector(connector);
    server.setHandler(new Handler.Abstract() {
      @Override public boolean handle(Request request, Response response, Callback callback) {
        return receiver.handle(request, response, callback);
      }
    });
    server.start();
    int accepted = 0, rejected = 0, queueAtError = -1;
    long errorNanos = 0;
    String errorType = "none";
    boolean stallMessage = false;
    long detectorElapsedMs = -1;
    int completedAtError = -1;
    ObservedClient updateClient = null;
    try (HttpJettySolrClient http = new HttpJettySolrClient.Builder()
        .useHttp1_1(false)
        .withRequestWriter(new XMLRequestWriter())
        .withIdleTimeout(20, TimeUnit.SECONDS).build()) {
      String base = "http://127.0.0.1:" + connector.getLocalPort() + "/solr";
      var builder = new ConcurrentUpdateJettySolrClient.Builder(base, http);
      builder.withQueueSize(QUEUE_SIZE);
      builder.withThreadCount(1);
      builder.setPollQueueTime(20, TimeUnit.MILLISECONDS);
      updateClient = new ObservedClient(builder);
      ModifiableSolrParams params = new ModifiableSolrParams();
      long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(PRODUCER_LIMIT_MS);
      for (int i = 0; i < MAX_UPDATES && System.nanoTime() < deadline; i++) {
        if (updateClient.asyncErrors.get() != 0) break;
        SolrInputDocument doc = new SolrInputDocument();
        doc.setField("id", "synthetic-" + i);
        doc.setField("payload_s", PAYLOAD);
        UpdateRequest request = new UpdateRequest();
        request.addHeader("Authorization", AUTH_CANARY);
        request.setParams(params);
        request.add(doc);
        try {
          updateClient.request(request, "fixture");
          accepted++;
        } catch (Exception e) {
          rejected++;
          errorNanos = System.nanoTime();
          errorType = e.getClass().getName();
          stallMessage = e instanceof IOException && e.getMessage() != null
              && e.getMessage().contains("Request processing has stalled");
          if (stallMessage) {
            var match = Pattern.compile("stalled for ([0-9]+)ms").matcher(e.getMessage());
            if (match.find()) detectorElapsedMs = Long.parseLong(match.group(1));
          }
          queueAtError = updateClient.queueDepth();
          completedAtError = updateClient.completed.get();
          break;
        }
      }
      boolean opened = receiver.opened.await(2, TimeUnit.SECONDS);
      long end = errorNanos == 0 ? System.nanoTime() : errorNanos;
      List<Sample> copy;
      synchronized (receiver.samples) { copy = List.copyOf(receiver.samples); }
      long cutoff = end - TimeUnit.MILLISECONDS.toNanos(STALL_MS);
      List<Sample> window = copy.stream().filter(s -> s.nanos() >= cutoff && s.nanos() <= end).toList();
      long span = window.size() < 2 ? 0 : TimeUnit.NANOSECONDS.toMillis(window.getLast().nanos() - window.getFirst().nanos());
      long recentMs = window.isEmpty() ? -1 : TimeUnit.NANOSECONDS.toMillis(end - window.getLast().nanos());
      long delta = window.size() < 2 ? 0 : window.getLast().bytes() - window.getFirst().bytes();
      int docsDelta = window.size() < 2 ? 0 : window.getLast().documents() - window.getFirst().documents();
      boolean stall = stallMessage && detectorElapsedMs > STALL_MS && updateClient.asyncErrors.get() == 0
          && receiver.protocol.startsWith("HTTP/2") && receiver.sawCanaryHeader.get()
          && (receiver.blocked || receiver.sawCanaryBody.get());
      boolean sameStream = receiver.streams.get() == 1 && receiver.completedStreams.get() == 0 && completedAtError == 0;
      boolean progressDuringWindow = window.size() >= 2 && span >= STALL_MS / 2 && recentMs <= STALL_MS / 3 && delta > 0 && docsDelta > 0;
      String verdict;
      if (receiver.blocked) {
        verdict = opened && stall && queueAtError > 0 && sameStream && receiver.bytes.get() == 0
            ? "blocked_receiver_stall_observed" : "inconclusive";
      } else if (stall && queueAtError > 0 && sameStream && progressDuringWindow) {
        verdict = "stall_with_same_stream_progress_observed";
      } else {
        verdict = "inconclusive";
      }
      System.out.printf(Locale.ROOT,
          "{\"mode\":\"%s\",\"protocol\":\"%s\",\"verdict\":\"%s\",\"opened\":%s,\"streams\":%d,\"receiver_completed\":%d,\"client_completed_at_error\":%d,\"accepted\":%d,\"rejected\":%d,\"async_errors\":%d,\"error_type\":\"%s\",\"stall_threshold_ms\":%d,\"detector_elapsed_ms\":%d,\"queue_at_error\":%d,\"receiver_bytes\":%d,\"receiver_documents\":%d,\"window_samples\":%d,\"window_span_ms\":%d,\"last_read_age_ms\":%d,\"window_bytes\":%d,\"window_documents\":%d}%n",
          args[0], receiver.protocol, verdict, opened, receiver.streams.get(), receiver.completedStreams.get(), completedAtError,
          accepted, rejected, updateClient.asyncErrors.get(), errorType, STALL_MS, detectorElapsedMs, queueAtError, receiver.bytes.get(), receiver.documents.get(),
          window.size(), span, recentMs, delta, docsDelta);
      System.out.printf("{\"saw_canary_header\":%s,\"saw_canary_body\":%s}%n",
          receiver.sawCanaryHeader.get(), receiver.sawCanaryBody.get());
      if (verdict.equals("inconclusive")) throw new IllegalStateException("fixture inconclusive");
    } finally {
      receiver.release.countDown();
      server.stop();
      if (updateClient != null) updateClient.shutdownNow();
    }
  }
}
