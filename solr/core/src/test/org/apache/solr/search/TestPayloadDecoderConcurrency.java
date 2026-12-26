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

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.queries.payloads.PayloadDecoder;
import org.apache.lucene.util.BytesRef;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.schema.IndexSchema;
import org.apache.solr.schema.IndexSchemaFactory;
import org.apache.solr.schema.SchemaField;
import org.apache.solr.schema.TextField;
import org.junit.BeforeClass;

public class TestPayloadDecoderConcurrency extends SolrTestCaseJ4 {
  @BeforeClass
  public static void setupCore() throws Exception {
    initCore("solrconfig.xml", "schema11.xml");
  }

  public void testConcurrentDecoderInitialization() throws Exception {
    IndexSchema schema =
        IndexSchemaFactory.buildIndexSchema("schema11.xml", h.getCore().getSolrConfig());
    Analyzer floatAnalyzer = schema.getFieldType("vals_dpf").getIndexAnalyzer();
    CountDownLatch firstEntered = new CountDownLatch(1);
    CountDownLatch releaseFirst = new CountDownLatch(1);
    // Distinct hash buckets let the second initialization finish while the first is paused.
    schema
        .getFields()
        .put(
            "slow_payload",
            new SchemaField(
                "slow_payload", new PayloadType(floatAnalyzer, 0, firstEntered, releaseFirst)));
    schema
        .getFields()
        .put(
            "fast_payload",
            new SchemaField("fast_payload", new PayloadType(floatAnalyzer, 1, null, null)));

    ExecutorService executor = Executors.newSingleThreadExecutor();
    try {
      Future<PayloadDecoder> first =
          executor.submit(() -> schema.getPayloadDecoder("slow_payload"));
      assertTrue("first decoder did not start", firstEntered.await(30, TimeUnit.SECONDS));
      PayloadDecoder second = schema.getPayloadDecoder("fast_payload");
      assertNotNull(second);
      releaseFirst.countDown();
      PayloadDecoder firstDecoder = first.get(30, TimeUnit.SECONDS);
      assertNotNull(firstDecoder);
      BytesRef payload = new BytesRef(new byte[] {0x40, 0x20, 0, 0});
      assertEquals(2.5, firstDecoder.computePayloadFactor(payload), 0.00001);
      assertEquals(2.5, second.computePayloadFactor(payload), 0.00001);
      assertSame(firstDecoder, schema.getPayloadDecoder("slow_payload"));
      assertSame(second, schema.getPayloadDecoder("fast_payload"));
    } finally {
      releaseFirst.countDown();
      executor.shutdownNow();
      assertTrue("decoder worker did not stop", executor.awaitTermination(30, TimeUnit.SECONDS));
    }
  }

  public void testUnsupportedEncoderStillReturnsNull() {
    IndexSchema schema =
        IndexSchemaFactory.buildIndexSchema("schema11.xml", h.getCore().getSolrConfig());
    assertNull(schema.getPayloadDecoder("vals_dps"));
    assertNull(schema.getPayloadDecoder("vals_dps"));
  }

  private static class PayloadType extends TextField {
    private final Analyzer analyzer;
    private final int hash;
    private final CountDownLatch entered;
    private final CountDownLatch release;

    private PayloadType(
        Analyzer analyzer, int hash, CountDownLatch entered, CountDownLatch release) {
      this.analyzer = analyzer;
      this.hash = hash;
      this.entered = entered;
      this.release = release;
    }

    @Override
    public Analyzer getIndexAnalyzer() {
      if (entered != null) {
        entered.countDown();
        try {
          if (!release.await(30, TimeUnit.SECONDS)) {
            throw new IllegalStateException("decoder wait timed out");
          }
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          throw new IllegalStateException("decoder wait interrupted", e);
        }
      }
      return analyzer;
    }

    @Override
    public int hashCode() {
      return hash;
    }

    @Override
    @SuppressWarnings("ReferenceEquality")
    public boolean equals(Object other) {
      return this == other;
    }
  }
}
