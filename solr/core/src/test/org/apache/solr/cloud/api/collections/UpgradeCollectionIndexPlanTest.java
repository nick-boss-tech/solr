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
      var plan = UpgradeCollectionIndexCmd.ShardPlan.create(shard);
      assertEquals(scenario.getValue(), plan.writers());
      assertEquals(all, plan.replicas());
    }
    expectThrows(
        SolrException.class, () -> UpgradeCollectionIndexCmd.ShardPlan.create(shard(pull, all)));
    expectThrows(
        SolrException.class, () -> UpgradeCollectionIndexCmd.ShardPlan.create(shard(null, all)));
  }

  @Test
  public void testLeaderChangeWithStableReplicaMembership() {
    Replica first = replica("core_node1", Replica.Type.NRT, Replica.State.ACTIVE);
    Replica second = replica("core_node2", Replica.Type.TLOG, Replica.State.ACTIVE);
    Slice shard = shard(first, List.of(first, second));
    DocCollection collection = mock(DocCollection.class);
    when(collection.getSlices()).thenReturn(List.of(shard));
    Map<String, String> before = UpgradeCollectionIndexCmd.topology(collection);
    when(shard.getLeader()).thenReturn(second);
    assertNotEquals(before, UpgradeCollectionIndexCmd.topology(collection));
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
    Map<String, String> expected = UpgradeCollectionIndexCmd.topology(collection);
    assertSame(
        collection, UpgradeCollectionIndexCmd.requireUnchangedTopology(state, "books", expected));

    when(shard.getLeader()).thenReturn(follower);
    expectThrows(
        SolrException.class,
        () -> UpgradeCollectionIndexCmd.requireUnchangedTopology(state, "books", expected));
    when(shard.getLeader()).thenReturn(leader);
    Replica changedType = replica("follower", Replica.Type.PULL, Replica.State.ACTIVE);
    when(shard.getReplicas()).thenReturn(List.of(leader, changedType));
    expectThrows(
        SolrException.class,
        () -> UpgradeCollectionIndexCmd.requireUnchangedTopology(state, "books", expected));
    when(shard.getReplicas()).thenReturn(List.of(leader, follower));
    when(state.getLiveNodes()).thenReturn(Set.of("leader-node"));
    expectThrows(
        SolrException.class,
        () -> UpgradeCollectionIndexCmd.requireUnchangedTopology(state, "books", expected));
    when(state.getLiveNodes()).thenReturn(Set.of("leader-node", "follower-node"));
    Replica recovering = replica("follower", Replica.Type.TLOG, Replica.State.RECOVERING);
    when(shard.getReplicas()).thenReturn(List.of(leader, recovering));
    expectThrows(
        SolrException.class,
        () -> UpgradeCollectionIndexCmd.requireUnchangedTopology(state, "books", expected));
    when(shard.getReplicas()).thenReturn(List.of(leader, follower));
    when(shard.getState()).thenReturn(Slice.State.INACTIVE);
    expectThrows(
        SolrException.class,
        () -> UpgradeCollectionIndexCmd.requireUnchangedTopology(state, "books", expected));
    when(shard.getState()).thenReturn(Slice.State.ACTIVE);
    when(collection.isReadOnly()).thenReturn(true);
    expectThrows(
        SolrException.class,
        () -> UpgradeCollectionIndexCmd.requireUnchangedTopology(state, "books", expected));
    when(collection.isReadOnly()).thenReturn(false);
    when(shard.getLeader()).thenReturn(null);
    expectThrows(
        SolrException.class,
        () -> UpgradeCollectionIndexCmd.requireUnchangedTopology(state, "books", expected));
    when(collection.getSlices()).thenReturn(List.of());
    expectThrows(
        SolrException.class,
        () -> UpgradeCollectionIndexCmd.requireUnchangedTopology(state, "books", expected));
    when(state.getCollectionOrNull("books")).thenReturn(null);
    expectThrows(
        SolrException.class,
        () -> UpgradeCollectionIndexCmd.requireUnchangedTopology(state, "books", expected));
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
    var plan = UpgradeCollectionIndexCmd.ShardPlan.create(shard);
    // A different shard becomes inactive; neither restoration target has changed.
    Slice otherShard = mock(Slice.class);
    when(otherShard.getState()).thenReturn(Slice.State.INACTIVE);
    when(collection.getSlices()).thenReturn(List.of(shard, otherShard));
    List<Replica> sent = new ArrayList<>();
    Exception failure =
        UpgradeCollectionIndexCmd.restorePolicies(
            List.of(first, second),
            replica ->
                UpgradeCollectionIndexCmd.requireStableRestorationTarget(
                    state, "books", plan, replica),
            replica -> {
              sent.add(replica);
              when(shard.getReplica("second"))
                  .thenReturn(replica("second", Replica.Type.PULL, Replica.State.ACTIVE));
            });
    assertEquals(List.of(first), sent);
    assertNotNull(failure);
    assertTrue(failure.getMessage().contains("target changed"));
  }

  @Test
  public void testRestorationContinuesAndCollectsFailures() {
    Replica first = replica("first", Replica.Type.NRT, Replica.State.ACTIVE);
    Replica second = replica("second", Replica.Type.NRT, Replica.State.ACTIVE);
    Replica third = replica("third", Replica.Type.NRT, Replica.State.ACTIVE);
    List<Replica> attempted = new ArrayList<>();
    Exception failure =
        UpgradeCollectionIndexCmd.restorePolicies(
            List.of(first, second, third),
            replica -> {},
            replica -> {
              attempted.add(replica);
              if (replica != second) throw new IllegalStateException(replica.getName());
            });
    assertEquals(List.of(first, second, third), attempted);
    assertEquals("first", failure.getMessage());
    assertEquals(1, failure.getSuppressed().length);
    assertEquals("third", failure.getSuppressed()[0].getMessage());
    assertNull(
        UpgradeCollectionIndexCmd.restorePolicies(List.of(first), replica -> {}, replica -> {}));
    attempted.clear();
    int[] checks = {0};
    failure =
        UpgradeCollectionIndexCmd.restorePolicies(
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
