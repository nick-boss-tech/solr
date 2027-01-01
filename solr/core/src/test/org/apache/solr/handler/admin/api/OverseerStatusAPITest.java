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

import org.apache.solr.client.solrj.request.ClusterApi;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.response.RequestStatusState;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.junit.BeforeClass;
import org.junit.Test;

/** HTTP coverage for the generated Overseer status client. */
public class OverseerStatusAPITest extends SolrCloudTestCase {
  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(1).configure();
  }

  @Test
  public void testStatusMatchesV1() throws Exception {
    var client = cluster.getSolrClient();
    var legacy = CollectionAdminRequest.getOverseerStatus().process(client).getResponse();
    var response = new ClusterApi.GetOverseerStatus().process(client);
    assertEquals(0, response.responseHeader.status);
    assertEquals(legacy.get("leader"), response.leader);
    boolean distributed =
        new CollectionAdminRequest.RequestApiDistributedProcessing()
            .process(client)
            .getIsCollectionApiDistributed();
    if (distributed) {
      assertNull(response.overseerOperations);
      assertNull(response.collectionOperations);
    } else {
      assertNotNull(response.overseerQueueSize);
      assertNotNull(response.overseerCollectionQueueSize);
      assertNotNull(response.overseerOperations);
      assertNotNull(response.collectionOperations);
    }
  }

  @Test
  public void testAsyncRequestId() throws Exception {
    var request = new ClusterApi.GetOverseerStatus();
    request.setAsync("overseer-status-async-test");
    var response = request.process(cluster.getSolrClient());
    assertEquals("overseer-status-async-test", response.requestId);
    assertEquals(
        RequestStatusState.COMPLETED,
        CollectionAdminRequest.requestStatus(response.requestId)
            .waitFor(cluster.getSolrClient(), 30));
  }
}
