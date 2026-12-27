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

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.api.model.GetNodeCommandStatusResponse;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.CoreAdminRequest;
import org.apache.solr.client.solrj.request.CoresApi;
import org.apache.solr.client.solrj.request.NodeApi;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.embedded.JettySolrRunner;
import org.apache.solr.request.SolrQueryRequestBase;
import org.apache.solr.update.AddUpdateCommand;
import org.apache.solr.update.UpdateCommand;
import org.apache.solr.update.UpdateLog;
import org.apache.solr.util.TestInjection;
import org.apache.solr.util.TimeOut;
import org.junit.BeforeClass;
import org.junit.Test;

/** Exercises node-addressed status against two real, separately addressed Solr nodes. */
@SuppressSSL
public class NodeTaskLookupCloudTest extends SolrCloudTestCase {
  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2).addConfig("conf", configset("cloud-minimal")).configure();
  }

  @Test
  public void testTaskStatusIsLocalAndLostWhenNodeContainerRestarts() throws Exception {
    String collection = "localTaskLookup";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    Replica replica = getCollectionState(collection).getSlice("shard1").getLeader();
    JettySolrRunner owner = cluster.getReplicaJetty(replica);
    JettySolrRunner other =
        cluster.getJettySolrRunners().stream()
            .filter(jetty -> jetty != owner)
            .findFirst()
            .orElseThrow();
    assertNotEquals(owner.getBaseUrl(), other.getBaseUrl());
    SolrClient ownerClient = owner.getSolrClient();
    SolrClient otherClient = other.getSolrClient();
    String coreName = replica.getCoreName();
    new CoresApi.RequestBufferUpdates(coreName).process(ownerClient);
    bufferDocument(owner, coreName);
    assertDocumentCount(collection, 0);
    owner
        .getCoreContainer()
        .getCoreDescriptor(coreName)
        .getCloudDescriptor()
        .setLastPublished(Replica.State.RECOVERING);

    String requestId = "local-success-" + random().nextLong();
    CountDownLatch barrierEntered = new CountDownLatch(1);
    CountDownLatch release =
        new CountDownLatch(1) {
          @Override
          public boolean await(long timeout, TimeUnit unit) throws InterruptedException {
            barrierEntered.countDown();
            return super.await(timeout, unit);
          }
        };
    assertNull("test injection must be unused", TestInjection.directUpdateLatch);
    TestInjection.directUpdateLatch = release;
    try {
      CoresApi.RequestApplyCoreUpdates apply = new CoresApi.RequestApplyCoreUpdates(coreName);
      apply.setAsync(requestId);
      assertEquals(requestId, apply.process(ownerClient).requestId);
      new TimeOut(10, TimeUnit.SECONDS, TimeSource.NANO_TIME)
          .waitFor(
              "buffer replay did not start",
              () -> {
                try (var core = owner.getCoreContainer().getCore(coreName)) {
                  return core.getUpdateHandler().getUpdateLog().getState()
                      == UpdateLog.State.APPLYING_BUFFERED;
                }
              });
      assertTrue(
          "replay did not reach its update barrier", barrierEntered.await(10, TimeUnit.SECONDS));
      assertEquals("running", status(ownerClient, requestId).status);
      assertEquals("notfound", status(otherClient, requestId).status);
      assertEquals("notfound", status(ownerClient, "unknown-" + requestId).status);
    } finally {
      release.countDown();
      TestInjection.directUpdateLatch = null;
    }

    GetNodeCommandStatusResponse completed = waitForStatus(ownerClient, requestId, "completed");
    assertEquals("BUFFER_APPLIED", ((Map<?, ?>) completed.response).get("status"));
    assertEquals(coreName, ((Map<?, ?>) completed.response).get("core"));
    assertEquals("completed", status(ownerClient, requestId).status);
    assertEquals("notfound", status(otherClient, requestId).status);
    assertDocumentCount(collection, 1);

    String failedId = "local-failure-" + random().nextLong();
    CoresApi.RequestApplyCoreUpdates fail = new CoresApi.RequestApplyCoreUpdates(coreName);
    fail.setAsync(failedId);
    assertEquals(failedId, fail.process(ownerClient).requestId);
    GetNodeCommandStatusResponse failed = waitForStatus(ownerClient, failedId, "failed");
    assertTrue(String.valueOf(failed.response).contains("not in buffering state"));
    assertEquals("failed", status(ownerClient, failedId).status);
    assertEquals("notfound", status(otherClient, failedId).status);

    CoreAdminRequest.reloadCore(coreName, ownerClient);
    assertEquals("completed", status(ownerClient, requestId).status);
    assertEquals("failed", status(ownerClient, failedId).status);

    String ownerUrl = owner.getBaseUrl().toString();
    var oldContainer = owner.getCoreContainer();
    cluster.stopJettySolrRunner(owner);
    try {
      try (var unreachable =
          new HttpJettySolrClient.Builder(ownerUrl)
              .withConnectionTimeout(2, TimeUnit.SECONDS)
              .withIdleTimeout(2, TimeUnit.SECONDS)
              .build()) {
        expectThrows(Exception.class, () -> status(unreachable, requestId));
      }
      assertEquals("notfound", status(otherClient, requestId).status);
    } finally {
      cluster.startJettySolrRunner(owner);
    }
    assertNotSame(oldContainer, owner.getCoreContainer());
    assertEquals("notfound", status(owner.getSolrClient(), requestId).status);
    assertEquals("notfound", status(owner.getSolrClient(), failedId).status);
    // This restarts the embedded node container in the same JVM, not an OS process.
  }

  private static GetNodeCommandStatusResponse status(SolrClient client, String id)
      throws Exception {
    return new NodeApi.GetCommandStatus(id).process(client);
  }

  private static GetNodeCommandStatusResponse waitForStatus(
      SolrClient client, String id, String expected) throws Exception {
    AtomicReference<GetNodeCommandStatusResponse> result = new AtomicReference<>();
    new TimeOut(30, TimeUnit.SECONDS, TimeSource.NANO_TIME)
        .waitFor(
            "task did not reach " + expected,
            () -> {
              try {
                result.set(status(client, id));
                return expected.equals(result.get().status);
              } catch (Exception e) {
                throw new AssertionError(e);
              }
            });
    return result.get();
  }

  private static void bufferDocument(JettySolrRunner owner, String coreName) throws Exception {
    try (var core = owner.getCoreContainer().getCore(coreName);
        var request = new SolrQueryRequestBase(core, params())) {
      UpdateLog updateLog = core.getUpdateHandler().getUpdateLog();
      assertEquals(UpdateLog.State.BUFFERING, updateLog.getState());
      AddUpdateCommand add = new AddUpdateCommand(request);
      add.solrDoc = sdoc("id", "node-status-buffered-doc", "_version_", 1L);
      add.setVersion(1L);
      add.setFlags(UpdateCommand.BUFFERING);
      updateLog.add(add);
    }
  }

  private static void assertDocumentCount(String collection, long expected) throws Exception {
    assertEquals(
        expected,
        cluster
            .getSolrClient()
            .query(collection, params("q", "id:node-status-buffered-doc"))
            .getResults()
            .getNumFound());
  }
}
