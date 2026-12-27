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

import static org.apache.solr.common.params.CommonParams.NAME;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.solr.cloud.api.collections.UpgradePlan.Target;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.cloud.ZkNodeProps;
import org.apache.solr.common.params.CollectionAdminParams;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.util.TestInjection;

/** Coordinates an online rewrite of old-format segments in a SolrCloud collection. */
public class UpgradeCollectionIndexCmd implements CollApiCmds.CollectionApiCommand {
  public static final String REPLICA_CONVERGENCE_TIMEOUT_SECS_PARAM =
      "replicaConvergenceTimeoutSecs";
  public static final String ACKNOWLEDGE_COPY_FIELD_RISK = "acknowledgeCopyFieldRisk";
  private static final int DEFAULT_CONVERGENCE_TIMEOUT_SECS = 1800;
  private final UpgradeShardExecutor executor;

  public UpgradeCollectionIndexCmd(CollectionCommandContext ccc) {
    this(new UpgradeShardExecutor(ccc));
  }

  UpgradeCollectionIndexCmd(UpgradeShardExecutor executor) {
    this.executor = executor;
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

    UpgradePlan plan = new UpgradePlan(executor.clusterState(), collectionName);
    if (message.getBool("checkOnly", false)) {
      var writerInspections = new ArrayList<Map<String, Object>>();
      for (var shard : plan.shards()) {
        for (Target writer : shard.writers()) {
          plan.requireUnchangedTopology(executor.clusterState());
          var inspection = executor.inspectSchemaIdentity(context, writer);
          Map<String, Object> item = new LinkedHashMap<>();
          item.put("shard", shard.shardName());
          item.put("replica", writer.name());
          item.put("core", writer.coreName());
          item.put("node", writer.nodeName());
          item.put("schemaIdentity", inspection.get("schemaIdentity"));
          item.put("schemaResource", inspection.get("schemaResource"));
          item.put("schemaIdentityComplete", inspection.get("schemaIdentityComplete"));
          item.put("copyFieldRisks", inspection.get("copyFieldRisks"));
          item.put("indexUpgraded", inspection.get("indexUpgraded"));
          writerInspections.add(item);
        }
      }
      plan.requireUnchangedTopology(executor.clusterState());
      results.add("writerInspections", writerInspections);
      // Loaded-schema observations do not cover the full reconstruction dependency inventory.
      results.add("planAcknowledgmentAvailable", false);
      return;
    }
    String owner = UUID.randomUUID().toString();
    boolean acknowledgeCopyFieldRisk = message.getBool(ACKNOWLEDGE_COPY_FIELD_RISK, false);
    List<UpgradeShardState> shards =
        plan.shards().stream().map(shard -> new UpgradeShardState(shard, owner)).toList();
    try {
      // Check every writer before allowing any shard to change its merge policies.
      for (UpgradeShardState shard : shards) {
        for (Target writer : shard.plan.writers()) {
          plan.requireUnchangedTopology(executor.clusterState());
          executor.checkOwnershipSupport(context, writer);
          executor.checkCopyFieldRisk(context, writer, acknowledgeCopyFieldRisk);
        }
      }
      for (UpgradeShardState shard : shards) {
        plan.requireUnchangedTopology(executor.clusterState());
        executor.execute(context, plan, shard, timeoutSecs, acknowledgeCopyFieldRisk);
      }
      plan.requireUnchangedTopology(executor.clusterState());
    } finally {
      // Both runners add the primary exception to these same results on failure.
      Map<String, Object> shardResults = new LinkedHashMap<>();
      for (UpgradeShardState shard : shards) {
        shardResults.put(shard.plan.shardName(), shard.result(/* terminal= */ true));
      }
      results.add("shardResults", shardResults);
    }
  }
}
