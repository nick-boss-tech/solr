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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.apache.solr.SolrTestCaseHS;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.response.QueryResponse;
import org.apache.solr.client.solrj.response.json.BucketJsonFacet;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.handler.component.ResponseBuilder;
import org.apache.solr.handler.component.SearchComponent;
import org.apache.solr.handler.component.SearchHandler;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.response.SolrQueryResponse;
import org.apache.solr.security.AllowListUrlChecker;
import org.junit.AfterClass;
import org.junit.BeforeClass;

/** Skewed distributed top-one facet with a deliberately missing shard contribution. */
public class TestStringFacetDistributedRefinement extends SolrTestCaseHS {
  private static SolrInstances servers;
  private static String previousAllowListSetting;
  private static final ConcurrentLinkedQueue<String> TRACE = new ConcurrentLinkedQueue<>();

  /** Enable shard debug before SearchHandler selects its debug timer. */
  public static class TraceSearchHandler extends SearchHandler {
    @Override
    public void handleRequestBody(SolrQueryRequest req, SolrQueryResponse rsp) throws Exception {
      if (req.getParams().get("_facet_") != null) {
        ModifiableSolrParams params = new ModifiableSolrParams(req.getParams());
        params.set("debugQuery", true);
        req.setParams(params);
      }
      super.handleRequestBody(req, rsp);
    }
  }

  /** Diagnostic only: record actual shard requests and their facet processor tree. */
  public static class TraceComponent extends SearchComponent {
    @Override
    public void prepare(ResponseBuilder rb) {}

    @Override
    public void process(ResponseBuilder rb) {
      String info = rb.req.getParams().get("_facet_");
      if (info == null) return;
      FacetDebugInfo debug = (FacetDebugInfo) rb.req.getContext().get("FacetDebugInfo");
      TRACE.add(info + " :: " + (debug == null ? "NO_FACET_DEBUG" : debug.getFacetDebugInfo()));
    }

    @Override
    public String getDescription() {
      return "P3 test-only shard facet phase recorder";
    }
  }

  @BeforeClass
  public static void setupCore() throws Exception {
    previousAllowListSetting = System.getProperty(AllowListUrlChecker.ENABLE_URL_ALLOW_LIST);
    System.setProperty(AllowListUrlChecker.ENABLE_URL_ALLOW_LIST, "false");
    initCore("solrconfig-tlog.xml", "schema-docValuesJoin.xml");
    servers =
        new SolrInstances(3, "solrconfig-p3-refinement-trace.xml", "schema-docValuesJoin.xml");
  }

  @AfterClass
  public static void stopServers() throws Exception {
    try {
      if (servers != null) servers.stop();
    } finally {
      servers = null;
      if (previousAllowListSetting == null) {
        System.clearProperty(AllowListUrlChecker.ENABLE_URL_ALLOW_LIST);
      } else {
        System.setProperty(AllowListUrlChecker.ENABLE_URL_ALLOW_LIST, previousAllowListSetting);
      }
    }
  }

  public void testRefinementProcessorSelection() throws Exception {
    try (SolrQueryRequest request = req("q", "*:*")) {
      FacetField facet = new FacetField();
      facet.field = "key_s_dv";
      facet.method = FacetField.FacetMethod.DVHASH;
      facet.mincount = 1;
      facet.sort = FacetRequest.FacetSort.COUNT_DESC;
      FacetContext context = new FacetContext();
      context.searcher = request.getSearcher();
      assertEquals(
          FacetFieldProcessorByHashDV.class, facet.createFacetProcessor(context).getClass());
      context.facetInfo = Map.of("_l", List.of("A"));
      assertEquals(
          FacetFieldProcessorByArrayDV.class, facet.createFacetProcessor(context).getClass());
    }
  }

  public void testArrayVarianceRefinement() throws Exception {
    exercise("dv", "variance");
  }

  public void testHashVarianceRefinement() throws Exception {
    exercise("dvhash", "variance");
  }

  public void testArrayStddevRefinement() throws Exception {
    exercise("dv", "stddev");
  }

  public void testHashStddevRefinement() throws Exception {
    exercise("dvhash", "stddev");
  }

