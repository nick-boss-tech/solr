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
package org.apache.solr.search.facet;

import static org.apache.solr.SolrTestCaseJ4.DEFAULT_TEST_COLLECTION_NAME;
import static org.apache.solr.SolrTestCaseJ4.newRandomConfig;

import java.util.List;
import org.apache.solr.SolrTestCase;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.request.SolrQuery;
import org.apache.solr.client.solrj.response.QueryResponse;
import org.apache.solr.client.solrj.response.json.BucketJsonFacet;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.core.SolrCore;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.request.SolrQueryRequestBase;
import org.apache.solr.search.QueryContext;
import org.apache.solr.search.function.FieldNameValueSource;
import org.apache.solr.util.EmbeddedSolrServerTestRule;
import org.apache.solr.util.ExternalPaths;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;

/** Checks numeric facet statistics when the hash table grows and relocates buckets. */
public class TestNumericFacetStddevGrowth extends SolrTestCase {
  // With a 1024-slot table and load factor 0.7, the 720 distinct keys force
  // a rehash after both observations for many keys have been collected.
  private static final int GROWTH_BUCKETS = 720;

  @ClassRule
  public static final EmbeddedSolrServerTestRule solrTestRule = new EmbeddedSolrServerTestRule();

  @BeforeClass
  public static void setupCore() throws Exception {
    solrTestRule.startSolr();
    newRandomConfig();
    solrTestRule
        .newCollection()
        .withConfigSet(
            ExternalPaths.SOURCE_HOME.resolve("core/src/test-files/solr/collection1/conf"))
        .withConfigFile("solrconfig-tlog.xml")
        .withSchemaFile("schema.xml")
        .create();
  }

  @Test
  public void testStddevWithoutGrowth() throws Exception {
    exercise(12, 1024, "stddev");
  }

  @Test
  public void testVarianceWithGrowth() throws Exception {
    exercise(GROWTH_BUCKETS, 1024, "variance");
  }

  @Test
  public void testStddevWithGrowth() throws Exception {
    exercise(GROWTH_BUCKETS, 0, "stddev");
  }

  @Test
  public void testStddevWithRelocation() throws Exception {
    // The same low ten hash bits select the original slots. The next bit moves every
    // populated slot into the upper half when the table grows from 1024 to 2048.
    exercise(GROWTH_BUCKETS, 1024, "stddev");
  }

  private void exercise(int bucketCount, int firstKey, String statistic) throws Exception {
    assertEquals(1024, FacetFieldProcessorByHashDV.MAXIMUM_STARTING_TABLE_SIZE);
    SolrClient client = solrTestRule.getSolrClient();
    client.deleteByQuery("*:*");
    for (int bucket = 0; bucket < bucketCount; bucket++) {
      for (int observation = 0; observation < 2; observation++) {
        int value = observation == 0 ? 100 : 101 + bucket;
        SolrInputDocument doc = new SolrInputDocument();
        doc.addField("id", Integer.toString(2 * bucket + observation));
        doc.addField("bucket_i_p", firstKey + bucket);
        doc.addField("value_i_p", value);
        client.add(doc);
      }
    }
    client.commit();

    // The regular field source must select the single-valued accumulator under study.
    try (SolrCore core = solrTestRule.getCoreContainer().getCore(DEFAULT_TEST_COLLECTION_NAME);
        SolrQueryRequest request = new SolrQueryRequestBase(core, new ModifiableSolrParams())) {
      FacetContext context = new FacetContext();
      context.qcontext = QueryContext.newContext(request.getSearcher());
      try (SlotAcc acc =
          new StddevAgg(new FieldNameValueSource("value_i_p"))
              .createSlotAcc(context, 2L * bucketCount, 1024)) {
        assertEquals(SlotAcc.StddevSlotAcc.class, acc.getClass());
      }
    }

    String facet =
        "{b:{type:terms,field:bucket_i_p,method:dvhash,mincount:1,limit:-1,"
            + "sort:'s desc',facet:{s:'"
            + statistic
            + "(value_i_p)'}}}";
    SolrQuery query = new SolrQuery("*:*");
    query.setRows(0);
    query.set("debugQuery", "true");
    query.set("json.facet", facet);
    QueryResponse response = client.query(query);
    assertTrue(
        response.toString(),
        response.getResponse().toString().contains("FacetFieldProcessorByHashDV"));
    List<BucketJsonFacet> buckets =
        response.getJsonFacetingResponse().getBucketBasedFacets("b").getBuckets();
    assertEquals(bucketCount, buckets.size());
    for (int i = 0; i < bucketCount; i++) {
      int expectedBucket = bucketCount - 1 - i;
      BucketJsonFacet actual = buckets.get(i);
      assertEquals(
          "bucket at " + i, firstKey + expectedBucket, ((Number) actual.getVal()).intValue());
      assertEquals("count at " + i, 2L, actual.getCount());
      double a = 100;
      double b = 101 + expectedBucket;
      double mean = (a + b) / 2;
      double expectedVariance = (Math.pow(a - mean, 2) + Math.pow(b - mean, 2));
      double expected = statistic.equals("stddev") ? Math.sqrt(expectedVariance) : expectedVariance;
      assertEquals(
          "statistic for bucket " + expectedBucket,
          expected,
          ((Number) actual.getStatValue("s")).doubleValue(),
          1e-8);
    }
  }
}
