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
package org.apache.solr.cloud;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.solr.SolrTestCase;
import org.apache.solr.common.util.ExecutorUtil;
import org.junit.Assume;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;

/** Opt-in, fork-only control for the actual logger configuration and chunk output. */
public class AsyncDiagnosticLogControlTest extends SolrTestCase {
  private static final Logger log = LoggerFactory.getLogger(AsyncDiagnosticLogControlTest.class);

  @Test
  public void testServerStyleAsyncDump() throws Exception {
    Assume.assumeTrue("opt-in diagnostic control", Boolean.getBoolean("solr.diagnostic.asyncProbe"));
    verifyServerLogging();

    CountDownLatch release = new CountDownLatch(1);
    CountDownLatch ready = new CountDownLatch(25);
    List<Thread> threads = new ArrayList<>();
    try {
      for (int i = 0; i < 25; i++) {
        String name = i == 0 ? "async-probe-long-" + "x".repeat(4099) + "-END"
            : i == 24 ? "async-probe-worker" : "async-probe-filler-" + i;
        Thread thread = new Thread(() -> {
          ready.countDown();
          try {
            release.await();
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
          }
        }, name);
        threads.add(thread);
        thread.start();
      }
      assertTrue("diagnostic threads started", ready.await(10, TimeUnit.SECONDS));
      long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
      for (Thread thread : threads) {
        while (thread.isAlive() && thread.getState() != Thread.State.WAITING
            && System.nanoTime() < deadline) {
          Thread.sleep(5);
        }
        assertEquals("diagnostic thread reached its latch", Thread.State.WAITING, thread.getState());
      }
      ExecutorUtil.logThreadDump(log, Level.WARN, "ASYNC CONTROL THREAD DUMP:", false);
    } finally {
      release.countDown();
      for (Thread thread : threads) {
        thread.join(TimeUnit.SECONDS.toMillis(10));
        assertFalse("diagnostic thread stopped", thread.isAlive());
      }
    }
  }

  /** Verify the same server configuration in each workload JVM, not just the control JVM. */
  static void verifyServerLogging() throws Exception {
    var context = (LoggerContext) LogManager.getContext(false);
    var config = context.getConfiguration();
    URI actualSource = config.getConfigurationSource().getURI();
    assertNotNull("actual Log4j configuration URI", actualSource);
    String expectedSource = System.getProperty("solr.diagnostic.expectedConfig");
    assertNotNull("expected Log4j configuration path", expectedSource);
    assertEquals("file", actualSource.getScheme());
    assertTrue("server Log4j configuration must be active", Files.isSameFile(Path.of(expectedSource), Path.of(actualSource)));
    assertTrue(
        "expected AsyncRoot, got " + config.getRootLogger().getClass().getName(),
        config.getRootLogger().getClass().getName().contains("AsyncLoggerConfig"));
    assertTrue("expected server file appender", config.getRootLogger().getAppenders().containsKey("MainLogFile"));
    assertTrue("expected server stdout appender", config.getRootLogger().getAppenders().containsKey("STDOUT"));
    System.out.println("ASYNC_CONTROL_CONFIG " + actualSource + " " + config.getRootLogger().getClass().getName());
  }
}
