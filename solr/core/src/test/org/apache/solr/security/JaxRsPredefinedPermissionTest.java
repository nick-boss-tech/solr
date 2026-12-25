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
package org.apache.solr.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.apache.solr.client.api.model.GetClusterCommandStatusResponse.CommandStatus.RequestState;
import org.apache.solr.client.solrj.RemoteSolrException;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.request.ClusterApi;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.CollectionsApi;
import org.apache.solr.client.solrj.request.LoggingApi;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.common.util.Utils;
import org.apache.solr.embedded.JettySolrRunner;
import org.apache.solr.util.TimeOut;
import org.eclipse.jetty.client.StringRequestContent;
import org.eclipse.jetty.http.HttpHeader;
import org.junit.BeforeClass;
import org.junit.Test;

public class JaxRsPredefinedPermissionTest extends SolrCloudTestCase {
  private static final String PASSWORD = "pwd";

  @BeforeClass
  public static void setupCluster() throws Exception {
    String hash = Sha256AuthenticationProvider.getSaltedHashedValue(PASSWORD);
    Map<String, Object> security =
        Map.of(
            "authentication",
            Map.of(
                "blockUnknown",
                true,
                "class",
                "solr.BasicAuthPlugin",
                "credentials",
                Map.of("admin", hash, "monitor", hash, "reader", hash, "editor", hash)),
            "authorization",
            Map.of(
                "class",
                "solr.RuleBasedAuthorizationPlugin",
                "permissions",
                List.of(
                    Map.of("name", "config-read", "role", "monitor"),
                    Map.of("name", "collection-admin-edit", "role", List.of("editor", "admin")),
                    Map.of("name", "collection-admin-read", "role", List.of("reader", "admin")),
                    Map.of("name", "all", "role", "admin")),
                "user-role",
                Map.of(
                    "admin", "admin", "monitor", "monitor", "reader", "reader", "editor",
                    "editor")));
    configureCluster(2)
        .withSecurityJson(Utils.toJSONString(security))
        .addConfig("upgrade", configset("cloud-minimal-inplace-updates"))
        .configure();
  }

  private static void listLoggers(String user) throws Exception {
    LoggingApi.ListAllLoggersAndLevels req = new LoggingApi.ListAllLoggersAndLevels();
    req.setBasicAuthCredentials(user, PASSWORD);
    req.process(cluster.getJettySolrRunner(0).getSolrClient());
  }

  @Test
  public void testUpgradeRequiresCollectionEdit() {
    // Only an authorized client should reach collection validation.
    assertEquals(403, tryUpgrade("reader").code());
    assertEquals(404, tryUpgrade("editor").code());
  }

  @Test
  public void testCommandStatusDenialIsDistinctFromMissing() throws Exception {
    var client = cluster.getJettySolrRunner(0).getSolrClient();
    var denied = new ClusterApi.GetClusterCommandStatus("upgrade-permission");
    denied.setBasicAuthCredentials("editor", PASSWORD);
    assertEquals(403, expectThrows(RemoteSolrException.class, () -> denied.process(client)).code());
    var allowed = new ClusterApi.GetClusterCommandStatus("upgrade-permission");
    allowed.setBasicAuthCredentials("admin", PASSWORD);
    assertEquals(RequestState.NOT_FOUND, allowed.process(client).status.state);
  }

