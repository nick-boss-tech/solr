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

import static org.apache.solr.common.params.CommonParams.CORES_HANDLER_PATH;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.client.api.model.PrepareCoreRecoveryRequestBody;
import org.apache.solr.client.api.model.RejoinLeaderElectionRequestBody;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.params.SolrParams;
import org.apache.solr.core.CoreContainer;
import org.apache.solr.handler.admin.CoreAdminHandler;
import org.apache.solr.handler.admin.CoreAdminOperation;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.response.SolrQueryResponse;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

public class CoreCommandParametersTest extends SolrTestCaseJ4 {
  private CoreContainer container;
  private CoreAdminHandler handler;
  private SolrQueryRequest request;
  private SolrQueryResponse response;

  @BeforeClass
  public static void ensureWorkingMockito() {
    assumeWorkingMockito();
  }

  @Before
  public void setup() {
    container = mock(CoreContainer.class);
    handler = mock(CoreAdminHandler.class);
    request = mock(SolrQueryRequest.class);
    response = new SolrQueryResponse();
    when(container.getRequestHandler(CORES_HANDLER_PATH)).thenReturn(handler);
    when(request.getParams()).thenReturn(new ModifiableSolrParams().set("async", "task1"));
  }

  @Test
  public void testPrepareRecoveryParameters() throws Exception {
    final var body = new PrepareCoreRecoveryRequestBody();
    body.nodeName = "node1";
    body.coreNodeName = "coreNode1";
    body.state = "recovering";
    body.checkLive = true;
    body.onlyIfLeader = true;
    body.onlyIfLeaderActive = false;

    new PrepareCoreRecovery(request, response, container, null).prepareCoreRecovery("core1", body);
    verify(handler).handleRequestBody(request, response, CoreAdminOperation.PREPRECOVERY_OP);
    final SolrParams params = capturedParams();
    assertEquals("core1", params.get("core"));
    assertEquals("node1", params.get("nodeName"));
    assertEquals("coreNode1", params.get("coreNodeName"));
    assertEquals("recovering", params.get("state"));
    assertTrue(params.getBool("checkLive"));
    assertTrue(params.getBool("onlyIfLeader"));
    assertFalse(params.getBool("onlyIfLeaderActive"));
    assertEquals("task1", params.get("async"));
  }

  @Test
  public void testRejoinElectionParameters() throws Exception {
    final var body = new RejoinLeaderElectionRequestBody();
    body.collection = "collection1";
    body.core = "core1";
    body.coreNodeName = "coreNode1";
    body.rejoinAtHead = true;

    new RejoinLeaderElection(request, response, container, null).rejoinLeaderElection(body);
    verify(handler).handleRequestBody(request, response, CoreAdminOperation.REJOINLEADERELECTION_OP);
    final SolrParams params = capturedParams();
    assertEquals("collection1", params.get("collection"));
    assertEquals("core1", params.get("core"));
    assertEquals("coreNode1", params.get("core_node_name"));
    assertTrue(params.getBool("rejoinAtHead"));
  }

  @Test
  public void testRequestRecoveryParameters() throws Exception {
    new RequestCoreRecovery(request, response, container, null).requestCoreRecovery("core1");
    verify(handler).handleRequestBody(request, response, CoreAdminOperation.REQUESTRECOVERY_OP);
    assertEquals("core1", capturedParams().get("core"));
  }

  @Test
  public void testRequestSyncShardParameters() throws Exception {
    new RequestSyncShard(request, response, container, null).requestSyncShard("core1");
    verify(handler).handleRequestBody(request, response, CoreAdminOperation.REQUESTSYNCSHARD_OP);
    assertEquals("core1", capturedParams().get("core"));
  }

  private SolrParams capturedParams() {
    final var captor = ArgumentCaptor.forClass(SolrParams.class);
    verify(request).setParams(captor.capture());
    return captor.getValue();
  }
}
