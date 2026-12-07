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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.FieldInfos;
import org.apache.lucene.index.LeafReader;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.core.SolrCore;
import org.apache.solr.uninverting.UninvertingReader;
import org.apache.solr.util.RefCounted;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * End-to-end check of {@link FieldInfosReuse} through a real SolrCore.
 *
 * <p>After every commit (soft and hard, adds/updates/deletes/new fields/optimize/reload) the
 * searcher's per-segment and merged FieldInfos and the SolrDocumentFetcher field sets must be
 * identical to an independent stock computation, and documents/sort/facets must be correct. Runs in
 * all three modes: with -Dsolr.fieldInfosReuse=off it checks stock against stock (baseline). The
 * schema (v1.6) makes text/string fields uninvertible, so the A1 cache is exercised with real
 * uninverting wrappers.
 */
public class TestFieldInfosReuse extends SolrTestCaseJ4 {

  @BeforeClass
  public static void beforeClass() throws Exception {
    initCore("solrconfig.xml", "schema15.xml");
  }

  static final String[] SUFFIX = {"_t", "_s", "_i", "_l"};

  /** id -> (field -> value) model of what is in the index. */
  private final Map<String, Map<String, String>> model = new HashMap<>();

  @Test
  public void testReuseMatchesStockAcrossOperations() throws Exception {
    clearIndex();
    assertU(commit());
    model.clear();
    Random r = random();
    int nextId = 0;
    int nextNewField = 0;

    // build several segments
    for (int c = 0; c < 8; c++) {
      for (int i = 0; i < 20; i++) {
        addModelDoc("d" + nextId++, randomFields(r, 6, 300));
      }
      assertU(commit());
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
            assertU(delI(id));
            model.remove(id);
          }
        }
        case 5 -> { // delete by query on a field value
          String id = randomExistingId(r);
          if (id != null) {
            assertU(delQ("id:" + id));
            model.remove(id);
          }
        }
        default -> addModelDoc("d" + nextId++, randomFields(r, 4, 300));
      }
      assertU(commit("softCommit", "true"));
      checkSearcher("step " + step + " op " + op);
    }

    // FORM3 case: a doc with field names that no other doc has, updated repeatedly
    for (int i = 0; i < 15; i++) {
      Map<String, String> f = randomFields(r, 3, 300);
      f.put("form3only_t", "v" + i);
      f.put("form3only_s", "v" + i);
      addModelDoc("FORM3", f);
      assertU(commit("softCommit", "true"));
      checkSearcher("FORM3 update " + i);
    }

    // delete every doc that has a given field -> the field disappears
    addModelDoc("lonely", Map.of("lonelyfield_t", "x"));
    assertU(commit("softCommit", "true"));
    checkSearcher("lonely added");
    assertU(delI("lonely"));
    model.remove("lonely");
    assertU(commit("expungeDeletes", "true"));
    checkSearcher("lonely deleted");

    assertU(optimize());
    checkSearcher("optimize");
    addModelDoc("d" + nextId++, randomFields(r, 4, 300));
    assertU(commit("softCommit", "true"));
    checkSearcher("after optimize + add");

    FieldInfosReuse.Tracker trackerBeforeReload = h.getCore().getFieldInfosReuseTracker();
    h.reload();
    assertNotSame(
        "A core reload must create a fresh metadata tracker",
        trackerBeforeReload,
        h.getCore().getFieldInfosReuseTracker());
    checkSearcher("after core reload");
    addModelDoc("d" + nextId++, randomFields(r, 4, 300));
    assertU(commit("softCommit", "true"));
    checkSearcher("after reload + add");

    // real-time get of an uncommitted update (realtime searcher path)
    addModelDoc("rtg1", Map.of("rtgfield_s", "abc"));
    assertJQ(req("qt", "/get", "id", "rtg1", "fl", "id,rtgfield_s"), "/doc/rtgfield_s==['abc']");
    assertU(commit());
    checkSearcher("after rtg + commit");

    FieldInfosReuse.Mode mode = FieldInfosReuse.modeFor(h.getCore());
    long[] stats = h.getCore().getFieldInfosReuseTracker().stats();
    if (mode != FieldInfosReuse.Mode.OFF) {
      assertEquals("verifyMismatches", 0, stats[6]);
      assertEquals("errors", 0, stats[7]);
      assertTrue("merged FieldInfos must be reused at least once: " + stats[1], stats[1] > 0);
    }
  }

  @Test
  public void testVerifyDoesNotSwallowFatalErrors() throws Exception {
    SolrCore core = h.getCore();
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

  private void addModelDoc(String id, Map<String, String> fields) {
    SolrInputDocument d = new SolrInputDocument();
    d.addField("id", id);
    fields.forEach(d::addField);
    assertU(adoc(d));
    model.put(id, new HashMap<>(fields));
  }

  /** Compares the live searcher with an independent stock computation and with the model. */
  private void checkSearcher(String when) throws Exception {
    SolrCore core = h.getCore();
    RefCounted<SolrIndexSearcher> ref = core.getSearcher();
    try {
      SolrIndexSearcher s = ref.get();
      DirectoryReader raw = s.getRawReader();
      // A1: per segment
      List<org.apache.lucene.index.LeafReaderContext> live = s.getIndexReader().leaves();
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
          when, stockFetcher.getDvsCanSubstituteStored(), liveFetcher.getDvsCanSubstituteStored());
      assertEquals(when, stockFetcher.getNonStoredDVs(true), liveFetcher.getNonStoredDVs(true));
      assertEquals(when, stockFetcher.getNonStoredDVs(false), liveFetcher.getNonStoredDVs(false));
      assertEquals(
          when,
          stockFetcher.getNonStoredDVsWithoutCopyTargets(),
          liveFetcher.getNonStoredDVsWithoutCopyTargets());
      // index content vs model (committed state only)
      assertEquals(when, model.size(), s.getIndexReader().numDocs());
    } finally {
      ref.decref();
    }
    // all stored fields of a few docs come back via fl=* (uses the fetcher's allStored set)
    int checked = 0;
    for (Map.Entry<String, Map<String, String>> e : model.entrySet()) {
      if (checked++ >= 5) break;
      List<String> tests = new ArrayList<>();
      for (Map.Entry<String, String> f : e.getValue().entrySet()) {
        String n = f.getKey();
        String v = f.getValue();
        if (n.endsWith("_t") || n.endsWith("_s")) {
          tests.add("//doc/*[@name='" + n + "'][.='" + v + "' or str='" + v + "']");
        } else {
          tests.add("//doc/*[@name='" + n + "'][.='" + v + "']");
        }
      }
      tests.add("//result[@numFound='1']");
      assertQ(when, req("q", "id:" + e.getKey(), "fl", "*"), tests.toArray(new String[0]));
    }
    // sort + facet on uninverted fields still work and agree with the model
    Set<String> withF1 = new HashSet<>();
    for (Map.Entry<String, Map<String, String>> e : model.entrySet()) {
      if (e.getValue().containsKey("f1_s")) withF1.add(e.getKey());
    }
    assertQ(
        when,
        req("q", "*:*", "rows", "0", "facet", "true", "facet.field", "f1_s", "facet.mincount", "1"),
        "//result[@numFound='" + model.size() + "']");
    assertQ(
        when,
        req("q", "f1_s:[* TO *]", "rows", "0"),
        "//result[@numFound='" + withF1.size() + "']");
    assertQ(when, req("q", "*:*", "sort", "f1_i asc, id asc", "rows", "1"), "//result");
  }
}
