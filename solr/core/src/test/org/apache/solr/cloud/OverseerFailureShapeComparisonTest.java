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

import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import org.apache.solr.client.solrj.RemoteSolrException;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.common.util.JavaBinCodec;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.common.util.Utils;
import org.eclipse.jetty.client.ContentResponse;
import org.junit.BeforeClass;
import org.junit.Test;

/** Test-only base/head observation of a real Overseer failure's wire shape. */
public class OverseerFailureShapeComparisonTest extends SolrCloudTestCase {
  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2).withOverseer(true).addConfig("conf", configset("cloud-minimal")).configure();
  }

  @Test
  public void observeFailureResponseShapes() throws Exception {
    var client = cluster.getSolrClient();
    assertFalse(
        new CollectionAdminRequest.RequestApiDistributedProcessing()
            .process(client)
            .getIsCollectionApiDistributed());
    expectThrows(
        RemoteSolrException.class,
        () ->
            CollectionAdminRequest.splitShard("non_existent_collection")
                .setShardName("non_existent_shard")
                .process(client));

    var jetty = cluster.getJettySolrRunner(0);
    String url = jetty.getBaseURLV2().toString() + "/cluster/overseer";
    Map<String, Object> observations = new TreeMap<>();
    for (String style : List.of("default", "flat", "map", "arrarr", "arrmap", "arrntv")) {
      String query = "?wt=json" + (style.equals("default") ? "" : "&json.nl=" + style);
      ContentResponse response = jetty.getSolrClient().getHttpClient().GET(url + query);
      assertEquals("JSON status for " + style, 200, response.getStatus());
      Object parsed = Utils.fromJSON(response.getContent());
      observations.put("json-" + style, failureShape(parsed));
    }

    ContentResponse xml = jetty.getSolrClient().getHttpClient().GET(url + "?wt=xml");
    assertEquals("XML status", 200, xml.getStatus());
    observations.put("xml", xmlFailureShape(xml.getContentAsString()));

    ContentResponse binary = jetty.getSolrClient().getHttpClient().GET(url + "?wt=javabin");
    assertEquals("JavaBin status", 200, binary.getStatus());
    try (JavaBinCodec codec = new JavaBinCodec()) {
      Object parsed = codec.unmarshal(new ByteArrayInputStream(binary.getContent()));
      observations.put("javabin", failureShape(parsed));
    }

    String output = System.getenv("OVERSEER_COMPARISON_OUTPUT");
    assertNotNull("Set OVERSEER_COMPARISON_OUTPUT to an absolute evidence path", output);
    Files.writeString(Path.of(output), Utils.toJSONString(observations), StandardCharsets.UTF_8);
  }

  private static Object field(Object value, String name) {
    if (value instanceof NamedList<?> named) return named.get(name);
    if (value instanceof Map<?, ?> map) return map.get(name);
    throw new AssertionError("Expected object or NamedList for " + name + ": " + value);
  }

  private static Object failureShape(Object response) {
    Object ops = field(response, "collection_operations");
    assertNotNull("collection operations", ops);
    Object split = field(ops, "splitshard");
    assertNotNull("splitshard statistics", split);
    Object failures = field(split, "recent_failures");
    assertTrue("expected at least one failure", failures instanceof List<?>);
    List<?> list = (List<?>) failures;
    assertFalse("failure list is empty", list.isEmpty());
    Object first = list.get(0);
    assertNotNull("failure request", field(first, "request"));
    assertNotNull("failure response", field(first, "response"));
    return shape(first);
  }

  private static Object shape(Object value) {
    if (value == null) return "null";
    if (value instanceof NamedList<?> named) {
      List<Object> entries = new ArrayList<>();
      named.forEach((name, item) -> entries.add(List.of(safeName(name), shape(item))));
      return Map.of("NamedList", entries);
    }
    if (value instanceof Map<?, ?> map) {
      Map<String, Object> entries = new TreeMap<>();
      map.forEach((key, item) -> entries.put(safeName(String.valueOf(key)), shape(item)));
      return Map.of("object", entries);
    }
    if (value instanceof List<?> list) {
      List<Object> entries = new ArrayList<>();
      for (Object item : list) entries.add(shape(item));
      return Map.of("array", entries);
    }
    if (value instanceof Number) return "number";
    if (value instanceof Boolean) return "boolean";
    return "string";
  }

  private static String safeName(String name) {
    if (name == null) return "<null>";
    return name.length() > 100 ? "<long-name>" : name;
  }

  private static Object xmlFailureShape(String xml) throws Exception {
    XMLInputFactory factory = XMLInputFactory.newFactory();
    factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
    factory.setProperty("javax.xml.stream.isSupportingExternalEntities", false);
    var reader = factory.createXMLStreamReader(new StringReader(xml));
    List<String> nodes = new ArrayList<>();
    int depth = 0;
    boolean found = false;
    while (reader.hasNext()) {
      int event = reader.next();
      if (event == XMLStreamConstants.START_ELEMENT) {
        String name = reader.getAttributeValue(null, "name");
        if (!found && "recent_failures".equals(name)) {
          found = true;
          depth = 1;
        } else if (found) {
          depth++;
        }
        if (found) nodes.add("+" + reader.getLocalName() + ":" + safeName(name));
      } else if (event == XMLStreamConstants.END_ELEMENT && found) {
        nodes.add("-" + reader.getLocalName());
        if (--depth == 0) break;
      }
    }
    reader.close();
    assertTrue("XML recent_failures missing", found);
    return nodes;
  }
}
