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
package org.apache.solr.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.junit.Test;

/** Regression tests for bounded export queue failures. */
public class ExportQueueProbeTest extends ExportToolTest {
  private static final Pattern ID = Pattern.compile("\\\"id\\\":\\\"([0-9]+)\\\"");

  private enum Mode {
    HEALTHY,
    SLOW,
    PRODUCER_ERROR,
    DOCUMENT_TIMEOUT,
    END_TIMEOUT
  }

  protected int runProbe(String[] args, QueueProbeTool tool) throws Exception {
    return tool.runTool(SolrCLI.parseCmdLine(tool, args));
  }

  private String[] args(Path output, String query) {
    return new String[] {
      "export",
      "-c",
      "exportToolColl",
      "--solr-url",
      cluster.getJettySolrRunner(0).getBaseUrl().toString(),
      "--format",
      "jsonl",
      "--output",
      output.toString(),
      "--limit",
      "-1",
      "--query",
      query
    };
  }

  private static Set<String> ids(Path output) throws IOException {
    Set<String> ids = new HashSet<>();
    for (String line : Files.readAllLines(output)) {
      Matcher matcher = ID.matcher(line);
      if (!matcher.find() || !ids.add(matcher.group(1))) {
        throw new IOException("Missing or duplicate document id: " + line);
      }
    }
    return ids;
  }

  private static Set<String> allIds() {
    Set<String> result = new HashSet<>();
    for (int i = 0; i < 10; i++) result.add(Integer.toString(i));
    return result;
  }

  @Test(timeout = 90000)
  public void testHealthyAndSlowControls() throws Exception {
    for (Mode mode : new Mode[] {Mode.HEALTHY, Mode.SLOW}) {
      Path output = createTempDir().resolve(mode.name().toLowerCase(Locale.ROOT) + ".jsonl");
      QueueProbeTool tool = new QueueProbeTool(new CLITestHelper.TestingRuntime(true), mode);
      assertEquals(0, runProbe(args(output, "*:*"), tool));
      assertEquals(allIds(), ids(output));
      assertEquals(0, tool.queue.documentRejects.get());
      assertEquals(0, tool.queue.endRejects.get());
      assertEquals(10, tool.reportedReceived);
      assertTrue("worker executors still running", tool.executorsStopped);
      CLIO.out("CONTROL " + mode + " status=0 expected=10 emitted=10 reported=10");
    }
  }

  @Test(timeout = 90000)
  public void testProducerErrorReturnsFailure() throws Exception {
    Path output = createTempDir().resolve("producer-error.jsonl");
    QueueProbeTool tool =
        new QueueProbeTool(new CLITestHelper.TestingRuntime(true), Mode.PRODUCER_ERROR);
    int status = runProbe(args(output, "*:*"), tool);
    assertTrue(
        "producer Error was not delivered", tool.queue.errorObserved.await(10, TimeUnit.SECONDS));
    assertTrue(tool.queue.workerError.get() instanceof AssertionError);
    assertEquals("An abnormal producer exit must fail the export", 1, status);
    assertEquals(1, tool.reportedReceived);
    assertEquals(1, ids(output).size());
    assertTrue("worker executors still running", tool.executorsStopped);
  }

  @Test(timeout = 90000)
  public void testDocumentOfferTimeoutObservation() throws Exception {
    Path output = createTempDir().resolve("document-timeout.jsonl");
    QueueProbeTool tool =
        new QueueProbeTool(new CLITestHelper.TestingRuntime(true), Mode.DOCUMENT_TIMEOUT);
    int status = runProbe(args(output, "*:*"), tool);
    assertTrue("No document offer timed out", tool.queue.documentRejects.get() > 0);
    assertEquals("A rejected document must fail the export", 1, status);
    assertEquals(1, tool.queue.rejectedIds.size());
    assertEquals(tool.queue.acceptedDocuments.get(), tool.reportedReceived);
    assertEquals(0, tool.queue.endRejects.get());
    assertFalse("Failed export should follow the existing deletion policy", Files.exists(output));
    assertTrue("worker executors still running", tool.executorsStopped);
  }

  @Test(timeout = 90000)
  public void testEndMarkerOfferTimeoutObservation() throws Exception {
    Path output = createTempDir().resolve("end-timeout.jsonl");
    QueueProbeTool tool =
        new QueueProbeTool(new CLITestHelper.TestingRuntime(true), Mode.END_TIMEOUT);
    ExecutorService driver =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(
            new SolrNamedThreadFactory("export-queue-probe"));
    Future<Integer> run = null;
    try {
      run = driver.submit(() -> runProbe(args(output, "id:(0 OR 1)"), tool));
      assertTrue("No end-marker offer timed out", tool.endRejected.await(35, TimeUnit.SECONDS));
      assertEquals(0, tool.queue.documentRejects.get());
      int status = run.get(15, TimeUnit.SECONDS);
      assertEquals("A rejected end marker must fail the export", 1, status);
      assertEquals(2, tool.reportedReceived);
      assertFalse("Failed export should follow the existing deletion policy", Files.exists(output));
      assertTrue("worker executors still running", tool.executorsStopped);
    } finally {
      tool.release.countDown();
      try {
        if (run != null && !run.isDone()) {
          if (tool.queue != null && tool.endMarker != null) {
            tool.queue.offer(tool.endMarker, 5, TimeUnit.SECONDS);
          }
          try {
            // Give the baseline export a chance to close its clients after recovery.
            run.get(10, TimeUnit.SECONDS);
          } catch (ExecutionException | TimeoutException ignored) {
            // The test has already failed; cancellation below bounds cleanup.
          }
        }
      } finally {
        if (run != null && !run.isDone()) run.cancel(true);
        driver.shutdownNow();
        assertTrue("driver still running", driver.awaitTermination(20, TimeUnit.SECONDS));
      }
    }
  }

