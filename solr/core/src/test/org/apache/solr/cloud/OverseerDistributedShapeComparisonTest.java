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

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.common.util.Utils;
import org.junit.BeforeClass;
import org.junit.Test;

/** Test-only observation of the status response with distributed command execution. */
public class OverseerDistributedShapeComparisonTest extends SolrCloudTestCase {
  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(1).withOverseer(false).configure();
  }

  @Test
  public void observeDistributedResponse() throws Exception {
    assertTrue(
        new CollectionAdminRequest.RequestApiDistributedProcessing()
            .process(cluster.getSolrClient())
            .getIsCollectionApiDistributed());
    var jetty = cluster.getJettySolrRunner(0);
    String url = jetty.getBaseURLV2().toString() + "/cluster/overseer?wt=json";
    var response = jetty.getSolrClient().getHttpClient().GET(url);
    assertEquals(200, response.getStatus());
    Object parsed = Utils.fromJSON(response.getContent());
    assertTrue(parsed instanceof Map<?, ?>);
    Map<?, ?> map = (Map<?, ?>) parsed;
    Map<String, String> states = new TreeMap<>();
    for (String key :
        new String[] {
          "leader",
          "overseer_queue_size",
          "overseer_collection_queue_size",
          "overseer_operations",
          "collection_operations"
        }) {
      states.put(key, !map.containsKey(key) ? "absent" : map.get(key) == null ? "null" : "present");
    }
    String output = System.getenv("OVERSEER_DISTRIBUTED_OUTPUT");
    assertNotNull("Set OVERSEER_DISTRIBUTED_OUTPUT to an absolute evidence path", output);
    Files.writeString(Path.of(output), Utils.toJSONString(states), StandardCharsets.UTF_8);
  }
}
