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
package org.apache.solr.cloud;

import java.io.InputStream;
import org.apache.solr.client.api.model.IndexType;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.ConfigApi;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.embedded.JettySolrRunner;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

/** Exercises config-file access through a non-hosting node. */
public class ConfigFileV2CloudTest extends SolrCloudTestCase {
  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2).addConfig("conf", configset("cloud-minimal")).configure();
  }

  @After
  public void cleanupCollections() throws Exception {
    cluster.deleteAllCollections();
  }

  @Test
  public void testReadFromNonHostingNode() throws Exception {
    String collection = "config_file_proxy";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    Replica replica = getCollectionState(collection).getSlice("shard1").getLeader();
    JettySolrRunner proxy = null;
    for (JettySolrRunner node : cluster.getJettySolrRunners()) {
      if (!node.getNodeName().equals(replica.getNodeName())) proxy = node;
    }
    assertNotNull(proxy);
    var response =
        new ConfigApi.GetCoreConfigFile(IndexType.COLLECTION, collection, "solrconfig.xml")
            .process(proxy.getSolrClient());
    assertEquals(200, response.getHttpStatus());
    try (InputStream input = response.getResponseStream()) {
      assertTrue(input.readAllBytes().length > 0);
    }
  }
}
