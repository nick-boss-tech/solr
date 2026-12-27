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

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.apache.lucene.store.Directory;
import org.apache.lucene.tests.util.LuceneTestCase;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.CoresApi;
import org.apache.solr.client.solrj.request.GenericSolrRequest;
import org.apache.solr.client.solrj.request.NodeApi;
import org.apache.solr.client.solrj.request.V2Request;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.cloud.api.collections.AbstractInstallShardTest;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.core.DirectoryFactory;
import org.apache.solr.core.backup.repository.BackupRepository;
import org.apache.solr.core.backup.repository.LocalFileSystemRepository;
import org.apache.solr.embedded.JettySolrRunner;
import org.apache.solr.util.LogListener;
import org.apache.solr.util.TimeOut;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/** Tests the wire and node-tracker behavior of the core-install asyncId field. */
@SuppressSSL
@LuceneTestCase.SuppressCodecs({"SimpleText"})
public class InstallCoreRouteControlTest extends SolrCloudTestCase {
  private static final String REPOSITORY = "barrierRepo";
  private static Path backupDir;
  private static String previousDirectoryFactory;

  /** A bounded test-only barrier inside RestoreCore's repository listing. */
  public static class BarrierRepository extends LocalFileSystemRepository {
    static volatile CountDownLatch entered;
    static volatile CountDownLatch release;
    static volatile boolean fail;

    @Override
    public String[] listAll(URI path) throws IOException {
      CountDownLatch enteredHere = entered;
      CountDownLatch releaseHere = release;
      if (enteredHere != null && releaseHere != null) {
        enteredHere.countDown();
        try {
          if (!releaseHere.await(30, TimeUnit.SECONDS)) {
            throw new IOException("timed out at test restore barrier");
          }
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          throw new IOException("interrupted at test restore barrier", e);
        }
        if (fail) throw new IOException("injected restore listing failure");
      }
      return super.listAll(path);
    }
  }

  @BeforeClass
  public static void setupCluster() throws Exception {
    previousDirectoryFactory = System.getProperty("solr.directoryFactory");
    System.setProperty("solr.directoryFactory", "solr.StandardDirectoryFactory");
    backupDir = createTempDir("install-core-contract");
    String repositoryXml =
        "<str name=\"allowPaths\">"
            + backupDir.toAbsolutePath()
            + "</str><backup><repository name=\""
            + REPOSITORY
            + "\" class=\""
            + BarrierRepository.class.getName()
            + "\"/></backup>";
    configureCluster(1)
        .addConfig("conf", configset("cloud-minimal"))
        .withSolrXml(AbstractInstallShardTest.defaultSolrXmlTextWithBackupRepository(repositoryXml))
        .configure();
  }

  @AfterClass
  public static void restoreDirectoryFactory() {
    if (previousDirectoryFactory == null) {
      System.clearProperty("solr.directoryFactory");
    } else {
      System.setProperty("solr.directoryFactory", previousDirectoryFactory);
    }
  }

