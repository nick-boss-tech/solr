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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.apache.solr.cloud.api.collections.CollectionHandlingUtils.ShardRequestTracker;
import org.apache.solr.cloud.api.collections.UpgradePlan.Target;
import org.apache.solr.cloud.api.collections.UpgradeShardState.Child;
import org.apache.solr.cloud.api.collections.UpgradeShardState.Phase;
import org.apache.solr.cloud.api.collections.UpgradeShardState.Policy;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.cloud.ClusterState;
import org.apache.solr.common.cloud.DocCollection;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.cloud.Slice;
import org.apache.solr.common.params.CoreAdminParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.handler.component.ShardHandler;
import org.apache.solr.util.TimeOut;

/** Executes one shard at a time. All per-command state stays with the caller. */
class UpgradeShardExecutor {
  private static final long POLL_INTERVAL_MS = TimeUnit.SECONDS.toMillis(5);
  private static final String POLICY_PARAM = "latestVersionMergePolicy";
  private final CollectionCommandContext ccc;

  UpgradeShardExecutor(CollectionCommandContext ccc) {
    this.ccc = ccc;
  }

  ClusterState clusterState() {
    return ccc.getZkStateReader().getClusterState();
  }

  void checkOwnershipSupport(AdminCmdContext context, Target replica) {
    // Older cores ignore an owner parameter on enable. Probe without changing the policy.
    var params = upgradeParams(replica);
    params.set("checkOnly", true);
    params.set("checkPolicyOwnership", true);
    var response = send(context, replica, params, null);
    if (!Boolean.TRUE.equals(response.get("latestVersionMergePolicyOwnerSupported"))) {
      throw new SolrException(
          SolrException.ErrorCode.BAD_REQUEST,
          "Cannot verify merge policy ownership support on " + replica.coreName());
    }
  }

  void checkCopyFieldRisk(AdminCmdContext context, Target replica, boolean acknowledged) {
    var params = upgradeParams(replica);
    params.set("checkOnly", true);
    params.set("checkCopyFieldRisk", true);
    var response = send(context, replica, params, null);
    Object risks = response.get("copyFieldRisks");
    if (!Boolean.TRUE.equals(response.get("copyFieldRiskChecked")) || !(risks instanceof List<?>)) {
      throw new SolrException(
          SolrException.ErrorCode.BAD_REQUEST,
          "Cannot inspect copy-field risk on " + replica.coreName());
    }
    if (Boolean.TRUE.equals(response.get("indexUpgraded"))) return;
    if (!Boolean.FALSE.equals(response.get("indexUpgraded"))) {
      throw new SolrException(
          SolrException.ErrorCode.BAD_REQUEST,
          "Cannot verify index format on " + replica.coreName());
    }
    for (Object risk : (List<?>) risks) {
      if (!(risk instanceof String text) || text.startsWith("Unknown current schema field: ")) {
        throw new SolrException(
            SolrException.ErrorCode.BAD_REQUEST,
            "Incomplete copy-field inspection on " + replica.coreName() + ": " + risk);
      }
    }
    if (!((List<?>) risks).isEmpty() && !acknowledged) {
      throw new SolrException(
          SolrException.ErrorCode.BAD_REQUEST,
          "UPGRADEINDEX may change copy-field values on "
              + replica.coreName()
              + ": "
              + risks
              + ". Rebuild from authoritative input or set acknowledgeCopyFieldRisk=true.");
    }
  }

  NamedList<Object> inspectSchemaIdentity(AdminCmdContext context, Target replica) {
    var params = upgradeParams(replica);
    params.set("checkOnly", true);
    params.set("checkCopyFieldRisk", true);
    var response = send(context, replica, params, null);
    if (!Boolean.TRUE.equals(response.get("copyFieldRiskChecked"))
        || !(response.get("copyFieldRisks") instanceof List<?>)
        || !(response.get("schemaIdentity") instanceof String)
        || !(response.get("schemaResource") instanceof String)
        || !(response.get("schemaIdentityComplete") instanceof Boolean)
        || !(response.get("indexUpgraded") instanceof Boolean)) {
      throw new SolrException(
          SolrException.ErrorCode.BAD_REQUEST,
          "Cannot inspect schema identity on " + replica.coreName());
    }
    return response;
  }

  void execute(
      AdminCmdContext context,
      UpgradePlan plan,
      UpgradeShardState shard,
      int timeoutSecs,
      boolean acknowledgeCopyFieldRisk) {
    String shardName = shard.plan.shardName();
    try {
      protectWriters(context, plan, shard);
      upgradeWriters(context, plan, shard, acknowledgeCopyFieldRisk);
      shard.phase = Phase.CONVERGE;
      waitForConvergence(context, plan, shardName, timeoutSecs);
      shard.validated();
    } catch (Exception e) {
      if (e instanceof InterruptedException) Thread.currentThread().interrupt();
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR,
          "UPGRADEINDEX stopped before validating shard "
              + shardName
              + ". An internal request may still be running. Inspect shardResults and restore "
              + "temporary policies only after confirming that core operations have stopped.",
          e);
    }

