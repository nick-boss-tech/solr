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
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.solr.SolrTestCase;
import org.apache.solr.common.SolrInputDocument;
import org.junit.Test;

/** Direct writer characterization; this does not send a request or exercise Cloud routing. */
public class WriterShapeDiagnosticTest extends SolrTestCase {
  private enum Shape {
    MAP,
    ITERATOR,
    MIXED,
    CLEARED_MAP_ITERATOR
  }

  private static SolrInputDocument doc(String id) {
    SolrInputDocument doc = new SolrInputDocument();
    doc.addField("id", id);
    return doc;
  }

  private static UpdateRequest request(Shape shape) {
    UpdateRequest request = new UpdateRequest();
    if (shape == Shape.MAP || shape == Shape.MIXED || shape == Shape.CLEARED_MAP_ITERATOR) {
      request.add(doc("map-doc"));
    }
    if (shape == Shape.CLEARED_MAP_ITERATOR) request.clear();
    if (shape != Shape.MAP) request.setDocIterator(List.of(doc("iterator-doc")).iterator());
    request.deleteById("delete-doc");
    request.setParam("diagnostic", "present");
    return request;
  }

  private static byte[] write(RequestWriter writer, UpdateRequest request) throws Exception {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    RequestWriter.ContentWriter body = writer.getContentWriter(request);
    assertNotNull(body);
    body.write(out);
    return out.toByteArray();
  }

  private static List<String> xmlIds(byte[] body) {
    String xml = new String(body, StandardCharsets.UTF_8);
    assertTrue("delete must be present", xml.contains("<id>delete-doc</id>"));
    List<String> ids = new ArrayList<>();
    if (xml.contains(">map-doc</field>")) ids.add("map-doc");
    if (xml.contains(">iterator-doc</field>")) ids.add("iterator-doc");
    return ids;
  }

  private static List<String> binaryIds(byte[] body) throws Exception {
    List<String> ids = new ArrayList<>();
    UpdateRequest decoded =
        new JavaBinUpdateRequestCodec()
            .unmarshal(
                new ByteArrayInputStream(body),
                (document, request, commitWithin, overwrite) ->
                    ids.add(document.getFieldValue("id").toString()));
    assertEquals(List.of("delete-doc"), decoded.getDeleteById());
    assertEquals("present", decoded.getParams().get("diagnostic"));
    return ids;
  }

  private void check(
      boolean binary,
      Shape shape,
      List<String> firstExpected,
      List<String> secondExpected,
      boolean iteratorRemains)
      throws Exception {
    UpdateRequest request = request(shape);
    RequestWriter writer = binary ? new JavaBinRequestWriter() : new XMLRequestWriter();
    byte[] first = write(writer, request);
    List<String> firstIds = binary ? binaryIds(first) : xmlIds(first);
    boolean remainingAfterFirst =
        request.getDocIterator() != null && request.getDocIterator().hasNext();
    byte[] second = write(writer, request);
    List<String> secondIds = binary ? binaryIds(second) : xmlIds(second);
    System.out.println(
        "WRITER_SHAPE writer="
            + (binary ? "javabin" : "xml")
            + " shape="
            + shape
            + " first="
            + firstIds
            + " second="
            + secondIds
            + " iteratorRemaining="
            + remainingAfterFirst
            + " firstBytes="
            + first.length
            + " secondBytes="
            + second.length);
    assertEquals(firstExpected, firstIds);
    assertEquals(secondExpected, secondIds);
    assertEquals(iteratorRemains, remainingAfterFirst);
    assertEquals("present", request.getParams().get("diagnostic"));
  }

  @Test
  public void testXmlShapes() throws Exception {
    check(false, Shape.MAP, List.of("map-doc"), List.of("map-doc"), false);
    check(false, Shape.ITERATOR, List.of("iterator-doc"), List.of(), false);
    check(false, Shape.MIXED, List.of("map-doc", "iterator-doc"), List.of("map-doc"), false);
    check(false, Shape.CLEARED_MAP_ITERATOR, List.of("iterator-doc"), List.of(), false);
  }

  @Test
  public void testJavaBinShapes() throws Exception {
    check(true, Shape.MAP, List.of("map-doc"), List.of("map-doc"), false);
    check(true, Shape.ITERATOR, List.of("iterator-doc"), List.of(), false);
    check(true, Shape.MIXED, List.of("map-doc"), List.of("map-doc"), true);
    check(true, Shape.CLEARED_MAP_ITERATOR, List.of(), List.of(), true);
  }
}
