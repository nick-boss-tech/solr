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

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.lucene.index.MultiDocValues;
import org.apache.lucene.index.SortedDocValues;
import org.apache.lucene.util.BytesRef;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.common.util.Utils;
import org.apache.solr.request.SolrQueryRequest;
import org.junit.BeforeClass;

/** String facet correctness controls around the production hash-table growth boundary. */
public class TestStringFacetHashBoundary extends SolrTestCaseJ4 {
  @BeforeClass
  public static void setupCore() throws Exception {
    initCore("solrconfig-basic.xml", "schema-docValuesFaceting.xml");
  }

  public void testProductionTableThreshold() throws Exception {
    assertEquals(1024, FacetFieldProcessorByHashDV.MAXIMUM_STARTING_TABLE_SIZE);
    Class<?> tableClass =
        Class.forName(FacetFieldProcessorByHashDV.class.getName() + "$LongCounts");
    Constructor<?> constructor = tableClass.getDeclaredConstructor(int.class);
    Method add = tableClass.getDeclaredMethod("add", long.class);
    Method slots = tableClass.getDeclaredMethod("numSlots");
    constructor.setAccessible(true);
    add.setAccessible(true);
    slots.setAccessible(true);
    Object table = constructor.newInstance(1024);
    for (long i = 0; i < 715; i++) add.invoke(table, i);
    add.invoke(table, 0L);
    assertEquals(1024, slots.invoke(table));
    add.invoke(table, 715L);
    assertEquals(1024, slots.invoke(table));
    add.invoke(table, 0L); // even an existing key triggers growth on the next observation
    assertEquals(2048, slots.invoke(table));
  }

  public void testHashStddev715() throws Exception {
    exercise(715, "dvhash", "stddev");
  }

  public void testHashStddev716() throws Exception {
    exercise(716, "dvhash", "stddev");
  }

  public void testHashStddev717() throws Exception {
    exercise(717, "dvhash", "stddev");
  }

  public void testHashVariance715() throws Exception {
    exercise(715, "dvhash", "variance");
  }

  public void testHashVariance716() throws Exception {
    exercise(716, "dvhash", "variance");
  }

  public void testHashVariance717() throws Exception {
    exercise(717, "dvhash", "variance");
  }

  public void testArrayStddev717() throws Exception {
    exercise(717, "dv", "stddev");
  }

  public void testSmartStddev717() throws Exception {
    exercise(717, "smart", "stddev");
  }

  public void testHashIneligibleControls() throws Exception {
    assertU(delQ("*:*"));
    assertU(adoc("id", "1", "key_s_dv", "alpha", "multi_ss_dv", "alpha"));
    assertU(commit());
    for (String extra : List.of("prefix:'a'", "mincount:0")) {
      String facet = "{b:{type:terms,field:key_s_dv,method:dvhash,limit:-1," + extra + "}}";
      String response =
          h.query(
              req(
                  "q",
                  "*:*",
                  "rows",
                  "0",
                  "wt",
                  "json",
                  "debugQuery",
                  "true",
                  "json.facet",
                  facet));
      assertTrue(extra + " " + response, response.contains("FacetFieldProcessorByArrayDV"));
    }
    String facet = "{b:{type:terms,field:multi_ss_dv,method:dvhash,mincount:1,limit:-1}}";
    String response =
        h.query(
            req("q", "*:*", "rows", "0", "wt", "json", "debugQuery", "true", "json.facet", facet));
    assertTrue(response, response.contains("FacetFieldProcessorByArrayDV"));
  }

  public void testArrayStddevRelocation() throws Exception {
    exercise(717, "dv", "stddev", true);
  }

  public void testHashVarianceRelocation() throws Exception {
    exercise(717, "dvhash", "variance", true);
  }

  public void testHashStddevRelocation() throws Exception {
    exercise(717, "dvhash", "stddev", true);
  }

  private void exercise(int count, String method, String statistic) throws Exception {
    exercise(count, method, statistic, false);
  }

  @SuppressWarnings("unchecked")
  private void exercise(int count, String method, String statistic, boolean relocate)
      throws Exception {
    assertEquals(1024, FacetFieldProcessorByHashDV.MAXIMUM_STARTING_TABLE_SIZE);
    assertU(delQ("*:*"));
    if (relocate) {
      // These earlier dictionary entries stay outside the facet domain.
      for (int i = 0; i < 1024; i++) {
        assertU(adoc("id", "pad" + i, "key_s_dv", "a" + i));
      }
    }
    // Add the two observations together before moving on to the next key, so the
    // table holds accumulated statistics when its threshold is crossed.
    for (int key = 0; key < count; key++) {
      for (int obs = 0; obs < 2; obs++) {
        assertU(
            adoc(
                "id",
                "" + (2 * key + obs),
                "key_s_dv",
                String.format(Locale.ROOT, "k%04d", key),
                "value_i_dv",
                "" + (obs == 0 ? 100 : 101 + key)));
      }
    }
    assertU(commit());
    if (relocate) verifyOrdinals(count);
    String facet =
        "{b:{type:terms,field:key_s_dv,method:"
            + method
            + ",mincount:1,limit:-1,sort:'s desc',facet:{s:'"
            + statistic
            + "(value_i_dv)'}}}";
    String response =
        h.query(
            req(
                "q",
                relocate ? "*:* AND -id:pad*" : "*:*",
                "rows",
                "0",
                "wt",
                "json",
                "debugQuery",
                "true",
                "json.facet",
                facet));
    String expectedProcessor =
        method.equals("dvhash") ? "FacetFieldProcessorByHashDV" : "FacetFieldProcessorByArrayDV";
    assertTrue(response, response.contains(expectedProcessor));
    Map<String, Object> root = (Map<String, Object>) Utils.fromJSONString(response);
    Map<String, Object> terms =
        (Map<String, Object>) ((Map<String, Object>) root.get("facets")).get("b");
    List<Map<String, Object>> buckets = (List<Map<String, Object>>) terms.get("buckets");
    assertEquals(count, buckets.size());
    for (int i = 0; i < count; i++) {
      int key = count - 1 - i;
      Map<String, Object> actual = buckets.get(i);
      assertEquals(String.format(Locale.ROOT, "k%04d", key), actual.get("val"));
      assertEquals(2L, ((Number) actual.get("count")).longValue());
      double delta = key + 1;
      double variance = delta * delta / 2.0;
      double expected = statistic.equals("stddev") ? Math.sqrt(variance) : variance;
      assertEquals("bucket " + key, expected, ((Number) actual.get("s")).doubleValue(), 1e-8);
    }
  }

  private void verifyOrdinals(int count) throws Exception {
    try (SolrQueryRequest request = req("q", "*:*")) {
      SortedDocValues values =
          MultiDocValues.getSortedValues(request.getSearcher().getIndexReader(), "key_s_dv");
      assertNotNull(values);
      for (int i = 0; i < count; i++) {
        String key = String.format(Locale.ROOT, "k%04d", i);
        int ordinal = values.lookupTerm(new BytesRef(key));
        assertEquals(key, 1024 + i, ordinal);
        assertEquals(i, ordinal & 1023);
        assertEquals(1024 + i, ordinal & 2047);
      }
      System.out.println("P3 verified global ordinals 1024.." + (1023 + count));
    }
  }
}
