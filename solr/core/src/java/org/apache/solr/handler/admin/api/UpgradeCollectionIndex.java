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

import static org.apache.solr.cloud.api.collections.UpgradeCollectionIndexCmd.REPLICA_CONVERGENCE_TIMEOUT_SECS_PARAM;
import static org.apache.solr.common.cloud.ZkStateReader.COLLECTION_PROP;
import static org.apache.solr.common.params.CollectionParams.CollectionAction.UPGRADEINDEX;
import static org.apache.solr.common.params.CommonParams.NAME;
import static org.apache.solr.security.PermissionNameProvider.Name.COLL_EDIT_PERM;

import jakarta.inject.Inject;
import java.util.HashMap;
import java.util.Map;
import org.apache.solr.client.api.endpoint.UpgradeCollectionIndexApi;
import org.apache.solr.client.api.model.AsyncJerseyResponse;
import org.apache.solr.client.api.model.UpgradeCollectionIndexRequestBody;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.cloud.ZkNodeProps;
import org.apache.solr.core.CoreContainer;
import org.apache.solr.jersey.PermissionName;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.response.SolrQueryResponse;

/** Submits the same collection command as the v1 UPGRADEINDEX action. */
public class UpgradeCollectionIndex extends AdminAPIBase implements UpgradeCollectionIndexApi {
  @Inject
  public UpgradeCollectionIndex(
      CoreContainer coreContainer, SolrQueryRequest request, SolrQueryResponse response) {
    super(coreContainer, request, response);
  }

  @Override
  @PermissionName(COLL_EDIT_PERM)
  public AsyncJerseyResponse upgradeCollectionIndex(
      String collectionName, UpgradeCollectionIndexRequestBody requestBody) throws Exception {
    ensureRequiredParameterProvided(COLLECTION_PROP, collectionName);
    ensureRequiredRequestBodyProvided(requestBody);
    if (requestBody.async == null || requestBody.async.isBlank()) {
      throw new SolrException(SolrException.ErrorCode.BAD_REQUEST, "UPGRADEINDEX requires async");
    }
    Integer timeout = requestBody.replicaConvergenceTimeoutSecs;
    if (timeout != null && timeout <= 0) {
      throw new SolrException(
          SolrException.ErrorCode.BAD_REQUEST, "replicaConvergenceTimeoutSecs must be positive");
    }
    fetchAndValidateZooKeeperAwareCoreContainer();
    resolveCollectionName(collectionName, false);
    recordCollectionForLogAndTracing(collectionName, solrQueryRequest);

    Map<String, Object> message = new HashMap<>();
    message.put(NAME, collectionName);
    insertIfNotNull(message, REPLICA_CONVERGENCE_TIMEOUT_SECS_PARAM, timeout);
    insertIfNotNull(message, "acknowledgeCopyFieldRisk", requestBody.acknowledgeCopyFieldRisk);
    insertIfNotNull(message, "checkOnly", requestBody.checkOnly);
    var response = instantiateJerseyResponse(AsyncJerseyResponse.class);
    submitRemoteMessageAndHandleAsync(
        response, UPGRADEINDEX, new ZkNodeProps(message), requestBody.async);
    return response;
  }
}
