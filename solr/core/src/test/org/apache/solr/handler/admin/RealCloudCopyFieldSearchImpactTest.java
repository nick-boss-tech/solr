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
package org.apache.solr.handler.admin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.apache.commons.io.file.PathUtils;
import org.apache.lucene.index.FilterLeafReader;
import org.apache.lucene.index.IndexOptions;
import org.apache.lucene.index.LeafReader;
import org.apache.lucene.index.PostingsEnum;
import org.apache.lucene.index.SegmentReader;
import org.apache.lucene.tests.util.LuceneTestCase;
import org.apache.lucene.util.BytesRef;
import org.apache.solr.client.api.model.GetClusterCommandStatusResponse.CommandStatus.RequestState;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.cloud.MiniSolrCloudCluster;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.handler.component.TrackingShardHandlerFactory;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.response.SolrQueryResponse;
import org.apache.solr.schema.StrField;
import org.apache.solr.update.AddUpdateCommand;
import org.apache.solr.update.processor.LogUpdateProcessorFactory;
import org.apache.solr.update.processor.UpdateRequestProcessor;
import org.apache.solr.update.processor.UpdateRequestProcessorFactory;
import org.junit.BeforeClass;
import org.junit.Test;

/** Compare indexed search output after rewriting a separate stopped Solr 9 fixture. */
@LuceneTestCase.SuppressCodecs({"SimpleText"})
@SolrCloudTestCase.NoPrs
public class RealCloudCopyFieldSearchImpactTest extends SolrCloudTestCase {
  private static final List<String> SORTED = List.of("a", "z");
  private static final Map<String, List<String>> INPUT =
      Map.of(
          "both", List.of("z", "a", "z"),
          "order", List.of("z", "a"),
          "repeat", List.of("a", "a", "z"),
          "sorted", SORTED);
  private static Path backup;

  @BeforeClass
  public static void setupCluster() throws Exception {
    String source = System.getenv("SOLR_SEARCH_IMPACT_BACKUP");
    assumeTrue("Requires staged Solr 9 search-impact backup", source != null && !source.isBlank());
    Path input = Path.of(source);
    assertTrue(input.isAbsolute() && Files.isDirectory(input.resolve("fixture_backup")));
    backup = createTempDir("copy-backup").toAbsolutePath();
    PathUtils.copyDirectory(input, backup);
    configureCluster(2)
        .withJettyConfig(b -> b.withFilter(UpgradeReplyProbe.Ingress.class, "/*"))
        .withSolrXml(
            MiniSolrCloudCluster.DEFAULT_CLOUD_SOLR_XML
                .replace("HttpShardHandlerFactory", TrackingShardHandlerFactory.class.getName())
                .replace(
                    "${solr.security.allow.paths:}",
                    backup.toString().replace("&", "&amp;").replace("<", "&lt;")))
        .configure();
  }

  private record Row(long version, List<String> copy, int frequency, int twinFrequency) {}

  private record ReAdd(
      String id, long version, List<Object> dv, List<Object> twin, boolean hasTarget) {}

  // Wrap the implicit logging factory on this disposable leader. Observe the actual reconstructed
  // document before distribution, without invoking the chain twice or modifying the input.
  private static final class Capture extends LogUpdateProcessorFactory {
    final ConcurrentLinkedQueue<ReAdd> attempts = new ConcurrentLinkedQueue<>();
    private final UpdateRequestProcessorFactory original;

    Capture(UpdateRequestProcessorFactory original) {
      this.original = original;
    }

    @Override
    public UpdateRequestProcessor getInstance(
        SolrQueryRequest req, SolrQueryResponse rsp, UpdateRequestProcessor next) {
      return new UpdateRequestProcessor(original.getInstance(req, rsp, next)) {
        @Override
        public void processAdd(AddUpdateCommand cmd) throws IOException {
          var input = cmd.getSolrInputDocument();
          attempts.add(
              new ReAdd(
                  (String) input.getFieldValue("id"),
                  cmd.getVersion(),
                  List.copyOf(input.getFieldValues("dv")),
                  List.copyOf(input.getFieldValues("twin")),
                  input.containsKey("dv_copy")
                      || input.containsKey("twin_copy")
                      || input.containsKey("dv_search")
                      || input.containsKey("twin_search")));
          super.processAdd(cmd);
        }
      };
    }
  }

