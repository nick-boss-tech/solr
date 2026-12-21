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

import com.carrotsearch.randomizedtesting.annotations.ParametersFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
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
import org.eclipse.jetty.client.Request;
import org.junit.BeforeClass;
import org.junit.Test;

/** Characterizes initial delivery only; it injects no failure and makes no retry policy claim. */
@SuppressSSL
public class MixedUpdateDeliveryDiagnosticTest extends SolrCloudTestCase {
  private static final String COLLECTION = "mixed_writer_delivery";
  private static final AtomicInteger NEXT = new AtomicInteger(500000);

  public enum Path {
    DIRECT,
    CLOUD_GENERAL,
    CLOUD_ROUTE
  }

  public enum Format {
    XML,
    JAVABIN
  }

  public enum Shape {
    MAP,
    ITERATOR,
    MIXED,
    CLEARED_MAP_ITERATOR,
    ITERATOR_DELETE
  }

  @ParametersFactory
  public static Iterable<Object[]> cases() {
    List<Object[]> rows = new ArrayList<>();
    for (Path path : Path.values()) {
      for (Format format : Format.values()) {
        for (Shape shape : Shape.values()) rows.add(new Object[] {path, format, shape});
      }
    }
    return rows;
  }

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2).addConfig("conf", TEST_COLL1_CONF()).configure();
    CollectionAdminRequest.createCollection(COLLECTION, "conf", 2, 1)
        .withProperty("config", "solrconfig-tlog.xml")
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(COLLECTION, 2, 2);
  }

  private final Path path;
  private final Format format;
  private final Shape shape;

  public MixedUpdateDeliveryDiagnosticTest(Path path, Format format, Shape shape) {
    this.path = path;
    this.format = format;
    this.shape = shape;
  }

  private static SolrInputDocument doc(String id) {
    return new SolrInputDocument("id", id);
  }

  private static String shard(DocCollection collection, String id) {
    return collection.getRouter().getTargetSlice(id, null, null, null, collection).getName();
  }

  private static String[] distinctShardIds(DocCollection collection) {
    Map<String, String> byShard = new LinkedHashMap<>();
    for (int i = 0; i < 200 && byShard.size() < 2; i++) {
      String id = Integer.toString(NEXT.getAndIncrement());
      byShard.putIfAbsent(shard(collection, id), id);
    }
    assertEquals("need two routed shards", 2, byShard.size());
    return byShard.values().toArray(String[]::new);
  }

  private static boolean exists(DocCollection collection, String id) throws Exception {
    Replica leader = collection.getLeader(shard(collection, id));
    assertNotNull("missing leader", leader);
    try (var reader = new HttpJettySolrClient.Builder(leader.getBaseUrl()).build()) {
      return reader.getById(leader.getCoreName(), id) != null;
    }
  }

  private static final class ObservedUpdate extends UpdateRequest {
    final List<String> routes = new ArrayList<>();
    int routeCalls;

    @Override
    public Map<String, LBSolrClient.Req> getRoutesToCollection(
        DocRouter router,
        DocCollection collection,
        Map<String, List<String>> urls,
        ModifiableSolrParams params,
        String idField) {
      routeCalls++;
      Map<String, LBSolrClient.Req> result =
          super.getRoutesToCollection(router, collection, urls, params, idField);
      if (result == null) {
        routes.add("fallback");
      } else {
        for (var entry : result.entrySet()) {
          UpdateRequest update = (UpdateRequest) entry.getValue().getRequest();
          List<String> ids = new ArrayList<>();
          if (update.getDocuments() != null) {
            for (var doc : update.getDocuments()) ids.add(doc.getFieldValue("id").toString());
          }
          routes.add(
              entry.getKey()
                  + "|docs="
                  + String.join(",", ids)
                  + "|deletes="
                  + update.getDeleteById()
                  + "|iterator="
                  + (update.getDocIterator() != null));
        }
      }
      return result;
    }
  }

  private record Body(byte[] bytes, String parameter, boolean complete) {}

  /** Copies bytes actually supplied to the transport, without pre-consuming the tested iterator. */
  private static final class RecordingWriter extends RequestWriter {
    final RequestWriter delegate;
    final List<Body> bodies = new CopyOnWriteArrayList<>();

    RecordingWriter(Format format) {
      delegate = format == Format.XML ? new XMLRequestWriter() : new JavaBinRequestWriter();
    }

    @Override
    public ContentWriter getContentWriter(SolrRequest<?> request) {
      ContentWriter writer = delegate.getContentWriter(request);
      if (writer == null || !(request instanceof UpdateRequest)) return writer;
      return new ContentWriter() {
        @Override
        public void write(OutputStream out) throws IOException {
          ByteArrayOutputStream copy = new ByteArrayOutputStream();
          boolean complete = false;
          try {
            writer.write(
                new OutputStream() {
                  @Override
                  public void write(int b) throws IOException {
                    out.write(b);
                    copy.write(b);
                  }

                  @Override
                  public void write(byte[] b, int off, int len) throws IOException {
                    out.write(b, off, len);
                    copy.write(b, off, len);
                  }

                  @Override
                  public void flush() throws IOException {
                    out.flush();
                  }
                });
            complete = true;
          } finally {
            String parameter =
                request.getParams() == null ? null : request.getParams().get("diagnostic");
            bodies.add(new Body(copy.toByteArray(), parameter, complete));
          }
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

  private String describeBody(byte[] bytes, String mapId, String iteratorId, String deleteId)
      throws Exception {
    List<String> ids = new ArrayList<>();
    boolean hasDelete;
    String decodedParameter = "not-in-xml-body";
    if (format == Format.XML) {
      String body = new String(bytes, StandardCharsets.UTF_8);
      if (body.contains(">" + mapId + "</field>")) ids.add(mapId);
      if (body.contains(">" + iteratorId + "</field>")) ids.add(iteratorId);
      hasDelete = body.contains("<id>" + deleteId + "</id>");
    } else {
      UpdateRequest decoded =
          new JavaBinUpdateRequestCodec()
              .unmarshal(
                  new ByteArrayInputStream(bytes),
                  (document, request, commitWithin, overwrite) ->
                      ids.add(document.getFieldValue("id").toString()));
      hasDelete = decoded.getDeleteById() != null && decoded.getDeleteById().contains(deleteId);
      decodedParameter = decoded.getParams() == null ? null : decoded.getParams().get("diagnostic");
    }
    return "ids=" + ids + ":delete=" + hasDelete + ":decodedParameter=" + decodedParameter;
  }

  private static RequestResponseListener listener(List<String> attempts) {
    return new RequestResponseListener() {
      @Override
      public void onQueued(Request request) {
        if ("POST".equals(request.getMethod()) && request.getURI().getPath().endsWith("/update")) {
          attempts.add(request.getURI().toString());
        }
      }
    };
  }

  @Test
  public void testInitialDelivery() throws Exception {
    DocCollection collection = getCollectionState(COLLECTION);
    String[] ids = distinctShardIds(collection);
    String mapId = ids[0];
    String iteratorId = ids[1];
    String deleteId = Integer.toString(NEXT.getAndIncrement());
    assertFalse(exists(collection, mapId));
    assertFalse(exists(collection, iteratorId));
    if (shape == Shape.ITERATOR_DELETE) {
      cluster.getSolrClient().add(COLLECTION, doc(deleteId));
      assertTrue("delete control must exist before request", exists(collection, deleteId));
    }

    ObservedUpdate update = new ObservedUpdate();
    if (shape == Shape.MAP || shape == Shape.MIXED || shape == Shape.CLEARED_MAP_ITERATOR) {
      update.add(doc(mapId));
    }
    if (shape == Shape.CLEARED_MAP_ITERATOR) update.clear();
    if (shape != Shape.MAP) update.setDocIterator(List.of(doc(iteratorId)).iterator());
    if (shape == Shape.ITERATOR_DELETE) update.deleteById(deleteId);
    update.setParam("diagnostic", "present");
    if (path == Path.CLOUD_GENERAL) update.setSendToLeaders(false);

    RecordingWriter writer = new RecordingWriter(format);
    List<String> attempts = new CopyOnWriteArrayList<>();
    String outcome = "ok";
    try (SolrClient client =
        path == Path.DIRECT
            ? new HttpJettySolrClient.Builder(cluster.getJettySolrRunner(0).getBaseUrl().toString())
                .withRequestWriter(writer)
                .withListenerFactories(List.of(() -> listener(attempts)))
                .build()
            : new CloudSolrClient.Builder(cluster.getZkServer().getZkAddress())
                .withRequestWriter(writer)
                .withParallelUpdates(false)
                .withHttpClientBuilder(
                    new HttpJettySolrClient.Builder()
                        .withListenerFactories(List.of(() -> listener(attempts))))
                .build()) {
      try {
        client.request(update, COLLECTION);
      } catch (Exception e) {
        outcome = e.getClass().getName();
        e.printStackTrace(System.out);
      }
    }

    boolean mapPresent = exists(collection, mapId);
    boolean iteratorPresent = exists(collection, iteratorId);
    boolean deletePresent = shape == Shape.ITERATOR_DELETE && exists(collection, deleteId);
    boolean remaining = update.getDocIterator() != null && update.getDocIterator().hasNext();
    List<String> bodySummaries = new ArrayList<>();
    for (Body body : writer.bodies) {
      String decoded =
          body.complete() ? describeBody(body.bytes(), mapId, iteratorId, deleteId) : "incomplete";
      bodySummaries.add(
          decoded
              + ":bytes="
              + body.bytes().length
              + ":parameter="
              + body.parameter()
              + ":complete="
              + body.complete());
    }
    System.out.println(
        "MIXED_RESULT path="
            + path
            + " writer="
            + format
            + " shape="
            + shape
            + " outcome="
            + outcome
            + " mapId="
            + mapId
            + " mapShard="
            + shard(collection, mapId)
            + " iteratorId="
            + iteratorId
            + " iteratorShard="
            + shard(collection, iteratorId)
            + " mapPresent="
            + mapPresent
            + " iteratorPresent="
            + iteratorPresent
            + " deleteId="
            + deleteId
            + " deletePresent="
            + deletePresent
            + " iteratorRemaining="
            + remaining
            + " routeCalls="
            + update.routeCalls
            + " routes="
            + update.routes
            + " attempts="
            + attempts
            + " bodies="
            + bodySummaries);

    assertFalse("no captured update attempt", attempts.isEmpty());
    assertFalse("no captured writer body", writer.bodies.isEmpty());
    for (Body body : writer.bodies) assertTrue("body write incomplete", body.complete());
    if (path == Path.CLOUD_GENERAL || path == Path.DIRECT) assertEquals(0, update.routeCalls);
    if (path == Path.CLOUD_ROUTE)
      assertTrue("Cloud did not evaluate routes", update.routeCalls > 0);
    if (shape == Shape.MAP || shape == Shape.ITERATOR) {
      assertEquals("control request failed", "ok", outcome);
      assertEquals(shape == Shape.MAP, mapPresent);
      assertEquals(shape == Shape.ITERATOR, iteratorPresent);
    }
  }
}
