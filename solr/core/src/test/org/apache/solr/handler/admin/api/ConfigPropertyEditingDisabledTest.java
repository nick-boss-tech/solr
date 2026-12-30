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

import static org.apache.solr.SolrTestCaseJ4.params;
import static org.apache.solr.core.CoreContainer.ALLOW_PATHS_SYSPROP;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.apache.commons.io.file.PathUtils;
import org.apache.solr.SolrTestCase;
import org.apache.solr.client.solrj.RemoteSolrException;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.request.V2Request;
import org.apache.solr.common.util.EnvUtils;
import org.apache.solr.util.ExternalPaths;
import org.apache.solr.util.SolrJettyTestRule;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;

/** Checks config-edit-disabled behavior in an isolated test JVM. */
public class ConfigPropertyEditingDisabledTest extends SolrTestCase {
  @ClassRule public static final SolrJettyTestRule SOLR = new SolrJettyTestRule();

  @BeforeClass
  public static void startSolr() throws Exception {
    EnvUtils.setProperty("solr.api.config.edit.enabled", "false");
    Path config = createTempDir("configset");
    PathUtils.copyDirectory(ExternalPaths.DEFAULT_CONFIGSET, config);
    EnvUtils.setProperty(ALLOW_PATHS_SYSPROP, config.toAbsolutePath().toString());
    SOLR.startSolr(createTempDir());
    SOLR.newCollection("config_disabled").withConfigSet(config).create();
  }

