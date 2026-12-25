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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.cloud.ClusterState;
import org.apache.solr.common.cloud.DocCollection;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.cloud.Slice;

/**
 * Fixed targets and execution order for one upgrade. Check liveness against fresh cluster state.
 */
final class UpgradePlan {
  private final String collectionName;
  private final Map<String, String> topology;
  private final List<ShardPlan> shards;

  UpgradePlan(ClusterState state, String collectionName) {
    this.collectionName = collectionName;
    DocCollection collection = requireHealthyCollection(state, collectionName);
    topology = Map.copyOf(topology(collection));
    shards = collection.getSlices().stream().map(ShardPlan::create).toList();
  }

  List<ShardPlan> shards() {
    return shards;
  }

  // Do not retain Replica instances, which can reflect later per-replica state updates.
  record Target(String name, String nodeName, String coreName, Replica.Type type) {
    static Target of(Replica replica) {
      return new Target(
          replica.getName(), replica.getNodeName(), replica.getCoreName(), replica.getType());
    }
  }

  record ShardPlan(String shardName, List<Target> writers, List<Target> replicas) {
    ShardPlan {
      writers = List.copyOf(writers);
      replicas = List.copyOf(replicas);
    }

    static ShardPlan create(Slice shard) {
      Replica leader = shard.getLeader();
      if (leader == null || !leader.getType().leaderEligible) {
        throw new SolrException(
            SolrException.ErrorCode.BAD_REQUEST,
            "Shard has no eligible leader: " + shard.getName());
      }
      List<Target> replicas = shard.getReplicas().stream().map(Target::of).toList();
      List<Target> writers = new ArrayList<>();
      writers.add(Target.of(leader));
      for (Target replica : replicas) {
        if (replica.type() == Replica.Type.NRT && !replica.name().equals(leader.getName())) {
          writers.add(replica);
        }
      }
      return new ShardPlan(shard.getName(), writers, replicas);
    }
  }

  // A failure on an unrelated shard must not prevent cleanup on an unchanged target.
  void requireStableRestorationTarget(ClusterState state, ShardPlan plan, Target target) {
    DocCollection collection = state.getCollectionOrNull(collectionName);
    Slice shard = collection == null ? null : collection.getSlice(plan.shardName());
    Replica leader = shard == null ? null : shard.getLeader();
    Replica current = shard == null ? null : shard.getReplica(target.name());
    if (shard == null
        || shard.getState() != Slice.State.ACTIVE
        || leader == null
        || !Target.of(leader).equals(plan.writers().getFirst())
        || !leader.isActive(state.getLiveNodes())
        || current == null
        || !current.isActive(state.getLiveNodes())
        || !Target.of(current).equals(target)) {
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR,
          "Shard or target changed before restoring merge policy on " + target.coreName());
    }
  }

  DocCollection requireUnchangedTopology(ClusterState state) {
    DocCollection current = requireHealthyCollection(state, collectionName);
    if (!topology(current).equals(topology)) {
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR,
          "Collection topology changed during UPGRADEINDEX. Inspect shardResults, core tasks and"
              + " replica state before taking further action.");
    }
    return current;
  }

  private static DocCollection requireHealthyCollection(ClusterState state, String name) {
    DocCollection collection = state.getCollectionOrNull(name);
    if (collection == null || collection.isReadOnly()) {
      throw new SolrException(
          SolrException.ErrorCode.BAD_REQUEST, "Collection is missing or read-only: " + name);
    }
    if (collection.getSlices().isEmpty()) {
      throw new SolrException(
          SolrException.ErrorCode.BAD_REQUEST, "Collection has no shards: " + name);
    }
    for (Slice shard : collection.getSlices()) {
      if (shard.getState() != Slice.State.ACTIVE || shard.getLeader() == null) {
        throw new SolrException(
            SolrException.ErrorCode.BAD_REQUEST,
            "Shard is inactive or has no leader: " + shard.getName());
      }
      for (Replica replica : shard.getReplicas()) {
        if (!replica.isActive(state.getLiveNodes())) {
          throw new SolrException(
              SolrException.ErrorCode.BAD_REQUEST, "Replica is not active: " + replica.getName());
        }
      }
    }
    return collection;
  }

  private static Map<String, String> topology(DocCollection collection) {
    Map<String, String> topology = new LinkedHashMap<>();
    for (Slice shard : collection.getSlices()) {
      topology.put("leader/" + shard.getName(), shard.getLeader().getName());
      for (Replica replica : shard.getReplicas()) {
        topology.put(
            "replica/" + shard.getName() + "/" + replica.getName(),
            replica.getNodeName() + "/" + replica.getCoreName() + "/" + replica.getType());
      }
    }
    return topology;
  }
}
