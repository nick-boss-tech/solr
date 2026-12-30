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
package org.apache.solr.core;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.apache.commons.io.file.PathUtils;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.client.solrj.response.XMLResponseParser;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.common.util.Utils;
import org.apache.solr.util.RestTestBase;
import org.apache.solr.util.RestTestHarness;
import org.eclipse.jetty.client.ContentResponse;
import org.eclipse.jetty.client.StringRequestContent;
import org.eclipse.jetty.http.HttpMethod;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Test that a ConfigSet marked as immutable cannot be modified via the known APIs, i.e.
 * SolrConfigHandler and SchemaHandler.
 */
// See: https://issues.apache.org/jira/browse/SOLR-12028 Tests cannot remove files on Windows
// machines occasionally
public class TestConfigSetImmutable extends RestTestBase {

  private static final String collection = "collection1";
  private static final String confDir = collection + "/conf";

  @Before
  public void before() throws Exception {
    Path tmpSolrHome = createTempDir();
    Path tmpConfDir = tmpSolrHome.resolve(confDir);
    PathUtils.copyDirectory(TEST_HOME(), tmpSolrHome);
    // make the ConfigSet immutable
    Files.writeString(
        tmpConfDir.resolve("configsetprops.json"),
        "{\"immutable\":\"true\"}",
        StandardCharsets.UTF_8);

    System.setProperty("managed.schema.mutable", "true");

    createJettyAndHarness(tmpSolrHome, "solrconfig-schemaless.xml", "schema-rest.xml");
  }

  @After
  public void after() throws Exception {
    solrTestRule.reset();
  }

  @Test
  public void testSolrConfigHandlerImmutable() throws Exception {
    String payload =
        "{\n"
            + "'create-requesthandler' : { 'name' : '/x', 'class': 'org.apache.solr.handler.DumpRequestHandler' , 'startup' : 'lazy'}\n"
            + "}";
    String uri = "/config";
    String response = restTestHarness.post(uri, SolrTestCaseJ4.json(payload));
    Map<?, ?> map = (Map<?, ?>) Utils.fromJSONString(response);
    assertNotNull(map.get("error"));
    assertTrue(map.get("error").toString().contains("immutable"));
  }

  @Test
  public void testV2CommonPropertyWritesImmutable() throws Exception {
    String base = getBaseUrl() + "/____v2/cores/" + DEFAULT_TEST_CORENAME;
    RestTestHarness v2 = restTestHarness.newWithUrl(base);
    String url = base + "/config/properties/updateHandler.autoCommit.maxDocs";
    ContentResponse setResponse =
        v2.getHttpClient()
            .newRequest(url)
            .method(HttpMethod.PUT)
            .body(new StringRequestContent("application/json", "{\"value\":100}"))
            .send();
    ContentResponse unsetResponse =
        v2.getHttpClient().newRequest(url).method(HttpMethod.DELETE).send();
    assertEquals(setResponse.getContentAsString(), 403, setResponse.getStatus());
    assertEquals(unsetResponse.getContentAsString(), 403, unsetResponse.getStatus());
    assertTrue(setResponse.getContentAsString().contains("immutable"));
    assertTrue(unsetResponse.getContentAsString().contains("immutable"));
  }

  @Test
  public void testV2SearchComponentWritesImmutable() throws Exception {
    String base = getBaseUrl() + "/____v2/cores/" + DEFAULT_TEST_CORENAME;
    RestTestHarness v2 = restTestHarness.newWithUrl(base);
    String url = base + "/config/searchComponents/component";
    ContentResponse put =
        v2.getHttpClient()
            .newRequest(url)
            .method(HttpMethod.PUT)
            .body(
                new StringRequestContent("application/json", "{\"class\":\"solr.TermsComponent\"}"))
            .send();
    ContentResponse delete = v2.getHttpClient().newRequest(url).method(HttpMethod.DELETE).send();
    assertEquals(put.getContentAsString(), 403, put.getStatus());
    assertEquals(delete.getContentAsString(), 403, delete.getStatus());
  }

  @Test
  public void testV2QueryConverterWritesImmutable() throws Exception {
    String base = getBaseUrl() + "/____v2/cores/" + DEFAULT_TEST_CORENAME;
    RestTestHarness v2 = restTestHarness.newWithUrl(base);
    String url = base + "/config/queryConverters/component";
    ContentResponse put =
        v2.getHttpClient()
            .newRequest(url)
            .method(HttpMethod.PUT)
            .body(
                new StringRequestContent("application/json", "{\"class\":\"solr.TermsComponent\"}"))
            .send();
    ContentResponse delete = v2.getHttpClient().newRequest(url).method(HttpMethod.DELETE).send();
    assertEquals(put.getContentAsString(), 403, put.getStatus());
    assertEquals(delete.getContentAsString(), 403, delete.getStatus());
  }

