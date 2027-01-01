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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.apache.solr.client.solrj.RemoteSolrException;
import org.apache.solr.client.solrj.request.V2Request;
import org.apache.solr.common.util.Utils;
import org.apache.solr.security.Sha256AuthenticationProvider;
import org.junit.BeforeClass;
import org.junit.Test;

/** Compares ordinary allow and deny decisions under a custom route rule. */
public class OverseerCustomRuleComparisonTest extends SolrCloudTestCase {
  private static final String PASSWORD = "pwd";

  @BeforeClass
  public static void setupCluster() throws Exception {
    String hash = Sha256AuthenticationProvider.getSaltedHashedValue(PASSWORD);
    Map<String, Object> routeRule = new LinkedHashMap<>();
    routeRule.put("name", "overseer-status-reader");
    routeRule.put("collection", null);
    routeRule.put("path", "/cluster/overseer");
    routeRule.put("method", "GET");
    routeRule.put("role", List.of("viewer", "admin"));
    Map<String, Object> security =
        Map.of(
            "authentication",
            Map.of(
                "blockUnknown", true,
                "class", "solr.BasicAuthPlugin",
                "credentials", Map.of("viewer", hash, "reader", hash, "admin", hash)),
            "authorization",
            Map.of(
                "class", "solr.RuleBasedAuthorizationPlugin",
                "permissions", List.of(routeRule, Map.of("name", "all", "role", "admin")),
                "user-role", Map.of("viewer", "viewer", "reader", "reader", "admin", "admin")));
    configureCluster(1).withSecurityJson(Utils.toJSONString(security)).configure();
  }

  @Test
  public void compareOrdinaryDecisions() throws Exception {
    Map<String, Integer> statuses = new TreeMap<>();
    for (String user : List.of("viewer", "reader", "admin")) {
      var request = new V2Request.Builder("/cluster/overseer").GET().build();
      request.setBasicAuthCredentials(user, PASSWORD);
      try {
        request.process(cluster.getJettySolrRunner(0).getSolrClient());
        statuses.put(user, 200);
      } catch (RemoteSolrException e) {
        statuses.put(user, e.code());
      }
    }
    String output = System.getenv("OVERSEER_RULE_OUTPUT");
    assertNotNull("Set OVERSEER_RULE_OUTPUT to an absolute evidence path", output);
    Files.writeString(Path.of(output), Utils.toJSONString(statuses), StandardCharsets.UTF_8);
    assertEquals(Integer.valueOf(200), statuses.get("viewer"));
    assertEquals(Integer.valueOf(403), statuses.get("reader"));
    assertEquals(Integer.valueOf(200), statuses.get("admin"));
  }
}
