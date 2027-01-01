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

package org.apache.solr.update.processor;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.solr.SolrTestCase;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.request.GenericSolrRequest;
import org.apache.solr.client.solrj.request.SolrQuery;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.util.EmbeddedSolrServerTestRule;
import org.apache.solr.util.RandomNoReverseMergePolicyFactory;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.rules.TestRule;

/** Exercises field processors before distributed merging and checks the resulting documents. */
public class AtomicOperandRegressionTest extends SolrTestCase {
  private static final String BLANKS = "atomic-remove-blank";
  private static final String IGNORE = "atomic-ignore-drop";

  @ClassRule
  public static final TestRule noReverseMerge = RandomNoReverseMergePolicyFactory.createRule();

  @ClassRule
  public static final EmbeddedSolrServerTestRule server = new EmbeddedSolrServerTestRule();

  private SolrClient client;

  @BeforeClass
  public static void startCore() throws Exception {
    SolrTestCaseJ4.newRandomConfig();
    server.startSolr();
    server
        .newCollection()
        .withConfigSet(SolrTestCaseJ4.TEST_COLL1_CONF())
        .withConfigFile("solrconfig-tlog.xml")
        .withSchemaFile("schema-nest.xml")
        .create();
  }

  @Before
  public void resetIndex() throws Exception {
    client = server.getSolrClient();
    server.clearIndex();
  }

  private void update(String json, String chain) throws Exception {
    var params = new ModifiableSolrParams();
    if (chain != null) {
      params.set("update.chain", chain);
    }
    new GenericSolrRequest(SolrRequest.METHOD.POST, "/update", params)
        .setRequiresCollection(true)
        .withContent(json.getBytes(StandardCharsets.UTF_8), "application/json")
        .process(client);
  }

  private SolrDocument stored(String id) throws Exception {
    var docs = client.query(new SolrQuery("id:" + id)).getResults();
    assertEquals("expected one document for id " + id, 1, docs.getNumFound());
    return docs.getFirst();
  }

  private void indexFamily() throws Exception {
    update(
        """
        [{"id":"1","keep_s":"parent","child1":[
          {"id":"2","keep_s":"a"},{"id":"3","keep_s":"b"}]}]
        """,
        null);
    client.commit();
    assertEquals(List.of("2:a", "3:b"), children());
  }

  private List<String> children() throws Exception {
    var params = new ModifiableSolrParams().set("fl", "id,keep_s,child1,[child]");
    SolrDocument parent = client.getById("1", params);
    assertNotNull(parent);
    assertEquals("parent", parent.getFieldValue("keep_s"));
    assertNotNull(parent.getFieldValues("child1"));
    return parent.getFieldValues("child1").stream()
        .map(SolrDocument.class::cast)
        .map(child -> child.getFieldValue("id") + ":" + child.getFieldValue("keep_s"))
        .sorted()
        .toList();
  }

  private void assertFamily(List<String> expected) throws Exception {
    List<String> beforeCommit = children();
    client.commit();
    assertEquals(
        "children before and after commit",
        List.of(expected, expected),
        List.of(beforeCommit, children()));
  }

  @Test
  public void testBlankChildIdDoesNotRemoveAnotherChild() throws Exception {
    indexFamily();
    update(
        """
        [{"id":"1","child1":{"remove":{"id":""}}}]
        """,
        BLANKS);
    assertFamily(List.of("2:a", "3:b"));
  }

  @Test
  public void testRemoveChildByIdControl() throws Exception {
    indexFamily();
    update(
        """
        [{"id":"1","child1":{"remove":{"id":"3"}}}]
        """,
        BLANKS);
    assertFamily(List.of("2:a"));
  }

  @Test
  public void testIgnoringLastOperationPreservesOtherChildFields() throws Exception {
    indexFamily();
    update(
        """
        [{"id":"1","child1":{"add":{"id":"2","drop_s":{"set":"new"}}}}]
        """,
        IGNORE);
    // The processor may ignore drop_s. The patch must never replace the entire child.
    assertFamily(List.of("2:a", "3:b"));
  }

  @Test
  public void testUnfilteredChildPatchControl() throws Exception {
    indexFamily();
    update(
        """
        [{"id":"1","child1":{"add":{"id":"2","other_s":{"set":"new"}}}}]
        """,
        IGNORE);
    assertFamily(List.of("2:a", "3:b"));
    assertEquals("new", stored("2").getFieldValue("other_s"));
  }

