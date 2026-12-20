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
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.solrj.impl.CloudSolrClient;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.jetty.HttpListenerFactory.RequestResponseListener;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.params.CommonParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.params.ShardParams;
import org.apache.solr.embedded.JettySolrRunner;
import org.apache.solr.util.SocketProxy;
import org.eclipse.jetty.client.Request;
import org.eclipse.jetty.client.Result;
import org.junit.Test;

/** Measures endpoint attempts and direct RTG across a real recovery-test proxy cut. */
@SuppressSSL
public class RecoveryRoutingObservationTest extends RecoveryAfterSoftCommitTest {
  private static final AtomicInteger NEXT_ID = new AtomicInteger(10_000);

  @Test
  public void testProbeAnyReplicaReusedCut() throws Exception {
    observe(false, false, true);
  }

  @Test
  public void testProbeAnyReplicaFreshCut() throws Exception {
    observe(false, true, true);
  }

  @Test
  public void testProbeLeaderFirstReusedCut() throws Exception {
    observe(true, false, true);
  }

  @Test
  public void testProbeLeaderFirstFreshCut() throws Exception {
    observe(true, true, true);
  }

  @Test
  public void testProbeAnyReplicaReusedUncut() throws Exception {
    observe(false, false, false);
  }

  @Test
  public void testProbeAnyReplicaFreshUncut() throws Exception {
    observe(false, true, false);
  }

  @Test
  public void testProbeLeaderFirstReusedUncut() throws Exception {
    observe(true, false, false);
  }

  @Test
  public void testProbeLeaderFirstFreshUncut() throws Exception {
    observe(true, true, false);
  }

  @Test
  public void testCloudDropOnCommit() throws Exception {
    waitForRecoveriesToFinish(DEFAULT_COLLECTION, true);
    Replica follower = ensureAllReplicasAreActive(DEFAULT_COLLECTION, "shard1", 1, 2, 30).get(0);
    SocketProxy proxy = getProxyForReplica(follower);
    Traffic traffic = new Traffic();
    try (CloudSolrClient client = newClient(false, traffic)) {
      Replica leader =
          client.getClusterStateProvider().getCollection(DEFAULT_COLLECTION).getLeader("shard1");
      assertNotEquals(leader.getName(), follower.getName());
      client.request(update(nextId(), follower));
      assertFirstAttempt(follower, traffic);
      traffic.attempts.clear();
      String id = nextId();
      traffic.drop = proxy;
      Exception failure = null;
      proxy.pause();
      try {
        client.request(update(id, follower));
      } catch (Exception e) {
        failure = e;
      } finally {
        // Also release parked pumps if no request reached the commit callback.
        traffic.drop = null;
        if (!traffic.closed.get()) closePaused(proxy);
        proxy.reopen();
      }
      SolrDocument found = readLeaderDirectly(leader, id);
      System.out.printf(
          Locale.ROOT,
          "CLOUD_COMMIT_CUT id=%s attempts=%s closed=%s failure=%s leaderRtg=%s%n",
          id,
          traffic.attempts,
          traffic.closed,
          failure,
          found);
      if (failure != null) failure.printStackTrace(System.out);
      assertFirstAttempt(follower, traffic);
      assertTrue("No commit-triggered disconnect", traffic.closed.get());
      if (failure == null) {
        assertNotNull("Successful add must reach the leader", found);
        assertEquals(id, found.getFieldValue("id"));
      }
    }
  }

  private static void closePaused(SocketProxy proxy) {
    var paused = List.copyOf(proxy.connections);
    proxy.close();
    paused.forEach(SocketProxy.Bridge::goOn);
  }

  @Test
  public void testRandomizedAnyReplicaCut() throws Exception {
    waitForRecoveriesToFinish(DEFAULT_COLLECTION, true);
    Replica follower = ensureAllReplicasAreActive(DEFAULT_COLLECTION, "shard1", 1, 2, 30).get(0);
    SocketProxy proxy = getProxyForReplica(follower);
    Traffic traffic = new Traffic();
    try (CloudSolrClient client = newClient(false, traffic)) {
      Replica leader =
          client.getClusterStateProvider().getCollection(DEFAULT_COLLECTION).getLeader("shard1");
      assertNotEquals(leader.getName(), follower.getName());
      client.request(update(nextId(), follower));
      assertFirstAttempt(follower, traffic);
      traffic.attempts.clear();
      String id = nextId();
      UpdateRequest req = new UpdateRequest().add(new SolrInputDocument("id", id));
      Exception failure = null;
      proxy.close();
      try {
        client.request(req);
      } catch (Exception e) {
        failure = e;
      } finally {
        proxy.reopen();
      }
      SolrDocument found = readLeaderDirectly(leader, id);
      System.out.printf(
          Locale.ROOT,
          "CLOUD_RANDOM_CUT id=%s cut=%s attempts=%s failure=%s leaderRtg=%s%n",
          id,
          follower.getBaseUrl(),
          traffic.attempts,
          failure,
          found);
      if (failure != null) failure.printStackTrace(System.out);
      assertFalse(traffic.attempts.isEmpty());
      if (failure == null) {
        assertNotNull(found);
        assertEquals(id, found.getFieldValue("id"));
      }
    }
  }