  @Test
  public void testUpgradeSubmissionAndObservationHaveSeparatePermissions() throws Exception {
    String collection = "upgrade_permissions";
    var local = cluster.getJettySolrRunner(0);
    var remote = cluster.getJettySolrRunner(1);
    var create =
        CollectionAdminRequest.createCollection(collection, "upgrade", 1, 1)
            .setCreateNodeSet(local.getNodeName());
    create.setBasicAuthCredentials("admin", PASSWORD);
    create.process(local.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    assertFalse(local.getCoreContainer().getAllCoreNames().isEmpty());
    assertTrue(remote.getCoreContainer().getAllCoreNames().isEmpty());
    checkUpgradePermissions(collection, local, remote);
    checkUpgradePermissions(collection, remote, local);
  }

  private void checkUpgradePermissions(
      String collection, JettySolrRunner sender, JettySolrRunner reader) throws Exception {
    var forbidden = new CollectionsApi.UpgradeCollectionIndex(collection);
    forbidden.setAsync(UUID.randomUUID().toString());
    forbidden.setBasicAuthCredentials("reader", PASSWORD);
    assertEquals(
        403,
        expectThrows(RemoteSolrException.class, () -> forbidden.process(sender.getSolrClient()))
            .code());

    // Use independent IDs for the two submissions. A status read never needs the POST response.
    for (boolean raw : List.of(false, true)) {
      String id = UUID.randomUUID().toString();
      if (raw) {
        var response =
            sender
                .getSolrClient()
                .getHttpClient()
                .POST(
                    sender.getBaseURLV2() + "/collections/" + collection + "/upgrade-index?wt=json")
                .headers(h -> h.put(HttpHeader.AUTHORIZATION, basicAuth("editor")))
                .body(
                    new StringRequestContent(
                        "application/json",
                        Utils.toJSONString(
                            Map.of("async", id, "replicaConvergenceTimeoutSecs", 60))))
                .timeout(15, TimeUnit.SECONDS)
                .send();
        assertEquals(response.getContentAsString(), 200, response.getStatus());
        assertEquals(id, ((Map<?, ?>) Utils.fromJSON(response.getContent())).get("requestid"));
      } else {
        var submit = new CollectionsApi.UpgradeCollectionIndex(collection);
        submit.setAsync(id);
        submit.setReplicaConvergenceTimeoutSecs(60);
        submit.setBasicAuthCredentials("editor", PASSWORD);
        assertEquals(id, submit.process(sender.getSolrClient()).requestId);
      }

      try (var client =
          new HttpJettySolrClient.Builder(reader.getBaseUrl().toString())
              .withRequestTimeout(5, TimeUnit.SECONDS)
              .build()) {
        var denied = new ClusterApi.GetClusterCommandStatus(id);
        denied.setBasicAuthCredentials("editor", PASSWORD);
        assertEquals(
            403, expectThrows(RemoteSolrException.class, () -> denied.process(client)).code());

        var get = new ClusterApi.GetClusterCommandStatus(id);
        get.setBasicAuthCredentials("reader", PASSWORD);
        new TimeOut(60, TimeUnit.SECONDS, TimeSource.NANO_TIME)
            .waitFor(
                "No result for " + id,
                () -> {
                  try {
                    var status = get.process(client);
                    assertNotEquals(
                        status.unknownProperties().toString(),
                        RequestState.FAILED,
                        status.status.state);
                    return status.status.state == RequestState.COMPLETED;
                  } catch (IOException | SolrServerException e) {
                    throw new AssertionError(e);
                  }
                });
        var retained = get.process(client);
        assertEquals(RequestState.COMPLETED, retained.status.state);
        var shards = retained.unknownProperties().get("shardResults");
        assertNotNull(shards);
        var wire =
            client
                .getHttpClient()
                .newRequest(reader.getBaseURLV2() + "/cluster/commands/" + id + "?wt=json")
                .headers(h -> h.put(HttpHeader.AUTHORIZATION, basicAuth("reader")))
                .timeout(5, TimeUnit.SECONDS)
                .send();
        assertEquals(200, wire.getStatus());
        assertEquals(shards, ((Map<?, ?>) Utils.fromJSON(wire.getContent())).get("shardResults"));
      }
    }
  }

  private static String basicAuth(String user) {
    return "Basic "
        + Base64.getEncoder()
            .encodeToString((user + ":" + PASSWORD).getBytes(StandardCharsets.UTF_8));
  }

  private static RemoteSolrException tryUpgrade(String user) {
    var request = new CollectionsApi.UpgradeCollectionIndex("missing");
    request.setBasicAuthCredentials(user, PASSWORD);
    request.setAsync("upgrade-permission");
    return expectThrows(
        RemoteSolrException.class,
        () -> request.process(cluster.getJettySolrRunner(0).getSolrClient()));
  }

  @Test
  public void testPredefinedPermissionAllowedDespiteAllRule() throws Exception {
    listLoggers("monitor");
  }

  @Test
  public void testUserWithoutPermissionForbidden() {
    RemoteSolrException e = expectThrows(RemoteSolrException.class, () -> listLoggers("reader"));
    assertEquals(403, e.code());
  }
}
