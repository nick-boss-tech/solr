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
package org.apache.solr.client.solrj.request;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.solr.SolrTestCase;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.WrappedSolrRequest;
import org.apache.solr.common.SolrInputDocument;
import org.junit.Test;

public class UpdateBodyReconstructionTest extends SolrTestCase {
  @Test
  public void testMaterializedMixedUpdateWithBuiltInWriters() throws IOException {
    var child = new SolrInputDocument("id", "child");
    child.addField("counter_i", Map.of("inc", 1));
    var parent = new SolrInputDocument("id", "parent");
    parent.addField("children", Map.of("add", child));
    UpdateRequest request =
        new UpdateRequest().add(parent).deleteById("obsolete").deleteByQuery("obsolete_b:true");

    for (RequestWriter writer : List.of(new JavaBinRequestWriter(), new XMLRequestWriter())) {
      byte[] first = body(writer, request);
      byte[] second = body(writer, request);
      assertTrue(first.length > 0);
      assertArrayEquals(first, second);
      System.out.printf(
          "REPLAY_BODY mixed writer=%s firstBytes=%d secondBytes=%d%n",
          writer.getClass().getSimpleName(), first.length, second.length);
    }
  }

  @Test
  public void testIteratorLosesDocumentsOnSecondSerialization() throws IOException {
    UpdateRequest request = new UpdateRequest();
    request.setDocIterator(
        List.of(new SolrInputDocument("id", "one"), new SolrInputDocument("id", "two")).iterator());
    JavaBinRequestWriter writer = new JavaBinRequestWriter();

    List<Object> first = documentIds(body(writer, request));
    List<Object> second = documentIds(body(writer, request));
    assertEquals(List.of("one", "two"), first);
    assertTrue(second.isEmpty());
    System.out.printf("REPLAY_BODY iterator firstIds=%s secondIds=%s%n", first, second);
  }

  @Test
  public void testWrappedStreamingBodiesDependOnTheirWriter() throws IOException {
    String json = "[{\"id\":\"streamed\"}]";
    JavaBinRequestWriter writer = new JavaBinRequestWriter();
    var reconstructible =
        new WrappedSolrRequest<>(new StreamingUpdateRequest("/update", json, "application/json"));
    var oneShot =
        new WrappedSolrRequest<>(new StreamingUpdateRequest("/update", oneShotWriter(json)));

    byte[] expected = json.getBytes(StandardCharsets.UTF_8);
    assertArrayEquals(expected, body(writer, reconstructible));
    assertArrayEquals(expected, body(writer, reconstructible));
    assertArrayEquals(expected, body(writer, oneShot));
    assertEquals(0, body(writer, oneShot).length);
    System.out.println("REPLAY_BODY wrapped-stream string=repeatable inputStream=consumed");
  }

  @Test
  public void testConfiguredWriterCanConsumeBodyForMaterializedRequest() throws IOException {
    String json = "[{\"id\":\"materialized\"}]";
    var content = oneShotWriter(json);
    RequestWriter configuredWriter =
        new JavaBinRequestWriter() {
          @Override
          public ContentWriter getContentWriter(SolrRequest<?> request) {
            return content;
          }
        };
    var request = new UpdateRequest().add("id", "materialized");

    assertArrayEquals(json.getBytes(StandardCharsets.UTF_8), body(configuredWriter, request));
    assertEquals(0, body(configuredWriter, request).length);
    assertEquals(1, request.getDocuments().size());
    System.out.println("REPLAY_BODY configured-writer first=complete second=empty documents=1");
  }

  private static RequestWriter.ContentWriter oneShotWriter(String json) {
    var input = new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
    return new RequestWriter.ContentWriter() {
      @Override
      public void write(OutputStream out) throws IOException {
        input.transferTo(out);
      }

      @Override
      public String getContentType() {
        return "application/json";
      }
    };
  }

  private static byte[] body(RequestWriter writer, SolrRequest<?> request) throws IOException {
    RequestWriter.ContentWriter content = writer.getContentWriter(request);
    assertNotNull(content);
    var out = new ByteArrayOutputStream();
    content.write(out);
    return out.toByteArray();
  }

  private static List<Object> documentIds(byte[] body) throws IOException {
    List<Object> ids = new ArrayList<>();
    new JavaBinUpdateRequestCodec()
        .unmarshal(
            new ByteArrayInputStream(body),
            (document, request, commitWithin, overwrite) -> ids.add(document.getFieldValue("id")));
    return ids;
  }
}
