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

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.FieldInfos;
import org.apache.lucene.index.LeafReader;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.solr.SolrTestCase;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.request.SolrQuery;
import org.apache.solr.client.solrj.response.QueryResponse;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrDocumentList;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.core.SolrCore;
import org.apache.solr.uninverting.UninvertingReader;
import org.apache.solr.util.EmbeddedSolrServerTestRule;
import org.apache.solr.util.RefCounted;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;

/**
 * End-to-end check of {@link FieldInfosReuse} through a real SolrCore.
 *
 * <p>After every commit (soft and hard, adds/updates/deletes/new fields/optimize/reload) the
 * searcher's per-segment and merged FieldInfos and the SolrDocumentFetcher field sets must be
 * identical to an independent stock computation, and documents/sort/facets must be correct. The
 * schema (v1.6) makes text/string fields uninvertible, so the A1 cache is exercised with real
 * uninverting wrappers. Run with -Dsolr.fieldInfosReuse=verify or on to exercise reuse.
 */
public class TestFieldInfosReuse extends SolrTestCase {

  @ClassRule
  public static final EmbeddedSolrServerTestRule solrTestRule = new EmbeddedSolrServerTestRule();

  @BeforeClass
  public static void beforeClass() throws Exception {
    solrTestRule.startSolr(SolrTestCaseJ4.TEST_HOME());
    SolrTestCaseJ4.newRandomConfig();
    solrTestRule
        .newCollection(SolrTestCaseJ4.DEFAULT_TEST_COLLECTION_NAME)
        .withConfigSet(SolrTestCaseJ4.TEST_COLL1_CONF())
        .withSchemaFile("schema15.xml")
        .create();
  }

  static final String[] SUFFIX = {"_t", "_s", "_i", "_l"};

  /** id -> (field -> value) model of what is in the index. */
  private final Map<String, Map<String, String>> model = new HashMap<>();

  private static SolrClient client() {
    return solrTestRule.getSolrClient();
  }

  private static SolrCore core() {
    return solrTestRule.getCoreContainer().getCore(SolrTestCaseJ4.DEFAULT_TEST_COLLECTION_NAME);
  }

  private static void hardCommit() throws Exception {
    client().commit();
  }

  private static void softCommit() throws Exception {
    client().commit(true, true, true);
  }

  @Test
  public void testReuseMatchesStockAcrossOperations() throws Exception {
    client().deleteByQuery("*:*");
    hardCommit();
    model.clear();
    Random r = random();
    int nextId = 0;
    int nextNewField = 0;

    // build several segments
    for (int c = 0; c < 8; c++) {
      for (int i = 0; i < 20; i++) {
        addModelDoc("d" + nextId++, randomFields(r, 6, 300));
      }
      hardCommit();
      checkSearcher("bulk commit " + c);
    }

    // random NRT operations, each followed by a soft commit and a full check
    for (int step = 0; step < 120; step++) {
      int op = r.nextInt(7);
      switch (op) {
        case 0, 1 -> addModelDoc("d" + nextId++, randomFields(r, 4, 300)); // existing names
        case 2 -> { // brand-new field names
          Map<String, String> f = randomFields(r, 3, 300);
          f.put("brandnew" + (nextNewField++) + "_t", "nv");
          addModelDoc("d" + nextId++, f);
        }
        case 3 -> { // update an existing doc (delete+add)
          String id = randomExistingId(r);
          if (id != null) addModelDoc(id, randomFields(r, 4, 300));
        }
        case 4 -> { // delete by id
          String id = randomExistingId(r);
          if (id != null) {
            client().deleteById(id);
            model.remove(id);
          }
        }
        case 5 -> { // delete by query on a field value
          String id = randomExistingId(r);
          if (id != null) {
            client().deleteByQuery("id:" + id);
            model.remove(id);
          }
        }
        default -> addModelDoc("d" + nextId++, randomFields(r, 4, 300));
      }
      softCommit();
      checkSearcher("step " + step + " op " + op);
    }

    // FORM3 case: a doc with field names that no other doc has, updated repeatedly
    for (int i = 0; i < 15; i++) {
      Map<String, String> f = randomFields(r, 3, 300);
      f.put("form3only_t", "v" + i);
      f.put("form3only_s", "v" + i);
      addModelDoc("FORM3", f);
      softCommit();
      checkSearcher("FORM3 update " + i);
    }

    // delete every doc that has a given field -> the field disappears
    addModelDoc("lonely", Map.of("lonelyfield_t", "x"));
    softCommit();
    checkSearcher("lonely added");
    client().deleteById("lonely");
    model.remove("lonely");
    client().optimize();
    checkSearcher("lonely deleted");

    client().optimize();
    checkSearcher("optimize");
    addModelDoc("d" + nextId++, randomFields(r, 4, 300));
    softCommit();
    checkSearcher("after optimize + add");

    FieldInfosReuse.Tracker trackerBeforeReload;
    try (SolrCore core = core()) {
      trackerBeforeReload = core.getFieldInfosReuseTracker();
    }
    solrTestRule.getCoreContainer().reload(SolrTestCaseJ4.DEFAULT_TEST_COLLECTION_NAME);
    try (SolrCore core = core()) {
      assertNotSame(
          "A core reload must create a fresh metadata tracker",
          trackerBeforeReload,
          core.getFieldInfosReuseTracker());
    }
    checkSearcher("after core reload");
    addModelDoc("d" + nextId++, randomFields(r, 4, 300));
    softCommit();
    checkSearcher("after reload + add");

    // real-time get of an uncommitted update (realtime searcher path)
    addModelDoc("rtg1", Map.of("rtgfield_s", "abc"));
    SolrDocumentList rtg =
        client().getById(List.of("rtg1"), new SolrQuery().setFields("id", "rtgfield_s"));
    assertEquals(1, rtg.size());
    assertEquals(List.of("abc"), rtg.get(0).getFieldValues("rtgfield_s"));
    hardCommit();
    checkSearcher("after rtg + commit");

    try (SolrCore core = core()) {
      FieldInfosReuse.Mode mode = FieldInfosReuse.modeFor(core);
      long[] stats = core.getFieldInfosReuseTracker().stats();
      if (mode != FieldInfosReuse.Mode.OFF) {
        assertEquals("verifyMismatches", 0, stats[6]);
        assertEquals("errors", 0, stats[7]);
        assertTrue("merged FieldInfos must be reused at least once: " + stats[1], stats[1] > 0);
      }
    }
  }

