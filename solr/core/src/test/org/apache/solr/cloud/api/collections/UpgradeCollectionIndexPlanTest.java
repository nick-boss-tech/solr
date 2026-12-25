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
package org.apache.solr.cloud.api.collections;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.cloud.api.collections.UpgradePlan.ShardPlan;
import org.apache.solr.cloud.api.collections.UpgradePlan.Target;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.cloud.ClusterState;
import org.apache.solr.common.cloud.DocCollection;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.cloud.Slice;
import org.junit.BeforeClass;
import org.junit.Test;

public class UpgradeCollectionIndexPlanTest extends SolrTestCaseJ4 {
  @BeforeClass
  public static void checkMockito() {
    assumeWorkingMockito();
  }

  @Test
  public void testWriterRolesAndOrdering() {
    Replica nrt = replica("nrt", Replica.Type.NRT, Replica.State.ACTIVE);
    Replica otherNrt = replica("nrt2", Replica.Type.NRT, Replica.State.ACTIVE);
    Replica tlog = replica("tlog", Replica.Type.TLOG, Replica.State.ACTIVE);
    Replica pull = replica("pull", Replica.Type.PULL, Replica.State.ACTIVE);
    List<Replica> all = List.of(otherNrt, tlog, pull, nrt);
    for (var scenario :
        List.of(
            Map.entry(nrt, List.of(nrt, otherNrt)),
            Map.entry(tlog, List.of(tlog, otherNrt, nrt)))) {
      Slice shard = shard(scenario.getKey(), all);
      var plan = ShardPlan.create(shard);
      assertEquals(scenario.getValue().stream().map(Target::of).toList(), plan.writers());
      assertEquals(all.stream().map(Target::of).toList(), plan.replicas());
    }
    expectThrows(SolrException.class, () -> ShardPlan.create(shard(pull, all)));
    expectThrows(SolrException.class, () -> ShardPlan.create(shard(null, all)));
  }

  @Test
  public void testPlanFreezesOrderButRechecksMembership() {
    Replica leader = replica("leader", Replica.Type.TLOG, Replica.State.ACTIVE);
    Replica follower = replica("follower", Replica.Type.NRT, Replica.State.ACTIVE);
    Replica pull = replica("pull", Replica.Type.PULL, Replica.State.ACTIVE);
    List<Replica> copies = new ArrayList<>(List.of(pull, follower, leader));
    Slice shard = shard(leader, copies);
    DocCollection collection = mock(DocCollection.class);
    when(collection.getSlices()).thenReturn(List.of(shard));
    ClusterState state = mock(ClusterState.class);
    when(state.getCollectionOrNull("books")).thenReturn(collection);
    when(state.getLiveNodes()).thenReturn(Set.of("leader-node", "follower-node", "pull-node"));

    UpgradePlan plan = new UpgradePlan(state, "books");
    ShardPlan original = plan.shards().getFirst();
    expectThrows(UnsupportedOperationException.class, () -> plan.shards().clear());
    expectThrows(UnsupportedOperationException.class, () -> original.writers().clear());
    expectThrows(UnsupportedOperationException.class, () -> original.replicas().clear());
    copies.addLast(copies.removeFirst());
    assertSame(collection, plan.requireUnchangedTopology(state));
    copies.removeLast();
    expectThrows(SolrException.class, () -> plan.requireUnchangedTopology(state));
    assertEquals(List.of(Target.of(leader), Target.of(follower)), original.writers());
    assertEquals(
        List.of(Target.of(pull), Target.of(follower), Target.of(leader)), original.replicas());
  }

  @Test
  public void testLeaderChangeWithStableReplicaMembership() {
    Replica first = replica("core_node1", Replica.Type.NRT, Replica.State.ACTIVE);
    Replica second = replica("core_node2", Replica.Type.TLOG, Replica.State.ACTIVE);
    Slice shard = shard(first, List.of(first, second));
    DocCollection collection = mock(DocCollection.class);
    when(collection.getSlices()).thenReturn(List.of(shard));
    ClusterState state = mock(ClusterState.class);
    when(state.getCollectionOrNull("books")).thenReturn(collection);
    when(state.getLiveNodes()).thenReturn(Set.of("core_node1-node", "core_node2-node"));
    UpgradePlan plan = new UpgradePlan(state, "books");
    when(shard.getLeader()).thenReturn(second);
    assertEquals(Target.of(first), plan.shards().getFirst().writers().getFirst());
    SolrException failure =
        expectThrows(SolrException.class, () -> plan.requireUnchangedTopology(state));
    assertEquals(500, failure.code());
  }

