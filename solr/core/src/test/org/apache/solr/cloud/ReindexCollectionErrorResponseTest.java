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

import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.junit.BeforeClass;
import org.junit.Test;

@SuppressSSL
public class ReindexCollectionErrorResponseTest extends SolrCloudTestCase {
  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(1).addConfig("conf", configset("cloud-minimal")).configure();
  }

  @Test
  public void testSynchronousErrorRetainsStatus() throws Exception {
    CollectionAdminRequest.createCollection("sourceError", "conf", 1, 1)
        .process(cluster.getSolrClient());
    CollectionAdminRequest.createCollection("targetError", "conf", 1, 1)
        .process(cluster.getSolrClient());
    final var url =
        cluster
            .getJettySolrRunner(0)
            .getBaseUrl()
            .toURI()
            .resolve("/api/collections/sourceError/reindex?wt=json")
            .toURL();
    final var connection = (HttpURLConnection) url.openConnection();
    try {
      connection.setRequestMethod("POST");
      connection.setRequestProperty("Content-Type", "application/json");
      connection.setDoOutput(true);
      try (var output = connection.getOutputStream()) {
        output.write("{\"target\":\"targetError\"}".getBytes(StandardCharsets.UTF_8));
      }
      assertEquals(500, connection.getResponseCode());
      final String body =
          new String(connection.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
      assertTrue(body, body.contains("already exists"));
      assertTrue(body, body.contains("reindexStatus"));
      assertTrue(body, body.contains("aborted"));
    } finally {
      connection.disconnect();
    }
  }
}
