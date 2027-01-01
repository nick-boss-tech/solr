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

import java.util.List;
import java.util.Map;
import org.apache.solr.SolrTestCase;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.request.SolrQuery;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.util.EmbeddedSolrServerTestRule;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;

/** A vector of length one must still reach the indexer as a vector. */
public class AtomicVectorOperandTest extends SolrTestCase {
  private static final String ONE = "vector_single_value_float_1d";
  private static final String FOUR = "vector_single_value_float_encoding";

  @ClassRule
  public static final EmbeddedSolrServerTestRule server = new EmbeddedSolrServerTestRule();

  @BeforeClass
  public static void startCore() throws Exception {
    SolrTestCaseJ4.newRandomConfig();
    server.startSolr();
    server
        .newCollection()
        .withConfigSet(SolrTestCaseJ4.TEST_COLL1_CONF())
        .withConfigFile("solrconfig-tlog.xml")
        .withSchemaFile("schema-densevector-raw.xml")
        .create();
  }

  @Test
  public void testSingleDimensionSet() throws Exception {
    checkSet("1", ONE, List.of(1.25f), true);
  }

  @Test
  public void testSingleDimensionWithoutProcessorControl() throws Exception {
    checkSet("2", ONE, List.of(1.25f), false);
  }

  @Test
  public void testFourDimensionsControl() throws Exception {
    checkSet("3", FOUR, List.of(1.25f, 2.5f, 3.75f, 4.0f), true);
  }

  private void checkSet(String id, String field, List<Float> vector, boolean removeBlanks)
      throws Exception {
    SolrClient client = server.getSolrClient();
    client.add(new SolrInputDocument("id", id, "a_string_field", "keep"));
    client.commit();

    var change = new SolrInputDocument("id", id);
    change.setField(field, Map.of("set", vector));
    UpdateRequest request = new UpdateRequest().add(change);
    if (removeBlanks) {
      request.setParam("update.chain", "atomic-remove-blank");
    }
    request.process(client);
    client.commit();

    var query = new SolrQuery("id:" + id).setFields("a_string_field", field);
    SolrDocument result = client.query(query).getResults().getFirst();
    assertEquals("keep", result.getFieldValue("a_string_field"));
    assertEquals(vector, result.getFieldValue(field));
  }
}
