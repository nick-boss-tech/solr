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
import static org.apache.solr.common.params.CoreAdminParams.CORE;
import static org.apache.solr.security.PermissionNameProvider.Name.CORE_EDIT_PERM;

import jakarta.inject.Inject;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.apache.solr.client.api.endpoint.PrepareCoreRecoveryApi;
import org.apache.solr.client.api.model.AsyncJerseyResponse;
import org.apache.solr.client.api.model.PrepareCoreRecoveryRequestBody;
import org.apache.solr.common.params.CoreAdminParams;
import org.apache.solr.core.CoreContainer;
import org.apache.solr.handler.admin.CoreAdminHandler;
import org.apache.solr.handler.admin.CoreAdminOperation;
import org.apache.solr.jersey.PermissionName;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.response.SolrQueryResponse;

/**
 * V2 API for preparing a core to recover by buffering updates.
 *
 * <p>This API (POST /v2/cores/coreName/prep-recovery) is equivalent to the v1
 * /admin/cores?action=preprecovery command.
 */
public class PrepareCoreRecovery extends CoreAdminAPIBase implements PrepareCoreRecoveryApi {

  @Inject
  public PrepareCoreRecovery(
      SolrQueryRequest solrQueryRequest,
      SolrQueryResponse solrQueryResponse,
      CoreContainer coreContainer,
      CoreAdminHandler.CoreAdminAsyncTracker coreAdminAsyncTracker) {
    super(coreContainer, coreAdminAsyncTracker, solrQueryRequest, solrQueryResponse);
  }

  @Override
  @PermissionName(CORE_EDIT_PERM)
  public AsyncJerseyResponse prepareCoreRecovery(
      String coreName, PrepareCoreRecoveryRequestBody requestBody, String asyncId)
      throws Exception {
    ensureRequiredParameterProvided(CORE, coreName);
    if (requestBody == null) {
      requestBody = new PrepareCoreRecoveryRequestBody();
    }

    final Map<String, Object> v1Params = new HashMap<>();
    v1Params.put(
        ACTION, CoreAdminParams.CoreAdminAction.PREPRECOVERY.name().toLowerCase(Locale.ROOT));
    v1Params.put(CORE, coreName);
    if (requestBody.nodeName != null) {
      v1Params.put("nodeName", requestBody.nodeName);
    }
    if (requestBody.coreNodeName != null) {
      v1Params.put("coreNodeName", requestBody.coreNodeName);
    }
    if (requestBody.state != null) {
      v1Params.put("state", requestBody.state);
    }
    if (requestBody.checkLive != null) {
      v1Params.put("checkLive", requestBody.checkLive);
    }
    if (requestBody.onlyIfLeader != null) {
      v1Params.put("onlyIfLeader", requestBody.onlyIfLeader);
    }
    if (requestBody.onlyIfLeaderActive != null) {
      v1Params.put("onlyIfLeaderActive", requestBody.onlyIfLeaderActive);
    }

    return invokeCoreAdminAction(v1Params, CoreAdminOperation.PREPRECOVERY_OP, asyncId);
  }
}
