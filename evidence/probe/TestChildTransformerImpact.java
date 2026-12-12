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
package org.apache.solr.response.transform;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jdk.jfr.Recording;
import org.apache.lucene.document.Document;
import org.apache.lucene.index.IndexReader;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.index.StoredFields;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.common.util.Utils;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.search.SolrIndexSearcher;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Gate probe for SOLR-12937 / PR 5483 child transformer runtime impact.
 *
 * <p>This is a test-only overlay, byte-identical on the pinned base and head. It never changes
 * production code. It prints machine-readable {@code OBS {json}} lines and writes a JSON summary
 * per method and revision under the evidence tree. It fails only when the fixture or setup is
 * invalid, never merely because base and head behave differently.
 */
public class TestChildTransformerImpact extends SolrTestCaseJ4 {

  private static final int N_CHILDREN = 20_000;
  private static final int[] PAGE_SIZES = {500, 1_000, 2_000, 4_000, 8_000};
  private static final String ROOT_ID = "1000000";

  @BeforeClass
  public static void beforeClass() throws Exception {
    initCore("solrconfig-minimal.xml", "schema-nest.xml");
  }

  @After
  public void after() {
    // leave a clean core for the next method regardless of test order
    assertU(delQ("*:*"));
    assertU(commit());
  }

  // ------------------------------------------------------------------------------------------
  // Probe 1: overlapping block path memory and cost
  // ------------------------------------------------------------------------------------------

