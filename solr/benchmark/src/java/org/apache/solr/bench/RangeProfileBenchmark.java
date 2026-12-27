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
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedStackTrace;
import jdk.jfr.consumer.RecordingFile;
import org.apache.lucene.index.DocValues;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.index.NumericDocValues;
import org.apache.lucene.search.Query;
import org.apache.lucene.util.Bits;
import org.apache.solr.bench.SharedWorkload.Row;
import org.apache.solr.bench.SharedWorkload.Spec;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.response.QueryResponse;
import org.apache.solr.client.solrj.response.json.BucketJsonFacet;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.core.CoreContainer;
import org.apache.solr.core.SolrCore;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.request.SolrQueryRequestBase;
import org.apache.solr.search.QParser;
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
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Threads;

/** One bounded range workload with independent correctness checks and separate CPU sampling. */
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Threads(1)
public class RangeProfileBenchmark {
  private static final String ORDERED = "p5ordered";
  private static final String SHUFFLED = "p5shuffled";
  private static final long BASE = Instant.parse("2020-01-01T00:00:00Z").toEpochMilli();
  private static final int DOCUMENTS = 10000;
  private static final long GAP = 1000000;

  @State(Scope.Benchmark)
  public static class RangeState {
    @Param({"ordered", "shuffled"})
    public String order;

    @Param({"point", "dv", "both"})
    public String access;

    @Param({"selective", "all"})
    public String tenant;

    @Param({"narrow", "broad", "boundary", "empty", "missing"})
    public String width;

    @Param({"count", "docs", "facet"})
    public String mode;

    @Param({"false"})
    public boolean cpuProfile;

    @Param({"p5-cpu.jfr"})
    public String cpuFile;

    private SolrBenchState solr;
    private List<Row> rows;
    private List<Row> referenceRows;
    private Recording recording;
    private long requests;
    private long profileStartRequests;

    @Setup(Level.Trial)
    public void setup(SolrBenchState solr) throws Exception {
      this.solr = solr;
      rows =
          SharedWorkload.generate(new Spec(DOCUMENTS, 1000, 500, 30, 100, 4, 42, "en-US", "UTC"));
      referenceRows = new ArrayList<>(rows.size());
      for (Row row : rows) {
        referenceRows.add(
            new Row(
                row.id(),
                tenant.equals("all") || row.selected(),
                row.key(),
                row.observation(),
                row.orderedMillis(),
                row.shuffledMillis(),
                row.deleted(),
                row.requestedSegment(),
                row.date()));
      }
      System.out.println(
          "P5 source_seed=42 p0_records_sha256="
              + SharedWorkload.digest(SharedWorkload.recordsTsv(rows)));
      solr.startSolr(1);
      solr.cluster.uploadConfigSet(Path.of("src/resources/configs/p5-range/conf"), "p5-range");
      for (String collection : List.of(ORDERED, SHUFFLED)) {
        CollectionAdminRequest.createCollection(collection, "p5-range", 1, 1)
            .process(solr.cluster.getSolrClient());
        solr.cluster.waitForActiveCollection(collection, 1, 1);
        index(collection, collection.equals(SHUFFLED));
        inspectIndex(collection, collection.equals(SHUFFLED));
        inspectQueries(collection);
      }
      // Verify complete IDs and range buckets across both insertion orders and all field layouts.
      for (String collection : List.of(ORDERED, SHUFFLED)) {
        for (String accessKind : List.of("point", "dv", "both")) {
          for (String range : List.of("narrow", "broad", "boundary", "empty", "missing")) {
            QueryResponse actual = query(collection, accessKind, range, "verify", true);
            verify(actual, range, "verify");
            System.out.println(
                "P5 verified collection="
                    + collection
                    + " access="
                    + accessKind
                    + " range="
                    + range
                    + " count="
                    + actual.getResults().getNumFound());
          }
        }
      }
      verifyResponseModes();
      // Reload to obtain a new searcher before one separately recorded first request.
      reloadAndConfirmNewSearcher(collection());
      long started = System.nanoTime();
      QueryResponse first = query(collection(), access, width, mode, false);
      long elapsed = System.nanoTime() - started;
      verify(first, width, mode);
      System.out.println(
          "P5 fresh_searcher_first_request_ns="
              + elapsed
              + " order="
              + order
              + " access="
              + access
              + " width="
              + width
              + " mode="
              + mode
              + " tenant="
              + tenant
              + " disk_cache=uncontrolled");
      System.out.println(
          "P5 setup verified reference IDs, buckets, processor inputs and physical order");
      if (cpuProfile) {
        profileStartRequests = requests;
        recording = new Recording();
        recording.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(10)).withStackTrace();
        recording.start();
      }
    }

