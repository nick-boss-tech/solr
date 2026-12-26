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
package org.apache.solr.bench;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.apache.lucene.index.DocValues;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.index.MultiDocValues;
import org.apache.solr.bench.SharedWorkload.Bucket;
import org.apache.solr.bench.SharedWorkload.Row;
import org.apache.solr.bench.SharedWorkload.Spec;
import org.apache.solr.bench.SharedWorkload.StddevBucket;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.response.FacetField;
import org.apache.solr.client.solrj.response.QueryResponse;
import org.apache.solr.client.solrj.response.json.BucketJsonFacet;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.core.CoreContainer;
import org.apache.solr.core.SolrCore;
import org.apache.solr.search.SolrIndexSearcher;
import org.apache.solr.util.RefCounted;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Threads;

/** Stock JSON string-facet comparison; setup refuses mismatched paths or results. */
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Threads(1)
public class StringFacetSelectionBenchmark {
  private static final String COLLECTION = "p3facets";
  private static final int DOCUMENTS = 10000;

  @State(Scope.Benchmark)
  public static class FacetState {
    @Param({"smart", "dv", "dvhash"})
    public String method;

    @Param({"100", "1000"})
    public int cardinality;

    @Param({"500", "5000"})
    public int selected;

    @Param({"0", "80"})
    public int skew;

    @Param({"1", "4"})
    public int segments;

    @Param({"count", "stddev", "top10"})
    public String metric;

    private SolrBenchState solr;
    private List<Row> rows;

    @Setup(Level.Trial)
    public void setup(SolrBenchState solr) throws Exception {
      this.solr = solr;
      rows =
          SharedWorkload.generate(
              new Spec(DOCUMENTS, cardinality, selected, skew, 100, segments, 42, "en-US", "UTC"));
      System.out.println(
          "P3 seed=42 input_sha256=" + SharedWorkload.digest(SharedWorkload.recordsTsv(rows)));
      System.out.println(
          "P3 live_selected="
              + rows.stream().filter(r -> r.selected() && !r.deleted()).count()
              + " live_selected_cardinality="
              + rows.stream()
                  .filter(r -> r.selected() && !r.deleted())
                  .map(Row::key)
                  .distinct()
                  .count()
              + " live_field_cardinality="
              + rows.stream().filter(r -> !r.deleted()).map(Row::key).distinct().count());
      solr.startSolr(1);
      solr.cluster.uploadConfigSet(Path.of("src/resources/configs/p3-facets/conf"), "p3-facets");
      CollectionAdminRequest.createCollection(COLLECTION, "p3-facets", 1, 1)
          .process(solr.cluster.getSolrClient());
      solr.cluster.waitForActiveCollection(COLLECTION, 1, 1);
      index();
      inspectIndex();

      // Compare all three methods on identical input before measuring any of them.
      for (String candidate : List.of("smart", "dv", "dvhash")) {
        QueryResponse response = query(candidate, metric, true);
        String debug = String.valueOf(response.getResponse().get("debug"));
        String processor =
            candidate.equals("dvhash")
                ? "FacetFieldProcessorByHashDV"
                : "FacetFieldProcessorByArrayDV";
        if (!debug.contains(processor))
          throw new IllegalStateException(
              "processor not observed: " + candidate + " debug=" + debug);
        verify(response, metric);
        System.out.println(
            "P3 verified method=" + candidate + " processor=" + processor + " debug=" + debug);
      }
      verifyClassic();
      reloadSearcher();
      long start = System.nanoTime();
      QueryResponse first = query(method, metric, false);
      long elapsed = System.nanoTime() - start;
      verify(first, metric);
      System.out.println(
          "P3 first_query_new_searcher_ns="
              + elapsed
              + " method="
              + method
              + " disk_cache=uncontrolled");
    }

    private void index() throws Exception {
      List<SolrInputDocument> batch = new ArrayList<>();
      int segment = 0;
      for (Row row : rows) {
        if (row.requestedSegment() != segment) {
          solr.cluster.getSolrClient().add(COLLECTION, batch);
          solr.cluster.getSolrClient().commit(COLLECTION);
          batch.clear();
          segment = row.requestedSegment();
        }
        SolrInputDocument doc = new SolrInputDocument();
        doc.setField("id", id(row.id()));
        doc.setField("selected_b", row.selected());
        doc.setField("key_s", row.key());
        doc.setField("multi_ss", List.of(row.key(), "shared"));
        doc.setField("value_d", row.observation());
        batch.add(doc);
      }
      if (!batch.isEmpty()) solr.cluster.getSolrClient().add(COLLECTION, batch);
      solr.cluster.getSolrClient().commit(COLLECTION);
      solr.cluster
          .getSolrClient()
          .deleteById(COLLECTION, rows.stream().filter(Row::deleted).map(r -> id(r.id())).toList());
      solr.cluster.getSolrClient().commit(COLLECTION);
    }

    private CoreContainer container() {
      return solr.cluster.getJettySolrRunner(0).getCoreContainer();
    }

    private String coreName() {
      return container().getLoadedCoreNames().stream()
          .filter(n -> n.startsWith(COLLECTION + "_"))
          .findFirst()
          .orElseThrow();
    }