  @Test
  public void testSearchImpactAfterUpgrade() throws Exception {
    var control = restore("copy_control");
    var candidate = restore("copy_upgrade");
    var reingest = restore("copy_reingest");
    var before = observe(control, 9);
    assertEquals(before, observe(candidate, 9));
    assertEquals(before, observe(reingest, 9));
    for (var entry : before.entrySet()) {
      int expected = entry.getKey().equals("both") ? 2 : 1;
      assertEquals(entry.getKey(), expected, entry.getValue().frequency());
      assertEquals(entry.getKey(), expected, entry.getValue().twinFrequency());
    }
    var fresh = new ArrayList<SolrInputDocument>();
    for (var entry : INPUT.entrySet()) {
      var doc = new SolrInputDocument();
      doc.addField("id", entry.getKey());
      doc.addField("dv", entry.getValue());
      doc.addField("twin", entry.getValue());
      fresh.add(doc);
    }
    cluster.getSolrClient().add("copy_reingest", fresh);
    cluster.getSolrClient().commit("copy_reingest");
    var rebuilt = observe(reingest, 10);
    for (var entry : rebuilt.entrySet()) {
      var id = entry.getKey();
      assertNotEquals(id, before.get(id).version(), entry.getValue().version());
      assertEquals(id, INPUT.get(id), entry.getValue().copy());
      assertEquals(id, before.get(id).frequency(), entry.getValue().frequency());
      assertEquals(id, before.get(id).twinFrequency(), entry.getValue().twinFrequency());
    }
    var leader = candidate.getFirst();
    try (var core =
        cluster.getReplicaJetty(leader).getCoreContainer().getCore(leader.getCoreName())) {
      var chain = core.getUpdateProcessingChain(null).getProcessors();
      var original = chain.getFirst();
      assertEquals(LogUpdateProcessorFactory.class, original.getClass());
      var capture = new Capture(original);
      chain.set(0, capture);
      try {
        upgrade(candidate);
      } finally {
        chain.set(0, original);
      }
      var seen = new TreeMap<String, ReAdd>();
      for (var add : capture.attempts) {
        System.out.println("U6B reconstructed " + add);
        assertNull(add.id(), seen.put(add.id(), add));
        assertEquals(before.get(add.id()).version(), add.version());
        assertEquals(SORTED, add.dv());
        assertEquals(INPUT.get(add.id()), add.twin());
        assertFalse(add.hasTarget());
      }
      assertEquals(INPUT.keySet(), seen.keySet());
    }

    cluster.getSolrClient().commit("copy_upgrade");
    assertEquals(
        leader.getName(),
        getCollectionState("copy_upgrade").getSlice("shard1").getLeader().getName());
    assertEquals(before, observe(control, 9));
    var after = observe(candidate, 10);
    var changed = new ArrayList<String>();
    for (var entry : after.entrySet()) {
      var id = entry.getKey();
      var old = before.get(id);
      var current = entry.getValue();
      assertNotEquals(id, old.version(), current.version());
      assertEquals(id, old.twinFrequency(), current.twinFrequency());
      if (id.equals("sorted")) assertEquals(id, old.frequency(), current.frequency());
      if (old.frequency() != current.frequency()) {
        changed.add(
            id
                + " frequency="
                + old.frequency()
                + " -> "
                + current.frequency()
                + " atLeastTwo="
                + (old.frequency() >= 2)
                + " -> "
                + (current.frequency() >= 2));
      }
    }
    // Report the comparison only once both replicas and every control have been checked.
    assertTrue("U6B search frequency changed after upgrade: " + changed, changed.isEmpty());
  }

  private static List<Replica> restore(String name) throws Exception {
    CollectionAdminRequest.restoreCollection(name, "fixture_backup")
        .setLocation(backup.toUri().toString())
        .setNrtReplicas(2)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(name, 1, 2);
    var slice = getCollectionState(name).getSlice("shard1");
    var leader = slice.getLeader();
    assertNotNull(leader);
    assertEquals(2, slice.getReplicas().size());
    var other =
        slice.getReplicas().stream()
            .filter(replica -> !replica.getName().equals(leader.getName()))
            .findFirst()
            .orElseThrow();
    assertNotEquals(leader.getNodeName(), other.getNodeName());
    assertEquals(Replica.Type.NRT, leader.getType());
    assertEquals(Replica.Type.NRT, other.getType());
    return List.of(leader, other);
  }

