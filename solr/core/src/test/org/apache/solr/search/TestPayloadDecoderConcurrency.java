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
package org.apache.solr.search;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.apache.lucene.queries.payloads.PayloadDecoder;
import org.apache.lucene.util.BytesRef;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.Utils;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.request.SolrQueryRequestBase;
import org.apache.solr.schema.IndexSchema;
import org.apache.solr.schema.IndexSchemaFactory;
import org.junit.BeforeClass;

/** Bounded first-request experiment. A clean run does not establish race freedom. */
public class TestPayloadDecoderConcurrency extends SolrTestCaseJ4 {
  private static final int THREADS = 8;
  private static final int TRIALS = 8;

  @BeforeClass
  public static void setupCore() throws Exception {
    initCore("solrconfig.xml", "schema11.xml");
    assertU(adoc("id", "1", "vals_dpf", "F|2.5", "vals_dpi", "I|7", "vals_dps", "S|x"));
    assertU(commit());
  }

  private IndexSchema freshSchema() {
    IndexSchema schema =
        IndexSchemaFactory.buildIndexSchema("schema11.xml", h.getCore().getSolrConfig());
    assertTrue("fresh schema decoder cache", cache(schema).isEmpty());
    return schema;
  }

  @SuppressWarnings("unchecked")
  private Map<Object, Object> cache(IndexSchema schema) {
    try {
      Field field = IndexSchema.class.getDeclaredField("decoders");
      field.setAccessible(true);
      return (Map<Object, Object>) field.get(schema);
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
  }

  public void testSerialColdAndUnsupportedEncoder() throws Exception {
    IndexSchema schema = freshSchema();
    h.getCore().setLatestSchema(schema);
    for (int i = 0; i < 4; i++) {
      Outcome outcome = request(schema, i, false);
      assertOutcome(outcome);
    }
    assertNotNull(cache(schema).get(schema.getFieldType("vals_dpf")));
    assertNotNull(cache(schema).get(schema.getFieldType("vals_dpi")));
    SolrException failure =
        expectThrows(
            SolrException.class,
            () -> h.query(req("q", "{!func}payload(vals_dps,S)", "fl", "score")));
    assertTrue(failure.toString(), failure.toString().contains("No payload decoder found"));
    assertNull(cache(schema).get(schema.getFieldType("vals_dps")));
  }

  public void testConcurrentColdSameType() throws Exception {
    for (int trial = 0; trial < TRIALS; trial++) runTrial("cold-same", trial, false, false, true);
  }

  public void testConcurrentColdMixedTypes() throws Exception {
    for (int trial = 0; trial < TRIALS; trial++) runTrial("cold-mixed", trial, false, false, false);
  }

  public void testConcurrentWarm() throws Exception {
    for (int trial = 0; trial < TRIALS; trial++) runTrial("warm", trial, true, false, false);
  }

  public void testIndependentSchemas() throws Exception {
    for (int trial = 0; trial < TRIALS; trial++) runTrial("independent", trial, false, true, false);
  }

  private void runTrial(String label, int trial, boolean warm, boolean independent, boolean same)
      throws Exception {
    IndexSchema shared = freshSchema();
    h.getCore().setLatestSchema(shared);
    List<IndexSchema> schemas = new ArrayList<>();
    for (int i = 0; i < THREADS; i++) {
      IndexSchema target = independent ? freshSchema() : shared;
      if (independent) {
        assertNotSame(shared, target);
        for (IndexSchema previous : schemas) assertNotSame(previous, target);
      }
      schemas.add(target);
    }
    if (warm) {
      assertOutcome(request(shared, 0, false));
      assertOutcome(request(shared, 1, false));
    }

    CountDownLatch ready = new CountDownLatch(THREADS);
    CountDownLatch start = new CountDownLatch(1);
    ExecutorService executor = Executors.newFixedThreadPool(THREADS);
    List<Future<Outcome>> futures = new ArrayList<>();
    try {
      for (int i = 0; i < THREADS; i++) {
        final int index = i;
        futures.add(
            executor.submit(
                () -> {
                  ready.countDown();
                  if (!start.await(30, TimeUnit.SECONDS))
                    throw new IllegalStateException("start timeout");
                  return request(schemas.get(index), same ? 2 * index : index, independent);
                }));
      }
      assertTrue("workers did not become ready", ready.await(30, TimeUnit.SECONDS));
      start.countDown();
      List<Outcome> results = new ArrayList<>();
      for (Future<Outcome> future : futures) results.add(future.get(30, TimeUnit.SECONDS));
      int errors = 0;
      for (Outcome result : results) {
        if (result.error != null) {
          errors++;
          result.error.printStackTrace(System.out);
        }
        System.out.println("P2 " + label + " trial=" + trial + " " + result);
      }
      System.out.println(
          "P2 " + label + " trial=" + trial + " requests=" + results.size() + " errors=" + errors);
      for (int i = 0; i < THREADS; i++) {
        String field = same || i % 2 == 0 ? "vals_dpf" : "vals_dpi";
        PayloadDecoder decoder =
            (PayloadDecoder) cache(schemas.get(i)).get(schemas.get(i).getFieldType(field));
        System.out.println(
            "P2 "
                + label
                + " trial="
                + trial
                + " field="
                + field
                + " decoder="
                + (decoder == null ? "missing" : decoder.getClass().getName()));
        assertNotNull("selected decoder for " + field, decoder);
        byte[] bytes =
            field.equals("vals_dpf") ? new byte[] {0x40, 0x20, 0, 0} : new byte[] {0, 0, 0, 7};
        assertEquals(
            "decoder meaning for " + field,
            field.equals("vals_dpf") ? 2.5 : 7.0,
            decoder.computePayloadFactor(new BytesRef(bytes)),
            0.00001);
      }
      if (independent) assertTrue("shared decoder cache was used", cache(shared).isEmpty());
      for (Outcome result : results) assertOutcome(result);
    } finally {
      start.countDown();
      executor.shutdownNow();
      assertTrue("worker shutdown", executor.awaitTermination(30, TimeUnit.SECONDS));
    }
  }

  private record Outcome(int index, double score, Throwable error) {}

  @SuppressWarnings("unchecked")
  private Outcome request(IndexSchema requestedSchema, int index, boolean injectSchema) {
    boolean useFloat = index % 2 == 0;
    String field = useFloat ? "vals_dpf" : "vals_dpi";
    String term = useFloat ? "F" : "I";
    String q =
        index % 4 < 2
            ? "{!payload_score f=" + field + " v=" + term + " func=min includeSpanScore=false}"
            : "{!func}payload(" + field + "," + term + ")";
    ModifiableSolrParams params = params("qt", "/select", "q", q, "fl", "id,score", "wt", "json");
    SolrQueryRequest request =
        injectSchema
            ? new SolrQueryRequestBase(h.getCore(), params) {
              {
                this.schema = requestedSchema;
              }
            }
            : req(params);
    try {
      assertSame("request schema", requestedSchema, request.getSchema());
      Map<String, Object> root = (Map<String, Object>) Utils.fromJSONString(h.query(request));
      Map<String, Object> response = (Map<String, Object>) root.get("response");
      List<Map<String, Object>> docs = (List<Map<String, Object>>) response.get("docs");
      if (docs.size() != 1)
        throw new IllegalStateException("expected one matching document: " + docs);
      return new Outcome(index, ((Number) docs.get(0).get("score")).doubleValue(), null);
    } catch (Exception e) {
      return new Outcome(index, Double.NaN, e);
    }
  }

  private void assertOutcome(Outcome outcome) {
    assertNull("request " + outcome.index + " failed: " + outcome.error, outcome.error);
    assertEquals(
        "score for request " + outcome.index,
        outcome.index % 2 == 0 ? 2.5 : 7.0,
        outcome.score,
        0.00001);
  }
}