  @Test
  public void testMemory() throws Exception {
    final boolean head = hasPagePathOrds();
    final String revision = head ? "head" : "base";
    final Path out = evidenceDir().resolve(revision);
    Files.createDirectories(out);

    resetCore();
    indexSingleRootWithLeaves();

    final SegmentMap seg = readSegmentMap();
    final List<Integer> rootSegDocs = seg.rootSegDocs;
    assertEquals("exactly one segment holds the block", 1, seg.leaves);
    assertEquals("root plus all leaves are present", N_CHILDREN + 1, seg.maxDoc);
    for (int child = 1; child <= N_CHILDREN; child++) {
      Integer doc = seg.segDocById.get(String.valueOf(child));
      assertNotNull("leaf id " + child + " present", doc);
      assertEquals("leaf " + child + " is a direct child of the root", ROOT_ID, seg.parentById.get(String.valueOf(child)));
    }

    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("probe", "testMemory");
    summary.put("revision", revision);
    summary.put("hasPagePathOrds", head);
    summary.put("nChildren", N_CHILDREN);
    summary.put("rootId", ROOT_ID);
    summary.put("leaves", seg.leaves);
    summary.put("maxDoc", seg.maxDoc);
    summary.put("seed", System.getProperty("tests.seed"));
    summary.put("cwd", System.getProperty("user.dir"));
    List<Object> sizes = new ArrayList<>();

    for (int pageSize : PAGE_SIZES) {
      Map<String, Object> sizeObs = new LinkedHashMap<>();
      sizeObs.put("pageSize", pageSize);

      // controls and validation: fl=id and fl=id,[child limit=1 fl=id]
      String controlJson = query(pageSize, "id");
      String nestedJson = query(pageSize, "id,[child limit=1 fl=id]");
      Map<String, Object> reqObs = new LinkedHashMap<>();
      reqObs.put("q", "{!cache=false}type_s:leaf");
      reqObs.put("rows", pageSize);
      reqObs.put("sort", "id_i asc");
      reqObs.put("nestedFl", "id,[child limit=1 fl=id]");
      reqObs.put("controlFl", "id");
      reqObs.put("wt", "json");
      reqObs.put("omitHeader", "true");
      sizeObs.put("request", reqObs);
      Files.writeString(out.resolve("response-" + revision + "-" + pageSize + "-control.json"), controlJson);
      Files.writeString(out.resolve("response-" + revision + "-" + pageSize + "-nested.json"), nestedJson);
      List<?> controlDocs = docs(controlJson);
      List<?> nestedDocs = docs(nestedJson);
      assertEquals("control doc count", pageSize, controlDocs.size());
      assertEquals("nested doc count", pageSize, nestedDocs.size());

      List<Integer> segDocs = new ArrayList<>();
      int withChildContent = 0;
      int maxChildItems = 0;
      for (int i = 0; i < pageSize; i++) {
        String controlId = String.valueOf(docMap(controlDocs, i).get("id"));
        String nestedId = String.valueOf(docMap(nestedDocs, i).get("id"));
        assertEquals("control and nested order agree", controlId, nestedId);
        Map<?, ?> d = docMap(nestedDocs, i);
        for (Object key : d.keySet()) {
          if ("id".equals(key)) {
            continue;
          }
          Object v = d.get(key);
          if (v instanceof List<?> l && !l.isEmpty()) {
            withChildContent++;
            maxChildItems = Math.max(maxChildItems, l.size());
          }
        }
        Integer doc = seg.segDocById.get(nestedId);
        assertNotNull("mapped segment doc for " + nestedId, doc);
        segDocs.add(doc);
      }
      sizeObs.put("nestedDocsWithChildContent", withChildContent);
      sizeObs.put("maxChildItemsInNested", maxChildItems);
      assertEquals("distinct page docs", pageSize, new java.util.HashSet<>(segDocs).size());

      // head's readPageBlocks builds int[segDoc - first + 1] per page doc, where first is
      // "previous root segDoc + 1", or 0 when no root precedes the doc. Stock nesting indexes
      // children before their parent, so the single root sits after all leaves and first is 0.
      // Compute the exact integer payload from the actual segment positions, never from page size.
      long theoreticalInts = 0;
      int prevRoot = -1;
      int firstDoc = -1;
      for (int doc : segDocs) {
        int first = rootSegDocs.isEmpty() || doc == 0 ? 0 : prevRootBefore(rootSegDocs, doc) + 1;
        if (firstDoc < 0) {
          firstDoc = first;
        }
        theoreticalInts += (doc - first + 1);
      }
      sizeObs.put("theoreticalPathInts", theoreticalInts);
      sizeObs.put("theoreticalPathBytes", theoreticalInts * 4L);
      sizeObs.put("firstDocFirst", firstDoc);
      sizeObs.put("rootSegDocs", rootSegDocs);
      sizeObs.put("firstDocSegId", segDocs.get(0));
      sizeObs.put("lastDocSegId", segDocs.get(segDocs.size() - 1));
      sizeObs.put("firstLeafSegId", seg.segDocById.get("1"));
      sizeObs.put("lastLeafSegId", seg.segDocById.get(String.valueOf(N_CHILDREN)));
      if (rootSegDocs.size() == 1) {
        prevRoot = rootSegDocs.get(0);
      }
      sizeObs.put("prevRootBoundary", prevRoot);
      sizeObs.put("fullBlockPathInts", fullBlockPathInts(seg, rootSegDocs));

      // warm the shape twice
      query(pageSize, "id");
      query(pageSize, "id,[child limit=1 fl=id]");
      query(pageSize, "id");
      query(pageSize, "id,[child limit=1 fl=id]");

      List<Object> runs = new ArrayList<>();
      long allocationTotal = 0;
      for (int r = 0; r < 3; r++) {
        Map<String, Object> run = new LinkedHashMap<>();
        run.put("run", r);
        run.put("control", measure(pageSize, "id"));
        run.put("nested", measure(pageSize, "id,[child limit=1 fl=id]"));
        allocationTotal += ((Number) ((Map<?, ?>) run.get("nested")).get("allocBytes")).longValue();
        runs.add(run);
      }
      sizeObs.put("runs", runs);
      sizeObs.put("nestedAllocBytesSum", allocationTotal);

      if (pageSize == 8_000) {
        Path jfr = out.resolve("alloc-" + revision + "-8000.jfr");
        sizeObs.put("jfr", jfr.toString());
        sizeObs.put("jfrSettings", "jdk.ObjectAllocationInNewTLAB threshold=8192; jdk.ObjectAllocationOutsideTLAB");
        sizeObs.put("jfrSamplingNote", "JFR event sampling is approximate; TLAB events under 8 KiB are not recorded");
        sizeObs.put("jfrNested", measureWithJfr(pageSize, "id,[child limit=1 fl=id]", jfr));
      }
      sizes.add(sizeObs);
      Map<String, Object> obs = new LinkedHashMap<>();
      obs.put("size", sizeObs);
      System.out.println("OBS " + Utils.toJSONString(obs));
    }
    summary.put("sizes", sizes);
    writeJson(out.resolve("testMemory-" + revision + ".json"), summary);
    System.out.println("OBS " + Utils.toJSONString(Map.of("probe", "testMemory", "revision", revision, "summaryFile", out.resolve("testMemory-" + revision + ".json").toString())));
  }

