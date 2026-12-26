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

import java.util.List;
import java.util.Map;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.common.util.Utils;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.search.QueryContext;
import org.apache.solr.search.function.FieldNameValueSource;
import org.junit.BeforeClass;

/** Independent numeric hash-table growth experiment; the growth test may fail on the baseline. */
public class TestNumericFacetStddevGrowth extends SolrTestCaseJ4 {
  // With a 1024-slot table and load factor 0.7, the 720 distinct keys force
  // a rehash after both observations for many keys have been collected.
  private static final int GROWTH_BUCKETS = 720;

  @BeforeClass
  public static void setupCore() throws Exception {
    initCore("solrconfig-tlog.xml", "schema.xml");
  }

  public void testStddevWithoutGrowth() throws Exception {
    exercise(12, 1024, "stddev");
  }

  public void testVarianceWithGrowth() throws Exception {
    exercise(GROWTH_BUCKETS, 1024, "variance");
  }

  public void testStddevWithGrowth() throws Exception {
    exercise(GROWTH_BUCKETS, 0, "stddev");
  }

  public void testStddevWithRelocation() throws Exception {
    // The same low ten hash bits select the original slots. The next bit moves every
    // populated slot into the upper half when the table grows from 1024 to 2048.
    exercise(GROWTH_BUCKETS, 1024, "stddev");
  }

  @SuppressWarnings("unchecked")
  private void exercise(int bucketCount, int firstKey, String statistic) throws Exception {
    assertEquals(1024, FacetFieldProcessorByHashDV.MAXIMUM_STARTING_TABLE_SIZE);
    assertU(delQ("*:*"));
    for (int bucket = 0; bucket < bucketCount; bucket++) {
      for (int observation = 0; observation < 2; observation++) {
        int value = observation == 0 ? 100 : 101 + bucket;
        assertU(
            adoc(
                "id",
                "" + (2 * bucket + observation),
                "bucket_i_p",
                "" + (firstKey + bucket),
                "value_i_p",
                "" + value));
      }
    }
    assertU(commit());

    // The regular field source must select the single-valued accumulator under study.
    try (SolrQueryRequest request = req("q", "*:*")) {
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
    String response =
        h.query(
            req("q", "*:*", "rows", "0", "wt", "json", "debugQuery", "true", "json.facet", facet));
    assertTrue(response, response.contains("FacetFieldProcessorByHashDV"));
    Map<String, Object> root = (Map<String, Object>) Utils.fromJSONString(response);
    Map<String, Object> facets = (Map<String, Object>) root.get("facets");
    Map<String, Object> terms = (Map<String, Object>) facets.get("b");
    List<Map<String, Object>> buckets = (List<Map<String, Object>>) terms.get("buckets");
    assertEquals(bucketCount, buckets.size());
    for (int i = 0; i < bucketCount; i++) {
      int expectedBucket = bucketCount - 1 - i;
      Map<String, Object> actual = buckets.get(i);
      assertEquals(
          "bucket at " + i, firstKey + expectedBucket, ((Number) actual.get("val")).intValue());
      assertEquals("count at " + i, 2L, ((Number) actual.get("count")).longValue());
      double a = 100;
      double b = 101 + expectedBucket;
      double mean = (a + b) / 2;
      double expectedVariance = (Math.pow(a - mean, 2) + Math.pow(b - mean, 2));
      double expected = statistic.equals("stddev") ? Math.sqrt(expectedVariance) : expectedVariance;
      assertEquals(
          "statistic for bucket " + expectedBucket,
          expected,
          ((Number) actual.get("s")).doubleValue(),
          1e-8);
    }
  }
}