  @Test
  public void testInstallIdIsNotRegisteredAndRestoreRunsInline() throws Exception {
    List<String> collections = new ArrayList<>();
    // The Jersey response logger serializes the actual request body cached by its reader.
    LogListener requestLog = LogListener.info("").substring("entity=");
    ExecutorService executor =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(
            new SolrNamedThreadFactory("install-contract"));
    try {
      String source = createCollection("installSource", collections);
      cluster.getSolrClient().add(source, sdoc("id", "installed-document", "val_s", "witness"));
      cluster.getSolrClient().commit(source);
      Replica sourceReplica = getCollectionState(source).getSlice("shard1").getLeader();
      JettySolrRunner node = cluster.getReplicaJetty(sourceReplica);
      String sourceCore = sourceReplica.getCoreName();
      URI backup = copyIndex(node, sourceCore);
      assertEquals(
          "notfound",
          new NodeApi.GetCommandStatus("route-control-absent")
              .process(node.getSolrClient())
              .status);

      for (int i = 0; i < 4; i++) {
        requestLog.getQueue().clear();
        String target = createCollection("installTarget" + i, collections);
        CollectionAdminRequest.modifyCollection(target, Map.of("readOnly", true))
            .process(cluster.getSolrClient());
        Replica replica = getCollectionState(target).getSlice("shard1").getLeader();
        assertEquals(node, cluster.getReplicaJetty(replica));
        String id = "install-contract-" + i;
        boolean supplied = i != 0;
        boolean failure = i == 2;
        boolean generatedClient = i == 3;
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        BarrierRepository.entered = entered;
        BarrierRepository.release = release;
        BarrierRepository.fail = failure;
        Map<String, String> body =
            supplied
                ? Map.of("location", backup.toString(), "repository", REPOSITORY, "asyncId", id)
                : Map.of("location", backup.toString(), "repository", REPOSITORY);
        Future<?> request =
            executor.submit(
                () -> {
                  if (generatedClient) {
                    CoresApi.InstallCoreData generated =
                        new CoresApi.InstallCoreData(replica.getCoreName());
                    generated.setLocation(backup.toString());
                    generated.setRepository(REPOSITORY);
                    generated.setAsyncId(id);
                    generated.process(node.getSolrClient());
                  } else {
                    new V2Request.Builder("/cores/" + replica.getCoreName() + "/install")
                        .withMethod(org.apache.solr.client.solrj.SolrRequest.METHOD.POST)
                        .withPayload(body)
                        .build()
                        .process(node.getSolrClient());
                  }
                  return null;
                });
        try {
          if (!entered.await(20, TimeUnit.SECONDS)) {
            // Surface a completed HTTP failure instead of masking it as only a barrier timeout.
            if (request.isDone()) request.get(1, TimeUnit.SECONDS);
            fail("request did not reach restore barrier");
          }
          assertFalse("HTTP response must wait for the restore", request.isDone());
          assertNull(
              node.getCoreContainer()
                  .getMultiCoreHandler()
                  .getCoreAdminAsyncTracker()
                  .getAsyncRequestForStatus(id));
          assertEquals(
              "notfound", new NodeApi.GetCommandStatus(id).process(node.getSolrClient()).status);
        } finally {
          release.countDown();
        }
        try {
          if (failure) {
            ExecutionException e =
                expectThrows(ExecutionException.class, () -> request.get(30, TimeUnit.SECONDS));
            assertTrue(e.getCause().toString().contains("injected restore listing failure"));
          } else {
            request.get(30, TimeUnit.SECONDS);
          }
        } finally {
          BarrierRepository.entered = null;
          BarrierRepository.release = null;
          BarrierRepository.fail = false;
        }
        if (!failure) {
          boolean observedBoundBody = false;
          String logged;
          while ((logged = requestLog.pollMessage()) != null) {
            if (logged.contains("entity=")
                && logged.contains(REPOSITORY)
                && (!supplied
                    || (logged.contains("\"asyncId\"") && logged.contains("\"" + id + "\"")))) {
              observedBoundBody = true;
            }
          }
          assertTrue("Jersey must log the deserialized install request body", observedBoundBody);
        }
        assertEquals(failure ? 0 : 1, countDocuments(target));
        assertEquals(
            "notfound", new NodeApi.GetCommandStatus(id).process(node.getSolrClient()).status);
      }

      String controlId = "install-control-" + random().nextLong();
      CoresApi.RequestBufferUpdates control = new CoresApi.RequestBufferUpdates(sourceCore);
      control.setAsync(controlId);
      assertEquals(controlId, control.process(node.getSolrClient()).requestId);
      new TimeOut(20, TimeUnit.SECONDS, TimeSource.NANO_TIME)
          .waitFor(
              "known async command was not registered and completed",
              () -> {
                try {
                  return "completed"
                      .equals(
                          new NodeApi.GetCommandStatus(controlId)
                              .process(node.getSolrClient())
                              .status);
                } catch (Exception e) {
                  throw new AssertionError(e);
                }
              });
      assertNotNull(
          node.getCoreContainer()
              .getMultiCoreHandler()
              .getCoreAdminAsyncTracker()
              .getAsyncRequestForStatus(controlId));
    } finally {
      try {
        if (BarrierRepository.release != null) BarrierRepository.release.countDown();
        BarrierRepository.entered = null;
        BarrierRepository.release = null;
        BarrierRepository.fail = false;
        executor.shutdownNow();
        assertTrue(executor.awaitTermination(30, TimeUnit.SECONDS));
        for (String collection : collections) {
          CollectionAdminRequest.deleteCollection(collection).process(cluster.getSolrClient());
        }
      } finally {
        requestLog.getQueue().clear();
        requestLog.close();
      }
    }
  }

