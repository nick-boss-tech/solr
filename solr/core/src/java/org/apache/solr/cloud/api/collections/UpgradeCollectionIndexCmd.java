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

import static org.apache.solr.common.params.CommonAdminParams.ASYNC;
import static org.apache.solr.common.params.CommonParams.NAME;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.apache.solr.cloud.api.collections.CollectionHandlingUtils.ShardRequestTracker;
import org.apache.solr.cloud.api.collections.UpgradeShardState.Child;
import org.apache.solr.cloud.api.collections.UpgradeShardState.Phase;
import org.apache.solr.cloud.api.collections.UpgradeShardState.Policy;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.cloud.ClusterState;
import org.apache.solr.common.cloud.DocCollection;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.cloud.Slice;
import org.apache.solr.common.cloud.ZkNodeProps;
import org.apache.solr.common.params.CollectionAdminParams;
import org.apache.solr.common.params.CoreAdminParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.handler.component.ShardHandler;
import org.apache.solr.util.TestInjection;
import org.apache.solr.util.TimeOut;

/** Coordinates an online rewrite of old-format segments in a SolrCloud collection. */
public class UpgradeCollectionIndexCmd implements CollApiCmds.CollectionApiCommand {
  public static final String REPLICA_CONVERGENCE_TIMEOUT_SECS_PARAM =
      "replicaConvergenceTimeoutSecs";
  private static final int DEFAULT_CONVERGENCE_TIMEOUT_SECS = 1800;
  private static final long POLL_INTERVAL_MS = TimeUnit.SECONDS.toMillis(5);
  private static final String POLICY_PARAM = "latestVersionMergePolicy";
  private final CollectionCommandContext ccc;

  public UpgradeCollectionIndexCmd(CollectionCommandContext ccc) {
    this.ccc = ccc;
  }

  @Override
  public void call(AdminCmdContext context, ZkNodeProps message, NamedList<Object> results)
      throws Exception {
    String collectionName = message.getStr(NAME);
    assert TestInjection.injectUpgradeCommandStart(collectionName, context.getAsyncId());
    if (collectionName == null || collectionName.isBlank()) {
      throw new SolrException(SolrException.ErrorCode.BAD_REQUEST, "Collection name is required");
    }
    if (context.getAsyncId() == null) {
      throw new SolrException(SolrException.ErrorCode.BAD_REQUEST, "UPGRADEINDEX requires async");
    }
    if (message.getBool(CollectionAdminParams.FOLLOW_ALIASES, false)) {
      throw new SolrException(SolrException.ErrorCode.BAD_REQUEST, "Aliases are not supported");
    }
    int timeoutSecs =
        message.getInt(REPLICA_CONVERGENCE_TIMEOUT_SECS_PARAM, DEFAULT_CONVERGENCE_TIMEOUT_SECS);
    if (timeoutSecs <= 0) {
      throw new SolrException(
          SolrException.ErrorCode.BAD_REQUEST, "replicaConvergenceTimeoutSecs must be positive");
    }

    ClusterState state = ccc.getZkStateReader().getClusterState();
    DocCollection collection = requireHealthyCollection(state, collectionName);
    Map<String, String> topology = topology(collection);
    String owner = UUID.randomUUID().toString();
    List<UpgradeShardState> shards =
        collection.getSlices().stream()
            .map(slice -> new UpgradeShardState(ShardPlan.create(slice), owner))
            .toList();
    try {
      // Older cores ignore an owner parameter on enable. Detect them without changing any policy.
      for (UpgradeShardState shard : shards) {
        for (Replica replica : shard.plan.writers()) {
          requireUnchangedTopology(collectionName, topology);
          var params = upgradeParams(replica);
          params.set("checkOnly", true);
          params.set("checkPolicyOwnership", true);
          var response = send(context, replica, params, null);
          if (!Boolean.TRUE.equals(response.get("latestVersionMergePolicyOwnerSupported"))) {
            throw new SolrException(
                SolrException.ErrorCode.BAD_REQUEST,
                "Cannot verify merge policy ownership support on " + replica.getCoreName());
          }
        }
      }
      for (UpgradeShardState shard : shards) {
        requireUnchangedTopology(collectionName, topology);
        upgradeShard(context, collectionName, shard, topology, timeoutSecs);
      }
      requireUnchangedTopology(collectionName, topology);
    } finally {
      // Both runners add the primary exception to these same results on failure.
      Map<String, Object> shardResults = new LinkedHashMap<>();
      for (UpgradeShardState shard : shards) {
        shardResults.put(shard.plan.shardName(), shard.result());
      }
      results.add("shardResults", shardResults);
    }
  }