  @Test
  public void testV2ResponseWriterWritesImmutable() throws Exception {
    String base = getBaseUrl() + "/____v2/cores/" + DEFAULT_TEST_CORENAME;
    RestTestHarness v2 = restTestHarness.newWithUrl(base);
    String url = base + "/config/queryResponseWriters/component";
    ContentResponse put =
        v2.getHttpClient()
            .newRequest(url)
            .method(HttpMethod.PUT)
            .body(
                new StringRequestContent("application/json", "{\"class\":\"solr.TermsComponent\"}"))
            .send();
    ContentResponse delete = v2.getHttpClient().newRequest(url).method(HttpMethod.DELETE).send();
    assertEquals(put.getContentAsString(), 403, put.getStatus());
    assertEquals(delete.getContentAsString(), 403, delete.getStatus());
  }

  @Test
  public void testV2QueryParserWritesImmutable() throws Exception {
    String base = getBaseUrl() + "/____v2/cores/" + DEFAULT_TEST_CORENAME;
    RestTestHarness v2 = restTestHarness.newWithUrl(base);
    String url = base + "/config/queryParsers/component";
    ContentResponse put =
        v2.getHttpClient()
            .newRequest(url)
            .method(HttpMethod.PUT)
            .body(
                new StringRequestContent("application/json", "{\"class\":\"solr.TermsComponent\"}"))
            .send();
    ContentResponse delete = v2.getHttpClient().newRequest(url).method(HttpMethod.DELETE).send();
    assertEquals(put.getContentAsString(), 403, put.getStatus());
    assertEquals(delete.getContentAsString(), 403, delete.getStatus());
  }

  @Test
  public void testV2ValueSourceParserWritesImmutable() throws Exception {
    String base = getBaseUrl() + "/____v2/cores/" + DEFAULT_TEST_CORENAME;
    RestTestHarness v2 = restTestHarness.newWithUrl(base);
    String url = base + "/config/valueSourceParsers/component";
    ContentResponse put =
        v2.getHttpClient()
            .newRequest(url)
            .method(HttpMethod.PUT)
            .body(
                new StringRequestContent("application/json", "{\"class\":\"solr.TermsComponent\"}"))
            .send();
    ContentResponse delete = v2.getHttpClient().newRequest(url).method(HttpMethod.DELETE).send();
    assertEquals(put.getContentAsString(), 403, put.getStatus());
    assertEquals(delete.getContentAsString(), 403, delete.getStatus());
  }

  @Test
  public void testV2TransformerWritesImmutable() throws Exception {
    String base = getBaseUrl() + "/____v2/cores/" + DEFAULT_TEST_CORENAME;
    RestTestHarness v2 = restTestHarness.newWithUrl(base);
    String url = base + "/config/transformers/component";
    ContentResponse put =
        v2.getHttpClient()
            .newRequest(url)
            .method(HttpMethod.PUT)
            .body(
                new StringRequestContent("application/json", "{\"class\":\"solr.TermsComponent\"}"))
            .send();
    ContentResponse delete = v2.getHttpClient().newRequest(url).method(HttpMethod.DELETE).send();
    assertEquals(put.getContentAsString(), 403, put.getStatus());
    assertEquals(delete.getContentAsString(), 403, delete.getStatus());
  }

  @Test
  public void testV2ExpressibleWritesImmutable() throws Exception {
    String base = getBaseUrl() + "/____v2/cores/" + DEFAULT_TEST_CORENAME;
    RestTestHarness v2 = restTestHarness.newWithUrl(base);
    String url = base + "/config/expressibles/component";
    ContentResponse put =
        v2.getHttpClient()
            .newRequest(url)
            .method(HttpMethod.PUT)
            .body(
                new StringRequestContent("application/json", "{\"class\":\"solr.TermsComponent\"}"))
            .send();
    ContentResponse delete = v2.getHttpClient().newRequest(url).method(HttpMethod.DELETE).send();
    assertEquals(put.getContentAsString(), 403, put.getStatus());
    assertEquals(delete.getContentAsString(), 403, delete.getStatus());
  }

