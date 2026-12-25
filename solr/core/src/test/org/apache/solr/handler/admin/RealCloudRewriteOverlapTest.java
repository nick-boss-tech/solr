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

import static org.hamcrest.CoreMatchers.containsString;

import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.commons.io.file.PathUtils;
import org.apache.lucene.index.FilterLeafReader;
import org.apache.lucene.index.MergePolicy;
import org.apache.lucene.index.SegmentReader;
import org.apache.lucene.tests.util.LuceneTestCase;
import org.apache.solr.client.api.model.GetClusterCommandStatusResponse.CommandStatus.RequestState;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.request.ClusterApi;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.CollectionsApi;
import org.apache.solr.client.solrj.request.GenericSolrRequest;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.cloud.MiniSolrCloudCluster;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.params.CoreAdminParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.apache.solr.core.SolrCore;
import org.apache.solr.handler.admin.RewriteBatchWitness.Timing;
import org.apache.solr.handler.admin.RewriteBatchWitness.Write;
import org.apache.solr.handler.admin.api.UpgradeCoreIndex;
import org.apache.solr.index.LatestVersionMergePolicy;
import org.apache.solr.response.SolrQueryResponse;
import org.apache.solr.search.SolrIndexSearcher;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Consumes the isolated Solr 9 backup described in dev-tools/real-upgrade/CLOUD-OVERLAP.md. */
@LuceneTestCase.SuppressCodecs({"SimpleText"})
@SolrCloudTestCase.NoPrs
public class RealCloudRewriteOverlapTest extends SolrCloudTestCase {
  private static final Logger log = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());
  private static final int SIZE = 150_000;
  private static final int WRITES = 24;
  private static Path backup;

  @BeforeClass
  public static void setupCluster() throws Exception {
    String source = System.getenv("SOLR_REAL_CLOUD_BACKUP");
    assumeTrue("Requires staged Solr 9 Cloud backup", source != null && !source.isBlank());
    Path input = Path.of(source);
    assertTrue(input.isAbsolute() && Files.isDirectory(input.resolve("fixture_backup")));
    backup = createTempDir("cloud-backup").toAbsolutePath();
    PathUtils.copyDirectory(input, backup);
    configureCluster(2)
        .withSolrXml(
            MiniSolrCloudCluster.DEFAULT_CLOUD_SOLR_XML.replace(
                "${solr.security.allow.paths:}",
                backup.toString().replace("&", "&amp;").replace("<", "&lt;")))
        .configure();
  }

  @After
  public void resetHook() {
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY = UpgradeCoreIndex::new;
  }

  private enum Arm {
    CONTROL,
    PAUSED,
    UNPAUSED
  }

  private record Target(int ordinal, String segment, String id, long version) {}

  private record Mutation(Target target, Write write, long newVersion) {}

  @Test
  public void testRealCloudOverlap() throws Exception {
    List<Target> reference = run(Arm.CONTROL, null);
    run(Arm.PAUSED, reference);
    run(Arm.UNPAUSED, reference);
  }

  private List<Target> run(Arm arm, List<Target> reference) throws Exception {
    String name = "old_cloud_" + arm.name().toLowerCase(Locale.ROOT);
    CollectionAdminRequest.restoreCollection(name, "fixture_backup")
        .setLocation(backup.toUri().toString())
        .setNrtReplicas(2)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(name, 1, 2);
    var slice = getCollectionState(name).getSlice("shard1");
    Replica leader = slice.getLeader();
    assertNotNull(leader);
    Replica follower =
        slice.getReplicas().stream()
            .filter(r -> !r.getName().equals(leader.getName()))
            .findFirst()
            .orElseThrow();
    assertNotEquals(leader.getNodeName(), follower.getNodeName());
    var replicas = List.of(leader, follower);
    Map<String, MergePolicy> policies = new HashMap<>();
    List<Target> targets = targets(leader);
    if (reference != null) assertEquals(reference, targets);
    assertEquals(targets, targets(follower));
    for (Replica replica : replicas) {
      assertEquals(Replica.Type.NRT, replica.getType());
      assertFalse(upgraded(replica));
      MergePolicy policy = policy(replica);
      assertFalse(policy instanceof LatestVersionMergePolicy);
      policies.put(replica.getCoreName(), policy);
    }

    String runId = UUID.randomUUID().toString();
    RewriteBatchWitness trace = new RewriteBatchWitness(runId, SIZE);
    CountDownLatch entered = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    AtomicBoolean first = new AtomicBoolean();
    // Count completed leader batches, or acknowledged writes in the no-upgrade control.
    var progress = new AtomicInteger();
    List<Mutation> writes;
    if (arm != Arm.CONTROL) {
      UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
          (container, tracker, req, rsp) ->
              new UpgradeCoreIndex(container, tracker, req, rsp) {
                private boolean monitored(SolrCore core) {
                  return core.getName().equals(leader.getCoreName());
                }

                @Override
                protected void beforeReindexPass(
                    SolrCore core, int pass, SolrIndexSearcher passReader) {
                  if (!monitored(core)) return;
                  if (pass != 1)
                    throw new IllegalStateException("Expected exactly one leader pass");
                  try {
                    if (!targets.equals(readTargets(passReader))) {
                      throw new IllegalStateException("Old target versions changed before pass");
                    }
                  } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                  }
                }

                @Override
                protected void afterReindexAttempt(SolrCore core, int docId, int inBatch) {
                  if (monitored(core)) trace.returned(docId, inBatch, System.nanoTime());
                }

                @Override
                protected void duringReindexBatch(SolrCore core) {
                  if (!monitored(core) || !first.compareAndSet(false, true)) return;
                  entered.countDown();
                  if (arm != Arm.PAUSED) return;
                  try {
                    if (!release.await(30, TimeUnit.SECONDS))
                      throw new IllegalStateException("No writer");
                  } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                  }
                }

                @Override
                protected void afterReindexBatch(SolrCore core) {
                  if (monitored(core)) {
                    trace.finished(System.nanoTime());
                    progress.incrementAndGet();
                  }
                }
              };
    }

    try (var writer = connect(leader);
        var observer = connect(follower);
        var reader = connect(follower);
        var searches = new SearchTraffic(reader, follower.getCoreName(), progress, arm)) {
      searches.awaitReady();
      // Establish the direct writer connection before the first batch.
      assertNotNull(writer.getById(name, targets.get(0).id()));
      if (arm != Arm.CONTROL) {
        var request = new CollectionsApi.UpgradeCollectionIndex(name);
        request.setAsync(runId);
        assertEquals(runId, request.process(writer).requestId);
        assertTrue("Missing first batch", entered.await(60, TimeUnit.SECONDS));
      }
      writes = writeTargets(writer, name, runId, targets, release, searches);
      if (arm != Arm.CONTROL) awaitRetained(observer, runId);
    } finally {
      release.countDown();
      resetHook();
    }
    if (arm == Arm.CONTROL) cluster.getSolrClient().commit(name);
    assertEquals(
        leader.getName(), getCollectionState(name).getSlice("shard1").getLeader().getName());
    verifyReplicas(replicas, policies, writes, arm);
    verifyObservations(arm, trace, targets, writes);
    CollectionAdminRequest.deleteCollection(name).process(cluster.getSolrClient());
    return targets;
  }

  private static void verifyReplicas(
      List<Replica> replicas, Map<String, MergePolicy> policies, List<Mutation> writes, Arm arm)
      throws Exception {
    long[] versions = null;
    for (Replica replica : replicas) {
      assertSame(policies.get(replica.getCoreName()), policy(replica));
      assertEquals(arm != Arm.CONTROL, upgraded(replica));
      long[] current = verifyEffects(replica, writes, arm);
      if (versions != null) assertArrayEquals(versions, current);
      versions = current;
    }
  }

  private static HttpJettySolrClient connect(Replica replica) {
    return new HttpJettySolrClient.Builder(cluster.getReplicaJetty(replica).getBaseUrl().toString())
        .withConnectionTimeout(5, TimeUnit.SECONDS)
        .withRequestTimeout(15, TimeUnit.SECONDS)
        .build();
  }

  /** One independent, rate-limited follower query at a time, including during status polling. */
  private static final class SearchTraffic implements AutoCloseable {
    private static final int WAIT_SECONDS = 20; // Allow one 15-second request to finish.
    // Bound even a lost stop signal. Include setup, submission, writes and both observation waits.
    private static final long MAX_NANOS =
        TimeUnit.SECONDS.toNanos(15L * (WRITES + 3) + 60 + 210 + WAIT_SECONDS);
    private final ExecutorService executor =
        ExecutorUtil.newMDCAwareSingleThreadExecutor(new SolrNamedThreadFactory("rewrite-search"));
    private final CountDownLatch stop = new CountDownLatch(1);
    private final CompletableFuture<Void> ready = new CompletableFuture<>();
    private final CompletableFuture<Void> controlSample = new CompletableFuture<>();
    private final AtomicInteger progress;
    private final Arm arm;
    private final Future<?> task;

    SearchTraffic(SolrClient reader, String core, AtomicInteger progress, Arm arm) {
      this.progress = progress;
      this.arm = arm;
      task =
          executor.submit(
              () -> {
                try {
                  observe(reader, core);
                } catch (Exception | AssertionError failure) {
                  ready.completeExceptionally(failure);
                  controlSample.completeExceptionally(failure);
                  throw failure;
                }
                return null;
              });
    }

    void awaitReady() throws Exception {
      ready.get(WAIT_SECONDS, TimeUnit.SECONDS);
    }

    void acknowledged() throws Exception {
      // The entire no-upgrade burst can finish before the next query. Pace only that control.
      if (arm == Arm.CONTROL && progress.incrementAndGet() == 1) {
        controlSample.get(WAIT_SECONDS, TimeUnit.SECONDS);
      }
    }

    private void observe(SolrClient reader, String core) throws Exception {
      var params = new ModifiableSolrParams().set("q", "*:*").set("rows", 0).set("distrib", false);
      long start = System.nanoTime();
      int searches = 0;
      int firstEnd = -1;
      do {
        assertTrue("Follower search deadline exceeded", System.nanoTime() - start < MAX_NANOS);
        int before = progress.get();
        var result = reader.query(core, params);
        int after = progress.get();
        assertEquals(0, result.getStatus());
        assertTrue(SolrQueryResponse.haveCompleteResults(result.getResponseHeader()));
        long found = result.getResults().getNumFound();
        assertTrue("Unexpected follower count: " + found, found == SIZE || found == SIZE - 1);
        if (before > 0 && firstEnd < 0) {
          firstEnd = after;
          if (arm == Arm.CONTROL) controlSample.complete(null);
        }
        searches++;
        if (searches == 1) {
          assertEquals(SIZE, found);
          ready.complete(null);
        }
      } while (!stop.await(20, TimeUnit.MILLISECONDS));

      // A complete query must fall between two distinct completions. This does not establish
      // movement within a single batch, which is checked independently for the writes.
      int total = progress.get();
      if (log.isInfoEnabled()) {
        log.info("U6 arm={} searches={} firstEnd={} progress={}", arm, searches, firstEnd, total);
      }
      assertTrue(
          "INCONCLUSIVE: no search bracketed by progress in " + arm,
          firstEnd > 0 && firstEnd < total);
    }

    @Override
    public void close() {
      stop.countDown();
      try {
        task.get(WAIT_SECONDS, TimeUnit.SECONDS);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new AssertionError("Interrupted waiting for follower searches", e);
      } catch (ExecutionException | TimeoutException e) {
        throw new AssertionError("Follower searches failed", e);
      } finally {
        ExecutorUtil.shutdownNowAndAwaitTermination(executor);
      }
    }
  }

  private static List<Mutation> writeTargets(
      SolrClient writer,
      String name,
      String runId,
      List<Target> targets,
      CountDownLatch release,
      SearchTraffic searches)
      throws Exception {
    List<Mutation> writes = new ArrayList<>();
    try {
      for (int i = 0; i < WRITES; i++) {
        writes.add(mutate(writer, name, runId, targets.get(i), i == WRITES - 1));
        searches.acknowledged();
        if (i == 0) release.countDown();
      }
      return writes;
    } finally {
      release.countDown();
    }
  }

  private static Mutation mutate(
      SolrClient writer, String name, String runId, Target target, boolean delete)
      throws Exception {
    var request = new UpdateRequest();
    request.setParam("versions", "true");
    if (delete) {
      request.deleteById(target.id(), target.version());
    } else {
      request.add(
          sdoc(
              "id",
              target.id(),
              "_version_",
              target.version(),
              "load_marker_s",
              Map.of("set", "frozen")));
    }
    long sent = System.nanoTime();
    var response = request.process(writer, name);
    long ack = System.nanoTime();
    assertEquals(0, response.getStatus());
    assertEquals(2, response.getResponseHeader().get("rf"));
    long newVersion = 0;
    if (!delete) {
      var adds = (NamedList<?>) response.getResponse().get("adds");
      assertEquals(1, adds.size());
      newVersion = ((Number) adds.get(target.id())).longValue();
      assertTrue(newVersion > 1 && newVersion != target.version());
    }
    return new Mutation(
        target, new Write(runId, target.ordinal(), target.version(), sent, ack), newVersion);
  }

  private static void awaitRetained(SolrClient observer, String id) throws Exception {
    long start = System.nanoTime();
    while (System.nanoTime() - start < TimeUnit.SECONDS.toNanos(210)) {
      var status = new ClusterApi.GetClusterCommandStatus(id).process(observer);
      assertNull(status.error);
      if (status.status.state == RequestState.COMPLETED) {
        Object details = status.unknownProperties().get("shardResults");
        assertNotNull(details);
        assertThat(String.valueOf(details), containsString("validatedReplicas"));
        var retained = new ClusterApi.GetClusterCommandStatus(id).process(observer);
        assertNull(retained.error);
        assertEquals(RequestState.COMPLETED, retained.status.state);
        assertEquals(details, retained.unknownProperties().get("shardResults"));
        return;
      }
      assertTrue(
          "Unexpected state for " + id + ": " + status.status.state,
          status.status.state == RequestState.RUNNING
              || status.status.state == RequestState.SUBMITTED);
      TimeUnit.MILLISECONDS.sleep(250);
    }
    fail("Timed out observing " + id);
  }

  private static boolean upgraded(Replica replica) throws Exception {
    var params = new ModifiableSolrParams();
    params.set(CoreAdminParams.ACTION, "UPGRADEINDEX");
    params.set(CoreAdminParams.CORE, replica.getCoreName());
    params.set("checkOnly", true);
    var check =
        cluster
            .getReplicaJetty(replica)
            .getSolrClient()
            .request(
                new GenericSolrRequest(
                    SolrRequest.METHOD.GET,
                    "/admin/cores",
                    SolrRequest.SolrRequestType.ADMIN,
                    params));
    int eligible = ((Number) check.get("numSegmentsEligibleForUpgrade")).intValue();
    assertTrue(eligible >= 0);
    assertEquals(Boolean.valueOf(eligible == 0), check.get("indexUpgraded"));
    return eligible == 0;
  }

  private static SolrCore openCore(Replica replica) {
    return cluster.getReplicaJetty(replica).getCoreContainer().getCore(replica.getCoreName());
  }

  private static MergePolicy policy(Replica replica) throws Exception {
    try (var core = openCore(replica)) {
      var writer = core.getSolrCoreState().getIndexWriter(core);
      try {
        return writer.get().getConfig().getMergePolicy();
      } finally {
        writer.decref();
      }
    }
  }

  private static List<Target> targets(Replica replica) throws Exception {
    try (var core = openCore(replica)) {
      return core.withSearcher(RealCloudRewriteOverlapTest::readTargets);
    }
  }

  // Take distinct IDs from the end of the actual pass order, independent of producer flush order.
  private static List<Target> readTargets(SolrIndexSearcher searcher) throws IOException {
    var reader = searcher.getIndexReader();
    assertEquals(SIZE, reader.numDocs());
    assertEquals(SIZE, reader.maxDoc());
    List<Target> selected = new ArrayList<>();
    for (var leaf : reader.leaves()) {
      var segment = (SegmentReader) FilterLeafReader.unwrap(leaf.reader());
      var info = segment.getSegmentInfo().info;
      assertEquals(9, info.getVersion().major);
      assertNotNull(info.getMinVersion());
      assertEquals(9, info.getMinVersion().major);
      String segmentId = HexFormat.of().formatHex(info.getId());
      var versions = leaf.reader().getNumericDocValues("_version_");
      var fields = leaf.reader().storedFields();
      int from = Math.max(0, SIZE - WRITES - leaf.docBase);
      for (int i = from; i < leaf.reader().maxDoc(); i++) {
        String id = fields.document(i).get("id");
        assertNotNull(id);
        assertTrue(versions.advanceExact(i));
        long version = versions.longValue();
        assertTrue(version > 1);
        selected.add(new Target(leaf.docBase + i, segmentId, id, version));
      }
    }
    assertEquals(WRITES, selected.size());
    assertEquals(WRITES, selected.stream().map(Target::id).distinct().count());
    return selected;
  }

  /** Compare all live IDs, preserved fields and exact acknowledged versions on each copy. */
  private static long[] verifyEffects(Replica replica, List<Mutation> writes, Arm arm)
      throws Exception {
    var updated = new HashMap<String, Long>();
    for (Mutation write : writes) {
      assertNull(updated.put(write.target().id(), write.newVersion()));
    }
    String deleted = writes.getLast().target().id();
    try (var core = openCore(replica)) {
      return core.withSearcher(
          searcher -> {
            var reader = searcher.getIndexReader();
            assertEquals(SIZE - 1, reader.numDocs());
            long[] actual = new long[SIZE];
            for (var leaf : reader.leaves()) {
              var segment = (SegmentReader) FilterLeafReader.unwrap(leaf.reader());
              if (arm != Arm.CONTROL && segment.numDocs() > 0) {
                var info = segment.getSegmentInfo().info;
                assertEquals(10, info.getVersion().major);
                assertNotNull(info.getMinVersion());
                assertEquals(10, info.getMinVersion().major);
              }
              var versions = leaf.reader().getNumericDocValues("_version_");
              var live = leaf.reader().getLiveDocs();
              var fields = leaf.reader().storedFields();
              for (int i = 0; i < leaf.reader().maxDoc(); i++) {
                if (live != null && !live.get(i)) continue;
                var doc = fields.document(i);
                String id = doc.get("id");
                assertNotEquals(deleted, id);
                int n = Math.toIntExact(doc.getField("load_count_l").numericValue().longValue());
                assertTrue(id, n >= 0 && n < SIZE);
                assertEquals(id, 0L, actual[n]);
                assertEquals(
                    String.format(Locale.ROOT, n < 20 ? "old_%04d" : "filler_%08d", n), id);
                String label = n < 20 ? "old" : "filler";
                assertEquals(id, label + "-" + n, doc.get("load_payload_s"));
                assertTrue(versions.advanceExact(i));
                actual[n] = versions.longValue();
                assertTrue(id, actual[n] > 1);
                Long expected = updated.get(id);
                assertEquals(id, expected == null ? label : "frozen", doc.get("load_marker_s"));
                if (expected != null) assertEquals(id, expected.longValue(), actual[n]);
              }
            }
            // SIZE - 1 distinct members of the original set and the deleted member is absent.
            return actual;
          });
    }
  }

  private static void verifyObservations(
      Arm arm, RewriteBatchWitness trace, List<Target> targets, List<Mutation> writes) {
    int old = 0;
    int moving = 0;
    int joint = 0;
    for (int i = 0; i < writes.size(); i++) {
      Write write = writes.get(i).write();
      boolean proven = trace.oldTargetProven(write, targets.get(i).version());
      Timing timing =
          trace.timing(
              write,
              movement -> {
                if (log.isInfoEnabled()) {
                  log.info(
                      "U6 arm={} targetOrdinal={} oldTarget={} {}",
                      arm,
                      write.ordinal(),
                      proven,
                      movement);
                }
              });
      if (arm == Arm.CONTROL) {
        assertEquals(Timing.UNKNOWN, timing);
        assertFalse(proven);
      } else {
        assertNotEquals("INCONCLUSIVE: incomplete leader trace", Timing.UNKNOWN, timing);
      }
      if (arm == Arm.PAUSED && i == 0) assertEquals(Timing.CONTAINED, timing);
      if (proven) old++;
      if (timing == Timing.MOVEMENT) {
        moving++;
        if (proven) joint++;
      }
    }
    if (log.isInfoEnabled()) {
      log.info(
          "U6 arm={} writes={} oldTargets={} moving={} joint={}",
          arm,
          writes.size(),
          old,
          moving,
          joint);
    }
    if (arm == Arm.UNPAUSED) {
      assertTrue(
          "INCONCLUSIVE: no acknowledged old-target write with observed movement", joint > 0);
    } else if (arm == Arm.PAUSED) {
      assertTrue(trace.oldTargetProven(writes.getFirst().write(), targets.getFirst().version()));
    }
  }
}
