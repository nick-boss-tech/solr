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

import static org.apache.solr.common.cloud.ZkStateReader.CORE_NODE_NAME_PROP;
import static org.apache.solr.security.PermissionNameProvider.Name.CORE_EDIT_PERM;

import jakarta.inject.Inject;
import org.apache.solr.client.api.endpoint.RejoinLeaderElectionApi;
import org.apache.solr.client.api.model.AsyncJerseyResponse;
import org.apache.solr.client.api.model.RejoinLeaderElectionRequestBody;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.params.SolrParams;
import org.apache.solr.core.CoreContainer;
import org.apache.solr.handler.admin.CoreAdminHandler;
import org.apache.solr.jersey.PermissionName;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.response.SolrQueryResponse;

/**
 * V2 API for rejoining the leader election for a core.
 *
 * <p>This API (POST /v2/node/rejoin-leader-election) is equivalent to the v1
 * /admin/cores?action=rejoinleaderelection command.
 */
public class RejoinLeaderElection extends CoreAdminAPIBase implements RejoinLeaderElectionApi {

  @Inject
  public RejoinLeaderElection(
      SolrQueryRequest solrQueryRequest,
      SolrQueryResponse solrQueryResponse,
      CoreContainer coreContainer,
      CoreAdminHandler.CoreAdminAsyncTracker coreAdminAsyncTracker) {
    super(coreContainer, coreAdminAsyncTracker, solrQueryRequest, solrQueryResponse);
  }

  @Override
  @PermissionName(CORE_EDIT_PERM)
  public AsyncJerseyResponse rejoinLeaderElection(RejoinLeaderElectionRequestBody requestBody)
      throws Exception {
    ensureRequiredRequestBodyProvided(requestBody);
    ensureRequiredParameterProvided("collection", requestBody.collection);
    ensureRequiredParameterProvided("coreNodeName", requestBody.coreNodeName);
    ensureRequiredParameterProvided("core", requestBody.core);

    final var params = new ModifiableSolrParams();
    params.set("collection", requestBody.collection);
    params.set("core", requestBody.core);
    params.set(CORE_NODE_NAME_PROP, requestBody.coreNodeName);
    if (requestBody.rejoinAtHead != null) params.set("rejoinAtHead", requestBody.rejoinAtHead);
    final var response = instantiateJerseyResponse(AsyncJerseyResponse.class);
    response.requestId = requestBody.async;
    return runCoreTask(
        response,
        requestBody.core,
        requestBody.async,
        "rejoinleaderelection",
        () -> rejoin(params));
  }

  /** Called by the v1 handler, which has already dealt with asynchronous submission. */
  public AsyncJerseyResponse rejoin(SolrParams params) {
    if (coreContainer.getZkController() != null) {
      coreContainer.getZkController().rejoinShardLeaderElection(params);
    }
    return new AsyncJerseyResponse();
  }
}