  private void exercise(String method, String statistic) throws Exception {
    Client client = servers.getClient(1);
    List<SolrClient> shards = client.getClientProvider().all();
    assertTrue(shards.size() >= 3);
    client.deleteByQuery("*:*");
    for (int shard = 0; shard < 2; shard++) {
      List<SolrInputDocument> docs = new ArrayList<>();
      // Each occupied shard has 717 distinct keys and at least two observations per key.
      for (int k = 0; k < 715; k++) {
        String key = String.format(Locale.ROOT, "z%d_%04d", shard, k);
        add(docs, shard + "-" + k + "-0", key, 0);
        add(docs, shard + "-" + k + "-1", key, 1);
      }
      add(docs, shard + "-A-0", "A", 0);
      add(docs, shard + "-A-1", "A", shard == 0 ? 1000 : 2);
      add(docs, shard + "-B-0", "B", 0);
      add(docs, shard + "-B-1", "B", shard == 1 ? 900 : 2);
      shards.get(shard).add(docs);
    }
    client.commit();

    String processor =
        method.equals("dvhash") ? "FacetFieldProcessorByHashDV" : "FacetFieldProcessorByArrayDV";
    for (int shard = 0; shard < 2; shard++) {
      ModifiableSolrParams p = query(method, statistic, false, 0);
      p.set("distrib", false);
      p.set("debugQuery", true);
      QueryResponse response = shards.get(shard).query(p);
      String debug = String.valueOf(response.getResponse().get("debug"));
      assertTrue(debug, debug.contains(processor));
      BucketJsonFacet top =
          response.getJsonFacetingResponse().getBucketBasedFacets("b").getBuckets().get(0);
      assertEquals(shard == 0 ? "A" : "B", top.getVal());
      assertEquals(2L, top.getCount());
    }

    ModifiableSolrParams missing = query(method, statistic, false, 0);
    missing.set("shards", servers.getShards());
    QueryResponse without = shards.get(0).query(missing);
    BucketJsonFacet partial =
        without.getJsonFacetingResponse().getBucketBasedFacets("b").getBuckets().get(0);
    assertEquals("A", partial.getVal());
    assertEquals(
        "without refinement the second shard is deliberately missing", 2L, partial.getCount());

    ModifiableSolrParams refined = query(method, statistic, true, 0);
    refined.set("shards", servers.getShards());
    TRACE.clear();
    QueryResponse complete = shards.get(0).query(refined);
    BucketJsonFacet result =
        complete.getJsonFacetingResponse().getBucketBasedFacets("b").getBuckets().get(0);
    assertEquals("A", result.getVal());
    assertEquals(4L, result.getCount());
    double mean = (1000.0 + 2.0) / 4.0;
    double variance =
        (mean * mean + (1000 - mean) * (1000 - mean) + mean * mean + (2 - mean) * (2 - mean)) / 3.0;
    double expected = statistic.equals("stddev") ? Math.sqrt(variance) : variance;
    assertEquals(expected, ((Number) result.getStatValue("s")).doubleValue(), 1e-7);
    List<String> trace = List.copyOf(TRACE);
    System.out.println("P3 actual shard phase trace=" + trace);
    assertTrue(
        "no first phase processor trace: " + trace,
        trace.stream().anyMatch(t -> t.startsWith("{}") && t.contains(processor)));
    assertTrue(
        "no refinement array processor trace: " + trace,
        trace.stream()
            .anyMatch(t -> t.contains("refine") && t.contains("FacetFieldProcessorByArrayDV")));
    ModifiableSolrParams overrequested = query(method, statistic, false, 1);
    overrequested.set("shards", servers.getShards());
    QueryResponse overrequestResponse = shards.get(0).query(overrequested);
    BucketJsonFacet overrequestTop =
        overrequestResponse.getJsonFacetingResponse().getBucketBasedFacets("b").getBuckets().get(0);
    assertEquals("A", overrequestTop.getVal());
    assertEquals(4L, overrequestTop.getCount());
    assertEquals(expected, ((Number) overrequestTop.getStatValue("s")).doubleValue(), 1e-7);
    System.out.println(
        "P3 refinement observed via partial count 2 -> complete count 4; method="
            + method
            + " stat="
            + statistic);
  }

  private static void add(List<SolrInputDocument> docs, String id, String key, int value) {
    docs.add(sdoc("id", id, "key_s_dv", key, "value_i_dv", value));
  }

  private static ModifiableSolrParams query(
      String method, String statistic, boolean refine, int overrequest) {
    ModifiableSolrParams p = new ModifiableSolrParams();
    p.set("q", "*:*");
    p.set("rows", 0);
    p.set(
        "json.facet",
        "{b:{type:terms,field:key_s_dv,method:"
            + method
            + ",mincount:1,limit:1,overrequest:"
            + overrequest
            + ",refine:"
            + refine
            + ",sort:'s desc',facet:{s:'"
            + statistic
            + "(value_i_dv)'}}}");
    return p;
  }
}