  static class ObservedQueue extends ArrayBlockingQueue<SolrDocument> {
    final SolrDocument end;
    final CountDownLatch release;
    final CountDownLatch endRejected;
    final Mode mode;
    final CountDownLatch errorObserved = new CountDownLatch(1);
    final AtomicReference<Throwable> workerError = new AtomicReference<>();
    final AtomicBoolean errorInjected = new AtomicBoolean();
    final AtomicInteger documentRejects = new AtomicInteger();
    final AtomicInteger endRejects = new AtomicInteger();
    final AtomicInteger acceptedDocuments = new AtomicInteger();
    final Set<String> rejectedIds = Collections.synchronizedSet(new HashSet<>());
    volatile long documentWaitMillis;
    volatile long endWaitMillis;

    ObservedQueue(SolrDocument end, CountDownLatch release, CountDownLatch endRejected, Mode mode) {
      super(1); // Diagnostic seam: production uses 1000 entries; timeout remains the real ten
      // seconds.
      this.end = end;
      this.release = release;
      this.endRejected = endRejected;
      this.mode = mode;
    }

    @Override
    @SuppressWarnings("ReferenceEquality") // The end marker is a unique sentinel.
    public boolean offer(SolrDocument doc, long timeout, TimeUnit unit)
        throws InterruptedException {
      if (mode == Mode.PRODUCER_ERROR
          && doc != end
          && acceptedDocuments.get() == 1
          && errorInjected.compareAndSet(false, true)) {
        Thread.currentThread()
            .setUncaughtExceptionHandler(
                (thread, error) -> {
                  workerError.set(error);
                  errorObserved.countDown();
                });
        throw new AssertionError("injected producer failure");
      }
      long start = System.nanoTime();
      boolean accepted = super.offer(doc, timeout, unit);
      long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
      if (accepted && doc != end) {
        acceptedDocuments.incrementAndGet();
      } else if (!accepted) {
        if (doc == end) {
          endWaitMillis = elapsed;
          endRejects.incrementAndGet();
          release.countDown();
          endRejected.countDown();
        } else {
          documentWaitMillis = elapsed;
          documentRejects.incrementAndGet();
          rejectedIds.add(String.valueOf(doc.getFieldValue("id")));
          release.countDown();
        }
      }
      return accepted;
    }
  }

  static class QueueProbeTool extends ExportTool {
    final Mode mode;
    final CountDownLatch release = new CountDownLatch(1);
    final CountDownLatch endRejected = new CountDownLatch(1);
    volatile ObservedQueue queue;
    volatile SolrDocument endMarker;
    long reportedReceived;
    boolean executorsStopped;

    QueueProbeTool(ToolRuntime runtime, Mode mode) {
      super(runtime);
      this.mode = mode;
    }

    @Override
    void export(ExportParams params) throws Exception {
      AtomicBoolean first = new AtomicBoolean(true);
      MultiThreadedRunner info =
          new MultiThreadedRunner(runtime, params.url(), params.credentials()) {
            @Override
            DocsSink getSink() {
              DocsSink delegate = super.getSink();
              return new DocsSink() {
                @Override
                void start() throws IOException {
                  delegate.start();
                }

                @Override
                void end() throws IOException {
                  delegate.end();
                }

                @Override
                void accept(SolrDocument doc) throws IOException {
                  delegate.accept(doc);
                  if (mode == Mode.SLOW
                      || ((mode == Mode.DOCUMENT_TIMEOUT || mode == Mode.END_TIMEOUT)
                          && first.compareAndSet(true, false))) {
                    try {
                      if (mode == Mode.SLOW) Thread.sleep(100);
                      else if (!release.await(25, TimeUnit.SECONDS))
                        throw new IOException("fixture stall timed out");
                    } catch (InterruptedException e) {
                      Thread.currentThread().interrupt();
                      throw new IOException("fixture interrupted", e);
                    }
                  }
                }
              };
            }
          };
      endMarker = info.EOFDOC;
      queue = new ObservedQueue(endMarker, release, endRejected, mode);
      info.queue = queue;
      info.query = params.query();
      info.setOutFormat(params.output(), params.format(), params.compress());
      info.fields = params.fields();
      info.setLimit(params.limit());
      try {
        info.exportDocs();
      } finally {
        release.countDown();
        reportedReceived =
            info.corehandlers.values().stream().mapToLong(h -> h.receivedDocs.get()).sum();
        executorsStopped =
            info.producerThreadpool != null
                && info.consumerThreadpool != null
                && info.producerThreadpool.awaitTermination(10, TimeUnit.SECONDS)
                && info.consumerThreadpool.awaitTermination(10, TimeUnit.SECONDS);
      }
    }
  }
}
