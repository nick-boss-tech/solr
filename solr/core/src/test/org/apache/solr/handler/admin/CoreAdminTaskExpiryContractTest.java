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
package org.apache.solr.handler.admin;

import static org.apache.solr.handler.admin.CoreAdminHandler.CoreAdminAsyncTracker.COMPLETED;
import static org.apache.solr.handler.admin.CoreAdminHandler.CoreAdminAsyncTracker.FAILED;
import static org.apache.solr.handler.admin.CoreAdminHandler.CoreAdminAsyncTracker.RUNNING;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.handler.admin.CoreAdminHandler.CoreAdminAsyncTracker;
import org.apache.solr.handler.admin.CoreAdminHandler.CoreAdminAsyncTracker.TaskObject;
import org.apache.solr.response.SolrQueryResponse;
import org.apache.solr.util.TimeOut;
import org.junit.Test;

/** Characterizes the local tracker lifetime without sleeping on its expiration clock. */
public class CoreAdminTaskExpiryContractTest extends SolrTestCaseJ4 {
  @Test
  public void testFirstAndRepeatedTerminalReadsShortenAndRefreshExpiry() throws Exception {
    AtomicLong clock = new AtomicLong();
    CoreAdminAsyncTracker tracker = new CoreAdminAsyncTracker(clock::get, 100L, 10L);
    CountDownLatch entered = new CountDownLatch(4);
    CountDownLatch release = new CountDownLatch(1);
    AtomicInteger effects = new AtomicInteger();
    TaskObject success = task("success", entered, release, effects, false);
    TaskObject failure = task("failure", entered, release, effects, true);
    TaskObject laterPoll = task("later-poll", entered, release, effects, false);
    TaskObject unpolled = task("unpolled", entered, release, effects, false);
    try {
      tracker.submitAsyncTask(success);
      tracker.submitAsyncTask(failure);
      tracker.submitAsyncTask(laterPoll);
      tracker.submitAsyncTask(unpolled);
      assertTrue("tasks did not enter", entered.await(10, TimeUnit.SECONDS));
      assertEquals(RUNNING, tracker.getAsyncRequestForStatus("success").getStatus());
      assertNull(tracker.getAsyncRequestForStatus("missing"));

      release.countDown();
      new TimeOut(10, TimeUnit.SECONDS, TimeSource.NANO_TIME)
          .waitFor(
              "tasks did not finish",
              () ->
                  COMPLETED.equals(success.getStatus())
                      && FAILED.equals(failure.getStatus())
                      && COMPLETED.equals(laterPoll.getStatus())
                      && COMPLETED.equals(unpolled.getStatus()));
      assertEquals(3, effects.get());

      clock.set(20L);
      assertEquals(COMPLETED, tracker.getAsyncRequestForStatus("success").getStatus());
      assertEquals(FAILED, tracker.getAsyncRequestForStatus("failure").getStatus());
      clock.set(25L);
      assertEquals(COMPLETED, tracker.getAsyncRequestForStatus("success").getStatus());
      clock.set(31L);
      assertNull(tracker.getAsyncRequestForStatus("failure"));
      clock.set(36L);
      assertNull(tracker.getAsyncRequestForStatus("success"));
      assertEquals(COMPLETED, tracker.getAsyncRequestForStatus("later-poll").getStatus());
      clock.set(47L);
      assertNull(tracker.getAsyncRequestForStatus("later-poll"));
      clock.set(101L);
      assertNull(tracker.getAsyncRequestForStatus("unpolled"));
    } finally {
      release.countDown();
      tracker.shutdown();
    }
  }

  private static TaskObject task(
      String id,
      CountDownLatch entered,
      CountDownLatch release,
      AtomicInteger effects,
      boolean fail) {
    return new TaskObject(
        id,
        "expiry-control",
        false,
        () -> {
          entered.countDown();
          if (!release.await(10, TimeUnit.SECONDS)) {
            throw new IOException("timed out waiting for test barrier");
          }
          if (fail) {
            throw new IOException("synthetic task failure");
          }
          effects.incrementAndGet();
          return new SolrQueryResponse();
        });
  }
}
