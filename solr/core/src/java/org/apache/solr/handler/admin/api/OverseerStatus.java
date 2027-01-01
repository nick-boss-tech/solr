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

import static org.apache.solr.common.params.CollectionParams.CollectionAction.OVERSEERSTATUS;
import static org.apache.solr.security.PermissionNameProvider.Name.COLL_READ_PERM;

import jakarta.inject.Inject;
import java.util.Map;
import org.apache.solr.client.api.endpoint.OverseerStatusApi;
import org.apache.solr.client.api.model.OverseerStatusResponse;
import org.apache.solr.cloud.api.collections.AdminCmdContext;
import org.apache.solr.common.cloud.ZkNodeProps;
import org.apache.solr.core.CoreContainer;
import org.apache.solr.jersey.PermissionName;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.response.SolrQueryResponse;

/** Container-level v2 Overseer status API. */
public class OverseerStatus extends AdminAPIBase implements OverseerStatusApi {
  @Inject
  public OverseerStatus(CoreContainer coreContainer, SolrQueryRequest req, SolrQueryResponse rsp) {
    super(coreContainer, req, rsp);
  }

  @Override
  @PermissionName(COLL_READ_PERM)
  public OverseerStatusResponse getOverseerStatus(String asyncId) throws Exception {
    var response = instantiateJerseyResponse(OverseerStatusResponse.class);
    fetchAndValidateZooKeeperAwareCoreContainer();
    var remote =
        submitRemoteMessageAndHandleException(
            response,
            new AdminCmdContext(OVERSEERSTATUS, asyncId, callingLockId),
            new ZkNodeProps(Map.of()));
    var values = remote.getResponse();
    response.leader = (String) values.get("leader");
    response.overseerQueueSize = (Integer) values.get("overseer_queue_size");
    response.overseerCollectionQueueSize = (Integer) values.get("overseer_collection_queue_size");
    response.overseerOperations = values.get("overseer_operations");
    response.collectionOperations = values.get("collection_operations");
    response.requestId = (String) values.get("requestid");
    disableResponseCaching();
    return response;
  }
}