  private static void upgrade(List<Replica> replicas) throws Exception {
    var id = UUID.randomUUID().toString();
    var reader = new UpgradeStatusReader(Duration.ofSeconds(210), Duration.ofSeconds(5));
    try (var probe = new UpgradeReplyProbe(cluster, "copy_upgrade", id);
        var observer = probe.newObserver()) {
      probe.submit(UpgradeReplyProbe.Reply.DELIVER);
      var result = reader.await(observer, id, RequestState.COMPLETED);
      probe.assertTraffic(1, result.reads(), 0);
      probe.assertDispatches(replicas.stream().map(Replica::getCoreName).toList());
      var shard = result.onlyShard("shard1");
      assertEquals("COMPLETE", shard.get("phase"));
      assertEquals("COMPLETE", shard.get("cleanup"));
      assertEquals("VALIDATED", shard.get("validation"));
      boolean distributed =
          cluster
              .getJettySolrRunner(0)
              .getCoreContainer()
              .getZkController()
              .getDistributedCommandRunner()
              .isPresent();
      System.out.println("U6B validated distributed=" + distributed + " id=" + id);
    }
  }

  private static Map<String, Row> observe(List<Replica> replicas, int major) throws Exception {
    var first = readReplica(replicas.getFirst(), major);
    assertEquals(first, readReplica(replicas.getLast(), major));
    return first;
  }

  private static Map<String, Row> readReplica(Replica replica, int major) throws Exception {
    var node = cluster.getReplicaJetty(replica);
    String name = replica.getCoreName();
    var rows = new TreeMap<String, Row>();
    try (var core = node.getCoreContainer().getCore(name)) {
      var schema = core.getLatestSchema();
      for (String field : List.of("dv", "twin", "dv_copy", "twin_copy")) {
        var sf = schema.getField(field);
        assertEquals(StrField.class, sf.getType().getClass());
        assertTrue(sf.multiValued());
        assertEquals(!field.equals("dv"), sf.stored());
        assertEquals(!field.endsWith("_copy"), sf.hasDocValues());
        assertEquals(field.endsWith("_copy"), schema.isCopyFieldTarget(sf));
      }
      for (String field : List.of("dv_search", "twin_search")) {
        var sf = schema.getField(field);
        assertTrue(sf.multiValued());
        assertTrue(sf.indexed());
        assertFalse(sf.stored());
        assertFalse(sf.hasDocValues());
        assertTrue(schema.isCopyFieldTarget(sf));
      }
      core.withSearcher(
          searcher -> {
            var reader = searcher.getIndexReader();
            assertEquals(INPUT.size(), reader.numDocs());
            for (var leaf : reader.leaves()) {
              var segment = (SegmentReader) FilterLeafReader.unwrap(leaf.reader());
              if (segment.numDocs() == 0) continue;
              var info = segment.getSegmentInfo().info;
              assertEquals(major, info.getVersion().major);
              assertNotNull(info.getMinVersion());
              assertEquals(major, info.getMinVersion().major);
              var live = leaf.reader().getLiveDocs();
              var versions = leaf.reader().getNumericDocValues("_version_");
              var fields = leaf.reader().storedFields();
              var frequencies = postings(leaf.reader(), "dv_search");
              var twinFrequencies = postings(leaf.reader(), "twin_search");
              for (int i = 0; i < leaf.reader().maxDoc(); i++) {
                if (live != null && !live.get(i)) continue;
                var doc = fields.document(i);
                String id = doc.get("id");
                assertTrue(id, INPUT.containsKey(id));
                assertTrue(versions.advanceExact(i));
                assertTrue(versions.longValue() > 1);
                assertNull(doc.get("dv"));
                assertEquals(id, INPUT.get(id), List.of(doc.getValues("twin")));
                assertEquals(id, INPUT.get(id), List.of(doc.getValues("twin_copy")));
                var row =
                    new Row(
                        versions.longValue(),
                        List.of(doc.getValues("dv_copy")),
                        frequency(frequencies, i),
                        frequency(twinFrequencies, i));
                assertNull(id, rows.put(id, row));
                System.out.println(
                    "U6B stored-and-postings core="
                        + name
                        + " major="
                        + major
                        + " segment="
                        + HexFormat.of().formatHex(info.getId())
                        + " id="
                        + id
                        + " "
                        + row);
                if (major == 9 || id.equals("sorted")) assertEquals(id, INPUT.get(id), row.copy());
              }
            }
            return null;
          });
    }
    assertEquals(INPUT.keySet(), rows.keySet());
    var docs =
        node.getSolrClient()
            .query(
                name,
                params(
                    "q",
                    "*:*",
                    "distrib",
                    "false",
                    "rows",
                    "4",
                    "fl",
                    "id,_version_,dv,twin,dv_copy,twin_copy"))
            .getResults();
    assertEquals(INPUT.size(), docs.getNumFound());
    assertEquals(INPUT.size(), docs.size());
    Map<String, Row> remaining = new TreeMap<>(rows);
    for (var doc : docs) {
      String id = (String) doc.getFieldValue("id");
      Row row = remaining.remove(id);
      assertNotNull(id, row);
      System.out.println("U6B API core=" + name + " " + doc);
      assertEquals(row.version(), ((Number) doc.getFieldValue("_version_")).longValue());
      assertEquals(id, SORTED, List.copyOf(doc.getFieldValues("dv")));
      assertEquals(id, INPUT.get(id), List.copyOf(doc.getFieldValues("twin")));
      assertEquals(id, INPUT.get(id), List.copyOf(doc.getFieldValues("twin_copy")));
      assertEquals(id, row.copy(), List.copyOf(doc.getFieldValues("dv_copy")));
    }
    assertTrue(remaining.isEmpty());
    verifyQueries(node.getSolrClient(), name, rows, "dv_search", false);
    verifyQueries(node.getSolrClient(), name, rows, "twin_search", true);
    return rows;
  }