  private void indexSingleRootWithLeaves() throws Exception {
    StringBuilder sb = new StringBuilder(N_CHILDREN * 40);
    sb.append("{\"add\":{\"doc\":{\"id\":\"").append(ROOT_ID).append("\",\"type_s\":\"root\",\"leaves\":[");
    for (int i = 1; i <= N_CHILDREN; i++) {
      if (i > 1) {
        sb.append(',');
      }
      sb.append("{\"id\":\"").append(i).append("\",\"type_s\":\"leaf\"}");
    }
    sb.append("]}}}");
    updateJ(sb.toString(), null);
    assertU(commit());
    assertU(optimize());
    assertU(commit());
  }

  private String query(int rows, String fl) throws Exception {
    // cache=false disables the query result cache for the main query; no filters are used.
    return h.query(
        req(
            "q", "{!cache=false}type_s:leaf",
            "rows", String.valueOf(rows),
            "sort", "id_i asc",
            "fl", fl,
            "wt", "json",
            "omitHeader", "true"));
  }

  private Map<String, Object> measure(int rows, String fl) throws Exception {
    Runtime rt = Runtime.getRuntime();
    long usedBefore = rt.totalMemory() - rt.freeMemory();
    String gcBefore = gcSnapshot();
    long allocBefore = threadAllocatedBytes();
    HeapPeakSampler sampler = new HeapPeakSampler();
    sampler.start();
    long t0 = System.nanoTime();
    String json = query(rows, fl);
    long elapsedNanos = System.nanoTime() - t0;
    sampler.stopSampling();
    long allocAfter = threadAllocatedBytes();
    long usedAfter = rt.totalMemory() - rt.freeMemory();
    String gcAfter = gcSnapshot();

    Map<String, Object> m = new LinkedHashMap<>();
    m.put("fl", fl);
    m.put("elapsedNanos", elapsedNanos);
    m.put("responseBytes", json.getBytes(StandardCharsets.UTF_8).length);
    m.put("allocBytes", allocBefore >= 0 && allocAfter >= 0 ? allocAfter - allocBefore : -1);
    m.put("heapUsedBefore", usedBefore);
    m.put("heapUsedAfter", usedAfter);
    m.put("heapPeakSampled", sampler.peak);
    m.put("gcBefore", gcBefore);
    m.put("gcAfter", gcAfter);
    m.put("vmRssKb", procStatusKb("VmRSS"));
    m.put("vmHwmKb", procStatusKb("VmHWM"));
    return m;
  }

