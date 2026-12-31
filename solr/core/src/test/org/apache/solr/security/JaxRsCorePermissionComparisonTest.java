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

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.commons.io.file.PathUtils;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.util.Utils;
import org.eclipse.jetty.client.ContentResponse;
import org.eclipse.jetty.http.HttpHeader;
import org.junit.BeforeClass;
import org.junit.Test;

/** Compares the same permission rules and conditional reads on a loaded core across revisions. */
public class JaxRsCorePermissionComparisonTest extends SolrCloudTestCase {
  private static final String PASSWORD = "pwd";
  private static final String CONFIG = "/api/collections/allowed/config";
  private static final String OVERLAY = CONFIG + "/overlay";
  private static final String NEVER = "/api/collections/never/config/overlay";

  /** Keep the real rule evaluation and record the contexts only for the requests below. */
  public static class RecordingRules extends RuleBasedAuthorizationPlugin {
    @Override
    public AuthorizationResponse authorize(AuthorizationContext context) {
      AuthorizationResponse result = super.authorize(context);
      if (context.getParams() != null && "yes".equals(context.getParams().get("authProbe"))) {
        var permission =
            context.getHandler() instanceof PermissionNameProvider provider
                ? provider.getPermissionName(context)
                : null;
        System.out.printf(
            Locale.ROOT,
            "RULE user=%s method=%s resource=%s type=%s collections=%s permission=%s status=%d%n",
            context.getUserPrincipal().getName(),
            context.getHttpMethod(),
            context.getResource(),
            context.getRequestType(),
            context.getCollectionRequests().stream().map(c -> c.collectionName).toList(),
            permission == null ? "none" : permission.getPermissionName(),
            result.statusCode);
      }
      return result;
    }
  }

  @BeforeClass
  public static void setupCluster() throws Exception {
    Path normal = configset("cache-control");
    Path never = createTempDir("never304");
    PathUtils.copyDirectory(normal, never);
    Path config = never.resolve("solrconfig.xml");
    String xml = Files.readString(config, StandardCharsets.UTF_8);
    assertTrue(xml.contains("<httpCaching>"));
    Files.writeString(
        config,
        xml.replace("<httpCaching>", "<httpCaching never304=\"true\">"),
        StandardCharsets.UTF_8);
    String hash = Sha256AuthenticationProvider.getSaltedHashedValue(PASSWORD);
    var authentication =
        Map.of(
            "class",
            "solr.BasicAuthPlugin",
            "blockUnknown",
            true,
            "credentials",
            Map.of("admin", hash, "reader", hash, "monitor", hash, "denied", hash));
    var authorization =
        Map.of(
            "class", RecordingRules.class.getName(),
            "permissions",
                List.of(
                    Map.of(
                        "name",
                        "locked-overlay",
                        "collection",
                        "locked",
                        "path",
                        "/config/overlay",
                        "role",
                        "admin"),
                    Map.of("name", "core-admin-read", "role", "reader"),
                    Map.of("name", "config-read", "role", "monitor"),
                    Map.of("name", "all", "role", "admin")),
            "user-role",
                Map.of(
                    "admin",
                    List.of("admin", "reader", "monitor"),
                    "reader",
                    "reader",
                    "monitor",
                    "monitor",
                    "denied",
                    "denied"));
    configureCluster(1)
        .addConfig("normal", normal)
        .addConfig("never", never)
        .withSecurityJson(
            Utils.toJSONString(
                Map.of("authentication", authentication, "authorization", authorization)))
        .configure();
    for (String name : List.of("allowed", "locked", "never")) {
      var create =
          CollectionAdminRequest.createCollection(
              name, "never".equals(name) ? "never" : "normal", 1, 1);
      create.setBasicAuthCredentials("admin", PASSWORD);
      create.process(cluster.getSolrClient());
      cluster.waitForActiveCollection(name, 1, 1);
    }
  }

