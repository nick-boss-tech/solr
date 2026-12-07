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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.FieldInfos;
import org.apache.lucene.index.LeafReader;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.core.SolrCore;
import org.apache.solr.index.NoMergePolicyFactory;
import org.apache.solr.uninverting.UninvertingReader;
import org.apache.solr.util.RefCounted;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * PATCH (FieldInfosReuse): {@link FieldInfosReuse} with a schema version 1.7 (Solr 10 default:
 * uninvertible=false, docValues=true) and in-place (docValues-only) atomic updates, which give
 * segments new FieldInfos objects with a new docValues generation.
 */
public class TestFieldInfosReuseInPlace extends SolrTestCaseJ4 {

  @BeforeClass
  public static void beforeClass() throws Exception {
    systemSetPropertySolrTestsMergePolicyFactory(NoMergePolicyFactory.class.getName());
    initCore("solrconfig-tlog.xml", "schema-inplace-updates.xml");
  }

  @Test
  public void testInPlaceUpdatesAndDynamicFields() throws Exception {
    clearIndex();
    assertU(commit());
    Random r = random();
    Map<String, Integer> inplace = new HashMap<>();
    int nextId = 0;
    for (int c = 0; c < 6; c++) {
      for (int i = 0; i < 15; i++) {
        String id = "d" + nextId++;
        assertU(
            adoc(
                "id",
                id,
                "inplace_updatable_int",
                "0",
                "f" + r.nextInt(200) + "_s",
                "a",
                "f" + r.nextInt(200) + "_i",
                "" + r.nextInt(100),
                "g" + r.nextInt(200) + "_l_dvo",
                "5"));
        inplace.put(id, 0);
      }
      assertU(commit());
      check("bulk " + c);
    }
    for (int step = 0; step < 60; step++) {
      String id = "d" + r.nextInt(nextId);
      int op = r.nextInt(3);
      if (op == 0) { // in-place update of a docValues-only field
        assertU(adoc(sdoc("id", id, "inplace_updatable_int", map("inc", 1))));
        inplace.merge(id, 1, Integer::sum);
      } else if (op == 1) { // in-place update of a dynamic docValues-only field
        assertU(adoc(sdoc("id", id, "g1_l_dvo", map("set", step))));
      } else { // regular add with a new dynamic field name
        String nid = "d" + nextId++;
        assertU(adoc("id", nid, "inplace_updatable_int", "0", "new" + step + "_s", "x"));
        inplace.put(nid, 0);
      }
      assertU(commit("softCommit", "true"));
      check("step " + step + " op " + op);
    }
    for (Map.Entry<String, Integer> e : inplace.entrySet()) {
      if (r.nextInt(10) == 0) {
        assertJQ(
            req("q", "id:" + e.getKey(), "fl", "id,inplace_updatable_int"),
            "/response/docs/[0]/inplace_updatable_int==" + e.getValue());
      }
    }
    FieldInfosReuse.Mode mode = FieldInfosReuse.modeFor(h.getCore());
    long[] stats = h.getCore().getFieldInfosReuseTracker().stats();
    if (mode != FieldInfosReuse.Mode.OFF) {
      assertEquals("verifyMismatches", 0, stats[6]);
      assertEquals("errors", 0, stats[7]);
      // No reuse assertion here: an in-place update of a docValues-only field that a segment did
      // not have gives that field a different field number in that segment. Lucene's merged result
      // depends on those numbers, so the patch (correctly) recomputes with the stock code while
      // such segments exist ("multiSignature"). Correctness is what this test checks.
    }
  }

  private void check(String when) throws Exception {
    SolrCore core = h.getCore();
    RefCounted<SolrIndexSearcher> ref = core.getSearcher();
    try {
      SolrIndexSearcher s = ref.get();
      DirectoryReader raw = s.getRawReader();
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
      FieldInfos stockMerged =
          FieldInfos.getMergedFieldInfos(
              UninvertingReader.wrap(raw, s.getSchema().getUninversionMapper()));
      assertTrue(
          when + " merged: " + FieldInfosReuse.firstDifference(stockMerged, s.getFieldInfos()),
          FieldInfosReuse.sameFieldInfos(stockMerged, s.getFieldInfos()));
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
    } finally {
      ref.decref();
    }
  }
}