  private Map<String, Object> measureWithJfr(int rows, String fl, Path jfr) throws Exception {
    Recording rec = null;
    try {
      rec = new Recording();
      rec.enable("jdk.ObjectAllocationInNewTLAB").with("threshold", "8192");
      rec.enable("jdk.ObjectAllocationOutsideTLAB");
      rec.start();
    } catch (Throwable t) {
      if (rec != null) {
        try {
          rec.close();
        } catch (Throwable ignored) {
          // best effort
        }
      }
      Map<String, Object> m = measure(rows, fl);
      m.put("jfrError", t.getClass().getName() + ": " + t.getMessage());
      return m;
    }
    Map<String, Object> m;
    try {
      m = measure(rows, fl);
    } finally {
      rec.stop();
    }
    Files.createDirectories(jfr.getParent());
    rec.dump(jfr);
    rec.close();
    m.put("jfrFile", jfr.toString());
    m.put("jfrBytes", Files.size(jfr));
    return m;
  }

  // ------------------------------------------------------------------------------------------
  // Probe 2: rerank original score
  // ------------------------------------------------------------------------------------------

  @Test
  public void testOriginalScore() throws Exception {
    final boolean head = hasPagePathOrds();
    final String revision = head ? "head" : "base";
    final Path out = evidenceDir().resolve(revision);
    Files.createDirectories(out);

    resetCore();
    String root = "2000001";
    String child = "2000002";
    updateJ(
        "{\"add\":{\"doc\":{\"id\":\"" + root + "\",\"type_s\":\"origroot\",\"childdocs\":[{\"id\":\""
            + child + "\",\"type_s\":\"origchild\"}]}}}",
        null);
    assertU(commit());
    assertU(optimize());
    assertU(commit());

    String reranked = originalScoreQuery(true, "id,score,originalScore(),childdocs,[child limit=10 fl=id,originalScore()]");
    String nonReranked = originalScoreQuery(false, "id,score,originalScore(),childdocs,[child limit=10 fl=id,originalScore()]");
    String childScore = originalScoreQuery(true, "id,score,originalScore(),childdocs,[child limit=10 fl=id,score]");

    Path rerankedFile = out.resolve("originalScore-" + revision + "-reranked.json");
    Path nonRerankedFile = out.resolve("originalScore-" + revision + "-nonreranked.json");
    Path childScoreFile = out.resolve("originalScore-" + revision + "-childscore.json");
    Files.writeString(rerankedFile, reranked);
    Files.writeString(nonRerankedFile, nonReranked);
    Files.writeString(childScoreFile, childScore);

    Map<?, ?> rerankedDoc = firstDoc(reranked);
    Map<?, ?> nonRerankedDoc = firstDoc(nonReranked);
    Map<?, ?> childScoreDoc = firstDoc(childScore);

    Object origScore = rerankedDoc.get("originalScore()");
    Object rerankedScore = rerankedDoc.get("score");
    assertNotNull("reranked top-level originalScore() must be non-null", origScore);
    assertNotNull("reranked top-level score must be present", rerankedScore);
    assertNotEquals("reranked score must differ from original score", num(rerankedScore), num(origScore));

    Object nonOrig = nonRerankedDoc.get("originalScore()");
    Object nonScore = nonRerankedDoc.get("score");
    // observed behavior: originalScore() is only populated when the request is reranked; record
    // the value rather than requiring it, so a null is reported, not mistaken for a failure.
    assertNotNull("non-reranked top-level score must be present", nonScore);
    if (nonOrig != null) {
      assertEquals("non-reranked original score equals score", num(nonScore), num(nonOrig));
    }

    Object children = rerankedDoc.get("childdocs");
    assertTrue("reranked root has the actual child", children instanceof List<?> l && !l.isEmpty());
    Map<?, ?> childDoc = (Map<?, ?>) ((List<?>) children).get(0);
    assertEquals("child id", child, String.valueOf(childDoc.get("id")));

    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("probe", "testOriginalScore");
    summary.put("revision", revision);
    summary.put("hasPagePathOrds", head);
    summary.put("rootId", root);
    summary.put("childId", child);
    summary.put("seed", System.getProperty("tests.seed"));
    summary.put("rerankedTopOriginalScore", origScore);
    summary.put("rerankedTopScore", rerankedScore);
    summary.put("nonRerankedTopOriginalScore", nonOrig);
    summary.put("nonRerankedTopScore", nonScore);
    summary.put("rerankedChildHasOriginalScore", childDoc.containsKey("originalScore()"));
    summary.put("rerankedChildOriginalScore", childDoc.get("originalScore()"));
    Map<?, ?> nonChild = null;
    if (nonRerankedDoc.get("childdocs") instanceof List<?> nl && !nl.isEmpty()) {
      nonChild = (Map<?, ?>) nl.get(0);
    }
    summary.put("nonRerankedChildPresent", nonChild != null);
    summary.put("nonRerankedChildHasOriginalScore", nonChild != null && nonChild.containsKey("originalScore()"));
    summary.put("nonRerankedChildOriginalScore", nonChild == null ? null : nonChild.get("originalScore()"));
    Object childScoreValue = null;
    if (childScoreDoc.get("childdocs") instanceof List<?> cl && !cl.isEmpty()) {
      childScoreValue = ((Map<?, ?>) cl.get(0)).get("score");
    }
    summary.put("childScoreFieldControl", childScoreValue);
    summary.put("childScoreHasOriginalScore", childScoreDoc.containsKey("originalScore()"));
    summary.put("rerankedFile", rerankedFile.toString());
    summary.put("nonRerankedFile", nonRerankedFile.toString());
    summary.put("childScoreFile", childScoreFile.toString());
    writeJson(out.resolve("testOriginalScore-" + revision + ".json"), summary);
    System.out.println("OBS " + Utils.toJSONString(summary));
  }