    // Before validation a child may still be running. Never restore from a finally block.
    Exception cleanupFailure =
        restorePolicies(
            shard.ownedWriters(),
            replica -> plan.requireStableRestorationTarget(clusterState(), shard.plan, replica),
            replica -> restorePolicy(context, shard, replica));
    if (cleanupFailure != null) {
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR,
          "UPGRADEINDEX validated shard "
              + shardName
              + " but could not restore every temporary merge policy. Inspect shardResults.",
          cleanupFailure);
    }
    shard.phase = Phase.COMPLETE;
  }

  private void protectWriters(AdminCmdContext context, UpgradePlan plan, UpgradeShardState shard) {
    shard.phase = Phase.PROTECT;
    for (Target replica : shard.plan.writers()) {
      plan.requireUnchangedTopology(clusterState());
      Child child = shard.child(replica);
      child.policy = Policy.UNKNOWN;
      NamedList<Object> response =
          send(context, replica, policyParams(replica, "enable", shard.owner), null);
      if (!Boolean.TRUE.equals(response.get("latestVersionMergePolicyEnabled"))
          || !(response.get("latestVersionMergePolicyChanged") instanceof Boolean changed)) {
        throw new SolrException(
            SolrException.ErrorCode.SERVER_ERROR,
            "Unconfirmed merge policy ownership for " + replica.coreName());
      }
      child.policy = changed ? Policy.OWNED : Policy.PREEXISTING;
    }
  }

  private void upgradeWriters(
      AdminCmdContext context,
      UpgradePlan plan,
      UpgradeShardState shard,
      boolean acknowledgeCopyFieldRisk) {
    shard.phase = Phase.UPGRADE;
    for (Target replica : shard.plan.writers()) {
      plan.requireUnchangedTopology(clusterState());
      Child child = shard.child(replica);
      ModifiableSolrParams params = upgradeParams(replica);
      if (acknowledgeCopyFieldRisk) params.set("acknowledgeCopyFieldRisk", true);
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
  }

  private void restorePolicy(AdminCmdContext context, UpgradeShardState shard, Target replica) {
    Child child = shard.child(replica);
    child.policy = Policy.UNKNOWN;
    NamedList<Object> response =
        send(context, replica, policyParams(replica, "disable", shard.owner), null);
    if (!Boolean.FALSE.equals(response.get("latestVersionMergePolicyEnabled"))
        || !Boolean.TRUE.equals(response.get("latestVersionMergePolicyChanged"))) {
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR,
          "Unconfirmed policy restoration on " + replica.coreName());
    }
    child.policy = Policy.RESTORED;
  }

  static Exception restorePolicies(
      List<Target> replicas, Consumer<Target> checkTarget, Consumer<Target> restore) {
    Exception failure = null;
    for (Target replica : replicas) {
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

  private void waitForConvergence(
      AdminCmdContext context, UpgradePlan plan, String shardName, int timeoutSecs)
      throws Exception {
    TimeOut timeout =
        new TimeOut(timeoutSecs, TimeUnit.SECONDS, ccc.getSolrCloudManager().getTimeSource());
    while (true) {
      DocCollection current = plan.requireUnchangedTopology(clusterState());
      Slice shard = current.getSlice(shardName);
      List<String> pending = new ArrayList<>();
      for (Replica copy : shard.getReplicas()) {
        Target replica = Target.of(copy);
        ModifiableSolrParams params = upgradeParams(replica);
        params.set("checkOnly", true);
        NamedList<Object> response = send(context, replica, params, null);
        if (!Boolean.TRUE.equals(response.get("indexUpgraded"))) {
          pending.add(replica.coreName());
        }
      }
      plan.requireUnchangedTopology(clusterState());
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
      AdminCmdContext context, Target replica, ModifiableSolrParams params, Child child) {
    ShardHandler handler = ccc.newShardHandler();
    ShardRequestTracker tracker =
        child != null
            ? CollectionHandlingUtils.asyncRequestTracker(context, ccc)
            : CollectionHandlingUtils.syncRequestTracker(context, ccc);
    NamedList<Object> result = new NamedList<>();
    tracker.sendShardRequest(replica.nodeName(), replica.name(), params, handler);
    if (child != null) child.dispatched(params.get(ASYNC));
    tracker.processResponses(
        result,
        handler,
        true,
        "Core upgrade request failed for " + replica.coreName(),
        Set.of(),
        child == null ? null : child::accepted);
    if (result.get("failure") != null) {
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR,
          "Core upgrade request failed for " + replica.coreName() + ": " + result.get("failure"));
    }
    Object successes = result.get("success");
    if (!(successes instanceof NamedList<?> success)) {
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR, "Missing core response for " + replica.coreName());
    }
    Object response =
        success.get(CollectionHandlingUtils.requestKey(replica.nodeName(), replica.name()));
    if (!(response instanceof NamedList<?> named)) {
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR, "Invalid core response for " + replica.coreName());
    }
    @SuppressWarnings("unchecked")
    NamedList<Object> typed = (NamedList<Object>) named;
    return typed;
  }

  private static ModifiableSolrParams upgradeParams(Target replica) {
    ModifiableSolrParams params = new ModifiableSolrParams();
    params.set(CoreAdminParams.ACTION, CoreAdminParams.CoreAdminAction.UPGRADEINDEX.toString());
    params.set(CoreAdminParams.CORE, replica.coreName());
    return params;
  }

  private static ModifiableSolrParams policyParams(Target replica, String mode, String owner) {
    ModifiableSolrParams params = upgradeParams(replica);
    params.set(POLICY_PARAM, mode);
    params.set("latestVersionMergePolicyOwner", owner);
    return params;
  }
}