  private static PostingsEnum postings(LeafReader reader, String field) throws IOException {
    var info = reader.getFieldInfos().fieldInfo(field);
    assertNotNull(field, info);
    assertTrue(field, info.getIndexOptions().compareTo(IndexOptions.DOCS_AND_FREQS) >= 0);
    var terms = reader.terms(field);
    assertNotNull(field, terms);
    var iterator = terms.iterator();
    return iterator.seekExact(new BytesRef("z"))
        ? iterator.postings(null, PostingsEnum.FREQS)
        : null;
  }

  private static int frequency(PostingsEnum postings, int docId) throws IOException {
    if (postings == null) return 0;
    int current = postings.docID();
    if (current < docId) current = postings.advance(docId);
    return current == docId ? postings.freq() : 0;
  }

  private static void verifyQueries(
      SolrClient client, String core, Map<String, Row> rows, String field, boolean twin)
      throws Exception {
    var values =
        client
            .query(
                core,
                params(
                    "q",
                    "*:*",
                    "distrib",
                    "false",
                    "rows",
                    "4",
                    "sort",
                    "id asc",
                    "fl",
                    "id,tf:termfreq(" + field + ",'z')"))
            .getResults();
    assertEquals(INPUT.size(), values.getNumFound());
    assertEquals(INPUT.size(), values.size());
    var ordinary = new TreeSet<String>();
    var atLeastTwo = new TreeSet<String>();
    var unseen = new TreeSet<String>(rows.keySet());
    for (var doc : values) {
      String id = (String) doc.getFieldValue("id");
      assertTrue(id, unseen.remove(id));
      int expected = twin ? rows.get(id).twinFrequency() : rows.get(id).frequency();
      Number value = (Number) doc.getFieldValue("tf");
      assertNotNull(id, value);
      assertEquals(id, (float) expected, value.floatValue(), 0.0f);
      int observed = value.intValue();
      if (observed > 0) ordinary.add(id);
      if (observed >= 2) atLeastTwo.add(id);
      System.out.println(
          "U6B frequency core=" + core + " field=" + field + " id=" + id + " tf=" + observed);
    }
    assertTrue(unseen.isEmpty());
    assertEquals(ordinary, queryIds(client, core, field + ":z", null));
    assertEquals(
        atLeastTwo, queryIds(client, core, "*:*", "{!frange l=2}termfreq(" + field + ",'z')"));
    System.out.println(
        "U6B membership core="
            + core
            + " field="
            + field
            + " ordinary="
            + ordinary
            + " atLeastTwo="
            + atLeastTwo);
  }

  private static Set<String> queryIds(SolrClient client, String core, String query, String filter)
      throws Exception {
    var parameters = params("q", query, "distrib", "false", "rows", "4", "fl", "id");
    if (filter != null) parameters.set("fq", filter);
    var docs = client.query(core, parameters).getResults();
    assertEquals(docs.getNumFound(), docs.size());
    Set<String> ids = new TreeSet<>();
    for (var doc : docs) assertTrue(ids.add((String) doc.getFieldValue("id")));
    return ids;
  }
}