  private ContentResponse request(
      String path, String user, String method, HttpHeader condition, String value)
      throws Exception {
    String credentials =
        Base64.getEncoder()
            .encodeToString((user + ":" + PASSWORD).getBytes(StandardCharsets.UTF_8));
    var jetty = cluster.getJettySolrRunner(0);
    String url = jetty.getBaseUrl().toURI().resolve(path + "?wt=json&authProbe=yes").toString();
    var request = jetty.getSolrClient().getHttpClient().newRequest(url).method(method);
    request.headers(
        headers -> {
          headers.put(HttpHeader.AUTHORIZATION, "Basic " + credentials);
          if (condition != null) headers.put(condition, value);
        });
    ContentResponse response = request.send();
    System.out.printf(
        Locale.ROOT,
        "HTTP user=%s method=%s path=%s condition=%s value=%s status=%d etag=%b lastModified=%b bytes=%d%n",
        user,
        method,
        path,
        condition,
        value,
        response.getStatus(),
        response.getHeaders().get(HttpHeader.ETAG) != null,
        response.getHeaders().get(HttpHeader.LAST_MODIFIED) != null,
        response.getContent().length);
    return response;
  }

  private String replicationPath() {
    String core = getCollectionState("allowed").getSlice("shard1").getLeader().getCoreName();
    return "/api/cores/" + core + "/replication";
  }

  private void checkDetails(String user) throws Exception {
    ContentResponse response = request(replicationPath(), user, "GET", null, null);
    assertEquals("replication details for " + user, 200, response.getStatus());
    assertTrue(
        Utils.fromJSON(response.getContent()) instanceof Map<?, ?> body
            && body.get("details") instanceof Map<?, ?>);
  }

  @Test
  public void testDefaultCoreAdminReadOnLoadedCore() throws Exception {
    checkDetails("reader");
  }

  @Test
  public void testReplicationControls() throws Exception {
    checkDetails("admin");
    assertEquals(403, request(replicationPath(), "denied", "GET", null, null).getStatus());
  }

  @Test
  public void testDefaultConfigRead() throws Exception {
    assertEquals(200, request(OVERLAY, "monitor", "GET", null, null).getStatus());
  }

  @Test
  public void testCollectionAndDenialControls() throws Exception {
    String locked = "/api/collections/locked/config/overlay";
    assertEquals(200, request(locked, "admin", "GET", null, null).getStatus());
    assertEquals(403, request(locked, "monitor", "GET", null, null).getStatus());
    assertEquals(403, request(OVERLAY, "denied", "GET", HttpHeader.IF_NONE_MATCH, "*").getStatus());
  }

  private void checkCondition(String path, HttpHeader condition, String value, int expected)
      throws Exception {
    // Use a principal allowed by the catch-all and the named permission on either revision.
    var get = request(path, "admin", "GET", condition, value);
    var head = request(path, "admin", "HEAD", condition, value);
    assertEquals(
        path + " " + condition,
        List.of(expected, expected),
        List.of(get.getStatus(), head.getStatus()));
    assertEquals(0, head.getContent().length);
    if (expected == 304) assertEquals(0, get.getContent().length);
  }

  @Test
  public void testFullConfigWildcard() throws Exception {
    checkCondition(CONFIG, HttpHeader.IF_NONE_MATCH, "*", 304);
  }

  @Test
  public void testFullConfigNonmatchingTag() throws Exception {
    checkCondition(CONFIG, HttpHeader.IF_MATCH, "\"old\"", 412);
  }

  @Test
  public void testOverlayNonmatchingTagWithNever304() throws Exception {
    checkCondition(NEVER, HttpHeader.IF_MATCH, "\"old\"", 412);
  }

  @Test
  public void testConditionalControls() throws Exception {
    checkCondition(CONFIG, null, null, 200);
    checkCondition(OVERLAY, HttpHeader.IF_NONE_MATCH, "*", 304);
    checkCondition(OVERLAY, HttpHeader.IF_MATCH, "\"old\"", 412);
    checkCondition(NEVER, HttpHeader.IF_NONE_MATCH, "*", 200);
  }
}
