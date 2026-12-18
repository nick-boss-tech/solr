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

import java.util.Map;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.solrj.impl.CloudSolrClient;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.embedded.JettySolrRunner;
import org.junit.BeforeClass;
import org.junit.Test;

/** Evidence-only comparison of local-core and remote-proxy state-version handling. */
@SuppressSSL
public class CloudStateVersionEvidenceTest extends SolrCloudTestCase {
  private static final String COLLECTION = "state_evidence";

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2).addConfig("conf", TEST_COLL1_CONF()).configure();
    JettySolrRunner hosted = cluster.getJettySolrRunner(0);
    CollectionAdminRequest.createCollection(COLLECTION, "conf", 1, 1)
        .withProperty("config", "solrconfig-tlog.xml")
        .setCreateNodeSet(hosted.getNodeName())
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(COLLECTION, 1, 1);
  }

  @Test
  public void testProbeStateVersionLocalAndRemote() throws Exception {
    JettySolrRunner hosted = cluster.getJettySolrRunner(0);
    JettySolrRunner remote = cluster.getJettySolrRunner(1);
    assertFalse(getCollectionState(COLLECTION).getReplicasOnNode(hosted.getNodeName()).isEmpty());
    assertTrue(getCollectionState(COLLECTION).getReplicasOnNode(remote.getNodeName()).isEmpty());
    CloudSolrClient reader = cluster.getSolrClient();
    probe(reader, hosted, "4001", false, "local_control");
    probe(reader, hosted, "4002", true, "local_wrong_state");
    probe(reader, remote, "4003", false, "remote_control");
    probe(reader, remote, "4004", true, "remote_wrong_state");
  }

  private void probe(
      CloudSolrClient reader, JettySolrRunner node, String id, boolean wrongState, String mode)
      throws Exception {
    SolrInputDocument initial = new SolrInputDocument("id", id);
    initial.addField("counter_i", 0);
    reader.add(COLLECTION, initial);
    reader.commit(COLLECTION);
    SolrInputDocument increment = new SolrInputDocument("id", id);
    increment.addField("counter_i", Map.of("inc", 1));
    UpdateRequest update = new UpdateRequest().add(increment);
    if (wrongState) update.setParam(CloudSolrClient.STATE_VERSION, COLLECTION + ":2147483647");
    try (HttpJettySolrClient client =
        new HttpJettySolrClient.Builder(node.getBaseUrl().toString()).build()) {
      try {
        NamedList<Object> result = client.request(update, COLLECTION);
        System.out.println(
            "SOLRJ_STATE_PROBE mode="
                + mode
                + " id="
                + id
                + " node="
                + node.getNodeName()
                + " outcome=success response="
                + result);
      } catch (Exception e) {
        System.out.println(
            "SOLRJ_STATE_PROBE mode="
                + mode
                + " id="
                + id
                + " node="
                + node.getNodeName()
                + " outcome=error error="
                + e);
        e.printStackTrace(System.out);
      }
    }
    SolrDocument result = reader.getById(COLLECTION, id);
    assertNotNull(result);
    System.out.println(
        "SOLRJ_STATE_PROBE mode="
            + mode
            + " id="
            + id
            + " counter="
            + result.getFieldValue("counter_i")
            + " version="
            + result.getFieldValue("_version_"));
  }
}