  @Test
  public void testUnhealthyAndStaleTopologyRejected() {
    // The replica name must not overwrite the entry that identifies the elected leader.
    Replica leader = replica("leader", Replica.Type.NRT, Replica.State.ACTIVE);
    Replica follower = replica("follower", Replica.Type.TLOG, Replica.State.ACTIVE);
    Slice shard = shard(leader, List.of(leader, follower));
    DocCollection collection = mock(DocCollection.class);
    ClusterState state = mock(ClusterState.class);
    when(state.getCollectionOrNull("books")).thenReturn(collection);
    when(state.getLiveNodes()).thenReturn(Set.of("leader-node", "follower-node"));
    when(collection.getSlices()).thenReturn(List.of(shard));
    UpgradePlan plan = new UpgradePlan(state, "books");
    assertSame(collection, plan.requireUnchangedTopology(state));

    when(shard.getLeader()).thenReturn(follower);
    expectThrows(SolrException.class, () -> plan.requireUnchangedTopology(state));
    when(shard.getLeader()).thenReturn(leader);
    Replica changedType = replica("follower", Replica.Type.PULL, Replica.State.ACTIVE);
    when(shard.getReplicas()).thenReturn(List.of(leader, changedType));
    expectThrows(SolrException.class, () -> plan.requireUnchangedTopology(state));
    when(shard.getReplicas()).thenReturn(List.of(leader, follower));
    when(state.getLiveNodes()).thenReturn(Set.of("leader-node"));
    expectThrows(SolrException.class, () -> plan.requireUnchangedTopology(state));
    when(state.getLiveNodes()).thenReturn(Set.of("leader-node", "follower-node"));
    Replica recovering = replica("follower", Replica.Type.TLOG, Replica.State.RECOVERING);
    when(shard.getReplicas()).thenReturn(List.of(leader, recovering));
    expectThrows(SolrException.class, () -> plan.requireUnchangedTopology(state));
    when(shard.getReplicas()).thenReturn(List.of(leader, follower));
    when(shard.getState()).thenReturn(Slice.State.INACTIVE);
    expectThrows(SolrException.class, () -> plan.requireUnchangedTopology(state));
    when(shard.getState()).thenReturn(Slice.State.ACTIVE);
    when(collection.isReadOnly()).thenReturn(true);
    expectThrows(SolrException.class, () -> plan.requireUnchangedTopology(state));
    when(collection.isReadOnly()).thenReturn(false);
    when(shard.getLeader()).thenReturn(null);
    expectThrows(SolrException.class, () -> plan.requireUnchangedTopology(state));
    when(collection.getSlices()).thenReturn(List.of());
    expectThrows(SolrException.class, () -> plan.requireUnchangedTopology(state));
    when(state.getCollectionOrNull("books")).thenReturn(null);
    expectThrows(SolrException.class, () -> plan.requireUnchangedTopology(state));
  }

  @Test
  public void testRestorationIgnoresOtherShardAndRejectsChangedTarget() {
    Replica first = replica("first", Replica.Type.NRT, Replica.State.ACTIVE);
    Replica second = replica("second", Replica.Type.NRT, Replica.State.ACTIVE);
    Slice shard = shard(first, List.of(first, second));
    DocCollection collection = mock(DocCollection.class);
    ClusterState state = mock(ClusterState.class);
    when(state.getCollectionOrNull("books")).thenReturn(collection);
    when(state.getLiveNodes()).thenReturn(Set.of("first-node", "second-node"));
    when(collection.getSlices()).thenReturn(List.of(shard));
    when(collection.getSlice("shard1")).thenReturn(shard);
    when(shard.getReplica("first")).thenReturn(first);
    when(shard.getReplica("second")).thenReturn(second);
    UpgradePlan plan = new UpgradePlan(state, "books");
    ShardPlan original = plan.shards().getFirst();
    // A different shard becomes inactive; neither restoration target has changed.
    Slice otherShard = mock(Slice.class);
    when(otherShard.getState()).thenReturn(Slice.State.INACTIVE);
    when(collection.getSlices()).thenReturn(List.of(shard, otherShard));
    List<Target> sent = new ArrayList<>();
    Exception failure =
        UpgradeShardExecutor.restorePolicies(
            original.writers(),
            replica -> plan.requireStableRestorationTarget(state, original, replica),
            replica -> {
              sent.add(replica);
              when(shard.getReplica("second"))
                  .thenReturn(replica("second", Replica.Type.PULL, Replica.State.ACTIVE));
            });
    assertEquals(List.of(Target.of(first)), sent);
    assertNotNull(failure);
    assertTrue(failure.getMessage().contains("target changed"));
  }

  @Test
  public void testRestorationContinuesAndCollectsFailures() {
    Target first = Target.of(replica("first", Replica.Type.NRT, Replica.State.ACTIVE));
    Target second = Target.of(replica("second", Replica.Type.NRT, Replica.State.ACTIVE));
    Target third = Target.of(replica("third", Replica.Type.NRT, Replica.State.ACTIVE));
    List<Target> attempted = new ArrayList<>();
    Exception failure =
        UpgradeShardExecutor.restorePolicies(
            List.of(first, second, third),
            replica -> {},
            replica -> {
              attempted.add(replica);
              if (replica != second) throw new IllegalStateException(replica.name());
            });
    assertEquals(List.of(first, second, third), attempted);
    assertEquals("first", failure.getMessage());
    assertEquals(1, failure.getSuppressed().length);
    assertEquals("third", failure.getSuppressed()[0].getMessage());
    assertNull(UpgradeShardExecutor.restorePolicies(List.of(first), replica -> {}, replica -> {}));
    attempted.clear();
    int[] checks = {0};
    failure =
        UpgradeShardExecutor.restorePolicies(
            List.of(first, second, third),
            replica -> {
              if (++checks[0] != 2) throw new IllegalStateException("stale");
            },
            attempted::add);
    assertEquals(3, checks[0]);
    assertEquals(List.of(second), attempted);
    assertEquals("stale", failure.getMessage());
    assertEquals(1, failure.getSuppressed().length);
  }

  private static Slice shard(Replica leader, List<Replica> replicas) {
    Slice shard = mock(Slice.class);
    when(shard.getName()).thenReturn("shard1");
    when(shard.getState()).thenReturn(Slice.State.ACTIVE);
    when(shard.getLeader()).thenReturn(leader);
    when(shard.getReplicas()).thenReturn(replicas);
    return shard;
  }

  private static Replica replica(String name, Replica.Type type, Replica.State state) {
    return new Replica(
        name,
        name + "-node",
        "books",
        "shard1",
        name + "-core",
        state,
        type,
        Map.of("base_url", "http://localhost:8983/solr"));
  }
}