  @Test
  public void testVerifyDoesNotSwallowFatalErrors() throws Exception {
    try (SolrCore core = core()) {
      RefCounted<SolrIndexSearcher> ref = core.getSearcher();
      try {
        SolrIndexSearcher searcher = ref.get();
        FieldInfosReuse.Tracker tracker = new FieldInfosReuse.Tracker(core.getName());
        FieldInfos merged = searcher.getFieldInfos();
        FieldInfosReuse.FetcherFieldSets sets =
            new FieldInfosReuse.FetcherFieldSets(
                Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of());
        tracker.fetcherFieldSets(merged, searcher.getSchema(), FieldInfosReuse.Mode.ON, () -> sets);

        AssertionError fatal = new AssertionError("fatal test error");
        int[] supplierCalls = {0};
        AssertionError thrown =
            expectThrows(
                AssertionError.class,
                () ->
                    tracker.fetcherFieldSets(
                        merged,
                        searcher.getSchema(),
                        FieldInfosReuse.Mode.VERIFY,
                        () -> {
                          if (supplierCalls[0]++ == 0) throw fatal;
                          return sets;
                        }));
        assertSame(fatal, thrown);
        assertEquals("The failed supplier must not be retried", 1, supplierCalls[0]);
      } finally {
        ref.decref();
      }
    }
  }

  private Map<String, String> randomFields(Random r, int n, int pool) {
    Map<String, String> f = new HashMap<>();
    for (int i = 0; i < n; i++) {
      String sfx = SUFFIX[r.nextInt(SUFFIX.length)];
      String name = "f" + r.nextInt(pool) + sfx;
      String v =
          (sfx.equals("_i") || sfx.equals("_l"))
              ? Integer.toString(r.nextInt(1000))
              : "w" + r.nextInt(20);
      f.put(name, v);
    }
    return f;
  }

  private String randomExistingId(Random r) {
    if (model.isEmpty()) return null;
    List<String> ids = new ArrayList<>(model.keySet());
    return ids.get(r.nextInt(ids.size()));
  }

  private void addModelDoc(String id, Map<String, String> fields) throws Exception {
    SolrInputDocument d = new SolrInputDocument();
    d.addField("id", id);
    fields.forEach(d::addField);
    client().add(d);
    model.put(id, new HashMap<>(fields));
  }