  @Test
  public void testDeliberateChildReplacementControl() throws Exception {
    indexFamily();
    update(
        """
        [{"id":"1","child1":{"add":{"id":"2","other_s":"replacement"}}}]
        """,
        IGNORE);
    assertFamily(List.of("2:null", "3:b"));
    assertEquals("replacement", stored("2").getFieldValue("other_s"));
  }

  @Test
  public void testSelectedProcessorsControl() throws Exception {
    update(
        """
        [{"id":"1","keep_s":"kept","drop_s":"ignored"}]
        """,
        IGNORE);
    update(
        """
        [{"id":"2","keep_s":"kept","drop_s":""}]
        """,
        BLANKS);
    client.commit();
    for (String id : List.of("1", "2")) {
      SolrDocument doc = stored(id);
      assertEquals("kept", doc.getFieldValue("keep_s"));
      assertFalse(doc.containsKey("drop_s"));
    }
  }

  private void indexTags() throws Exception {
    update(
        """
        [{"id":"1","keep_s":"parent","tags_ss":["old","keep"]}]
        """,
        null);
    client.commit();
  }

  @Test
  public void testRemoveWithNullEntry() throws Exception {
    indexTags();
    update(
        """
        [{"id":"1","tags_ss":{"remove":["old",null]}}]
        """,
        BLANKS);
    assertRemainingTag();
  }

  @Test
  public void testRemoveListControl() throws Exception {
    indexTags();
    update(
        """
        [{"id":"1","tags_ss":{"remove":["old","absent"]}}]
        """,
        BLANKS);
    assertRemainingTag();
  }

  private void assertRemainingTag() throws Exception {
    client.commit();
    SolrDocument doc = stored("1");
    assertEquals("parent", doc.getFieldValue("keep_s"));
    assertEquals(List.of("keep"), List.copyOf(doc.getFieldValues("tags_ss")));
  }

  // Two keys in JSON can mean a child document on this schema. Send an ordered JavaBin map.
  private SolrDocument orderedUpdate(String firstOp, String firstValue, String nextOp)
      throws Exception {
    Map<String, Object> operations = new LinkedHashMap<>();
    operations.put(firstOp, firstValue);
    operations.put(nextOp, "x");
    var doc = new SolrInputDocument("id", "1");
    doc.setField("tags_ss", operations);
    UpdateRequest request = new UpdateRequest().add(doc);
    request.setParam("update.chain", BLANKS);
    request.process(client);
    client.commit();
    SolrDocument result = stored("1");
    assertEquals("parent", result.getFieldValue("keep_s"));
    return result;
  }

  @Test
  public void testBlankAddThenAddDistinct() throws Exception {
    client.add(new SolrInputDocument("id", "1", "keep_s", "parent"));
    client.commit();
    SolrDocument doc = orderedUpdate("add", "", "add-distinct");
    // The base retains the blank. In either case the second operation must take effect.
    assertTrue(doc.getFieldValues("tags_ss").contains("x"));
  }

  @Test
  public void testBlankSetThenRemove() throws Exception {
    indexTags();
    assertCleared(orderedUpdate("set", "", "remove"));
  }

  @Test
  public void testBlankSetThenRemoveRegex() throws Exception {
    indexTags();
    assertCleared(orderedUpdate("set", "", "removeregex"));
  }

  private static void assertCleared(SolrDocument doc) {
    // Allow the base's retained empty string, but no old values.
    var tags = doc.getFieldValues("tags_ss");
    assertTrue("unexpected tags: " + tags, tags == null || List.copyOf(tags).equals(List.of("")));
  }

  @Test
  public void testOrderedOperationsControl() throws Exception {
    client.add(new SolrInputDocument("id", "1", "keep_s", "parent"));
    client.commit();
    SolrDocument added = orderedUpdate("add", "a", "add-distinct");
    assertEquals(List.of("a", "x"), List.copyOf(added.getFieldValues("tags_ss")));
    SolrDocument removed = orderedUpdate("set", "y", "remove");
    assertEquals(List.of("y"), List.copyOf(removed.getFieldValues("tags_ss")));
  }
}
