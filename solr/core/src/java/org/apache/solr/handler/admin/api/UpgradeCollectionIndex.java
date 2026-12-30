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

import static org.apache.solr.cloud.api.collections.UpgradeCollectionIndexCmd.MAX_PASSES_PARAM;
import static org.apache.solr.cloud.api.collections.UpgradeCollectionIndexCmd.REPLICA_CONVERGENCE_TIMEOUT_SECS_PARAM;
import static org.apache.solr.common.cloud.ZkStateReader.COLLECTION_PROP;
import static org.apache.solr.common.params.CollectionAdminParams.FOLLOW_ALIASES;
import static org.apache.solr.common.params.CollectionParams.CollectionAction.UPGRADEINDEX;
import static org.apache.solr.common.params.CommonParams.NAME;
import static org.apache.solr.common.params.UpdateParams.UPDATE_CHAIN;
import static org.apache.solr.security.PermissionNameProvider.Name.COLL_EDIT_PERM;

import jakarta.inject.Inject;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.apache.solr.client.api.endpoint.UpgradeCollectionIndexApi;
import org.apache.solr.client.api.model.UpgradeCollectionIndexRequestBody;
import org.apache.solr.client.api.model.UpgradeCollectionIndexResponse;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.cloud.ZkNodeProps;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.core.CoreContainer;
import org.apache.solr.jersey.PermissionName;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.response.SolrQueryResponse;

/** V2 entry point for the collection UPGRADEINDEX command. */
public class UpgradeCollectionIndex extends AdminAPIBase implements UpgradeCollectionIndexApi {
  @Inject
  public UpgradeCollectionIndex(
      CoreContainer coreContainer, SolrQueryRequest request, SolrQueryResponse response) {
    super(coreContainer, request, response);
  }

  @Override
  @PermissionName(COLL_EDIT_PERM)
  public UpgradeCollectionIndexResponse upgradeCollectionIndex(
      String collectionName, UpgradeCollectionIndexRequestBody requestBody) throws Exception {
    ensureRequiredParameterProvided(COLLECTION_PROP, collectionName);
    if (requestBody == null) {
      requestBody = new UpgradeCollectionIndexRequestBody();
    }
    validatePositive(MAX_PASSES_PARAM, requestBody.maxPasses);
    validatePositive(
        REPLICA_CONVERGENCE_TIMEOUT_SECS_PARAM, requestBody.replicaConvergenceTimeoutSecs);
    if (requestBody.async != null && requestBody.async.isBlank()) {
      throw new SolrException(SolrException.ErrorCode.BAD_REQUEST, "async must not be blank");
    }
    fetchAndValidateZooKeeperAwareCoreContainer();
    recordCollectionForLogAndTracing(collectionName, solrQueryRequest);

    Map<String, Object> message = new HashMap<>();
    message.put(NAME, collectionName);
    insertIfNotNull(message, FOLLOW_ALIASES, requestBody.followAliases);
    insertIfNotNull(message, MAX_PASSES_PARAM, requestBody.maxPasses);
    insertIfNotNull(message, UPDATE_CHAIN, requestBody.updateChain);
    insertIfNotNull(
        message, REPLICA_CONVERGENCE_TIMEOUT_SECS_PARAM, requestBody.replicaConvergenceTimeoutSecs);

    var response = instantiateJerseyResponse(UpgradeCollectionIndexResponse.class);
    var remote =
        submitRemoteMessageAndHandleAsync(
            response,
            UPGRADEINDEX,
            new ZkNodeProps(message),
            requestBody.async,
            TimeUnit.HOURS.toMillis(1));
    Object shards = remote.getResponse().get("shards");
    if (shards instanceof Map<?, ?> map) {
      response.shards = new LinkedHashMap<>();
      map.forEach((name, status) -> response.shards.put((String) name, (String) status));
    } else if (shards instanceof NamedList<?> list) {
      response.shards = new LinkedHashMap<>();
      list.forEach((name, status) -> response.shards.put(name, (String) status));
    } else if (shards != null) {
      throw new SolrException(
          SolrException.ErrorCode.SERVER_ERROR, "Unexpected shard status response");
    }
    return response;
  }

  private static void validatePositive(String name, Integer value) {
    if (value != null && value < 1) {
      throw new SolrException(
          SolrException.ErrorCode.BAD_REQUEST, name + " must be at least 1, but was " + value);
    }
  }
}
