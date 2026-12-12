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
import org.apache.solr.client.solrj.request.V2Request;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.junit.BeforeClass;
import org.junit.Test;

/** Exercises the migrated core command routes. */
public class CoreRecoveryV2IntegrationTest extends SolrCloudTestCase {

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(1).addConfig("conf", configset("cloud-minimal")).configure();
  }

  @Test
  public void testPrepareCoreRecoveryIsRouted() throws Exception {
    assertFailure(
        "/cores/missingCore/prep-recovery",
        "{\"coreNodeName\": \"core_node1\", \"state\": \"recovering\"}",
        "core not found");
  }

  @Test
  public void testRequestCoreRecoveryIsRouted() throws Exception {
    assertFailure("/cores/missingCore/request-recovery", "{}", "Unable to locate core");
  }

  private static V2Request request(String path, String payload) {
    return new V2Request.Builder(path)
        .withMethod(SolrRequest.METHOD.POST)
        .withPayload(payload)
        .build();
  }

  private static void assertFailure(String path, String payload, String expected) {
    final var error =
        expectThrows(
            RemoteSolrException.class,
            () -> request(path, payload).process(cluster.getSolrClient()));
    assertTrue(error.getMessage(), error.getMessage().contains(expected));
  }
}