  private void upgradeShard(
      AdminCmdContext context,
      String collectionName,
      UpgradeShardState shard,
      Map<String, String> topology,
      int timeoutSecs)
      throws Exception {
    ShardPlan plan = shard.plan;
    try {
      shard.phase = Phase.PROTECT;
      for (Replica replica : plan.writers()) {
        requireUnchangedTopology(collectionName, topology);
        Child child = shard.child(replica);
        child.policy = Policy.UNKNOWN;
        NamedList<Object> response =
            send(context, replica, policyParams(replica, "enable", shard.owner), null);
        if (!Boolean.TRUE.equals(response.get("latestVersionMergePolicyEnabled"))
            || !(response.get("latestVersionMergePolicyChanged") instanceof Boolean changed)) {
          throw new SolrException(
              SolrException.ErrorCode.SERVER_ERROR,
              "Unconfirmed merge policy ownership for " + replica.getCoreName());
        }
        child.policy = changed ? Policy.OWNED : Policy.PREEXISTING;
      }
      shard.phase = Phase.UPGRADE;
      for (Replica replica : plan.writers()) {
        requireUnchangedTopology(collectionName, topology);
        Child child = shard.child(replica);
        ModifiableSolrParams params = upgradeParams(replica);
        try {
          send(context, replica, params, child);
          child.completed();
        } catch (RuntimeException failure) {
          // A locally generated ID is useful for inspection even if submission itself threw.
          // A failed status can also mean the node's response was missing.
          child.lost(params.get(ASYNC));
          throw failure;
        }
      }
      shard.phase = Phase.CONVERGE;
      waitForConvergence(context, collectionName, plan.shardName(), topology, timeoutSecs);
      shard.validated();
    } catch (Exception e) {
      if (e instanceof InterruptedException) Thread.currentThread().interrupt();
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR,
          "UPGRADEINDEX stopped before validating shard "
              + plan.shardName()
              + ". An internal request may still be running. Inspect shardResults and restore "
              + "temporary policies only after confirming that core operations have stopped.",
          e);
    }
    Exception cleanupFailure =
        restorePolicies(
            shard.ownedWriters(),
            replica ->
                requireStableRestorationTarget(
                    ccc.getZkStateReader().getClusterState(), collectionName, plan, replica),
            replica -> {
              Child child = shard.child(replica);
              child.policy = Policy.UNKNOWN;
              NamedList<Object> response =
                  send(context, replica, policyParams(replica, "disable", shard.owner), null);
              if (!Boolean.FALSE.equals(response.get("latestVersionMergePolicyEnabled"))
                  || !Boolean.TRUE.equals(response.get("latestVersionMergePolicyChanged"))) {
                throw new SolrException(
                    SolrException.ErrorCode.SERVER_ERROR,
                    "Unconfirmed policy restoration on " + replica.getCoreName());
              }
              child.policy = Policy.RESTORED;
            });
    if (cleanupFailure != null) {
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR,
          "UPGRADEINDEX validated shard "
              + plan.shardName()
              + " but could not restore every temporary merge policy. Inspect shardResults.",
          cleanupFailure);
    }
    shard.phase = Phase.COMPLETE;
  }

  static Exception restorePolicies(
      List<Replica> replicas, Consumer<Replica> checkTarget, Consumer<Replica> restore) {
    Exception failure = null;
    for (Replica replica : replicas) {
      try {
        checkTarget.accept(replica);
        restore.accept(replica);
      } catch (Exception error) {
        if (failure == null) {
          failure = error;
        } else {
          failure.addSuppressed(error);
        }
      }
    }
    return failure;
  }

  static void requireStableRestorationTarget(
      ClusterState state, String collectionName, ShardPlan plan, Replica target) {
    DocCollection collection = state.getCollectionOrNull(collectionName);
    Slice shard = collection == null ? null : collection.getSlice(plan.shardName());
    Replica leader = shard == null ? null : shard.getLeader();
    Replica current = shard == null ? null : shard.getReplica(target.getName());
    if (shard == null
        || shard.getState() != Slice.State.ACTIVE
        || leader == null
        || !sameReplica(leader, plan.writers().get(0))
        || !leader.isActive(state.getLiveNodes())
        || current == null
        || !current.isActive(state.getLiveNodes())
        || !sameReplica(current, target)) {
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR,
          "Shard or target changed before restoring merge policy on " + target.getCoreName());
    }
  }

  private static boolean sameReplica(Replica current, Replica expected) {
    return current.getName().equals(expected.getName())
        && current.getNodeName().equals(expected.getNodeName())
        && current.getCoreName().equals(expected.getCoreName())
        && current.getType() == expected.getType();
  }

  record ShardPlan(String shardName, List<Replica> writers, List<Replica> replicas) {
    static ShardPlan create(Slice shard) {
      Replica leader = shard.getLeader();
      if (leader == null || !leader.getType().leaderEligible) {
        throw new SolrException(
            SolrException.ErrorCode.BAD_REQUEST,
            "Shard has no eligible leader: " + shard.getName());
      }
      List<Replica> writers = new ArrayList<>();
      writers.add(leader);
      for (Replica replica : shard.getReplicas()) {
        if (replica.getType() == Replica.Type.NRT && !replica.getName().equals(leader.getName())) {
          writers.add(replica);
        }
      }
      return new ShardPlan(shard.getName(), List.copyOf(writers), List.copyOf(shard.getReplicas()));
    }
  }

  private void waitForConvergence(
      AdminCmdContext context,
      String collectionName,
      String shardName,
      Map<String, String> topology,
      int timeoutSecs)
      throws Exception {
    TimeOut timeout =
        new TimeOut(timeoutSecs, TimeUnit.SECONDS, ccc.getSolrCloudManager().getTimeSource());
    while (true) {
      DocCollection current = requireUnchangedTopology(collectionName, topology);
      Slice shard = current.getSlice(shardName);
      List<String> pending = new ArrayList<>();
      for (Replica replica : shard.getReplicas()) {
        ModifiableSolrParams params = upgradeParams(replica);
        params.set("checkOnly", true);
        NamedList<Object> response = send(context, replica, params, null);
        if (!Boolean.TRUE.equals(response.get("indexUpgraded"))) {
          pending.add(replica.getCoreName());
        }
      }
      requireUnchangedTopology(collectionName, topology);
      if (pending.isEmpty()) return;
      if (timeout.hasTimedOut()) {
        throw new SolrException(
            SolrException.ErrorCode.SERVER_ERROR,
            "Timed out waiting for upgraded replicas in shard " + shardName + ": " + pending);
      }
      timeout.sleep(POLL_INTERVAL_MS);
    }
  }

  NamedList<Object> send(
      AdminCmdContext context, Replica replica, ModifiableSolrParams params, Child child) {
    ShardHandler handler = ccc.newShardHandler();
    ShardRequestTracker tracker =
        child != null
            ? CollectionHandlingUtils.asyncRequestTracker(context, ccc)
            : CollectionHandlingUtils.syncRequestTracker(context, ccc);
    NamedList<Object> result = new NamedList<>();
    tracker.sendShardRequest(replica, params, handler);
    if (child != null) child.dispatched(params.get(ASYNC));
    tracker.processResponses(
        result,
        handler,
        true,
        "Core upgrade request failed for " + replica.getCoreName(),
        Set.of(),
        child == null ? null : child::accepted);
    if (result.get("failure") != null) {
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR,
          "Core upgrade request failed for "
              + replica.getCoreName()
              + ": "
              + result.get("failure"));
    }
    Object successes = result.get("success");
    if (!(successes instanceof NamedList<?> success)) {
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR,
          "Missing core response for " + replica.getCoreName());
    }
    Object response = success.get(CollectionHandlingUtils.requestKey(replica));
    if (!(response instanceof NamedList<?> named)) {
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR,
          "Invalid core response for " + replica.getCoreName());
    }
    @SuppressWarnings("unchecked")
    NamedList<Object> typed = (NamedList<Object>) named;
    return typed;
  }

  private static ModifiableSolrParams upgradeParams(Replica replica) {
    ModifiableSolrParams params = new ModifiableSolrParams();
    params.set(CoreAdminParams.ACTION, CoreAdminParams.CoreAdminAction.UPGRADEINDEX.toString());
    params.set(CoreAdminParams.CORE, replica.getCoreName());
    return params;
  }

  private static ModifiableSolrParams policyParams(Replica replica, String mode, String owner) {
    ModifiableSolrParams params = upgradeParams(replica);
    params.set(POLICY_PARAM, mode);
    params.set("latestVersionMergePolicyOwner", owner);
    return params;
  }

  private DocCollection requireUnchangedTopology(
      String collectionName, Map<String, String> expected) {
    return requireUnchangedTopology(
        ccc.getZkStateReader().getClusterState(), collectionName, expected);
  }

  static DocCollection requireUnchangedTopology(
      ClusterState state, String collectionName, Map<String, String> expected) {
    DocCollection current = requireHealthyCollection(state, collectionName);
    if (!topology(current).equals(expected)) {
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR,
          "Collection topology changed during UPGRADEINDEX. Inspect shardResults, core tasks and"
              + " replica state before taking further action.");
    }
    return current;
  }

  static DocCollection requireHealthyCollection(ClusterState state, String name) {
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

  static Map<String, String> topology(DocCollection collection) {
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