    private String collection() {
      return switch (order) {
        case "ordered" -> ORDERED;
        case "shuffled" -> SHUFFLED;
        default -> throw new IllegalArgumentException("unknown order " + order);
      };
    }

    private void index(String collection, boolean shuffle) throws Exception {
      List<Row> insertion = new ArrayList<>(rows);
      if (shuffle) {
        SplittableRandom random = new SplittableRandom(42 ^ 0x512L);
        for (int i = insertion.size() - 1; i > 0; i--) {
          int j = random.nextInt(i + 1);
          Row temp = insertion.get(i);
          insertion.set(i, insertion.get(j));
          insertion.set(j, temp);
        }
      }
      StringBuilder orderDigest = new StringBuilder();
      List<SolrInputDocument> batch = new ArrayList<>();
      for (Row row : insertion) {
        orderDigest.append(row.id()).append('\n');
        SolrInputDocument doc = new SolrInputDocument();
        doc.setField("id", id(row.id()));
        doc.setField("selected_b", row.selected());
        if (row.orderedMillis() != null) {
          doc.setField("time_point_l", row.orderedMillis());
          doc.setField("time_dv_l", row.orderedMillis());
          doc.setField("time_both_l", row.orderedMillis());
        }
        batch.add(doc);
        if (batch.size() == DOCUMENTS / 4) {
          solr.cluster.getSolrClient().add(collection, batch);
          solr.cluster.getSolrClient().commit(collection);
          batch.clear();
        }
      }
      if (!batch.isEmpty()) {
        solr.cluster.getSolrClient().add(collection, batch);
        solr.cluster.getSolrClient().commit(collection);
      }
      List<String> deleted = rows.stream().filter(Row::deleted).map(row -> id(row.id())).toList();
      solr.cluster.getSolrClient().deleteById(collection, deleted);
      solr.cluster.getSolrClient().commit(collection);
      System.out.println(
          "P5 collection="
              + collection
              + " insertion_order_sha256="
              + SharedWorkload.digest(orderDigest.toString())
              + " requested_batches=4 deletes="
              + deleted.size());
    }

    private CoreContainer container() {
      return solr.cluster.getJettySolrRunner(0).getCoreContainer();
    }

    private String coreName(String collection) {
      return container().getLoadedCoreNames().stream()
          .filter(name -> name.startsWith(collection + "_"))
          .findFirst()
          .orElseThrow();
    }

    private void inspectIndex(String collection, boolean expectShuffled) throws Exception {
      try (SolrCore core = container().getCore(coreName(collection))) {
        RefCounted<SolrIndexSearcher> ref = core.getSearcher();
        try {
          long previous = Long.MIN_VALUE;
          long inversions = 0;
          for (LeafReaderContext leaf : ref.get().getIndexReader().leaves()) {
            Bits live = leaf.reader().getLiveDocs();
            NumericDocValues values = DocValues.getNumeric(leaf.reader(), "time_both_l");
            for (int doc = 0; doc < leaf.reader().maxDoc(); doc++) {
              if ((live == null || live.get(doc)) && values.advanceExact(doc)) {
                long value = values.longValue();
                if (value < previous) inversions++;
                previous = value;
              }
            }
            System.out.println(
                "P5 segment collection="
                    + collection
                    + " ord="
                    + leaf.ord
                    + " maxDoc="
                    + leaf.reader().maxDoc()
                    + " live="
                    + leaf.reader().numDocs()
                    + " deleted="
                    + leaf.reader().numDeletedDocs());
          }
          System.out.println(
              "P5 collection=" + collection + " live_timestamp_inversions=" + inversions);
          if ((!expectShuffled && inversions != 0) || (expectShuffled && inversions == 0)) {
            throw new IllegalStateException(
                "physical timestamp order did not match intended workload");
          }
        } finally {
          ref.decref();
        }
      }
    }

    private void inspectQueries(String collection) throws Exception {
      try (SolrCore core = container().getCore(coreName(collection));
          SolrQueryRequest req = new SolrQueryRequestBase(core, new ModifiableSolrParams())) {
        for (String kind : List.of("point", "dv", "both")) {
          String field = field(kind);
          long[] interval = bounds(width);
          String expression =
              width.equals("missing")
                  ? "-" + field + ":[* TO *]"
                  : field + ":[" + interval[0] + " TO " + interval[1] + "]";
          Query parsed = QParser.getParser(expression, req).getQuery();
          var schema = core.getLatestSchema().getField(field);
          boolean expectedIndexed = !kind.equals("dv");
          boolean expectedDocValues = !kind.equals("point");
          if (schema.indexed() != expectedIndexed || schema.hasDocValues() != expectedDocValues) {
            throw new IllegalStateException("unexpected schema access flags for " + field);
          }
          System.out.println(
              "P5 query_path collection="
                  + collection
                  + " access="
                  + kind
                  + " indexed="
                  + schema.indexed()
                  + " docValues="
                  + schema.hasDocValues()
                  + " parsed_class="
                  + parsed.getClass().getName()
                  + " query="
                  + parsed);
        }
      }
    }