  /** Compares the live searcher with an independent stock computation and with the model. */
  private void checkSearcher(String when) throws Exception {
    try (SolrCore core = core()) {
      RefCounted<SolrIndexSearcher> ref = core.getSearcher();
      try {
        SolrIndexSearcher s = ref.get();
        DirectoryReader raw = s.getRawReader();
        // A1: per segment
        List<LeafReaderContext> live = s.getIndexReader().leaves();
        assertEquals(when, raw.leaves().size(), live.size());
        for (int i = 0; i < raw.leaves().size(); i++) {
          LeafReader stockLeaf =
              UninvertingReader.wrap(
                  raw.leaves().get(i).reader(), s.getSchema().getUninversionMapper());
          assertTrue(
              when + " leaf " + i,
              FieldInfosReuse.sameFieldInfos(
                  stockLeaf.getFieldInfos(), live.get(i).reader().getFieldInfos()));
        }
        // A2: merged
        FieldInfos stockMerged =
            FieldInfos.getMergedFieldInfos(
                UninvertingReader.wrap(raw, s.getSchema().getUninversionMapper()));
        assertTrue(
            when + " merged: " + FieldInfosReuse.firstDifference(stockMerged, s.getFieldInfos()),
            FieldInfosReuse.sameFieldInfos(stockMerged, s.getFieldInfos()));
        // A3: fetcher sets (stock constructor = mode OFF)
        SolrDocumentFetcher stockFetcher = new SolrDocumentFetcher(s, core.getSolrConfig(), false);
        SolrDocumentFetcher liveFetcher = s.getDocFetcher();
        assertEquals(when, stockFetcher.getAllStored(), liveFetcher.getAllStored());
        assertEquals(
            when,
            stockFetcher.getDvsCanSubstituteStored(),
            liveFetcher.getDvsCanSubstituteStored());
        assertEquals(
            when,
            stockFetcher.getNonStoredDVsUsedAsStored(),
            liveFetcher.getNonStoredDVsUsedAsStored());
        assertEquals(when, stockFetcher.getNonStoredDVs(), liveFetcher.getNonStoredDVs());
        assertEquals(
            when,
            stockFetcher.getNonStoredDVsWithoutCopyTargets(),
            liveFetcher.getNonStoredDVsWithoutCopyTargets());
        // index content vs model (committed state only)
        assertEquals(when, model.size(), s.getIndexReader().numDocs());
      } finally {
        ref.decref();
      }
    }
    // stored fields from a few docs come back via a query with fl=*
    int checked = 0;
    for (Map.Entry<String, Map<String, String>> e : model.entrySet()) {
      if (checked++ >= 5) break;
      SolrQuery query = new SolrQuery("id:" + e.getKey()).setFields("*");
      QueryResponse response = client().query(query);
      assertEquals(when, 1, response.getResults().getNumFound());
      SolrDocument doc = response.getResults().get(0);
      for (Map.Entry<String, String> expected : e.getValue().entrySet()) {
        Object actual = doc.getFieldValue(expected.getKey());
        assertNotNull(when + " missing field " + expected.getKey(), actual);
        if (actual instanceof Collection<?> values) {
          assertTrue(
              when + " missing value " + expected.getValue() + " for " + expected.getKey(),
              values.stream().map(String::valueOf).anyMatch(expected.getValue()::equals));
        } else {
          assertEquals(
              when + " field " + expected.getKey(), expected.getValue(), String.valueOf(actual));
        }
      }
    }
    // sort + facet on uninverted fields still work
    Set<String> withF1 = new HashSet<>();
    for (Map.Entry<String, Map<String, String>> e : model.entrySet()) {
      if (e.getValue().containsKey("f1_s")) withF1.add(e.getKey());
    }
    SolrQuery facetQuery =
        new SolrQuery("*:*").setRows(0).setFacet(true).addFacetField("f1_s").setFacetMinCount(1);
    QueryResponse facetResponse = client().query(facetQuery);
    assertEquals(when, model.size(), facetResponse.getResults().getNumFound());
    SolrQuery existsQuery = new SolrQuery("f1_s:[* TO *]").setRows(0);
    assertEquals(when, withF1.size(), client().query(existsQuery).getResults().getNumFound());
    SolrQuery sortQuery =
        new SolrQuery("*:*")
            .setRows(1)
            .addSort("f1_i", SolrQuery.ORDER.asc)
            .addSort("id", SolrQuery.ORDER.asc);
    assertEquals(when, 1, client().query(sortQuery).getResults().size());
  }
}
