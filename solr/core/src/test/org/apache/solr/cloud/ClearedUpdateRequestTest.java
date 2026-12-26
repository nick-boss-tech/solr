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
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.invoke.MethodHandles;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.commons.io.output.TeeOutputStream;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.impl.CloudSolrClient;
import org.apache.solr.client.solrj.impl.LBSolrClient;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.jetty.HttpListenerFactory.RequestResponseListener;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.JavaBinRequestWriter;
import org.apache.solr.client.solrj.request.JavaBinUpdateRequestCodec;
import org.apache.solr.client.solrj.request.RequestWriter;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.client.solrj.request.XMLRequestWriter;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.cloud.DocCollection;
import org.apache.solr.common.cloud.DocRouter;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.util.SafeXMLParsing;
import org.eclipse.jetty.client.Request;
import org.junit.BeforeClass;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Element;

/** Checks the first delivery of an iterator installed after discarding a pending add. */
@SuppressSSL
public class ClearedUpdateRequestTest extends SolrCloudTestCase {
  private static final Logger log = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());
  private static final String COLLECTION = "request_reuse";

  private enum Path {
    HTTP,
    CLOUD_GENERAL,
    CLOUD_ROUTING
  }

  @BeforeClass
  public static void setupCluster() throws Exception {
    // Use a schema that accepts descriptive IDs without collection1's numeric copy-fields.
    configureCluster(1).addConfig("conf", configset("cloud-minimal")).configure();
    CollectionAdminRequest.createCollection(COLLECTION, "conf", 1, 1)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(COLLECTION, 1, 1);
  }

  private static SolrInputDocument doc(String id) {
    return new SolrInputDocument("id", id);
  }

  private static final class CountingIterator implements Iterator<SolrInputDocument> {
    private final Iterator<SolrInputDocument> input;
    final List<String> reads = new ArrayList<>();

    CountingIterator(String... ids) {
      input = Arrays.stream(ids).map(ClearedUpdateRequestTest::doc).iterator();
    }

    @Override
    public boolean hasNext() {
      return input.hasNext();
    }

    @Override
    public SolrInputDocument next() {
      SolrInputDocument next = input.next();
      reads.add(next.getFieldValue("id").toString());
      return next;
    }
  }

  private static final class ObservedUpdate extends UpdateRequest {
    final List<String> routes = new ArrayList<>();

    @Override
    public Map<String, LBSolrClient.Req> getRoutesToCollection(
        DocRouter router,
        DocCollection collection,
        Map<String, List<String>> urls,
        ModifiableSolrParams params,
        String idField) {
      var result = super.getRoutesToCollection(router, collection, urls, params, idField);
      routes.add(result == null ? "fallback" : "routed=" + result.size());
      return result;
    }
  }

  /** Copy what the transport writes. Encoding a second time could consume the iterator. */
  private static final class RecordingWriter extends RequestWriter {
    private final RequestWriter delegate;
    final List<byte[]> bodies = new CopyOnWriteArrayList<>();

    RecordingWriter(RequestWriter delegate) {
      this.delegate = delegate;
    }

    @Override
    public ContentWriter getContentWriter(SolrRequest<?> request) {
      ContentWriter writer = delegate.getContentWriter(request);
      if (writer == null || !(request instanceof UpdateRequest)) return writer;
      return new ContentWriter() {
        @Override
        public void write(OutputStream out) throws IOException {
          ByteArrayOutputStream copy = new ByteArrayOutputStream();
          writer.write(new TeeOutputStream(out, copy));
          bodies.add(copy.toByteArray());
        }

        @Override
        public String getContentType() {
          return writer.getContentType();
        }
      };
    }

    @Override
    public void write(SolrRequest<?> request, OutputStream out) throws IOException {
      delegate.write(request, out);
    }

    @Override
    public String getUpdateContentType() {
      return delegate.getUpdateContentType();
    }
  }

  private static List<String> documentIds(RequestWriter writer, byte[] bytes) throws Exception {
    var in = new ByteArrayInputStream(bytes);
    List<String> ids = new ArrayList<>();
    if (writer instanceof JavaBinRequestWriter) {
      new JavaBinUpdateRequestCodec()
          .unmarshal(
              in,
              (document, request, commitWithin, overwrite) ->
                  ids.add(document.getFieldValue("id").toString()));
    } else {
      var root = SafeXMLParsing.parseUntrustedXML(log, in).getDocumentElement();
      assertEquals("add", root.getTagName());
      var fields = root.getElementsByTagName("field");
      assertEquals(root.getElementsByTagName("doc").getLength(), fields.getLength());
      for (int i = 0; i < fields.getLength(); i++) {
        var field = (Element) fields.item(i);
        assertEquals("id", field.getAttribute("name"));
        ids.add(field.getTextContent());
      }
    }
    return ids;
  }

  private static RequestResponseListener listener(List<String> attempts) {
    return new RequestResponseListener() {
      @Override
      public void onQueued(Request request) {
        String path = request.getURI().getPath();
        if ("POST".equals(request.getMethod()) && path.endsWith("/update")) {
          attempts.add(path);
        }
      }
    };
  }

  private static SolrClient client(
      Path path, Replica leader, RecordingWriter writer, List<String> attempts) throws Exception {
    if (path == Path.HTTP) {
      return new HttpJettySolrClient.Builder(leader.getBaseUrl())
          .withRequestWriter(writer)
          .withListenerFactories(List.of(() -> listener(attempts)))
          .build();
    }
    return new CloudSolrClient.Builder(cluster.getZkServer().getZkAddress())
        .withRequestWriter(writer)
        .withHttpClientBuilder(
            new HttpJettySolrClient.Builder()
                .withListenerFactories(List.of(() -> listener(attempts))))
        .build();
  }

  @Test
  public void testIteratorAfterClear() throws Exception {
    Replica leader = getCollectionState(COLLECTION).getLeader("shard1");
    assertNotNull(leader);
    List<String> missing = new ArrayList<>();
    try (var reader = new HttpJettySolrClient.Builder(leader.getBaseUrl()).build()) {
      for (Path path : Path.values()) {
        for (RequestWriter format : List.of(new JavaBinRequestWriter(), new XMLRequestWriter())) {
          compareRequests(path, format, leader, reader, missing);
        }
      }
    }
    assertTrue(
        "Successful update omitted the new iterator ID after clear(): " + missing,
        missing.isEmpty());
  }

  @Test
  public void testTwoIteratorDocumentsAfterClear() throws Exception {
    Replica leader = getCollectionState(COLLECTION).getLeader("shard1");
    assertNotNull(leader);
    List<String> missing = new ArrayList<>();
    try (var reader = new HttpJettySolrClient.Builder(leader.getBaseUrl()).build()) {
      for (Path path : Path.values()) {
        for (RequestWriter format : List.of(new JavaBinRequestWriter(), new XMLRequestWriter())) {
          var writer = new RecordingWriter(format);
          List<String> attempts = new CopyOnWriteArrayList<>();
          try (SolrClient client = client(path, leader, writer, attempts)) {
            for (boolean reuse : List.of(false, true)) {
              String label =
                  "two-"
                      + path
                      + "-"
                      + format.getClass().getSimpleName()
                      + (reuse ? "-reuse" : "-fresh");
              String first = label + "-1";
              String second = label + "-2";
              String discarded = label + "-discarded";
              String core = leader.getCoreName();
              assertNull(reader.getById(core, first));
              assertNull(reader.getById(core, second));
              assertNull(reader.getById(core, discarded));
              var request = new ObservedUpdate();
              if (reuse) {
                request.add(doc(discarded));
                request.clear();
              }
              var iterator = new CountingIterator(first, second);
              request.setDocIterator(iterator);
              request.setSendToLeaders(path != Path.CLOUD_GENERAL);
              request.setParam("versions", "true");
              attempts.clear();
              writer.bodies.clear();
              var response = request.process(client, COLLECTION);
              var adds = (NamedList<?>) response.getResponse().get("adds");
              var firstDoc = reader.getById(core, first, params("fl", "id,_version_"));
              var secondDoc = reader.getById(core, second, params("fl", "id,_version_"));
              var oldDoc = reader.getById(core, discarded);
              assertEquals(label, 1, writer.bodies.size());
              List<String> encoded = documentIds(format, writer.bodies.get(0));
              System.out.printf(
                  Locale.ROOT,
                  "TWO id=%s routes=%s queued=%s reads=%s encoded=%s status=%d adds=%s"
                      + " leader1=%s leader2=%s discarded=%s%n",
                  label,
                  request.routes,
                  attempts,
                  iterator.reads,
                  encoded,
                  response.getStatus(),
                  adds,
                  firstDoc,
                  secondDoc,
                  oldDoc);
              assertEquals(label, 0, response.getStatus());
              assertEquals(label, 1, attempts.size());
              assertEquals(
                  label,
                  path == Path.CLOUD_ROUTING ? List.of("fallback") : List.of(),
                  request.routes);
              assertNull(label, oldDoc);
              if (reuse
                  && format instanceof JavaBinRequestWriter
                  && firstDoc == null
                  && secondDoc == null
                  && encoded.isEmpty()
                  && iterator.reads.isEmpty()
                  && (adds == null || adds.size() == 0)) {
                missing.add(label);
                continue;
              }
              assertEquals(label, List.of(first, second), iterator.reads);
              assertEquals(label, List.of(first, second), encoded);
              assertNotNull(label, firstDoc);
              assertNotNull(label, secondDoc);
              assertNotNull(label, adds);
              assertEquals(label, 2, adds.size());
              assertEquals(label, adds.get(first), firstDoc.getFieldValue("_version_"));
              assertEquals(label, adds.get(second), secondDoc.getFieldValue("_version_"));
            }
          }
        }
      }
    }
    assertTrue(
        "Successful update omitted two iterator IDs after clear(): " + missing, missing.isEmpty());
  }

  @Test
  public void testDirectRoutingMapControl() throws Exception {
    Replica leader = getCollectionState(COLLECTION).getLeader("shard1");
    assertNotNull(leader);
    try (var reader = new HttpJettySolrClient.Builder(leader.getBaseUrl()).build()) {
      for (RequestWriter format : List.of(new JavaBinRequestWriter(), new XMLRequestWriter())) {
        String id = "routed-" + format.getClass().getSimpleName();
        assertNull(reader.getById(leader.getCoreName(), id));
        var writer = new RecordingWriter(format);
        List<String> attempts = new CopyOnWriteArrayList<>();
        try (SolrClient client = client(Path.CLOUD_ROUTING, leader, writer, attempts)) {
          var request = new ObservedUpdate();
          request.add(doc(id));
          request.setParam("versions", "true");
          var response = request.process(client, COLLECTION);
          var adds = (NamedList<?>) response.getResponse().get("adds");
          var visible = reader.getById(leader.getCoreName(), id, params("fl", "id,_version_"));
          assertEquals(id, List.of("routed=1"), request.routes);
          assertEquals(id, 1, attempts.size());
          assertEquals(id, 1, writer.bodies.size());
          assertEquals(id, List.of(id), documentIds(format, writer.bodies.get(0)));
          assertEquals(id, 0, response.getStatus());
          assertNotNull(id, adds);
          assertNotNull(id, visible);
          assertEquals(id, adds.get(id), visible.getFieldValue("_version_"));
          System.out.printf(
              Locale.ROOT,
              "ROUTED id=%s routes=%s queued=%s status=%d adds=%s leader=%s%n",
              id,
              request.routes,
              attempts,
              response.getStatus(),
              adds,
              visible);
        }
      }
    }
  }

  @Test
  public void testIteratorReinstallationAfterClear() throws Exception {
    var writer = new JavaBinRequestWriter();
    var request = new UpdateRequest();
    request.add(doc("discarded-reinstallation"));
    var previous = new CountingIterator("previous-iterator");
    request.setDocIterator(previous);
    request.clear();
    request.setDocIterator(previous);
    var bytes = new ByteArrayOutputStream();
    writer.getContentWriter(request).write(bytes);
    assertEquals(List.of(), documentIds(writer, bytes.toByteArray()));
    assertTrue(previous.reads.isEmpty());

    var replacement = new CountingIterator("replacement-iterator");
    request.setDocIterator(replacement);
    request.setDocIterator(replacement);
    bytes.reset();
    writer.getContentWriter(request).write(bytes);
    assertEquals(List.of("replacement-iterator"), documentIds(writer, bytes.toByteArray()));
    assertEquals(List.of("replacement-iterator"), replacement.reads);
    assertTrue(previous.reads.isEmpty());
  }

  private static void compareRequests(
      Path path, RequestWriter format, Replica leader, SolrClient reader, List<String> missing)
      throws Exception {
    var writer = new RecordingWriter(format);
    List<String> attempts = new CopyOnWriteArrayList<>();
    String label = path + "-" + format.getClass().getSimpleName();
    try (SolrClient client = client(path, leader, writer, attempts)) {
      for (boolean reuse : List.of(false, true)) {
        String id = label + (reuse ? "-reuse" : "-fresh");
        String old = id + "-discarded";
        String core = leader.getCoreName();
        assertNull(reader.getById(core, id));
        assertNull(reader.getById(core, old));
        var request = new ObservedUpdate();
        if (reuse) {
          request.add(doc(old));
          request.clear();
        }
        var iterator = new CountingIterator(id);
        request.setDocIterator(iterator);
        request.setSendToLeaders(path != Path.CLOUD_GENERAL);
        request.setParam("versions", "true");
        attempts.clear();
        writer.bodies.clear();

        var response = request.process(client, COLLECTION);
        var adds = (NamedList<?>) response.getResponse().get("adds");
        var visible = reader.getById(core, id, params("fl", "id,_version_"));
        var discarded = reader.getById(core, old);
        assertEquals(id + " writer calls", 1, writer.bodies.size());
        List<String> encoded = documentIds(format, writer.bodies.get(0));
        System.out.printf(
            Locale.ROOT,
            "DELIVERY id=%s old=%s routes=%s queued=%s writer=%s writes=%d reads=%s"
                + " encoded=%s status=%d adds=%s leader=%s discarded=%s%n",
            id,
            old,
            request.routes,
            attempts,
            writer.getUpdateContentType(),
            writer.bodies.size(),
            iterator.reads,
            encoded,
            response.getStatus(),
            adds,
            visible,
            discarded);

        assertEquals(id, 0, response.getStatus());
        assertEquals(id, 1, attempts.size());
        assertEquals(
            id, path == Path.CLOUD_ROUTING ? List.of("fallback") : List.of(), request.routes);
        assertNull(id, discarded);
        if (reuse
            && format instanceof JavaBinRequestWriter
            && visible == null
            && encoded.isEmpty()
            && iterator.reads.isEmpty()
            && (adds == null || adds.size() == 0)) {
          // Finish the other comparisons before reporting the expected failure.
          missing.add(id);
          continue;
        }
        assertNotNull(id, visible);
        assertEquals(id, visible.getFieldValue("id"));
        assertEquals(id, List.of(id), iterator.reads);
        assertEquals(id, List.of(id), encoded);
        assertNotNull(id, adds);
        assertEquals(id, 1, adds.size());
        assertEquals(id, adds.getName(0));
        assertNotNull(id, adds.getVal(0));
        assertEquals(id, adds.getVal(0), visible.getFieldValue("_version_"));
      }
    }
  }

  @Test
  public void testClearControls() throws Exception {
    for (RequestWriter writer : List.of(new JavaBinRequestWriter(), new XMLRequestWriter())) {
      var request = new UpdateRequest();
      assertNull(writer.getContentWriter(request));
      request.add(doc("old"));
      var retained = request.getDocumentsMap();
      request.clear();
      assertTrue(retained.isEmpty());
      assertNull(writer.getContentWriter(request));

      var item = doc("map");
      request.add(item, 123, false);
      assertEquals(
          Map.of(UpdateRequest.COMMIT_WITHIN, 123, UpdateRequest.OVERWRITE, false),
          retained.get(item));
      var bytes = new ByteArrayOutputStream();
      writer.getContentWriter(request).write(bytes);
      assertEquals(List.of("map"), documentIds(writer, bytes.toByteArray()));
      if (writer instanceof JavaBinRequestWriter) {
        new JavaBinUpdateRequestCodec()
            .unmarshal(
                new ByteArrayInputStream(bytes.toByteArray()),
                (document, update, within, overwrite) -> {
                  assertEquals(Integer.valueOf(123), within);
                  assertEquals(Boolean.FALSE, overwrite);
                });
      } else {
        var add =
            SafeXMLParsing.parseUntrustedXML(log, new ByteArrayInputStream(bytes.toByteArray()))
                .getDocumentElement();
        assertEquals("123", add.getAttribute("commitWithin"));
        assertEquals("false", add.getAttribute("overwrite"));
      }

      request.clear();
      request.deleteById("delete");
      bytes.reset();
      writer.getContentWriter(request).write(bytes);
      var in = new ByteArrayInputStream(bytes.toByteArray());
      if (writer instanceof JavaBinRequestWriter) {
        var decoded =
            new JavaBinUpdateRequestCodec()
                .unmarshal(
                    in, (document, update, within, overwrite) -> fail("unexpected document"));
        assertEquals(List.of("delete"), decoded.getDeleteById());
      } else {
        var delete = SafeXMLParsing.parseUntrustedXML(log, in).getDocumentElement();
        assertEquals("delete", delete.getTagName());
        assertEquals("delete", delete.getTextContent());
      }
      request.clear();
      assertNull(writer.getContentWriter(request));

      // A populated retained map still takes precedence over an iterator in JavaBin.
      var mixed = new UpdateRequest();
      mixed.add(doc("old-mixed"));
      var mixedMap = mixed.getDocumentsMap();
      mixed.clear();
      var mixedIterator = new CountingIterator("mixed-iterator");
      mixed.setDocIterator(mixedIterator);
      mixedMap.put(doc("mixed-map"), null);
      bytes.reset();
      writer.getContentWriter(mixed).write(bytes);
      if (writer instanceof JavaBinRequestWriter) {
        assertEquals(List.of("mixed-map"), documentIds(writer, bytes.toByteArray()));
        assertTrue(mixedIterator.reads.isEmpty());
      } else {
        assertEquals(List.of("mixed-iterator"), mixedIterator.reads);
        String xml = bytes.toString(StandardCharsets.UTF_8);
        assertTrue(xml.contains("mixed-map"));
        assertTrue(xml.contains("mixed-iterator"));
        assertFalse(xml.contains("old-mixed"));
      }

      // Observe pre-existing iterators separately. The regression only proposes a rule for
      // iterators installed AFTER clear(). Never send these older inputs to the server.
      for (boolean withMap : List.of(false, true)) {
        var prior = new UpdateRequest();
        if (withMap) prior.add(doc("discarded"));
        var iterator = new CountingIterator("prior");
        prior.setDocIterator(iterator);
        prior.clear();
        assertTrue(iterator.reads.isEmpty());
        bytes.reset();
        var content = writer.getContentWriter(prior);
        if (content != null) content.write(bytes);
        List<String> encoded =
            bytes.size() == 0 ? List.of() : documentIds(writer, bytes.toByteArray());
        System.out.println(
            "PRIOR writer="
                + writer.getUpdateContentType()
                + " withMap="
                + withMap
                + " retained="
                + (prior.getDocIterator() == iterator)
                + " reads="
                + iterator.reads
                + " encoded="
                + encoded);
        assertFalse(encoded.contains("discarded"));
        if (withMap && writer instanceof JavaBinRequestWriter) {
          assertTrue("Do not start sending a pre-clear iterator", encoded.isEmpty());
        }
        assertEquals(iterator.reads, encoded);
      }
    }
  }
}
