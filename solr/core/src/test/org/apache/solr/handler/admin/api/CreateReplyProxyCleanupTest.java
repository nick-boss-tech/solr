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

import static org.apache.solr.SolrTestCaseJ4.assumeWorkingMockito;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import org.apache.solr.SolrTestCase;
import org.junit.BeforeClass;
import org.junit.Test;

public class CreateReplyProxyCleanupTest extends SolrTestCase {
  @BeforeClass
  public static void ensureWorkingMockito() {
    assumeWorkingMockito();
  }

  @Test
  public void testInterruptedDrainRestoresInterruptAndStopsExecutor() throws Exception {
    ExecutorService executor = mock(ExecutorService.class);
    when(executor.awaitTermination(20, TimeUnit.SECONDS)).thenThrow(new InterruptedException());
    try {
      AssertionError error =
          expectThrows(AssertionError.class, () -> CreateReplyProxy.awaitDrain(executor));
      boolean interrupted = Thread.currentThread().isInterrupted();
      Thread.interrupted();
      assertTrue(error.getCause() instanceof InterruptedException);
      assertTrue("interrupt status must be restored", interrupted);
      verify(executor).shutdownNow();
    } finally {
      Thread.interrupted();
    }
  }

  @Test
  public void testDrainTimeoutFailsAndStopsExecutor() throws Exception {
    ExecutorService executor = mock(ExecutorService.class);
    when(executor.awaitTermination(20, TimeUnit.SECONDS)).thenReturn(false);
    expectThrows(AssertionError.class, () -> CreateReplyProxy.awaitDrain(executor));
    verify(executor).shutdownNow();
  }
}
