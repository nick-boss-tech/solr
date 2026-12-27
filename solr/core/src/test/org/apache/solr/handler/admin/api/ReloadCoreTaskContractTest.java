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

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.solr.SolrTestCase;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.client.api.model.ErrorInfo;
import org.apache.solr.client.api.model.ReloadCoreRequestBody;
import org.apache.solr.client.api.model.SolrJerseyResponse;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.core.CoreContainer;
import org.apache.solr.handler.admin.CoreAdminHandler.CoreAdminAsyncTracker;
import org.apache.solr.response.SolrQueryResponse;
import org.apache.solr.util.TimeOut;
import org.junit.BeforeClass;
import org.junit.Test;

/** Captures the current ReloadCore task behavior before a helper migration. */
public class ReloadCoreTaskContractTest extends SolrTestCase {
  @BeforeClass
  public static void ensureWorkingMockito() {
    SolrTestCaseJ4.assumeWorkingMockito();
  }

  private static class CountingTracker extends CoreAdminAsyncTracker {
    final AtomicInteger accepted = new AtomicInteger();

    @Override
    public void submitAsyncTask(TaskObject task) throws SolrException {
      super.submitAsyncTask(task);
      accepted.incrementAndGet();
    }
  }

  private static class NewHelperProbe extends CoreAdminAPIBase {
    NewHelperProbe(CoreContainer container, CoreAdminAsyncTracker tracker, SolrQueryResponse rsp) {
      super(container, tracker, null, rsp);
    }

    SolrJerseyResponse run(
        SolrJerseyResponse acknowledgement, String id, Callable<SolrJerseyResponse> work)
        throws Exception {
      return runCoreTask(acknowledgement, "probe-core", id, "reload", work);
    }
  }

  @Test
  public void testDelayedReloadAndEmptyResultContract() throws Exception {
    CoreContainer container = mock(CoreContainer.class);
    CountingTracker tracker = new CountingTracker();
    CountDownLatch oldEntered = new CountDownLatch(1);
    CountDownLatch oldRelease = new CountDownLatch(1);
    CountDownLatch newEntered = new CountDownLatch(1);
    CountDownLatch newRelease = new CountDownLatch(1);
    try {
      doAnswer(
              invocation -> {
                oldEntered.countDown();
                if (!oldRelease.await(20, TimeUnit.SECONDS))
                  throw new AssertionError("reload barrier timeout");
                return null;
              })
          .when(container)
          .reload(anyString());
      SolrQueryResponse requestResponse = new SolrQueryResponse();
      ReloadCore api = new ReloadCore(null, requestResponse, container, tracker);
      ReloadCoreRequestBody body = new ReloadCoreRequestBody();
      body.async = "reload-old";
      SolrJerseyResponse acknowledgement = api.reloadCore("probe-core", body);
      assertTrue(oldEntered.await(10, TimeUnit.SECONDS));
      assertEquals("running", tracker.getAsyncRequestForStatus(body.async).getStatus());
      assertEquals(1, tracker.accepted.get());
      expectThrows(SolrException.class, () -> api.reloadCore("probe-core", body));
      assertEquals("duplicate ID must not be enqueued", 1, tracker.accepted.get());

      // A controlled marker shows the worker reads the same mutable acknowledgement object.
      acknowledgement.error = new ErrorInfo();
      acknowledgement.error.msg = "response-sharing-witness";
      oldRelease.countDown();
      waitForCompleted(tracker, body.async);
      verify(container, times(1)).reload("probe-core");
      NamedList<?> copiedError = (NamedList<?>) requestResponse.getValues().get("error");
      assertEquals("response-sharing-witness", copiedError.get("msg"));
      assertNull(
          "legacy empty operation response",
          tracker.getAsyncRequestForStatus(body.async).getOperationRspObject());

      SolrQueryResponse otherRequestResponse = new SolrQueryResponse();
      NewHelperProbe probe = new NewHelperProbe(container, tracker, otherRequestResponse);
      SolrJerseyResponse newAcknowledgement = new SolrJerseyResponse();
      SolrJerseyResponse workerResult = new SolrJerseyResponse();
      assertNotSame(newAcknowledgement, workerResult);
      SolrJerseyResponse returned =
          probe.run(
              newAcknowledgement,
              "reload-new-helper",
              () -> {
                newEntered.countDown();
                if (!newRelease.await(20, TimeUnit.SECONDS))
                  throw new AssertionError("new helper barrier timeout");
                return workerResult;
              });
      assertSame(newAcknowledgement, returned);
      assertTrue(newEntered.await(10, TimeUnit.SECONDS));
      assertEquals(2, tracker.accepted.get());
      newRelease.countDown();
      waitForCompleted(tracker, "reload-new-helper");
      Object operationResponse =
          tracker.getAsyncRequestForStatus("reload-new-helper").getOperationRspObject();
      assertTrue(operationResponse instanceof NamedList<?>);
      assertEquals(
          "new helper wraps an empty operation result",
          0,
          ((NamedList<?>) operationResponse).size());
      assertNull(otherRequestResponse.getResponse());
    } finally {
      oldRelease.countDown();
      newRelease.countDown();
      tracker.shutdown();
    }
  }

  private void waitForCompleted(CountingTracker tracker, String id) throws Exception {
    new TimeOut(20, TimeUnit.SECONDS, TimeSource.NANO_TIME)
        .waitFor(
            "task did not complete: " + id,
            () -> {
              var task = tracker.getAsyncRequestForStatus(id);
              return task != null && "completed".equals(task.getStatus());
            });
  }
}
