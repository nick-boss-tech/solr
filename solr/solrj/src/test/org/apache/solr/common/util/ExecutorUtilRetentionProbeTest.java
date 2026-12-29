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
package org.apache.solr.common.util;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.apache.solr.SolrTestCase;
import org.apache.solr.util.LogListener;
import org.junit.Test;

/** Fork-only diagnostic: compare normal CI output with the exact logged event. */
public class ExecutorUtilRetentionProbeTest extends SolrTestCase {
  @Test
  public void testPassingSuite() throws Exception {
    generateWarning();
  }

  @Test
  public void testFailingSuite() throws Exception {
    generateWarning();
    fail("Intentional failure after recording the diagnostic warning");
  }

  private void generateWarning() throws Exception {
    CountDownLatch started = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    CountDownLatch fillersStarted = new CountDownLatch(24);
    List<Thread> fillers = new ArrayList<>();
    for (int i = 0; i < 24; i++) {
      String fillerName =
          i == 0 ? "retention-probe-long-" + "x".repeat(4099) + "-END" : "retention-probe-filler-" + i;
      Thread filler =
          new Thread(
              () -> {
                fillersStarted.countDown();
                try {
                  release.await();
                } catch (InterruptedException e) {
                  Thread.currentThread().interrupt();
                }
              },
              fillerName);
      fillers.add(filler);
      filler.start();
    }
    ExecutorService executor = Executors.newSingleThreadExecutor(r -> new Thread(r, "retention-probe-worker"));
    executor.submit(() -> {
      started.countDown();
      while (true) {
        try {
          release.await();
          return;
        } catch (InterruptedException ignored) {
          // Keep the worker alive through both bounded shutdown waits.
        }
      }
    });
    try {
      assertTrue("fillers started", fillersStarted.await(10, TimeUnit.SECONDS));
      assertTrue("worker started", started.await(10, TimeUnit.SECONDS));
      executor.shutdown();
      try (LogListener listener =
          LogListener.warn(ExecutorUtil.class)
              .substring("THREAD DUMP:")
              .setQueue(new LinkedBlockingQueue<>())) {
        expectThrows(ExecutorUtil.ExecutorTerminationTimeoutException.class,
            () -> ExecutorUtil.awaitTermination(executor, 100, TimeUnit.MILLISECONDS));
        List<String> events = new ArrayList<>();
        String event;
        while ((event = listener.pollMessage()) != null) events.add(event);
        assertTrue("warning and multiple parts", events.size() > 2);
        assertTrue(events.get(0).contains("Pool did not terminate; interrupting its tasks."));
        StringBuilder snapshot = new StringBuilder();
        for (String part : events) {
          if (part.startsWith("THREAD DUMP: id=")) {
            snapshot.append(part.substring(part.indexOf('\n') + 1));
          }
        }
        assertTrue("snapshot exceeds normal event limit", snapshot.length() > 10240);
        assertTrue(
            "long thread name survived chunk boundaries",
            snapshot.indexOf("retention-probe-long-" + "x".repeat(4099) + "-END") >= 0);
        assertTrue("worker is beyond normal event limit", snapshot.indexOf("retention-probe-worker") > 10240);
        // Separate in-process events are the reference, not ordinary Gradle output.
        Files.writeString(
            Path.of(System.getProperty("java.io.tmpdir"), "retention-reference.txt"),
            events.stream()
                    .map(s -> Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8)))
                    .collect(Collectors.joining("\n"))
                + "\n",
            StandardCharsets.UTF_8);
      }
    } finally {
      release.countDown();
      executor.shutdownNow();
      assertTrue("worker stopped", executor.awaitTermination(10, TimeUnit.SECONDS));
      for (Thread filler : fillers) {
        filler.join(TimeUnit.SECONDS.toMillis(10));
        assertFalse("filler stopped", filler.isAlive());
      }
    }
  }
}