  private String originalScoreQuery(boolean rerank, String fl) throws Exception {
    List<String> p = new ArrayList<>();
    p.add("q");
    p.add("type_s:origroot");
    p.add("fl");
    p.add(fl);
    p.add("wt");
    p.add("json");
    p.add("omitHeader");
    p.add("true");
    if (rerank) {
      p.add("rq");
      p.add("{!rerank reRankQuery=$rqq reRankDocs=10}");
      p.add("rqq");
      p.add("type_s:origroot^5");
    }
    return h.query(req(p.toArray(new String[0])));
  }

  // ------------------------------------------------------------------------------------------
  // Helpers
  // ------------------------------------------------------------------------------------------

  private void resetCore() {
    assertU(delQ("*:*"));
    assertU(commit());
    assertU(optimize());
    assertU(commit());
  }

  private static final class SegmentMap {
    int leaves;
    int maxDoc;
    final Map<String, Integer> segDocById = new LinkedHashMap<>();
    final Map<String, String> parentById = new LinkedHashMap<>();
    final List<Integer> rootSegDocs = new ArrayList<>();
  }

  private SegmentMap readSegmentMap() throws Exception {
    SegmentMap m = new SegmentMap();
    try (SolrQueryRequest r = req("q", "*:*")) {
      SolrIndexSearcher searcher = r.getSearcher();
      IndexReader reader = searcher.getIndexReader();
      List<LeafReaderContext> leaves = reader.leaves();
      m.leaves = leaves.size();
      m.maxDoc = reader.maxDoc();
      int base = 0;
      for (LeafReaderContext lc : leaves) {
        StoredFields sf = lc.reader().storedFields();
        for (int i = 0; i < lc.reader().maxDoc(); i++) {
          Document d = sf.document(i);
          String id = d.get("id");
          if (id != null) {
            m.segDocById.put(id, base + i);
            String parent = d.get("_nest_parent_");
            if (parent != null) {
              m.parentById.put(id, parent);
            } else {
              m.rootSegDocs.add(base + i);
            }
          }
        }
        base += lc.reader().maxDoc();
      }
    }
    return m;
  }

