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

import static org.apache.solr.common.params.CommonParams.ACTION;
import static org.apache.solr.common.params.CoreAdminParams.NAME;
import static org.apache.solr.security.PermissionNameProvider.Name.CORE_EDIT_PERM;

import jakarta.inject.Inject;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.apache.solr.client.api.endpoint.RequestApplyCoreUpdatesApi;
import org.apache.solr.client.api.model.CoreUpdateBufferResponse;
import org.apache.solr.common.params.CoreAdminParams;
import org.apache.solr.core.CoreContainer;
import org.apache.solr.handler.admin.CoreAdminHandler;
import org.apache.solr.handler.admin.CoreAdminOperation;
import org.apache.solr.jersey.PermissionName;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.response.SolrQueryResponse;

/**
 * V2 API for the v1 /admin/cores?action=requestapplyupdates command.
 *
 * <p>This API is equivalent to the v1 CoreAdmin 'requestApplyCoreUpdates' command.
 */
public class RequestApplyCoreUpdates extends CoreAdminAPIBase
    implements RequestApplyCoreUpdatesApi {

  @Inject
  public RequestApplyCoreUpdates(
      SolrQueryRequest solrQueryRequest,
      SolrQueryResponse solrQueryResponse,
      CoreContainer coreContainer,
      CoreAdminHandler.CoreAdminAsyncTracker coreAdminAsyncTracker) {
    super(coreContainer, coreAdminAsyncTracker, solrQueryRequest, solrQueryResponse);
  }

  @Override
  @PermissionName(CORE_EDIT_PERM)
  public CoreUpdateBufferResponse requestApplyCoreUpdates(String coreName, String asyncId)
      throws Exception {
    ensureRequiredParameterProvided(NAME, coreName);

    final Map<String, Object> v1Params = new HashMap<>();
    v1Params.put(
        ACTION,
        CoreAdminParams.CoreAdminAction.REQUESTAPPLYUPDATES.name().toLowerCase(Locale.ROOT));
    v1Params.put(NAME, coreName);

    final var operationResponse = new SolrQueryResponse();
    invokeCoreAdminAction(
        v1Params, CoreAdminOperation.REQUESTAPPLYUPDATES_OP, asyncId, operationResponse);
    final var response = instantiateJerseyResponse(CoreUpdateBufferResponse.class);
    response.requestId = asyncId;
    if (asyncId == null) {
      response.core = (String) operationResponse.getValues().get("core");
      response.status = (String) operationResponse.getValues().get("status");
    }
    return response;
  }
}
