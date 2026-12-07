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
import org.apache.lucene.index.LeafReaderContext;
import org.apache.solr.SolrTestCase;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.request.SolrQuery;
import org.apache.solr.common.SolrDocumentList;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.core.SolrCore;
import org.apache.solr.index.NoMergePolicyFactory;
import org.apache.solr.uninverting.UninvertingReader;
import org.apache.solr.util.EmbeddedSolrServerTestRule;
import org.apache.solr.util.RefCounted;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;

/**
 * Tests {@link FieldInfosReuse} with a schema version 1.7 (Solr 10 default: uninvertible=false,
 * docValues=true) and in-place (docValues-only) atomic updates, which give segments new FieldInfos
 * objects with a new docValues generation. Run with -Dsolr.fieldInfosReuse=verify or on to exercise
 * reuse.
 */
public class TestFieldInfosReuseInPlace extends SolrTestCase {

  private static final String MERGE_POLICY_PROPERTY =
      SolrTestCaseJ4.SYSTEM_PROPERTY_SOLR_TESTS_MERGEPOLICYFACTORY;

  @ClassRule
  public static final EmbeddedSolrServerTestRule solrTestRule = new EmbeddedSolrServerTestRule();

  private static String previousMergePolicyFactory;

  @BeforeClass
  public static void beforeClass() throws Exception {
    previousMergePolicyFactory = System.getProperty(MERGE_POLICY_PROPERTY);
    System.setProperty(MERGE_POLICY_PROPERTY, NoMergePolicyFactory.class.getName());
    solrTestRule.startSolr(SolrTestCaseJ4.TEST_HOME());
    SolrTestCaseJ4.newRandomConfig();
    solrTestRule
        .newCollection(SolrTestCaseJ4.DEFAULT_TEST_COLLECTION_NAME)
        .withConfigSet(SolrTestCaseJ4.TEST_COLL1_CONF())
        .withConfigFile("solrconfig-tlog.xml")
        .withSchemaFile("schema-inplace-updates.xml")
        .create();
  }

  @AfterClass
  public static void afterClass() {
    if (previousMergePolicyFactory == null) {
      System.clearProperty(MERGE_POLICY_PROPERTY);
    } else {
      System.setProperty(MERGE_POLICY_PROPERTY, previousMergePolicyFactory);
    }
  }

  private static SolrClient client() {
    return solrTestRule.getSolrClient();
  }

  private static SolrCore core() {
    return solrTestRule.getCoreContainer().getCore(SolrTestCaseJ4.DEFAULT_TEST_COLLECTION_NAME);
  }

  private static SolrInputDocument doc(Object... fields) {
    SolrInputDocument doc = new SolrInputDocument();
    for (int i = 0; i < fields.length; i += 2) {
      doc.addField((String) fields[i], fields[i + 1]);
    }
    return doc;
  }

  private static SolrInputDocument atomicDoc(String id, String field, String op, Object value) {
    return doc("id", id, field, Map.of(op, value));
  }

  private static void hardCommit() throws Exception {
    client().commit();
  }

  private static void softCommit() throws Exception {
    client().commit(true, true, true);
  }

  @Test
  public void testInPlaceUpdatesAndDynamicFields() throws Exception {
    client().deleteByQuery("*:*");
    hardCommit();
    Random r = random();
    Map<String, Integer> inplace = new HashMap<>();
    int nextId = 0;
    for (int c = 0; c < 6; c++) {
      for (int i = 0; i < 15; i++) {
        String id = "d" + nextId++;
        client()
            .add(
                doc(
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
      hardCommit();
      check("bulk " + c);
    }
    for (int step = 0; step < 60; step++) {
      String id = "d" + r.nextInt(nextId);
      int op = r.nextInt(3);
      if (op == 0) { // in-place update of a docValues-only field
        client().add(atomicDoc(id, "inplace_updatable_int", "inc", 1));
        inplace.merge(id, 1, Integer::sum);
      } else if (op == 1) { // in-place update of a dynamic docValues-only field
        client().add(atomicDoc(id, "g1_l_dvo", "set", step));
      } else { // regular add with a new dynamic field name
        String nid = "d" + nextId++;
        client().add(doc("id", nid, "inplace_updatable_int", "0", "new" + step + "_s", "x"));
        inplace.put(nid, 0);
      }
      softCommit();
      check("step " + step + " op " + op);
    }
    for (Map.Entry<String, Integer> e : inplace.entrySet()) {
      if (r.nextInt(10) == 0) {
        SolrDocumentList docs =
            client()
                .getById(
                    List.of(e.getKey()), new SolrQuery().setFields("id", "inplace_updatable_int"));
        assertEquals(1, docs.size());
        assertEquals(e.getValue(), docs.get(0).getFieldValue("inplace_updatable_int"));
      }
    }
    try (SolrCore core = core()) {
      FieldInfosReuse.Mode mode = FieldInfosReuse.modeFor(core);
      long[] stats = core.getFieldInfosReuseTracker().stats();
      if (mode != FieldInfosReuse.Mode.OFF) {
        assertEquals("verifyMismatches", 0, stats[6]);
        assertEquals("errors", 0, stats[7]);
        // No reuse assertion here: an in-place update of a docValues-only field that a segment did
        // not have gives that field a different field number in that segment. Lucene's merged
        // result
        // depends on those numbers, so the optimization correctly recomputes in this case
        // ("multiSignature"). Correctness is what this test checks.
      }
    }
  }

  private void check(String when) throws Exception {
    try (SolrCore core = core()) {
      RefCounted<SolrIndexSearcher> ref = core.getSearcher();
      try {
        SolrIndexSearcher s = ref.get();
        DirectoryReader raw = s.getRawReader();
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
      } finally {
        ref.decref();
      }
    }
  }
}
