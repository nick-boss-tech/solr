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

import org.apache.solr.client.solrj.RemoteSolrException;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.NodeApi;
import org.apache.solr.client.solrj.request.V2Request;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.junit.BeforeClass;
import org.junit.Test;

/** Exercises the migrated core command routes. */
public class CoreElectionSyncV2IntegrationTest extends SolrCloudTestCase {

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(1).addConfig("conf", configset("cloud-minimal")).configure();
  }

  @Test
  public void testRequestSyncShardIsRouted() throws Exception {
    assertSuccess("/cores/missingCore/request-sync-shard", "{}");
  }

  @Test
  public void testRejoinLeaderElectionIsRouted() throws Exception {
    for (String[] example :
        new String[][] {
          {"{}", "collection"},
          {"{\"collection\":\"coll\"}", "coreNodeName"},
          {"{\"collection\":\"coll\",\"coreNodeName\":\"node\"}", "core"}
        }) {
      final var error =
          expectThrows(
              RemoteSolrException.class,
              () ->
                  request("/node/rejoin-leader-election", example[0])
                      .process(cluster.getSolrClient()));
      assertEquals(400, error.code());
      assertTrue(error.getMessage(), error.getMessage().contains(example[1]));
    }
  }

  @Test
  public void testRejoinLeaderElectionWithValidFields() throws Exception {
    final String collection = "v2RejoinElection";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    final var replica = getCollectionState(collection).getSlice("shard1").getLeader();
    final var request = new NodeApi.RejoinLeaderElection();
    request.setCollection(collection);
    request.setCoreNodeName(replica.getName());
    request.setCore(replica.getCoreName());
    assertNotNull(request.process(cluster.getSolrClient()));
    cluster.waitForActiveCollection(collection, 1, 1);
  }

  private static V2Request request(String path, String payload) {
    return new V2Request.Builder(path)
        .withMethod(SolrRequest.METHOD.POST)
        .withPayload(payload)
        .build();
  }

  private static void assertSuccess(String path, String payload) throws Exception {
    assertNotNull(request(path, payload).process(cluster.getSolrClient()));
  }
}