    private void reloadAndConfirmNewSearcher(String collection) throws Exception {
      String name = coreName(collection);
      try (SolrCore oldCore = container().getCore(name)) {
        RefCounted<SolrIndexSearcher> oldSearcher = oldCore.getSearcher();
        try {
          container().reload(name);
          solr.cluster.waitForActiveCollection(collection, 1, 1);
          try (SolrCore newCore = container().getCore(name)) {
            RefCounted<SolrIndexSearcher> nextSearcher = newCore.getSearcher();
            try {
              if (oldSearcher.get() == nextSearcher.get())
                throw new IllegalStateException("searcher was not replaced");
              System.out.println(
                  "P5 fresh_searcher=true collection="
                      + collection
                      + " prior="
                      + System.identityHashCode(oldSearcher.get())
                      + " current="
                      + System.identityHashCode(nextSearcher.get()));
            } finally {
              nextSearcher.decref();
            }
          }
        } finally {
          oldSearcher.decref();
        }
      }
    }

    private String field(String accessKind) {
      return switch (accessKind) {
        case "point" -> "time_point_l";
        case "dv" -> "time_dv_l";
        case "both" -> "time_both_l";
        default -> throw new IllegalArgumentException("unknown access " + accessKind);
      };
    }

    private long[] bounds(String range) {
      return switch (range) {
        case "narrow" -> new long[] {BASE + 100000, BASE + 200000};
        case "broad" -> new long[] {BASE, BASE + DOCUMENTS * 1000L};
        case "boundary" -> new long[] {BASE + 5000, BASE + 5000};
        case "empty" -> new long[] {BASE + DOCUMENTS * 1000L + 1, BASE + DOCUMENTS * 1000L + 1000};
        case "missing" -> new long[] {0, 0};
        default -> throw new IllegalArgumentException("unknown range " + range);
      };
    }

    private QueryResponse query(
        String collection, String accessKind, String range, String queryMode, boolean debug)
        throws Exception {
      String field = field(accessKind);
      long[] bounds = bounds(range);
      ModifiableSolrParams p = new ModifiableSolrParams();
      p.set("q", "*:*");
      if (tenant.equals("selective")) p.add("fq", "selected_b:true");
      else if (!tenant.equals("all"))
        throw new IllegalArgumentException("unknown tenant " + tenant);
      p.add(
          "fq",
          range.equals("missing")
              ? "-" + field + ":[* TO *]"
              : field + ":[" + bounds[0] + " TO " + bounds[1] + "]");
      p.set("rows", queryMode.equals("docs") || queryMode.equals("verify") ? DOCUMENTS : 0);
      p.set("fl", "id");
      p.set("sort", "id asc");
      if (queryMode.equals("facet") || queryMode.equals("verify")) {
        p.set(
            "json.facet",
            "{r:{type:range,field:"
                + field
                + ",start:"
                + BASE
                + ",end:"
                + (BASE + DOCUMENTS * 1000L)
                + ",gap:"
                + GAP
                + ",mincount:0}}");
      }
      if (debug) p.set("debug", "query");
      QueryResponse result = solr.cluster.getSolrClient().query(collection, p);
      requests++;
      if (debug
          && queryMode.equals("verify")
          && (result.getJsonFacetingResponse() == null
              || result.getJsonFacetingResponse().getBucketBasedFacets("r") == null)) {
        ModifiableSolrParams local = new ModifiableSolrParams(p);
        local.set("distrib", false);
        QueryResponse localResult = solr.cluster.getSolrClient().query(collection, local);
        System.out.println(
            "P5 missing bucket comparison distributed="
                + result.getResponse().get("facets")
                + " single_shard="
                + localResult.getResponse().get("facets"));
      }
      if (debug)
        System.out.println(
            "P5 debug collection="
                + collection
                + " access="
                + accessKind
                + " range="
                + range
                + " info="
                + result.getResponse().get("debug"));
      return result;
    }