    private void inspectIndex() throws Exception {
      try (SolrCore core = container().getCore(coreName())) {
        RefCounted<SolrIndexSearcher> searcher = core.getSearcher();
        try {
          var reader = searcher.get().getIndexReader();
          int global = MultiDocValues.getSortedValues(reader, "key_s").getValueCount();
          long sum = 0;
          for (LeafReaderContext leaf : reader.leaves()) {
            int ords = DocValues.getSorted(leaf.reader(), "key_s").getValueCount();
            sum += ords;
            System.out.println(
                "P3 segment="
                    + leaf.ord
                    + " maxDoc="
                    + leaf.reader().maxDoc()
                    + " live="
                    + leaf.reader().numDocs()
                    + " deleted="
                    + leaf.reader().numDeletedDocs()
                    + " ordinals="
                    + ords);
          }
          long domain = rows.stream().filter(r -> r.selected() && !r.deleted()).count();
          System.out.println(
              "P3 global_ordinals="
                  + global
                  + " summed_segment_ordinals="
                  + sum
                  + " count_array_per_segment_predicted="
                  + (2L * domain > global + 3));
        } finally {
          searcher.decref();
        }
      }
    }

    private void reloadSearcher() throws Exception {
      String name = coreName();
      try (SolrCore core = container().getCore(name)) {
        RefCounted<SolrIndexSearcher> before = core.getSearcher();
        try {
          container().reload(name);
          solr.cluster.waitForActiveCollection(COLLECTION, 1, 1);
          try (SolrCore reloaded = container().getCore(name)) {
            RefCounted<SolrIndexSearcher> after = reloaded.getSearcher();
            try {
              if (before.get() == after.get())
                throw new IllegalStateException("searcher not replaced");
            } finally {
              after.decref();
            }
          }
        } finally {
          before.decref();
        }
      }
    }

    private QueryResponse query(String candidate, String kind, boolean debug) throws Exception {
      ModifiableSolrParams p = new ModifiableSolrParams();
      p.set("q", "*:*");
      p.set("fq", "selected_b:true");
      p.set("rows", 0);
      String stats =
          kind.equals("stddev")
              ? ",sort:'s desc',facet:{s:'stddev(value_d)'}"
              : ",sort:'index asc'";
      if (kind.equals("top10")) stats = ",sort:'count desc'";
      int limit = kind.equals("top10") ? 10 : -1;
      p.set(
          "json.facet",
          "{b:{type:terms,field:key_s,method:"
              + candidate
              + ",mincount:1,limit:"
              + limit
              + stats
              + "}}");
      if (debug) p.set("debugQuery", true);
      return solr.cluster.getSolrClient().query(COLLECTION, p);
    }

    private List<Bucket> expected(String kind) {
      List<Bucket> result = new ArrayList<>(SharedWorkload.facetReference(rows));
      if (kind.equals("top10")) {
        result.sort(Comparator.comparingLong(Bucket::count).reversed().thenComparing(Bucket::key));
        return result.subList(0, Math.min(10, result.size()));
      }
      if (kind.equals("count")) result.sort(Comparator.comparing(Bucket::key));
      return result;
    }

    private void verify(QueryResponse response, String kind) {
      List<Bucket> expected = expected(kind);
      List<BucketJsonFacet> actual =
          response.getJsonFacetingResponse().getBucketBasedFacets("b").getBuckets();
      if (actual.size() != expected.size()) throw new IllegalStateException("bucket count differs");
      if (kind.equals("stddev")) {
        List<StddevBucket> returned = new ArrayList<>(actual.size());
        for (BucketJsonFacet bucket : actual) {
          returned.add(
              new StddevBucket(
                  (String) bucket.getVal(),
                  bucket.getCount(),
                  ((Number) bucket.getStatValue("s")).doubleValue()));
        }
        SharedWorkload.compareStddevBuckets(expected, returned, 1e-8);
        return;
      }
      for (int i = 0; i < expected.size(); i++) {
        Bucket e = expected.get(i);
        BucketJsonFacet a = actual.get(i);
        if (!e.key().equals(a.getVal()) || e.count() != a.getCount())
          throw new IllegalStateException(
              "bucket mismatch at "
                  + i
                  + " expected="
                  + e
                  + " actual="
                  + a.getVal()
                  + "/"
                  + a.getCount());
      }
    }

    private void verifyClassic() throws Exception {
      ModifiableSolrParams p = new ModifiableSolrParams();
      p.set("q", "*:*");
      p.set("fq", "selected_b:true");
      p.set("rows", 0);
      p.set("facet", true);
      p.set("facet.field", "key_s");
      p.set("facet.sort", "index");
      p.set("facet.limit", -1);
      p.set("facet.mincount", 1);
      QueryResponse response = solr.cluster.getSolrClient().query(COLLECTION, p);
      List<FacetField.Count> actual = response.getFacetField("key_s").getValues();
      List<Bucket> expected = expected("count");
      if (actual.size() != expected.size())
        throw new IllegalStateException("classic bucket count differs");
      for (int i = 0; i < expected.size(); i++) {
        if (!expected.get(i).key().equals(actual.get(i).getName())
            || expected.get(i).count() != actual.get(i).getCount())
          throw new IllegalStateException("classic bucket mismatch at " + i);
      }
      System.out.println("P3 classic facet matched independent counts; timed path remains JSON");
    }
  }

  private static String id(int id) {
    return String.format(Locale.ROOT, "d%08d", id);
  }

  @Benchmark
  public Object query(SolrBenchState solr, FacetState state) throws Exception {
    return state.query(state.method, state.metric, false);
  }
}
