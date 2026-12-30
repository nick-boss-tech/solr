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
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.apache.solr.client.solrj.RemoteSolrException;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.GenericSolrRequest;
import org.apache.solr.client.solrj.request.LoggingApi;
import org.apache.solr.client.solrj.request.V2Request;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.util.Utils;
import org.eclipse.jetty.client.ContentResponse;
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
                Map.of(
                    "admin",
                    hash,
                    "monitor",
                    hash,
                    "reader",
                    hash,
                    "collreader",
                    hash,
                    "editor",
                    hash)),
            "authorization",
            Map.of(
                "class",
                "solr.RuleBasedAuthorizationPlugin",
                "permissions",
                List.of(
                    Map.of(
                        "name",
                        "locked-config",
                        "collection",
                        "locked",
                        "path",
                        "/config/properties/*",
                        "role",
                        "admin"),
                    Map.of("name", "config-read", "role", "monitor"),
                    Map.of("name", "config-edit", "role", "editor"),
                    Map.of("name", "collection-admin-read", "role", "collreader"),
                    Map.of("name", "all", "role", "admin")),
                "user-role",
                Map.of(
                    "admin",
                    List.of("admin", "editor", "monitor"),
                    "monitor",
                    "monitor",
                    "reader",
                    "reader",
                    "collreader",
                    "collreader",
                    "editor",
                    "editor")));
    configureCluster(1)
        .addConfig("conf", configset("cloud-minimal"))
        .withSecurityJson(Utils.toJSONString(security))
        .configure();
  }

  private static void listLoggers(String user) throws Exception {
    LoggingApi.ListAllLoggersAndLevels req = new LoggingApi.ListAllLoggersAndLevels();
    req.setBasicAuthCredentials(user, PASSWORD);
    req.process(cluster.getJettySolrRunner(0).getSolrClient());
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

  @Test
  public void testNodeRoleReadPermissions() throws Exception {
    String node = cluster.getJettySolrRunner(0).getNodeName();
    for (String path :
        List.of(
            "/cluster/node-roles",
            "/cluster/node-roles/supported",
            "/cluster/node-roles/role/data",
            "/cluster/node-roles/role/data/on",
            "/cluster/node-roles/node/" + node)) {
      final var forbidden = new V2Request.Builder(path).GET().build();
      forbidden.setBasicAuthCredentials("reader", PASSWORD);
      assertEquals(
          path,
          403,
          expectThrows(
                  RemoteSolrException.class,
                  () -> forbidden.process(cluster.getJettySolrRunner(0).getSolrClient()))
              .code());
      final var allowed = new V2Request.Builder(path).GET().build();
      allowed.setBasicAuthCredentials("collreader", PASSWORD);
      assertNotNull(path, allowed.process(cluster.getJettySolrRunner(0).getSolrClient()));
    }
  }

  @Test
  public void testCommonPropertyEditPermissions() throws Exception {
    String collection = "config_permissions";
    var client = cluster.getJettySolrRunner(0).getSolrClient();
    var create = CollectionAdminRequest.createCollection(collection, "conf", 1, 1);
    create.setBasicAuthCredentials("admin", PASSWORD);
    create.process(client);
    cluster.waitForActiveCollection(collection, 1, 1);
    try {
      String core = getCollectionState(collection).getSlice("shard1").getLeader().getCoreName();
      for (String prefix :
          List.of("/collections/" + collection, "/c/" + collection, "/cores/" + core)) {
        String path = prefix + "/config/properties/updateHandler.autoCommit.maxDocs";
        for (SolrRequest.METHOD method :
            List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
          var builder = new V2Request.Builder(path).withMethod(method);
          if (method == SolrRequest.METHOD.PUT) builder.withPayload(Map.of("value", 100));
          var forbidden = builder.build();
          forbidden.setBasicAuthCredentials("monitor", PASSWORD);
          assertEquals(
              403, expectThrows(RemoteSolrException.class, () -> forbidden.process(client)).code());
          var allowed = builder.build();
          allowed.setBasicAuthCredentials("editor", PASSWORD);
          assertNotNull(allowed.process(client));
        }
      }
      var read =
          new V2Request.Builder("/collections/" + collection + "/config/overlay").GET().build();
      read.setBasicAuthCredentials("editor", PASSWORD);
      assertEquals(403, expectThrows(RemoteSolrException.class, () -> read.process(client)).code());
      var version = new GenericSolrRequest(SolrRequest.METHOD.GET, "/config/znodeVersion");
      version.setRequiresCollection(true);
      version.setBasicAuthCredentials("editor", PASSWORD);
      assertEquals(
          403,
          expectThrows(RemoteSolrException.class, () -> version.process(client, collection))
              .code());
    } finally {
      var delete = CollectionAdminRequest.deleteCollection(collection);
      delete.setBasicAuthCredentials("admin", PASSWORD);
      delete.process(client);
    }
  }

  @Test
  public void testSearchComponentEditPermissions() throws Exception {
    String collection = "component_config_permissions";
    var client = cluster.getJettySolrRunner(0).getSolrClient();
    var create = CollectionAdminRequest.createCollection(collection, "conf", 1, 1);
    create.setBasicAuthCredentials("admin", PASSWORD);
    create.process(client);
    cluster.waitForActiveCollection(collection, 1, 1);
    try {
      String path = "/collections/" + collection + "/config/searchComponents/example";
      for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
        var builder = new V2Request.Builder(path).withMethod(method);
        if (method == SolrRequest.METHOD.PUT) {
          builder.withPayload(Map.of("class", "org.apache.solr.handler.component.TermsComponent"));
        }
        var forbidden = builder.build();
        forbidden.setBasicAuthCredentials("monitor", PASSWORD);
        assertEquals(
            403, expectThrows(RemoteSolrException.class, () -> forbidden.process(client)).code());
        var allowed = builder.build();
        allowed.setBasicAuthCredentials("editor", PASSWORD);
        assertNotNull(allowed.process(client));
        if (method == SolrRequest.METHOD.PUT) {
          var readDenied = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readDenied.setBasicAuthCredentials("reader", PASSWORD);
          assertEquals(
              403,
              expectThrows(RemoteSolrException.class, () -> readDenied.process(client)).code());
          var readAllowed = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readAllowed.setBasicAuthCredentials("monitor", PASSWORD);
          assertNotNull(readAllowed.process(client));
        }
      }
    } finally {
      var delete = CollectionAdminRequest.deleteCollection(collection);
      delete.setBasicAuthCredentials("admin", PASSWORD);
      delete.process(client);
    }
  }

  @Test
  public void testQueryConverterEditPermissions() throws Exception {
    String collection = "component_config_permissions";
    var client = cluster.getJettySolrRunner(0).getSolrClient();
    var create = CollectionAdminRequest.createCollection(collection, "conf", 1, 1);
    create.setBasicAuthCredentials("admin", PASSWORD);
    create.process(client);
    cluster.waitForActiveCollection(collection, 1, 1);
    try {
      String path = "/collections/" + collection + "/config/queryConverters/example";
      for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
        var builder = new V2Request.Builder(path).withMethod(method);
        if (method == SolrRequest.METHOD.PUT) {
          builder.withPayload(Map.of("class", "org.apache.solr.spelling.SpellingQueryConverter"));
        }
        var forbidden = builder.build();
        forbidden.setBasicAuthCredentials("monitor", PASSWORD);
        assertEquals(
            403, expectThrows(RemoteSolrException.class, () -> forbidden.process(client)).code());
        var allowed = builder.build();
        allowed.setBasicAuthCredentials("editor", PASSWORD);
        assertNotNull(allowed.process(client));
        if (method == SolrRequest.METHOD.PUT) {
          var readDenied = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readDenied.setBasicAuthCredentials("reader", PASSWORD);
          assertEquals(
              403,
              expectThrows(RemoteSolrException.class, () -> readDenied.process(client)).code());
          var readAllowed = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readAllowed.setBasicAuthCredentials("monitor", PASSWORD);
          assertNotNull(readAllowed.process(client));
        }
      }
    } finally {
      var delete = CollectionAdminRequest.deleteCollection(collection);
      delete.setBasicAuthCredentials("admin", PASSWORD);
      delete.process(client);
    }
  }

  @Test
  public void testResponseWriterEditPermissions() throws Exception {
    String collection = "component_config_permissions";
    var client = cluster.getJettySolrRunner(0).getSolrClient();
    var create = CollectionAdminRequest.createCollection(collection, "conf", 1, 1);
    create.setBasicAuthCredentials("admin", PASSWORD);
    create.process(client);
    cluster.waitForActiveCollection(collection, 1, 1);
    try {
      String path = "/collections/" + collection + "/config/queryResponseWriters/example";
      for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
        var builder = new V2Request.Builder(path).withMethod(method);
        if (method == SolrRequest.METHOD.PUT) {
          builder.withPayload(Map.of("class", "org.apache.solr.response.JSONResponseWriter"));
        }
        var forbidden = builder.build();
        forbidden.setBasicAuthCredentials("monitor", PASSWORD);
        assertEquals(
            403, expectThrows(RemoteSolrException.class, () -> forbidden.process(client)).code());
        var allowed = builder.build();
        allowed.setBasicAuthCredentials("editor", PASSWORD);
        assertNotNull(allowed.process(client));
        if (method == SolrRequest.METHOD.PUT) {
          var readDenied = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readDenied.setBasicAuthCredentials("reader", PASSWORD);
          assertEquals(
              403,
              expectThrows(RemoteSolrException.class, () -> readDenied.process(client)).code());
          var readAllowed = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readAllowed.setBasicAuthCredentials("monitor", PASSWORD);
          assertNotNull(readAllowed.process(client));
        }
      }
    } finally {
      var delete = CollectionAdminRequest.deleteCollection(collection);
      delete.setBasicAuthCredentials("admin", PASSWORD);
      delete.process(client);
    }
  }

  @Test
  public void testQueryParserEditPermissions() throws Exception {
    String collection = "component_config_permissions";
    var client = cluster.getJettySolrRunner(0).getSolrClient();
    var create = CollectionAdminRequest.createCollection(collection, "conf", 1, 1);
    create.setBasicAuthCredentials("admin", PASSWORD);
    create.process(client);
    cluster.waitForActiveCollection(collection, 1, 1);
    try {
      String path = "/collections/" + collection + "/config/queryParsers/example";
      for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
        var builder = new V2Request.Builder(path).withMethod(method);
        if (method == SolrRequest.METHOD.PUT) {
          builder.withPayload(Map.of("class", "org.apache.solr.search.LuceneQParserPlugin"));
        }
        var forbidden = builder.build();
        forbidden.setBasicAuthCredentials("monitor", PASSWORD);
        assertEquals(
            403, expectThrows(RemoteSolrException.class, () -> forbidden.process(client)).code());
        var allowed = builder.build();
        allowed.setBasicAuthCredentials("editor", PASSWORD);
        assertNotNull(allowed.process(client));
        if (method == SolrRequest.METHOD.PUT) {
          var readDenied = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readDenied.setBasicAuthCredentials("reader", PASSWORD);
          assertEquals(
              403,
              expectThrows(RemoteSolrException.class, () -> readDenied.process(client)).code());
          var readAllowed = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readAllowed.setBasicAuthCredentials("monitor", PASSWORD);
          assertNotNull(readAllowed.process(client));
        }
      }
    } finally {
      var delete = CollectionAdminRequest.deleteCollection(collection);
      delete.setBasicAuthCredentials("admin", PASSWORD);
      delete.process(client);
    }
  }

  @Test
  public void testValueSourceParserEditPermissions() throws Exception {
    String collection = "component_config_permissions";
    var client = cluster.getJettySolrRunner(0).getSolrClient();
    var create = CollectionAdminRequest.createCollection(collection, "conf", 1, 1);
    create.setBasicAuthCredentials("admin", PASSWORD);
    create.process(client);
    cluster.waitForActiveCollection(collection, 1, 1);
    try {
      String path = "/collections/" + collection + "/config/valueSourceParsers/example";
      for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
        var builder = new V2Request.Builder(path).withMethod(method);
        if (method == SolrRequest.METHOD.PUT) {
          builder.withPayload(
              Map.of("class", "org.apache.solr.search.VectorSimilaritySourceParser"));
        }
        var forbidden = builder.build();
        forbidden.setBasicAuthCredentials("monitor", PASSWORD);
        assertEquals(
            403, expectThrows(RemoteSolrException.class, () -> forbidden.process(client)).code());
        var allowed = builder.build();
        allowed.setBasicAuthCredentials("editor", PASSWORD);
        assertNotNull(allowed.process(client));
        if (method == SolrRequest.METHOD.PUT) {
          var readDenied = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readDenied.setBasicAuthCredentials("reader", PASSWORD);
          assertEquals(
              403,
              expectThrows(RemoteSolrException.class, () -> readDenied.process(client)).code());
          var readAllowed = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readAllowed.setBasicAuthCredentials("monitor", PASSWORD);
          assertNotNull(readAllowed.process(client));
        }
      }
    } finally {
      var delete = CollectionAdminRequest.deleteCollection(collection);
      delete.setBasicAuthCredentials("admin", PASSWORD);
      delete.process(client);
    }
  }

  @Test
  public void testTransformerEditPermissions() throws Exception {
    String collection = "component_config_permissions";
    var client = cluster.getJettySolrRunner(0).getSolrClient();
    var create = CollectionAdminRequest.createCollection(collection, "conf", 1, 1);
    create.setBasicAuthCredentials("admin", PASSWORD);
    create.process(client);
    cluster.waitForActiveCollection(collection, 1, 1);
    try {
      String path = "/collections/" + collection + "/config/transformers/example";
      for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
        var builder = new V2Request.Builder(path).withMethod(method);
        if (method == SolrRequest.METHOD.PUT) {
          builder.withPayload(
              Map.of("class", "org.apache.solr.response.transform.DocIdAugmenterFactory"));
        }
        var forbidden = builder.build();
        forbidden.setBasicAuthCredentials("monitor", PASSWORD);
        assertEquals(
            403, expectThrows(RemoteSolrException.class, () -> forbidden.process(client)).code());
        var allowed = builder.build();
        allowed.setBasicAuthCredentials("editor", PASSWORD);
        assertNotNull(allowed.process(client));
        if (method == SolrRequest.METHOD.PUT) {
          var readDenied = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readDenied.setBasicAuthCredentials("reader", PASSWORD);
          assertEquals(
              403,
              expectThrows(RemoteSolrException.class, () -> readDenied.process(client)).code());
          var readAllowed = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readAllowed.setBasicAuthCredentials("monitor", PASSWORD);
          assertNotNull(readAllowed.process(client));
        }
      }
    } finally {
      var delete = CollectionAdminRequest.deleteCollection(collection);
      delete.setBasicAuthCredentials("admin", PASSWORD);
      delete.process(client);
    }
  }

  @Test
  public void testExpressibleEditPermissions() throws Exception {
    String collection = "component_config_permissions";
    var client = cluster.getJettySolrRunner(0).getSolrClient();
    var create = CollectionAdminRequest.createCollection(collection, "conf", 1, 1);
    create.setBasicAuthCredentials("admin", PASSWORD);
    create.process(client);
    cluster.waitForActiveCollection(collection, 1, 1);
    try {
      String path = "/collections/" + collection + "/config/expressibles/example";
      for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
        var builder = new V2Request.Builder(path).withMethod(method);
        if (method == SolrRequest.METHOD.PUT) {
          builder.withPayload(
              Map.of("class", "org.apache.solr.client.solrj.io.stream.UniqueStream"));
        }
        var forbidden = builder.build();
        forbidden.setBasicAuthCredentials("monitor", PASSWORD);
        assertEquals(
            403, expectThrows(RemoteSolrException.class, () -> forbidden.process(client)).code());
        var allowed = builder.build();
        allowed.setBasicAuthCredentials("editor", PASSWORD);
        assertNotNull(allowed.process(client));
        if (method == SolrRequest.METHOD.PUT) {
          var readDenied = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readDenied.setBasicAuthCredentials("reader", PASSWORD);
          assertEquals(
              403,
              expectThrows(RemoteSolrException.class, () -> readDenied.process(client)).code());
          var readAllowed = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readAllowed.setBasicAuthCredentials("monitor", PASSWORD);
          assertNotNull(readAllowed.process(client));
        }
      }
    } finally {
      var delete = CollectionAdminRequest.deleteCollection(collection);
      delete.setBasicAuthCredentials("admin", PASSWORD);
      delete.process(client);
    }
  }

  @Test
  public void testInitParamsEditPermissions() throws Exception {
    String collection = "component_config_permissions";
    var client = cluster.getJettySolrRunner(0).getSolrClient();
    var create = CollectionAdminRequest.createCollection(collection, "conf", 1, 1);
    create.setBasicAuthCredentials("admin", PASSWORD);
    create.process(client);
    cluster.waitForActiveCollection(collection, 1, 1);
    try {
      String path = "/collections/" + collection + "/config/initParams/example";
      for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
        var builder = new V2Request.Builder(path).withMethod(method);
        if (method == SolrRequest.METHOD.PUT) {
          builder.withPayload(Map.of("path", "/select"));
        }
        var forbidden = builder.build();
        forbidden.setBasicAuthCredentials("monitor", PASSWORD);
        assertEquals(
            403, expectThrows(RemoteSolrException.class, () -> forbidden.process(client)).code());
        var allowed = builder.build();
        allowed.setBasicAuthCredentials("editor", PASSWORD);
        assertNotNull(allowed.process(client));
        if (method == SolrRequest.METHOD.PUT) {
          var readDenied =
              new V2Request.Builder(path.substring(0, path.lastIndexOf('/')))
                  .withMethod(SolrRequest.METHOD.GET)
                  .build();
          readDenied.setBasicAuthCredentials("reader", PASSWORD);
          assertEquals(
              403,
              expectThrows(RemoteSolrException.class, () -> readDenied.process(client)).code());
          var readAllowed =
              new V2Request.Builder(path.substring(0, path.lastIndexOf('/')))
                  .withMethod(SolrRequest.METHOD.GET)
                  .build();
          readAllowed.setBasicAuthCredentials("monitor", PASSWORD);
          assertNotNull(readAllowed.process(client));
        }
      }
    } finally {
      var delete = CollectionAdminRequest.deleteCollection(collection);
      delete.setBasicAuthCredentials("admin", PASSWORD);
      delete.process(client);
    }
  }

  @Test
  public void testListenerEditPermissions() throws Exception {
    String collection = "component_config_permissions";
    var client = cluster.getJettySolrRunner(0).getSolrClient();
    var create = CollectionAdminRequest.createCollection(collection, "conf", 1, 1);
    create.setBasicAuthCredentials("admin", PASSWORD);
    create.process(client);
    cluster.waitForActiveCollection(collection, 1, 1);
    try {
      String path = "/collections/" + collection + "/config/listeners/example";
      for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
        var builder = new V2Request.Builder(path).withMethod(method);
        if (method == SolrRequest.METHOD.PUT) {
          builder.withPayload(
              Map.of("class", "org.apache.solr.core.MockEventListener", "event", "firstSearcher"));
        }
        var forbidden = builder.build();
        forbidden.setBasicAuthCredentials("monitor", PASSWORD);
        assertEquals(
            403, expectThrows(RemoteSolrException.class, () -> forbidden.process(client)).code());
        var allowed = builder.build();
        allowed.setBasicAuthCredentials("editor", PASSWORD);
        assertNotNull(allowed.process(client));
        if (method == SolrRequest.METHOD.PUT) {
          var readDenied =
              new V2Request.Builder(path.substring(0, path.lastIndexOf('/')))
                  .withMethod(SolrRequest.METHOD.GET)
                  .build();
          readDenied.setBasicAuthCredentials("reader", PASSWORD);
          assertEquals(
              403,
              expectThrows(RemoteSolrException.class, () -> readDenied.process(client)).code());
          var readAllowed =
              new V2Request.Builder(path.substring(0, path.lastIndexOf('/')))
                  .withMethod(SolrRequest.METHOD.GET)
                  .build();
          readAllowed.setBasicAuthCredentials("monitor", PASSWORD);
          assertNotNull(readAllowed.process(client));
        }
      }
    } finally {
      var delete = CollectionAdminRequest.deleteCollection(collection);
      delete.setBasicAuthCredentials("admin", PASSWORD);
      delete.process(client);
    }
  }

  @Test
  public void testRequestHandlerEditPermissions() throws Exception {
    String collection = "component_config_permissions";
    var client = cluster.getJettySolrRunner(0).getSolrClient();
    var create = CollectionAdminRequest.createCollection(collection, "conf", 1, 1);
    create.setBasicAuthCredentials("admin", PASSWORD);
    create.process(client);
    cluster.waitForActiveCollection(collection, 1, 1);
    try {
      String path = "/collections/" + collection + "/config/requestHandlers";
      for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
        var builder =
            new V2Request.Builder(path)
                .withMethod(method)
                .withParams(params("componentName", "/v2/nested"));
        if (method == SolrRequest.METHOD.PUT) {
          builder.withPayload(Map.of("class", "org.apache.solr.handler.DumpRequestHandler"));
        }
        var forbidden = builder.build();
        forbidden.setBasicAuthCredentials("monitor", PASSWORD);
        assertEquals(
            403, expectThrows(RemoteSolrException.class, () -> forbidden.process(client)).code());
        var allowed = builder.build();
        allowed.setBasicAuthCredentials("editor", PASSWORD);
        assertNotNull(allowed.process(client));
        if (method == SolrRequest.METHOD.PUT) {
          var readDenied =
              new V2Request.Builder(path)
                  .withMethod(SolrRequest.METHOD.GET)
                  .withParams(params("componentName", "/v2/nested"))
                  .build();
          readDenied.setBasicAuthCredentials("reader", PASSWORD);
          assertEquals(
              403,
              expectThrows(RemoteSolrException.class, () -> readDenied.process(client)).code());
          var readAllowed =
              new V2Request.Builder(path)
                  .withMethod(SolrRequest.METHOD.GET)
                  .withParams(params("componentName", "/v2/nested"))
                  .build();
          readAllowed.setBasicAuthCredentials("monitor", PASSWORD);
          assertNotNull(readAllowed.process(client));
        }
      }
    } finally {
      var delete = CollectionAdminRequest.deleteCollection(collection);
      delete.setBasicAuthCredentials("admin", PASSWORD);
      delete.process(client);
    }
  }

  @Test
  public void testUpdateProcessorEditPermissions() throws Exception {
    String collection = "component_config_permissions";
    var client = cluster.getJettySolrRunner(0).getSolrClient();
    var create = CollectionAdminRequest.createCollection(collection, "conf", 1, 1);
    create.setBasicAuthCredentials("admin", PASSWORD);
    create.process(client);
    cluster.waitForActiveCollection(collection, 1, 1);
    try {
      String path = "/collections/" + collection + "/config/updateProcessors/example";
      for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
        var builder = new V2Request.Builder(path).withMethod(method);
        if (method == SolrRequest.METHOD.PUT) {
          builder.withPayload(
              Map.of("class", "org.apache.solr.update.processor.LogUpdateProcessorFactory"));
        }
        var forbidden = builder.build();
        forbidden.setBasicAuthCredentials("monitor", PASSWORD);
        assertEquals(
            403, expectThrows(RemoteSolrException.class, () -> forbidden.process(client)).code());
        var allowed = builder.build();
        allowed.setBasicAuthCredentials("editor", PASSWORD);
        assertNotNull(allowed.process(client));
        if (method == SolrRequest.METHOD.PUT) {
          var readDenied = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readDenied.setBasicAuthCredentials("reader", PASSWORD);
          assertEquals(
              403,
              expectThrows(RemoteSolrException.class, () -> readDenied.process(client)).code());
          var readAllowed = new V2Request.Builder(path).withMethod(SolrRequest.METHOD.GET).build();
          readAllowed.setBasicAuthCredentials("monitor", PASSWORD);
          assertNotNull(readAllowed.process(client));
        }
      }
    } finally {
      var delete = CollectionAdminRequest.deleteCollection(collection);
      delete.setBasicAuthCredentials("admin", PASSWORD);
      delete.process(client);
    }
  }

  @Test
  public void testCollectionSpecificPathPermissionStillApplies() throws Exception {
    var client = cluster.getJettySolrRunner(0).getSolrClient();
    var create = CollectionAdminRequest.createCollection("locked", "conf", 1, 1);
    create.setBasicAuthCredentials("admin", PASSWORD);
    create.process(client);
    cluster.waitForActiveCollection("locked", 1, 1);
    try {
      String path = "/collections/locked/config/properties/updateHandler.autoCommit.maxDocs";
      for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
        var builder = new V2Request.Builder(path).withMethod(method);
        if (method == SolrRequest.METHOD.PUT) builder.withPayload(Map.of("value", 100));
        var forbidden = builder.build();
        forbidden.setBasicAuthCredentials("editor", PASSWORD);
        assertEquals(
            403, expectThrows(RemoteSolrException.class, () -> forbidden.process(client)).code());
        var allowed = builder.build();
        allowed.setBasicAuthCredentials("admin", PASSWORD);
        assertNotNull(allowed.process(client));
      }
    } finally {
      var delete = CollectionAdminRequest.deleteCollection("locked");
      delete.setBasicAuthCredentials("admin", PASSWORD);
      delete.process(client);
    }
  }

  @Test
  public void testConditionalRequestsAreAuthorizedBeforeResponse() throws Exception {
    var node = cluster.getJettySolrRunner(0);
    var client = node.getSolrClient();
    var create = CollectionAdminRequest.createCollection("cache_auth", "conf", 1, 1);
    create.setBasicAuthCredentials("admin", PASSWORD);
    create.process(client);
    cluster.waitForActiveCollection("cache_auth", 1, 1);
    try {
      String configUrl =
          node.getBaseUrl()
              .toURI()
              .resolve("/api/collections/cache_auth/config/overlay")
              .toString();
      assertEquals(403, conditionalGet(configUrl, "reader").getStatus());
      assertEquals(200, conditionalGet(configUrl, "monitor").getStatus());
      String unknownUrl =
          node.getBaseUrl().toURI().resolve("/api/collections/cache_auth/not-an-api").toString();
      assertEquals(404, conditionalGet(unknownUrl, "reader").getStatus());
      String selectUrl = node.getBaseUrl() + "/cache_auth/select?q=*:*";
      assertEquals(403, conditionalGet(selectUrl, "reader").getStatus());
      assertEquals(304, conditionalGet(selectUrl, "admin").getStatus());
    } finally {
      var delete = CollectionAdminRequest.deleteCollection("cache_auth");
      delete.setBasicAuthCredentials("admin", PASSWORD);
      delete.process(client);
    }
  }

  private ContentResponse conditionalGet(String url, String user) throws Exception {
    String credentials =
        Base64.getEncoder()
            .encodeToString((user + ":" + PASSWORD).getBytes(StandardCharsets.UTF_8));
    return cluster
        .getJettySolrRunner(0)
        .getSolrClient()
        .getHttpClient()
        .newRequest(url)
        .headers(
            headers -> {
              headers.put(HttpHeader.AUTHORIZATION, "Basic " + credentials);
              headers.put(HttpHeader.IF_NONE_MATCH, "*");
            })
        .send();
  }
}
