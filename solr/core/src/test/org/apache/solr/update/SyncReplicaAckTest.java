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
package org.apache.solr.update;

import static org.apache.solr.common.params.CommonParams.VERSION_FIELD;
import static org.hamcrest.CoreMatchers.containsString;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.apache.lucene.util.BytesRef;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.params.UpdateParams;
import org.apache.solr.core.SolrCore;
import org.apache.solr.update.processor.AtomicUpdateDocumentMerger;
import org.junit.BeforeClass;
import org.junit.Test;

/** Distinguishes the two possible paths for a versioned counter increment on both NRT copies. */
public class SyncReplicaAckTest extends SolrCloudTestCase {
  private static final String STORED = "stored_counter";
  private static final String DOC_VALUES = "doc_values_counter";
  private static final String ID = "target";

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2)
        .addConfig(STORED, config(false))
        .addConfig(DOC_VALUES, config(true))
        .configure();
  }

  private static Path config(boolean inPlace) throws Exception {
    Path dir = createTempDir();
    Files.copy(
        configset("cloud-minimal-inplace-updates").resolve("solrconfig.xml"),
        dir.resolve("solrconfig.xml"));
    String schema =
        """
        <schema name="counter" version="1.7">
          <fieldType name="string" class="solr.StrField"/>
          <fieldType name="long" class="solr.LongPointField"/>
          <field name="id" type="string" stored="true" indexed="true"/>
          <uniqueKey>id</uniqueKey>
          <field name="_version_" type="long" stored="false" indexed="false" docValues="true"/>
          <field name="counter" type="long" stored="FULL" indexed="FULL" docValues="PARTIAL"/>
          <field name="marker" type="string" stored="true" indexed="true"/>
        </schema>
        """;
    Files.writeString(
        dir.resolve("schema.xml"),
        schema
            .replace("FULL", Boolean.toString(!inPlace))
            .replace("PARTIAL", Boolean.toString(inPlace)));
    return dir;
  }

  @Test
  public void testStoredCounterReconstructsDocument() throws Exception {
    checkIncrement(STORED, false);
  }

  @Test
  public void testDocValuesCounterUpdatesInPlace() throws Exception {
    checkIncrement(DOC_VALUES, true);
  }

  private void checkIncrement(String collection, boolean inPlace) throws Exception {
    var cloud = cluster.getSolrClient();
    CollectionAdminRequest.createCollection(collection, collection, 1, 2, 0, 0).process(cloud);
    cluster.waitForActiveCollection(collection, 1, 2);
    var shard = getCollectionState(collection).getSlice("shard1");
    var copies = List.copyOf(shard.getReplicas());
    assertEquals(2, copies.size());
    for (Replica replica : copies) {
      assertEquals(Replica.Type.NRT, replica.getType());
      try (SolrCore core = openCore(replica)) {
        var schema = core.getLatestSchema();
        var counter = schema.getField("counter");
        assertEquals(!inPlace, counter.stored());
        assertEquals(!inPlace, counter.indexed());
        assertEquals(inPlace, counter.hasDocValues());
        assertFalse(counter.multiValued());
        assertTrue(schema.getCopyFieldsList("counter").isEmpty());
        assertTrue(
            AtomicUpdateDocumentMerger.isSupportedFieldForInPlaceUpdate(
                schema.getField(VERSION_FIELD)));
      }
    }

    cloud.add(collection, sdoc("id", ID, "marker", "keep", "counter", 41L));
    cloud.commit(collection);
    long before = assertCopies(copies, 41L);
    Replica leader = shard.getLeader();
    try (var client = cluster.getReplicaJetty(leader).newSolrClient(leader.getCoreName())) {
      // Observe the normal path before testing the explicit requirement.
      var update = increment(before).process(client);
      assertEquals(0, update.getStatus());
      int normalRf = ((Number) update.getResponseHeader().get(UpdateRequest.REPFACT)).intValue();
      long after = assertOperation(copies, before, inPlace);
      cloud.commit(collection);
      assertEquals(after, assertCopies(copies, 42L));

      var required = increment(after);
      required.setParam(UpdateParams.REQUIRE_PARTIAL_DOC_UPDATES_INPLACE, "true");
      if (inPlace) {
        var requiredResponse = required.process(client);
        assertEquals(0, requiredResponse.getStatus());
        int requiredRf =
            ((Number) requiredResponse.getResponseHeader().get(UpdateRequest.REPFACT)).intValue();
        long next = assertOperation(copies, after, true);
        cloud.commit(collection);
        assertEquals(next, assertCopies(copies, 43L));

        Replica follower =
            copies.stream().filter(replica -> !replica.equals(leader)).findFirst().orElseThrow();
        int forwardedRf;
        try (var followerClient =
            cluster.getReplicaJetty(follower).newSolrClient(follower.getCoreName())) {
          var forwarded = increment(next);
          forwarded.setParam(UpdateParams.REQUIRE_PARTIAL_DOC_UPDATES_INPLACE, "true");
          var response = forwarded.process(followerClient);
          assertEquals(0, response.getStatus());
          forwardedRf =
              ((Number) response.getResponseHeader().get(UpdateRequest.REPFACT)).intValue();
        }
        long forwardedVersion = assertOperation(copies, next, true);
        cloud.commit(collection);
        assertEquals(forwardedVersion, assertCopies(copies, 44L));
        // Keep data, version and in-place witnesses ahead of the expected baseline RF failure.
        assertEquals("normal in-place RF", 2, normalRf);
        assertEquals("required in-place RF", 2, requiredRf);
        assertEquals("forwarded in-place RF", 2, forwardedRf);
      } else {
        var failure = expectThrows(SolrException.class, () -> required.process(client));
        assertEquals(400, failure.code());
        assertThat(failure.getMessage(), containsString("Unable to update doc in-place"));
        cloud.commit(collection);
        assertEquals(after, assertCopies(copies, 42L));
        assertEquals("normal streaming RF", 2, normalRf);
      }
    }
  }

  private UpdateRequest increment(long version) {
    return new UpdateRequest()
        .add(sdoc("id", ID, VERSION_FIELD, version, "counter", Map.of("inc", 1L)));
  }

  private SolrCore openCore(Replica replica) {
    return cluster.getReplicaJetty(replica).getCoreContainer().getCore(replica.getCoreName());
  }

  // Inspect each transaction log before the commit can clear its lookup map.
  // DirectUpdateHandler2 and TransactionLog use the same AddUpdateCommand.isInPlaceUpdate flag.
  private long assertOperation(List<Replica> copies, long before, boolean inPlace) {
    long version = 0;
    for (Replica replica : copies) {
      try (SolrCore core = openCore(replica)) {
        var log = core.getUpdateHandler().getUpdateLog();
        var entry = (List<?>) log.lookup(new BytesRef(ID));
        assertNotNull(replica.getCoreName(), entry);
        int operation = (int) entry.get(UpdateLog.FLAGS_IDX) & UpdateLog.OPERATION_MASK;
        assertEquals(
            replica.getCoreName(), inPlace ? UpdateLog.UPDATE_INPLACE : UpdateLog.ADD, operation);
        var logged = (SolrInputDocument) entry.getLast();
        assertEquals(ID, logged.getFieldValue("id"));
        if (inPlace) {
          assertFalse(logged.containsKey("marker"));
          assertEquals(before, (long) entry.get(UpdateLog.PREV_VERSION_IDX));
        } else {
          assertEquals("keep", logged.getFieldValue("marker"));
        }
        long observed = (long) entry.get(UpdateLog.VERSION_IDX);
        assertTrue(observed > before);
        if (version != 0) assertEquals(version, observed);
        version = observed;
      }
    }
    return version;
  }

  private long assertCopies(List<Replica> copies, long expectedCounter) throws Exception {
    long version = 0;
    for (Replica replica : copies) {
      try (var client = cluster.getReplicaJetty(replica).newSolrClient(replica.getCoreName())) {
        var docs =
            client
                .query(params("q", "*:*", "distrib", "false", "fl", "id,marker,counter,_version_"))
                .getResults();
        assertEquals(1, docs.getNumFound());
        var doc = docs.get(0);
        assertEquals(ID, doc.get("id"));
        assertEquals("keep", doc.get("marker"));
        assertEquals(expectedCounter, (long) doc.get("counter"));
        long observed = (long) doc.get(VERSION_FIELD);
        assertTrue(observed > 0);
        if (version != 0) assertEquals(version, observed);
        version = observed;
      }
    }
    return version;
  }
}