  @Test
  public void testBothResourceWritesAreForbidden() {
    String path = "/cores/config_disabled/config/properties/updateHandler.autoCommit.maxDocs";
    for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
      V2Request.Builder builder = new V2Request.Builder(path).withMethod(method);
      if (method == SolrRequest.METHOD.PUT) builder.withPayload(Map.of("value", 100));
      V2Request request = builder.build();
      RemoteSolrException error =
          expectThrows(RemoteSolrException.class, () -> request.process(SOLR.getAdminClient()));
      assertEquals(403, error.code());
      assertTrue(error.getMessage(), error.getMessage().contains("solr.api.config.edit.enabled"));
    }
  }

  @Test
  public void testSearchComponentWritesAreForbidden() {
    String path = "/cores/config_disabled/config/searchComponents/example";
    for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
      V2Request.Builder builder = new V2Request.Builder(path).withMethod(method);
      if (method == SolrRequest.METHOD.PUT) {
        builder.withPayload(Map.of("class", "org.apache.solr.handler.component.TermsComponent"));
      }
      V2Request request = builder.build();
      RemoteSolrException error =
          expectThrows(RemoteSolrException.class, () -> request.process(SOLR.getAdminClient()));
      assertEquals(403, error.code());
    }
  }

  @Test
  public void testQueryConverterWritesAreForbidden() {
    String path = "/cores/config_disabled/config/queryConverters/example";
    for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
      V2Request.Builder builder = new V2Request.Builder(path).withMethod(method);
      if (method == SolrRequest.METHOD.PUT) {
        builder.withPayload(Map.of("class", "org.apache.solr.spelling.SpellingQueryConverter"));
      }
      V2Request request = builder.build();
      RemoteSolrException error =
          expectThrows(RemoteSolrException.class, () -> request.process(SOLR.getAdminClient()));
      assertEquals(403, error.code());
    }
  }

  @Test
  public void testResponseWriterWritesAreForbidden() {
    String path = "/cores/config_disabled/config/queryResponseWriters/example";
    for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
      V2Request.Builder builder = new V2Request.Builder(path).withMethod(method);
      if (method == SolrRequest.METHOD.PUT) {
        builder.withPayload(Map.of("class", "org.apache.solr.response.JSONResponseWriter"));
      }
      V2Request request = builder.build();
      RemoteSolrException error =
          expectThrows(RemoteSolrException.class, () -> request.process(SOLR.getAdminClient()));
      assertEquals(403, error.code());
    }
  }

  @Test
  public void testQueryParserWritesAreForbidden() {
    String path = "/cores/config_disabled/config/queryParsers/example";
    for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
      V2Request.Builder builder = new V2Request.Builder(path).withMethod(method);
      if (method == SolrRequest.METHOD.PUT) {
        builder.withPayload(Map.of("class", "org.apache.solr.search.LuceneQParserPlugin"));
      }
      V2Request request = builder.build();
      RemoteSolrException error =
          expectThrows(RemoteSolrException.class, () -> request.process(SOLR.getAdminClient()));
      assertEquals(403, error.code());
    }
  }

  @Test
  public void testValueSourceParserWritesAreForbidden() {
    String path = "/cores/config_disabled/config/valueSourceParsers/example";
    for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
      V2Request.Builder builder = new V2Request.Builder(path).withMethod(method);
      if (method == SolrRequest.METHOD.PUT) {
        builder.withPayload(Map.of("class", "org.apache.solr.search.VectorSimilaritySourceParser"));
      }
      V2Request request = builder.build();
      RemoteSolrException error =
          expectThrows(RemoteSolrException.class, () -> request.process(SOLR.getAdminClient()));
      assertEquals(403, error.code());
    }
  }

  @Test
  public void testTransformerWritesAreForbidden() {
    String path = "/cores/config_disabled/config/transformers/example";
    for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
      V2Request.Builder builder = new V2Request.Builder(path).withMethod(method);
      if (method == SolrRequest.METHOD.PUT) {
        builder.withPayload(
            Map.of("class", "org.apache.solr.response.transform.DocIdAugmenterFactory"));
      }
      V2Request request = builder.build();
      RemoteSolrException error =
          expectThrows(RemoteSolrException.class, () -> request.process(SOLR.getAdminClient()));
      assertEquals(403, error.code());
    }
  }

  @Test
  public void testExpressibleWritesAreForbidden() {
    String path = "/cores/config_disabled/config/expressibles/example";
    for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
      V2Request.Builder builder = new V2Request.Builder(path).withMethod(method);
      if (method == SolrRequest.METHOD.PUT) {
        builder.withPayload(Map.of("class", "org.apache.solr.client.solrj.io.stream.UniqueStream"));
      }
      V2Request request = builder.build();
      RemoteSolrException error =
          expectThrows(RemoteSolrException.class, () -> request.process(SOLR.getAdminClient()));
      assertEquals(403, error.code());
    }
  }

  @Test
  public void testInitParamsWritesAreForbidden() {
    String path = "/cores/config_disabled/config/initParams/example";
    for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
      V2Request.Builder builder = new V2Request.Builder(path).withMethod(method);
      if (method == SolrRequest.METHOD.PUT) {
        builder.withPayload(Map.of("path", "/select"));
      }
      V2Request request = builder.build();
      RemoteSolrException error =
          expectThrows(RemoteSolrException.class, () -> request.process(SOLR.getAdminClient()));
      assertEquals(403, error.code());
    }
  }

  @Test
  public void testListenerWritesAreForbidden() {
    String path = "/cores/config_disabled/config/listeners/example";
    for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
      V2Request.Builder builder = new V2Request.Builder(path).withMethod(method);
      if (method == SolrRequest.METHOD.PUT) {
        builder.withPayload(
            Map.of("class", "org.apache.solr.core.MockEventListener", "event", "firstSearcher"));
      }
      V2Request request = builder.build();
      RemoteSolrException error =
          expectThrows(RemoteSolrException.class, () -> request.process(SOLR.getAdminClient()));
      assertEquals(403, error.code());
    }
  }

  @Test
  public void testRequestHandlerWritesAreForbidden() {
    String path = "/cores/config_disabled/config/requestHandlers";
    for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
      V2Request.Builder builder =
          new V2Request.Builder(path)
              .withMethod(method)
              .withParams(params("componentName", "/v2/nested"));
      if (method == SolrRequest.METHOD.PUT) {
        builder.withPayload(Map.of("class", "org.apache.solr.handler.DumpRequestHandler"));
      }
      V2Request request = builder.build();
      RemoteSolrException error =
          expectThrows(RemoteSolrException.class, () -> request.process(SOLR.getAdminClient()));
      assertEquals(403, error.code());
    }
  }

  @Test
  public void testUpdateProcessorWritesAreForbidden() {
    String path = "/cores/config_disabled/config/updateProcessors/example";
    for (SolrRequest.METHOD method : List.of(SolrRequest.METHOD.PUT, SolrRequest.METHOD.DELETE)) {
      V2Request.Builder builder = new V2Request.Builder(path).withMethod(method);
      if (method == SolrRequest.METHOD.PUT) {
        builder.withPayload(
            Map.of("class", "org.apache.solr.update.processor.LogUpdateProcessorFactory"));
      }
      V2Request request = builder.build();
      RemoteSolrException error =
          expectThrows(RemoteSolrException.class, () -> request.process(SOLR.getAdminClient()));
      assertEquals(403, error.code());
    }
  }
}
