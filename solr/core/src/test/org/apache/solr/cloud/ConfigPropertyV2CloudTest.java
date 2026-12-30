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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.apache.solr.client.api.model.IndexType;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.ConfigApi;
import org.apache.solr.client.solrj.request.V2Request;
import org.apache.solr.client.solrj.response.json.JsonMapResponseParser;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.util.ExecutorUtil;
import org.apache.solr.common.util.SolrNamedThreadFactory;
import org.apache.solr.common.util.Utils;
import org.apache.solr.embedded.JettySolrRunner;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

/** HTTP coverage for config property edits through a non-hosting node and concurrent writes. */
public class ConfigPropertyV2CloudTest extends SolrCloudTestCase {
  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2).addConfig("conf", configset("cloud-minimal")).configure();
  }

  @After
  public void cleanupCollections() throws Exception {
    cluster.deleteAllCollections();
  }

  @Test
  public void testSearchComponentWithGeneratedSolrJClient() throws Exception {
    String collection = "search_component_generated_client";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    ConfigApi.PutSearchComponent put =
        new ConfigApi.PutSearchComponent(IndexType.COLLECTION, collection, "termsTest");
    put.setPropertyClass("org.apache.solr.handler.component.TermsComponent");
    put.setAdditionalProperty("name", "termsTest");
    put.process(cluster.getSolrClient());
    var overlay =
        new V2Request.Builder("/collections/" + collection + "/config/overlay")
            .GET()
            .withResponseParser(new JsonMapResponseParser())
            .build()
            .process(cluster.getSolrClient());
    assertEquals(
        "org.apache.solr.handler.component.TermsComponent",
        overlay._get("overlay/searchComponent/termsTest/class"));
    new ConfigApi.DeleteSearchComponent(IndexType.COLLECTION, collection, "termsTest")
        .process(cluster.getSolrClient());
  }

  @Test
  public void testQueryConverterWithGeneratedSolrJClient() throws Exception {
    String collection = "query_converter_generated_client";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    ConfigApi.PutQueryConverter put =
        new ConfigApi.PutQueryConverter(IndexType.COLLECTION, collection, "converterTest");
    put.setPropertyClass("org.apache.solr.spelling.SpellingQueryConverter");
    put.setAdditionalProperty("name", "converterTest");
    put.process(cluster.getSolrClient());
    var overlay =
        new V2Request.Builder("/collections/" + collection + "/config/overlay")
            .GET()
            .withResponseParser(new JsonMapResponseParser())
            .build()
            .process(cluster.getSolrClient());
    assertEquals(
        "org.apache.solr.spelling.SpellingQueryConverter",
        overlay._get("overlay/queryConverter/converterTest/class"));
    new ConfigApi.DeleteQueryConverter(IndexType.COLLECTION, collection, "converterTest")
        .process(cluster.getSolrClient());
  }

  @Test
  public void testResponseWriterWithGeneratedSolrJClient() throws Exception {
    String collection = "response_writer_generated_client";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    ConfigApi.PutResponseWriter put =
        new ConfigApi.PutResponseWriter(IndexType.COLLECTION, collection, "writerTest");
    put.setPropertyClass("org.apache.solr.response.JSONResponseWriter");
    put.setAdditionalProperty("name", "writerTest");
    put.process(cluster.getSolrClient());
    var overlay =
        new V2Request.Builder("/collections/" + collection + "/config/overlay")
            .GET()
            .withResponseParser(new JsonMapResponseParser())
            .build()
            .process(cluster.getSolrClient());
    assertEquals(
        "org.apache.solr.response.JSONResponseWriter",
        overlay._get("overlay/queryResponseWriter/writerTest/class"));
    new ConfigApi.DeleteResponseWriter(IndexType.COLLECTION, collection, "writerTest")
        .process(cluster.getSolrClient());
  }

  @Test
  public void testQueryParserWithGeneratedSolrJClient() throws Exception {
    String collection = "query_parser_generated_client";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    ConfigApi.PutQueryParser put =
        new ConfigApi.PutQueryParser(IndexType.COLLECTION, collection, "parserTest");
    put.setPropertyClass("org.apache.solr.search.LuceneQParserPlugin");
    put.setAdditionalProperty("name", "parserTest");
    put.process(cluster.getSolrClient());
    var overlay =
        new V2Request.Builder("/collections/" + collection + "/config/overlay")
            .GET()
            .withResponseParser(new JsonMapResponseParser())
            .build()
            .process(cluster.getSolrClient());
    assertEquals(
        "org.apache.solr.search.LuceneQParserPlugin",
        overlay._get("overlay/queryParser/parserTest/class"));
    new ConfigApi.DeleteQueryParser(IndexType.COLLECTION, collection, "parserTest")
        .process(cluster.getSolrClient());
  }

  @Test
  public void testValueSourceParserWithGeneratedSolrJClient() throws Exception {
    String collection = "value_parser_generated_client";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    ConfigApi.PutValueSourceParser put =
        new ConfigApi.PutValueSourceParser(IndexType.COLLECTION, collection, "valueParserTest");
    put.setPropertyClass("org.apache.solr.search.VectorSimilaritySourceParser");
    put.setAdditionalProperty("name", "valueParserTest");
    put.process(cluster.getSolrClient());
    var overlay =
        new V2Request.Builder("/collections/" + collection + "/config/overlay")
            .GET()
            .withResponseParser(new JsonMapResponseParser())
            .build()
            .process(cluster.getSolrClient());
    assertEquals(
        "org.apache.solr.search.VectorSimilaritySourceParser",
        overlay._get("overlay/valueSourceParser/valueParserTest/class"));
    new ConfigApi.DeleteValueSourceParser(IndexType.COLLECTION, collection, "valueParserTest")
        .process(cluster.getSolrClient());
  }

  @Test
  public void testTransformerWithGeneratedSolrJClient() throws Exception {
    String collection = "transformer_generated_client";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    ConfigApi.PutTransformer put =
        new ConfigApi.PutTransformer(IndexType.COLLECTION, collection, "transformerTest");
    put.setPropertyClass("org.apache.solr.response.transform.DocIdAugmenterFactory");
    put.setAdditionalProperty("name", "transformerTest");
    put.process(cluster.getSolrClient());
    var overlay =
        new V2Request.Builder("/collections/" + collection + "/config/overlay")
            .GET()
            .withResponseParser(new JsonMapResponseParser())
            .build()
            .process(cluster.getSolrClient());
    assertEquals(
        "org.apache.solr.response.transform.DocIdAugmenterFactory",
        overlay._get("overlay/transformer/transformerTest/class"));
    new ConfigApi.DeleteTransformer(IndexType.COLLECTION, collection, "transformerTest")
        .process(cluster.getSolrClient());
  }

  @Test
  public void testListenerWithGeneratedSolrJClient() throws Exception {
    String collection = "listener_generated_client";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    ConfigApi.PutListener put =
        new ConfigApi.PutListener(IndexType.COLLECTION, collection, "v2listener");
    put.setPropertyClass("org.apache.solr.core.MockEventListener");
    put.setAdditionalProperty("event", "newSearcher");
    put.process(cluster.getSolrClient());
    var overlay =
        new V2Request.Builder("/collections/" + collection + "/config/overlay")
            .GET()
            .withResponseParser(new JsonMapResponseParser())
            .build()
            .process(cluster.getSolrClient());
    assertEquals("newSearcher", overlay._get("overlay/listener/v2listener/event"));
    new ConfigApi.DeleteListener(IndexType.COLLECTION, collection, "v2listener")
        .process(cluster.getSolrClient());
  }

  @Test
  public void testInitParamsWithGeneratedSolrJClient() throws Exception {
    String collection = "init_params_generated_client";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    ConfigApi.PutInitParams put =
        new ConfigApi.PutInitParams(IndexType.COLLECTION, collection, "v2init");
    put.setAdditionalProperty("path", "/select");
    put.setAdditionalProperty("defaults", Map.of("v2param", "value"));
    put.process(cluster.getSolrClient());
    var overlay =
        new V2Request.Builder("/collections/" + collection + "/config/overlay")
            .GET()
            .withResponseParser(new JsonMapResponseParser())
            .build()
            .process(cluster.getSolrClient());
    assertEquals("value", overlay._get("overlay/initParams/v2init/defaults/v2param"));
    new ConfigApi.DeleteInitParams(IndexType.COLLECTION, collection, "v2init")
        .process(cluster.getSolrClient());
  }

  @Test
  public void testRequestHandlerWithGeneratedSolrJClient() throws Exception {
    String collection = "handler_generated_client";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    ConfigApi.PutRequestHandler put =
        new ConfigApi.PutRequestHandler(IndexType.COLLECTION, collection, "/v2/nested");
    put.setPropertyClass("org.apache.solr.handler.DumpRequestHandler");
    put.process(cluster.getSolrClient());
    var read =
        new V2Request.Builder("/collections/" + collection + "/config/requestHandlers")
            .GET()
            .withParams(params("componentName", "/v2/nested"))
            .withResponseParser(new JsonMapResponseParser())
            .build()
            .process(cluster.getSolrClient());
    String json = Utils.toJSONString(read);
    assertTrue(json, json.contains("DumpRequestHandler"));
    new ConfigApi.DeleteRequestHandler(IndexType.COLLECTION, collection, "/v2/nested")
        .process(cluster.getSolrClient());
  }

  @Test
  public void testExpressibleWithGeneratedSolrJClient() throws Exception {
    String collection = "expressible_generated_client";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    ConfigApi.PutExpressible put =
        new ConfigApi.PutExpressible(IndexType.COLLECTION, collection, "expressibleTest");
    put.setPropertyClass("org.apache.solr.client.solrj.io.stream.UniqueStream");
    put.setAdditionalProperty("name", "expressibleTest");
    put.process(cluster.getSolrClient());
    var overlay =
        new V2Request.Builder("/collections/" + collection + "/config/overlay")
            .GET()
            .withResponseParser(new JsonMapResponseParser())
            .build()
            .process(cluster.getSolrClient());
    assertEquals(
        "org.apache.solr.client.solrj.io.stream.UniqueStream",
        overlay._get("overlay/expressible/expressibleTest/class"));
    new ConfigApi.DeleteExpressible(IndexType.COLLECTION, collection, "expressibleTest")
        .process(cluster.getSolrClient());
  }

  @Test
  public void testUpdateProcessorWithGeneratedSolrJClient() throws Exception {
    String collection = "updateprocessor_generated_client";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    ConfigApi.PutUpdateProcessor put =
        new ConfigApi.PutUpdateProcessor(IndexType.COLLECTION, collection, "processorTest");
    put.setPropertyClass("org.apache.solr.update.processor.LogUpdateProcessorFactory");
    put.setAdditionalProperty("name", "processorTest");
    put.process(cluster.getSolrClient());
    var overlay =
        new V2Request.Builder("/collections/" + collection + "/config/overlay")
            .GET()
            .withResponseParser(new JsonMapResponseParser())
            .build()
            .process(cluster.getSolrClient());
    assertEquals(
        "org.apache.solr.update.processor.LogUpdateProcessorFactory",
        overlay._get("overlay/updateProcessor/processorTest/class"));
    new ConfigApi.DeleteUpdateProcessor(IndexType.COLLECTION, collection, "processorTest")
        .process(cluster.getSolrClient());
  }

  @Test
  public void testSetPropertyWithGeneratedSolrJClient() throws Exception {
    String collection = "properties_generated_client";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);

    ConfigApi.SetProperty setProperty =
        new ConfigApi.SetProperty(
            IndexType.COLLECTION, collection, "updateHandler.autoCommit.maxDocs");
    setProperty.setValue(654);
    setProperty.process(cluster.getSolrClient());

    var overlay =
        new V2Request.Builder("/collections/" + collection + "/config/overlay")
            .GET()
            .withResponseParser(new JsonMapResponseParser())
            .build()
            .process(cluster.getSolrClient());
    assertEquals(
        654, ((Number) overlay._get("overlay/props/updateHandler/autoCommit/maxDocs")).intValue());
  }

  @Test
  public void testGeneratedClientMissingValue() throws Exception {
    String collection = "properties_missing_value";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    String property = "updateHandler.autoCommit.maxDocs";
    var initial = new ConfigApi.SetProperty(IndexType.COLLECTION, collection, property);
    initial.setValue(654);
    initial.process(cluster.getSolrClient());
    try {
      var missing = new ConfigApi.SetProperty(IndexType.COLLECTION, collection, property);
      assertEquals("{}", requestBody(missing));
      SolrException error =
          expectThrows(SolrException.class, () -> missing.process(cluster.getSolrClient()));
      assertEquals(400, error.code());
      assertEquals(654, ((Number) storedAutoCommit().get("maxDocs")).intValue());
    } finally {
      new ConfigApi.UnsetProperty(IndexType.COLLECTION, collection, property)
          .process(cluster.getSolrClient());
    }
  }

  @Test
  public void testGeneratedClientExplicitNullValue() throws Exception {
    String collection = "properties_null_value";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    String property = "updateHandler.autoCommit.maxDocs";
    try {
      var explicitNull = new ConfigApi.SetProperty(IndexType.COLLECTION, collection, property);
      explicitNull.setValue(null);
      assertEquals("{\"value\":null}", requestBody(explicitNull));
      explicitNull.process(cluster.getSolrClient());
      Map<?, ?> autoCommit = storedAutoCommit();
      assertTrue(autoCommit.containsKey("maxDocs"));
      assertNull(autoCommit.get("maxDocs"));
    } finally {
      new ConfigApi.UnsetProperty(IndexType.COLLECTION, collection, property)
          .process(cluster.getSolrClient());
    }
  }

  private static String requestBody(ConfigApi.SetProperty request) throws IOException {
    var out = new ByteArrayOutputStream();
    request.getContentWriter("application/json").write(out);
    return out.toString(StandardCharsets.UTF_8);
  }

  private Map<?, ?> storedAutoCommit() throws Exception {
    Object overlay =
        Utils.fromJSON(
            cluster.getZkClient().getData("/configs/conf/configoverlay.json", null, null));
    return (Map<?, ?>)
        Utils.getObjectByPath(overlay, false, List.of("props", "updateHandler", "autoCommit"));
  }

  @Test
  public void testProxyAndConcurrentUpdates() throws Exception {
    String collection = "properties_proxy";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 1);
    Replica replica =
        getCollectionState(collection).getSlice("shard1").getReplicas().iterator().next();
    JettySolrRunner host = null;
    JettySolrRunner proxy = null;
    for (JettySolrRunner node : cluster.getJettySolrRunners()) {
      if (node.getNodeName().equals(replica.getNodeName())) host = node;
      else proxy = node;
    }
    assertNotNull(host);
    assertNotNull(proxy);
    SolrClient hostingClient = host.getSolrClient();
    SolrClient proxyClient = proxy.getSolrClient();
    String prefix = "/collections/" + collection + "/config/properties/";
    CountDownLatch start = new CountDownLatch(1);
    ExecutorService executor =
        ExecutorUtil.newMDCAwareFixedThreadPool(
            2, new SolrNamedThreadFactory("configPropertyTest"));
    try {
      Future<?> first =
          executor.submit(
              () -> {
                start.await();
                new V2Request.Builder(prefix + "updateHandler.autoCommit.maxDocs")
                    .PUT()
                    .withPayload(Map.of("value", 100))
                    .build()
                    .process(proxyClient);
                return null;
              });
      Future<?> second =
          executor.submit(
              () -> {
                start.await();
                new V2Request.Builder(prefix + "updateHandler.autoCommit.maxTime")
                    .PUT()
                    .withPayload(Map.of("value", 12000))
                    .build()
                    .process(hostingClient);
                return null;
              });
      start.countDown();
      first.get(90, TimeUnit.SECONDS);
      second.get(90, TimeUnit.SECONDS);
    } finally {
      executor.shutdownNow();
      assertTrue(executor.awaitTermination(30, TimeUnit.SECONDS));
    }
    var overlay =
        new V2Request.Builder("/collections/" + collection + "/config/overlay")
            .GET()
            .withResponseParser(new JsonMapResponseParser())
            .build()
            .process(proxyClient);
    assertEquals(
        100, ((Number) overlay._get("overlay/props/updateHandler/autoCommit/maxDocs")).intValue());
    assertEquals(
        12000,
        ((Number) overlay._get("overlay/props/updateHandler/autoCommit/maxTime")).intValue());
    for (String name : List.of("maxDocs", "maxTime")) {
      new V2Request.Builder(prefix + "updateHandler.autoCommit." + name)
          .DELETE()
          .build()
          .process(proxyClient);
    }
  }

  @Test
  public void testPropertyVisibleOnBothReplicas() throws Exception {
    String collection = "properties_replicated";
    CollectionAdminRequest.createCollection(collection, "conf", 1, 2)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(collection, 1, 2);
    String property =
        "/collections/" + collection + "/config/properties/updateHandler.autoCommit.maxDocs";
    new V2Request.Builder(property)
        .PUT()
        .withPayload(Map.of("value", 321))
        .build()
        .process(cluster.getJettySolrRunner(0).getSolrClient());
    for (Replica replica : getCollectionState(collection).getSlice("shard1").getReplicas()) {
      JettySolrRunner node = cluster.getReplicaJetty(replica);
      var overlay =
          new V2Request.Builder("/cores/" + replica.getCoreName() + "/config/overlay")
              .GET()
              .withResponseParser(new JsonMapResponseParser())
              .build()
              .process(node.getSolrClient());
      assertEquals(
          replica.toString(),
          321,
          ((Number) overlay._get("overlay/props/updateHandler/autoCommit/maxDocs")).intValue());
    }
    new V2Request.Builder(property)
        .DELETE()
        .build()
        .process(cluster.getJettySolrRunner(0).getSolrClient());
  }
}