    // A positive count with a valid facet section can still be missing documents, and vice versa.
    private void verifyResponseModes() throws Exception {
      for (String partial : List.of("docs", "facet", "count")) {
        QueryResponse response = query(collection(), access, "broad", partial, false);
        verify(response, "broad", partial);
        if (response.getResults().getNumFound() <= 0)
          throw new IllegalStateException("empty mode control");
        try {
          verify(response, "broad", "verify");
        } catch (IllegalStateException expected) {
          String reason =
              partial.equals("docs") ? "missing range buckets" : "document IDs differ for broad";
          if (!reason.equals(expected.getMessage())) throw expected;
          System.out.println(
              "P5 rejected incomplete response mode=" + partial + " reason=" + reason);
          continue;
        }
        throw new IllegalStateException("accepted incomplete response " + partial);
      }
    }

    private void verify(QueryResponse response, String range, String queryMode) {
      boolean requireDocs = queryMode.equals("docs") || queryMode.equals("verify");
      boolean requireFacets = queryMode.equals("facet") || queryMode.equals("verify");
      long[] bounds = bounds(range);
      List<Integer> ids =
          range.equals("missing")
              ? SharedWorkload.missingReference(referenceRows)
              : SharedWorkload.rangeReference(referenceRows, bounds[0], bounds[1], false);
      if (response.getResults().getNumFound() != ids.size())
        throw new IllegalStateException("count mismatch for " + range);
      if (requireDocs) {
        List<Integer> actual = new ArrayList<>();
        for (SolrDocument doc : response.getResults())
          actual.add(Integer.parseInt(doc.getFieldValue("id").toString().substring(1)));
        if (!actual.equals(ids))
          throw new IllegalStateException("document IDs differ for " + range);
      }
      if (requireFacets) {
        if (response.getJsonFacetingResponse() == null
            || response.getJsonFacetingResponse().getBucketBasedFacets("r") == null) {
          Object raw = response.getResponse().get("facets");
          System.out.println(
              "P5 missing range buckets: raw_facets="
                  + raw
                  + " raw_type="
                  + (raw == null ? "null" : raw.getClass().getName())
                  + " bucket_names="
                  + (response.getJsonFacetingResponse() == null
                      ? "null"
                      : response.getJsonFacetingResponse().getBucketBasedFacetNames()));
          throw new IllegalStateException("missing range buckets");
        }
        List<BucketJsonFacet> buckets =
            response.getJsonFacetingResponse().getBucketBasedFacets("r").getBuckets();
        if (buckets.size() != 10)
          throw new IllegalStateException("unexpected range bucket count " + buckets.size());
        Set<Integer> selected = new HashSet<>(ids);
        long[] counts = new long[10];
        for (Row row : referenceRows) {
          if (selected.contains(row.id()) && row.orderedMillis() != null) {
            int bucket = (int) ((row.orderedMillis() - BASE) / GAP);
            if (bucket >= 0 && bucket < counts.length) counts[bucket]++;
          }
        }
        for (int i = 0; i < counts.length; i++) {
          BucketJsonFacet bucket = buckets.get(i);
          if (((Number) bucket.getVal()).longValue() != BASE + GAP * i
              || bucket.getCount() != counts[i]) {
            throw new IllegalStateException(
                "range bucket mismatch at "
                    + i
                    + ": "
                    + bucket.getVal()
                    + " count="
                    + bucket.getCount()
                    + " expected="
                    + counts[i]);
          }
        }
      }
    }

    @TearDown(Level.Trial)
    public void close() throws Exception {
      if (recording == null) return;
      recording.stop();
      Path path = Path.of(cpuFile);
      recording.dump(path);
      recording.close();
      long samples = 0, solrSamples = 0, luceneSamples = 0;
      try (RecordingFile file = new RecordingFile(path)) {
        while (file.hasMoreEvents()) {
          RecordedEvent event = file.readEvent();
          if (!event.getEventType().getName().equals("jdk.ExecutionSample")) continue;
          samples++;
          RecordedStackTrace stack = event.getStackTrace();
          if (stack != null
              && stack.getFrames().stream()
                  .anyMatch(f -> f.getMethod().getType().getName().startsWith("org.apache.solr.")))
            solrSamples++;
          if (stack != null
              && stack.getFrames().stream()
                  .anyMatch(
                      f -> f.getMethod().getType().getName().startsWith("org.apache.lucene.")))
            luceneSamples++;
        }
      }
      System.out.println(
          "P5 cpu_recording="
              + path
              + " samples="
              + samples
              + " solr_stack_samples="
              + solrSamples
              + " lucene_stack_samples="
              + luceneSamples
              + " completed_requests="
              + (requests - profileStartRequests));
    }
  }

  private static String id(int id) {
    return String.format(Locale.ROOT, "d%08d", id);
  }

  @Benchmark
  public Object query(SolrBenchState solrBenchState, RangeState state) throws Exception {
    return state.query(state.collection(), state.access, state.width, state.mode, false);
  }
}
