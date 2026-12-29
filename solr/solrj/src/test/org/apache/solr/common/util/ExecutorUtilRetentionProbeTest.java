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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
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
      assertTrue("worker started", started.await(10, TimeUnit.SECONDS));
      executor.shutdown();
      try (LogListener listener = LogListener.warn(ExecutorUtil.class).substring("THREAD DUMP:")) {
        expectThrows(ExecutorUtil.ExecutorTerminationTimeoutException.class,
            () -> ExecutorUtil.awaitTermination(executor, 100, TimeUnit.MILLISECONDS));
        String warning = listener.pollMessage();
        assertNotNull("expected warning", warning);
        assertTrue("warning contains probe worker", warning.contains("retention-probe-worker"));
        // This separate reference is uploaded only by the experiment, never as normal CI output.
        Files.writeString(
            Path.of(System.getProperty("java.io.tmpdir"), "retention-reference.txt"),
            warning,
            StandardCharsets.UTF_8);
      }
    } finally {
      release.countDown();
      executor.shutdownNow();
      assertTrue("worker stopped", executor.awaitTermination(10, TimeUnit.SECONDS));
    }
  }
}
