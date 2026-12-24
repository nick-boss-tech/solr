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

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.util.Utils;
import org.apache.solr.util.ExternalPaths;
import org.junit.BeforeClass;
import org.junit.Test;

/** Observe raw query strings through Jetty, including values a typed client would normalize. */
@SuppressSSL
public class SchemaBooleanProbeTest extends SolrCloudTestCase {
  private static final String COLLECTION = "schema_bool_probe";

  @BeforeClass
  public static void setupProbe() throws Exception {
    configureCluster(1).addConfig("tech", ExternalPaths.TECHPRODUCTS_CONFIGSET).configure();
    CollectionAdminRequest.createCollection(COLLECTION, "tech", 1, 1).process(cluster.getSolrClient());
    cluster.waitForActiveCollection(COLLECTION, 1, 1);
  }

  private record Reply(int status, Map<?, ?> body) {}

  private static Reply get(String url) throws IOException {
    HttpURLConnection c = (HttpURLConnection) URI.create(url).toURL().openConnection();
    c.setInstanceFollowRedirects(false);
    c.setConnectTimeout(10000);
    c.setReadTimeout(30000);
    try {
      int status = c.getResponseCode();
      try (var in = status >= 400 ? c.getErrorStream() : c.getInputStream()) {
        if (in == null) throw new IOException("HTTP " + status + " without a body at " + url);
        String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        System.err.println("PROBE_HTTP " + url + " status=" + status + " body=" + json);
        return new Reply(status, (Map<?, ?>) Utils.fromJSONString(json));
      }
    } finally {
      c.disconnect();
    }
  }

  private static boolean single(String endpoint, String query) throws IOException {
    Reply r = get(endpoint + "/x_s?wt=json" + query);
    if (r.status() == 404) {
      assertTrue("unexpected 404 " + r.body(), String.valueOf(r.body().get("error")).contains("x_s"));
      return false;
    }
    assertEquals(r.toString(), 200, r.status());
    Map<?, ?> field = (Map<?, ?>) r.body().get("field");
    assertEquals("x_s", field.get("name"));
    assertEquals("*_s", field.get("dynamicBase"));
    return true;
  }

  @Test
  public void testHttpBooleanMatrix() throws Exception {
    var jetty = cluster.getJettySolrRunner(0);
    String v1 = jetty.getBaseUrl() + "/" + COLLECTION + "/schema/fields";
    String v2 = jetty.getBaseURLV2() + "/collections/" + COLLECTION + "/schema/fields";
    for (String value : List.of("true", "on", "yes", "false", "absent")) {
      String flag = value.equals("absent") ? "" : "&includeDynamic=" + value;
      boolean oldTrue = value.equals("true") || value.equals("on") || value.equals("yes");
      boolean v1Match = single(v1, flag);
      boolean withFl = single(v2, "&fl=x_s" + flag);
      boolean withoutFl = single(v2, flag);
      Reply list = get(v2 + "?wt=json&fl=id,x_s" + flag);
      assertEquals(list.toString(), 200, list.status());
      List<?> fields = (List<?>) list.body().get("fields");
      boolean listed = fields.stream().anyMatch(f -> "x_s".equals(((Map<?, ?>) f).get("name")));
      System.err.println("PROBE_SCHEMA value=" + value + " v1=" + v1Match + " withFl=" + withFl
          + " withoutFl=" + withoutFl + " list=" + listed);
      assertTrue(fields.stream().anyMatch(f -> "id".equals(((Map<?, ?>) f).get("name"))));
      assertEquals(value, oldTrue, v1Match);
      assertEquals(value, oldTrue, listed);
      if (value.equals("true")) assertTrue(withFl);
      if (!oldTrue) {
        assertFalse(withFl);
        assertFalse(withoutFl);
      }
    }
  }
}