  @Test
  public void testV2InitParamsWritesImmutable() throws Exception {
    String base = getBaseUrl() + "/____v2/cores/" + DEFAULT_TEST_CORENAME;
    RestTestHarness v2 = restTestHarness.newWithUrl(base);
    String url = base + "/config/initParams/component";
    ContentResponse put =
        v2.getHttpClient()
            .newRequest(url)
            .method(HttpMethod.PUT)
            .body(new StringRequestContent("application/json", "{\"path\":\"/select\"}"))
            .send();
    ContentResponse delete = v2.getHttpClient().newRequest(url).method(HttpMethod.DELETE).send();
    assertEquals(put.getContentAsString(), 403, put.getStatus());
    assertEquals(delete.getContentAsString(), 403, delete.getStatus());
  }

  @Test
  public void testV2ListenerWritesImmutable() throws Exception {
    String base = getBaseUrl() + "/____v2/cores/" + DEFAULT_TEST_CORENAME;
    RestTestHarness v2 = restTestHarness.newWithUrl(base);
    String url = base + "/config/listeners/component";
    ContentResponse put =
        v2.getHttpClient()
            .newRequest(url)
            .method(HttpMethod.PUT)
            .body(
                new StringRequestContent(
                    "application/json",
                    "{\"class\":\"org.apache.solr.core.MockEventListener\",\"event\":\"firstSearcher\"}"))
            .send();
    ContentResponse delete = v2.getHttpClient().newRequest(url).method(HttpMethod.DELETE).send();
    assertEquals(put.getContentAsString(), 403, put.getStatus());
    assertEquals(delete.getContentAsString(), 403, delete.getStatus());
  }

  @Test
  public void testV2RequestHandlerWritesImmutable() throws Exception {
    String base = getBaseUrl() + "/____v2/cores/" + DEFAULT_TEST_CORENAME;
    RestTestHarness v2 = restTestHarness.newWithUrl(base);
    String url = base + "/config/requestHandlers?componentName=%2Fv2%2Fnested";
    ContentResponse put =
        v2.getHttpClient()
            .newRequest(url)
            .method(HttpMethod.PUT)
            .body(
                new StringRequestContent("application/json", "{\"class\":\"solr.TermsComponent\"}"))
            .send();
    ContentResponse delete = v2.getHttpClient().newRequest(url).method(HttpMethod.DELETE).send();
    assertEquals(put.getContentAsString(), 403, put.getStatus());
    assertEquals(delete.getContentAsString(), 403, delete.getStatus());
  }

  @Test
  public void testV2UpdateProcessorWritesImmutable() throws Exception {
    String base = getBaseUrl() + "/____v2/cores/" + DEFAULT_TEST_CORENAME;
    RestTestHarness v2 = restTestHarness.newWithUrl(base);
    String url = base + "/config/updateProcessors/component";
    ContentResponse put =
        v2.getHttpClient()
            .newRequest(url)
            .method(HttpMethod.PUT)
            .body(
                new StringRequestContent("application/json", "{\"class\":\"solr.TermsComponent\"}"))
            .send();
    ContentResponse delete = v2.getHttpClient().newRequest(url).method(HttpMethod.DELETE).send();
    assertEquals(put.getContentAsString(), 403, put.getStatus());
    assertEquals(delete.getContentAsString(), 403, delete.getStatus());
  }

  @Test
  public void testSchemaHandlerImmutable() throws Exception {
    String payload =
        "{\n"
            + "    'add-field' : {\n"
            + "                 'name':'a1',\n"
            + "                 'type': 'string',\n"
            + "                 'stored':true,\n"
            + "                 'indexed':false\n"
            + "                 },\n"
            + "    }";

    String response = restTestHarness.post("/schema", json(payload));
    Map<?, ?> map = (Map<?, ?>) Utils.fromJSONString(response);
    Map<?, ?> error = (Map<?, ?>) map.get("error");
    assertNotNull("No errors", error);
    String msg = (String) error.get("msg");
    assertTrue(msg.contains("immutable"));
  }

  @Test
  public void testAddSchemaFieldsImmutable() {
    final String error = "error";

    // check writing an existing field is okay
    String updateXMLSafe = "<add><doc><field name=\"id\">\"testdoc\"</field></doc></add>";
    String response = restTestHarness.update(updateXMLSafe);
    XMLResponseParser parser = new XMLResponseParser();
    NamedList<Object> listResponse = parser.processResponse(new StringReader(response));
    assertNull(listResponse.get(error));

    // check writing a new field is not okay
    String updateXMLNotSafe =
        "<add><doc><field name=\"id\">\"testdoc\"</field>"
            + "<field name=\"newField67\">\"foobar\"</field></doc></add>";
    response = restTestHarness.update(updateXMLNotSafe);
    listResponse = parser.processResponse(new StringReader(response));
    assertNotNull(listResponse.get(error));
    assertTrue(listResponse.get(error).toString().contains("immutable"));
  }
}