  private void observe(boolean leaderFirst, boolean fresh, boolean cut) throws Exception {
    waitForRecoveriesToFinish(DEFAULT_COLLECTION, true);
    Replica follower = ensureAllReplicasAreActive(DEFAULT_COLLECTION, "shard1", 1, 2, 30).get(0);
    SocketProxy followerProxy = getProxyForReplica(follower);
    Traffic warmTraffic = new Traffic();
    Traffic traffic = fresh ? new Traffic() : warmTraffic;
    try (CloudSolrClient warmed = newClient(leaderFirst, warmTraffic)) {
      Replica leader =
          warmed.getClusterStateProvider().getCollection(DEFAULT_COLLECTION).getLeader("shard1");
      assertNotNull(leader);
      Replica expectedFirst = leaderFirst ? leader : follower;
      for (int i = 0; i < 3; i++) {
        warmTraffic.attempts.clear();
        warmed.request(update(nextId(), follower));
        assertFirstAttempt(expectedFirst, warmTraffic);
      }
      warmed.request(new UpdateRequest().setAction(UpdateRequest.ACTION.COMMIT, true, true, true));
      warmTraffic.attempts.clear();

      String id = nextId();
      if (cut) {
        followerProxy.close();
      }
      try (CloudSolrClient cold = fresh ? newClient(leaderFirst, traffic) : null) {
        CloudSolrClient writer = fresh ? cold : warmed;
        Exception failure = null;
        try {
          writer.request(update(id, follower));
        } catch (Exception e) {
          failure = e;
        }
        SolrDocument observed = readLeaderDirectly(leader, id);
        List<URI> attempts = List.copyOf(traffic.attempts);
        System.out.printf(
            Locale.ROOT,
            "RECOVERY_OBSERVATION leaderFirst=%s fresh=%s cut=%s id=%s expectedFirst=%s "
                + "attempts=%s additionalAttempts=%d callerFailure=%s leaderRtg=%s%n",
            leaderFirst,
            fresh,
            cut,
            id,
            expectedFirst.getCoreUrl(),
            attempts,
            Math.max(0, attempts.size() - 1),
            failure,
            observed);
        if (failure != null) {
          failure.printStackTrace(System.out);
        }
        assertFirstAttempt(expectedFirst, traffic);
        if (!cut || leaderFirst) {
          assertNull("Control write must reach the leader", failure);
        }
        if (failure == null) {
          assertNotNull("A successful write must be visible before replay", observed);
          assertEquals(id, observed.getFieldValue("id"));
        }
      } finally {
        if (cut) {
          followerProxy.reopen();
        }
      }
    }
    ensureAllReplicasAreActive(DEFAULT_COLLECTION, "shard1", 1, 2, 30);
  }

  private CloudSolrClient newClient(boolean leaderFirst, Traffic traffic) {
    CloudSolrClient.Builder builder =
        new CloudSolrClient.Builder(zkServer.getZkAddress())
            .withDefaultCollection(DEFAULT_COLLECTION)
            .withParallelUpdates(false)
            .withHttpClientBuilder(
                new HttpJettySolrClient.Builder()
                    .withConnectionTimeout(10, TimeUnit.SECONDS)
                    .withIdleTimeout(60, TimeUnit.SECONDS)
                    .withListenerFactories(List.of(traffic::newListener)));
    if (leaderFirst) {
      builder.sendUpdatesOnlyToShardLeaders().sendDirectUpdatesToShardLeadersOnly();
    } else {
      builder.sendUpdatesToAnyReplica().sendDirectUpdatesToAnyShardReplica();
    }
    return builder.build();
  }

  private SolrDocument readLeaderDirectly(Replica leader, String id) throws Exception {
    SocketProxy leaderProxy = getProxyForReplica(leader);
    JettySolrRunner leaderJetty =
        jettys.stream().filter(jetty -> jetty.getProxy() == leaderProxy).findFirst().orElseThrow();
    try (HttpJettySolrClient direct =
        new HttpJettySolrClient.Builder(leaderJetty.getBaseUrl() + "/" + leader.getCoreName())
            .withIdleTimeout(10, TimeUnit.SECONDS)
            .build()) {
      return direct.getById(id, new ModifiableSolrParams().set(CommonParams.DISTRIB, false));
    }
  }

  private static UpdateRequest update(String id, Replica preferred) {
    SolrInputDocument document = new SolrInputDocument();
    document.addField("id", id);
    document.addField("a_t", "recovery_probe_" + id);
    UpdateRequest update = new UpdateRequest();
    update.setParam(ShardParams.SHARDS_PREFERENCE, "replica.location:" + preferred.getBaseUrl());
    update.add(document);
    return update;
  }

  private static String nextId() {
    return Integer.toString(NEXT_ID.getAndIncrement());
  }

  private static void assertFirstAttempt(Replica expected, Traffic traffic) {
    URI endpoint = traffic.attempts.peek();
    assertNotNull("No HTTP update attempt was observed", endpoint);
    assertEquals(URI.create(expected.getBaseUrl()).getPort(), endpoint.getPort());
  }

  private static class Traffic {
    private volatile SocketProxy drop;
    private final AtomicBoolean closed = new AtomicBoolean();
    private final Queue<URI> attempts = new ConcurrentLinkedQueue<>();

    private RequestResponseListener newListener() {
      return new RequestResponseListener() {
        @Override
        public void onQueued(Request request) {
          URI target = request.getURI();
          if (target.getPath().endsWith("/update")) {
            attempts.add(target);
            SocketProxy proxy = drop;
            if (proxy != null && target.getPort() == proxy.getUrl().getPort()) {
              request.onRequestCommit(
                  written -> {
                    if (closed.compareAndSet(false, true)) closePaused(proxy);
                  });
            }
            System.out.println("RECOVERY_ATTEMPT target=" + target);
          }
        }

        @Override
        public void onComplete(Result result) {
          URI target = result.getRequest().getURI();
          if (target.getPath().endsWith("/update")) {
            System.out.println(
                "RECOVERY_COMPLETION target="
                    + target
                    + " requestFailure="
                    + result.getRequestFailure()
                    + " responseFailure="
                    + result.getResponseFailure());
          }
        }
      };
    }
  }
}