  @Test
  public void testV1OuterHandlerRegistersInstallOnce() throws Exception {
    List<String> collections = new ArrayList<>();
    ExecutorService executor =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("v1-install"));
    try {
      String source = createCollection("v1InstallSource", collections);
      cluster.getSolrClient().add(source, sdoc("id", "installed-document", "val_s", "witness"));
      cluster.getSolrClient().commit(source);
      Replica sourceReplica = getCollectionState(source).getSlice("shard1").getLeader();
      JettySolrRunner node = cluster.getReplicaJetty(sourceReplica);
      URI backup = copyIndex(node, sourceReplica.getCoreName());
      String target = createCollection("v1InstallTarget", collections);
      CollectionAdminRequest.modifyCollection(target, Map.of("readOnly", true))
          .process(cluster.getSolrClient());
      Replica replica = getCollectionState(target).getSlice("shard1").getLeader();
      assertEquals(node, cluster.getReplicaJetty(replica));
      String id = "v1-install-" + random().nextLong();
      var requestParams =
          params(
              "action",
              "INSTALLCOREDATA",
              "core",
              replica.getCoreName(),
              "location",
              backup.toString(),
              "repository",
              REPOSITORY,
              "async",
              id);
      CountDownLatch entered = new CountDownLatch(1);
      CountDownLatch release = new CountDownLatch(1);
      BarrierRepository.entered = entered;
      BarrierRepository.release = release;
      BarrierRepository.fail = false;
      try {
        Future<?> request =
            executor.submit(
                () -> {
                  new GenericSolrRequest(
                          org.apache.solr.client.solrj.SolrRequest.METHOD.GET,
                          "/admin/cores",
                          requestParams)
                      .process(node.getSolrClient());
                  return null;
                });
        request.get(20, TimeUnit.SECONDS);
        assertTrue("V1 task did not enter restore", entered.await(20, TimeUnit.SECONDS));
        assertEquals(
            "running", new NodeApi.GetCommandStatus(id).process(node.getSolrClient()).status);
        assertNotNull(
            node.getCoreContainer()
                .getMultiCoreHandler()
                .getCoreAdminAsyncTracker()
                .getAsyncRequestForStatus(id));
        SolrException duplicate =
            expectThrows(
                SolrException.class,
                () ->
                    new GenericSolrRequest(
                            org.apache.solr.client.solrj.SolrRequest.METHOD.GET,
                            "/admin/cores",
                            requestParams)
                        .process(node.getSolrClient()));
        assertTrue(duplicate.getMessage().contains("Duplicate request"));
      } finally {
        release.countDown();
      }
      new TimeOut(20, TimeUnit.SECONDS, TimeSource.NANO_TIME)
          .waitFor(
              "V1 install task did not complete",
              () -> {
                try {
                  return "completed"
                      .equals(
                          new NodeApi.GetCommandStatus(id).process(node.getSolrClient()).status);
                } catch (Exception e) {
                  throw new AssertionError(e);
                }
              });
      assertEquals(1, countDocuments(target));
    } finally {
      if (BarrierRepository.release != null) BarrierRepository.release.countDown();
      BarrierRepository.entered = null;
      BarrierRepository.release = null;
      BarrierRepository.fail = false;
      executor.shutdownNow();
      assertTrue(executor.awaitTermination(30, TimeUnit.SECONDS));
      for (String collection : collections) {
        CollectionAdminRequest.deleteCollection(collection).process(cluster.getSolrClient());
      }
    }
  }

  private String createCollection(String name, List<String> collections) throws Exception {
    CollectionAdminRequest.createCollection(name, "conf", 1, 1).process(cluster.getSolrClient());
    collections.add(name);
    cluster.waitForActiveCollection(name, 1, 1);
    return name;
  }

  private URI copyIndex(JettySolrRunner node, String coreName) throws Exception {
    var container = node.getCoreContainer();
    try (BackupRepository repository = container.newBackupRepository(REPOSITORY);
        var core = container.getCore(coreName)) {
      URI dest =
          repository.createDirectoryURI(Files.createTempDirectory(backupDir, "copy-").toString());
      Directory dir =
          core.getDirectoryFactory()
              .get(
                  core.getIndexDir(),
                  DirectoryFactory.DirContext.DEFAULT,
                  core.getSolrConfig().indexConfig.lockType);
      try {
        for (String file : dir.listAll()) {
          if (!file.equals("write.lock")) repository.copyFileFrom(dir, file, dest);
        }
      } finally {
        core.getDirectoryFactory().release(dir);
      }
      return dest;
    }
  }

  private long countDocuments(String collection) throws Exception {
    return cluster
        .getSolrClient()
        .query(collection, params("q", "id:installed-document"))
        .getResults()
        .getNumFound();
  }
}