  private static int prevRootBefore(List<Integer> rootSegDocs, int doc) {
    int prev = -1;
    for (int r : rootSegDocs) {
      if (r < doc) {
        prev = r;
      } else {
        break;
      }
    }
    return prev;
  }

  /** Integer payload if every one of the 20,000 leaves were on one result page. */
  private static long fullBlockPathInts(SegmentMap seg, List<Integer> rootSegDocs) {
    long total = 0;
    for (int child = 1; child <= N_CHILDREN; child++) {
      int doc = seg.segDocById.get(String.valueOf(child));
      int first = rootSegDocs.isEmpty() || doc == 0 ? 0 : prevRootBefore(rootSegDocs, doc) + 1;
      total += (doc - first + 1);
    }
    return total;
  }

  private static boolean hasPagePathOrds() {
    try {
      Class.forName("org.apache.solr.response.transform.ChildDocTransformer")
          .getDeclaredField("pagePathOrds");
      return true;
    } catch (ClassNotFoundException | NoSuchFieldException e) {
      return false;
    }
  }

  private static Path evidenceDir() {
    // Solr's test security manager grants write access to java.io.tmpdir only; the runner copies
    // this directory into the gate evidence tree after each leg.
    return Paths.get(System.getProperty("java.io.tmpdir")).resolve("probe-evidence");
  }

  private static List<?> docs(String json) {
    Map<?, ?> root = (Map<?, ?>) Utils.fromJSONString(json);
    Map<?, ?> response = (Map<?, ?>) root.get("response");
    return (List<?>) response.get("docs");
  }

  private static Map<?, ?> firstDoc(String json) {
    return docMap(docs(json), 0);
  }

  private static Map<?, ?> docMap(List<?> docs, int i) {
    return (Map<?, ?>) docs.get(i);
  }

  private static double num(Object o) {
    assertTrue("expected a number but was " + o, o instanceof Number);
    return ((Number) o).doubleValue();
  }

  private static long threadAllocatedBytes() {
    try {
      ThreadMXBean tmx = ManagementFactory.getThreadMXBean();
      Class<?> c = Class.forName("com.sun.management.ThreadMXBean");
      if (!c.isInstance(tmx)) {
        return -1;
      }
      Method m = c.getMethod("getThreadAllocatedBytes", long.class);
      return ((Number) m.invoke(tmx, Thread.currentThread().getId())).longValue();
    } catch (Throwable t) {
      return -1;
    }
  }

  private static String gcSnapshot() {
    long count = 0;
    long time = 0;
    for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
      if (gc.getCollectionCount() > 0) {
        count += gc.getCollectionCount();
      }
      if (gc.getCollectionTime() > 0) {
        time += gc.getCollectionTime();
      }
    }
    return "count=" + count + ",timeMs=" + time;
  }

  private static long procStatusKb(String key) {
    try {
      for (String line : Files.readAllLines(Paths.get("/proc/self/status"))) {
        if (line.startsWith(key + ":")) {
          return Long.parseLong(line.substring(key.length() + 1).trim().replace("kB", "").trim());
        }
      }
    } catch (Exception ignored) {
      // not Linux or unreadable
    }
    return -1;
  }

  private static void writeJson(Path p, Map<String, Object> m) throws Exception {
    Files.createDirectories(p.getParent());
    Files.writeString(p, Utils.toJSONString(m) + "\n");
  }

  private static final class HeapPeakSampler extends Thread {
    volatile boolean running = true;
    volatile long peak;

    HeapPeakSampler() {
      setDaemon(true);
      setName("heap-peak-sampler");
    }

    @Override
    public void run() {
      Runtime rt = Runtime.getRuntime();
      while (running) {
        long used = rt.totalMemory() - rt.freeMemory();
        if (used > peak) {
          peak = used;
        }
        try {
          Thread.sleep(2);
        } catch (InterruptedException e) {
          return;
        }
      }
    }

    void stopSampling() {
      running = false;
    }
  }
}
