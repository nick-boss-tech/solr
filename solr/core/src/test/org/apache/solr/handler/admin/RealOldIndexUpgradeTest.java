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

import java.lang.invoke.MethodHandles;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Set;
import org.apache.commons.io.file.PathUtils;
import org.apache.lucene.index.FilterLeafReader;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.index.SegmentInfos;
import org.apache.lucene.index.SegmentReader;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.store.FSDirectory;
import org.apache.lucene.util.BytesRef;
import org.apache.lucene.util.Version;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.common.params.CoreAdminParams;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.core.SolrCore;
import org.apache.solr.response.SolrQueryResponse;
import org.junit.BeforeClass;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Opt-in test consuming a stopped, unmodified Solr 9 fixture made by produce-solr9.sh. */
public class RealOldIndexUpgradeTest extends SolrTestCaseJ4 {
  private static final Logger log = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  @BeforeClass
  public static void beforeClass() throws Exception {
    String input = System.getenv("SOLR_REAL_OLD_INDEX");
    assumeTrue(
        "Set SOLR_REAL_OLD_INDEX to a stopped Solr 9 index", input != null && !input.isBlank());
    Path source = Path.of(input).toAbsolutePath();
    assertTrue("Fixture directory missing: " + source, Files.isDirectory(source));
    Path target = initAndGetDataDir().resolve("index");
    PathUtils.copyDirectory(source, target);
    try (var dir = FSDirectory.open(target)) {
      SegmentInfos infos = SegmentInfos.readLatestCommit(dir);
      assertEquals("Expected index created by Lucene 9", 9, infos.getIndexCreatedVersionMajor());
    }
    initCore("solrconfig-real-upgrade.xml", "schema-real-upgrade.xml");
  }

  @Test
  public void testRealSolr9IndexRewriteAndRepeat() throws Exception {
    assertEquals("This fixture targets a Lucene 10 consumer", 10, Version.LATEST.major);
    SolrCore core = h.getCore();
    Set<String> oldIds = oldSegmentIds(core);
    assertFalse("A live genuine Lucene 9 segment must survive core load", oldIds.isEmpty());
    assertTrue("The original segment must retain the deleted document", hasOldDelete(core));
    verifyDocuments(core);
    NamedList<Object> check = upgrade(core, "checkOnly", "true");
    assertEquals(Boolean.FALSE, check.get("indexUpgraded"));
    assertTrue(((Number) check.get("numSegmentsEligibleForUpgrade")).intValue() > 0);

    NamedList<Object> result = upgrade(core);
    assertEquals("UPGRADE_SUCCESSFUL", result.get("upgradeStatus"));
    assertTrue(((Number) result.get("numSegmentsEligibleForUpgrade")).intValue() > 0);
    assertTrue("Old segments should no longer remain live", oldSegmentIds(core).isEmpty());
    Set<String> afterIds = allSegmentIds(core);
    assertFalse("A rewritten index must have segments", afterIds.isEmpty());
    assertTrue(
        "Original old segment IDs should be gone",
        java.util.Collections.disjoint(oldIds, afterIds));
    verifyDocuments(core);
    assertEquals(Boolean.TRUE, upgrade(core, "checkOnly", "true").get("indexUpgraded"));
    assertEquals("NO_UPGRADE_NEEDED", upgrade(core).get("upgradeStatus"));
    verifyDocuments(core);
  }

  private static Set<String> oldSegmentIds(SolrCore core) throws Exception {
    return core.withSearcher(
        searcher -> {
          Set<String> ids = new HashSet<>();
          for (LeafReaderContext leaf : searcher.getIndexReader().leaves()) {
            SegmentReader reader = (SegmentReader) FilterLeafReader.unwrap(leaf.reader());
            var info = reader.getSegmentInfo().info;
            String id = HexFormat.of().formatHex(info.getId());
            if (log.isInfoEnabled()) {
              log.info(
                  "segment name={} id={} codec={} version={} minVersion={} live={} deleted={}",
                  info.name,
                  id,
                  info.getCodec().getName(),
                  info.getVersion(),
                  info.getMinVersion(),
                  reader.numDocs(),
                  reader.numDeletedDocs());
            }
            if (reader.numDocs() > 0
                && info.getVersion().major == 9
                && info.getMinVersion() != null
                && info.getMinVersion().major == 9) {
              ids.add(id);
            }
          }
          return ids;
        });
  }

  private static Set<String> allSegmentIds(SolrCore core) throws Exception {
    return core.withSearcher(
        searcher -> {
          Set<String> ids = new HashSet<>();
          for (LeafReaderContext leaf : searcher.getIndexReader().leaves()) {
            SegmentReader reader = (SegmentReader) FilterLeafReader.unwrap(leaf.reader());
            var info = reader.getSegmentInfo().info;
            assertEquals(10, info.getVersion().major);
            assertNotNull(info.getMinVersion());
            assertEquals(10, info.getMinVersion().major);
            ids.add(HexFormat.of().formatHex(info.getId()));
          }
          return ids;
        });
  }

  private static boolean hasOldDelete(SolrCore core) throws Exception {
    return core.withSearcher(
        searcher -> {
          for (LeafReaderContext leaf : searcher.getIndexReader().leaves()) {
            SegmentReader reader = (SegmentReader) FilterLeafReader.unwrap(leaf.reader());
            if (reader.getSegmentInfo().info.getVersion().major == 9 && reader.numDeletedDocs() > 0)
              return true;
          }
          return false;
        });
  }

  private static void verifyDocuments(SolrCore core) throws Exception {
    assertQ(req("q", "*:*"), "//result[@numFound='2']");
    assertQ(req("q", "id:b"), "//result[@numFound='0']");
    assertQ(
        req("q", "id:a", "fl", "id,marker,counter"),
        "//result[@numFound='1']",
        "//str[@name='marker'][.='unchanged']",
        "//long[@name='counter'][.='11']");
    assertQ(
        req("q", "id:c", "fl", "id,marker,counter"),
        "//result[@numFound='1']",
        "//str[@name='marker'][.='retained']",
        "//long[@name='counter'][.='33']");
    assertArrayEquals(new byte[] {0, 1, 2, (byte) 255}, binary(core, "a"));
    assertArrayEquals(new byte[] {(byte) 128, (byte) 255, 0}, binary(core, "c"));
  }

  private static byte[] binary(SolrCore core, String id) throws Exception {
    return core.withSearcher(
        searcher -> {
          var hits = searcher.search(new TermQuery(new Term("id", id)), 2);
          assertEquals(1, hits.scoreDocs.length);
          BytesRef value =
              searcher.storedFields().document(hits.scoreDocs[0].doc).getBinaryValue("payload");
          assertNotNull(value);
          return Arrays.copyOfRange(value.bytes, value.offset, value.offset + value.length);
        });
  }

  private static NamedList<Object> upgrade(SolrCore core, String... extra) throws Exception {
    var params = new org.apache.solr.common.params.ModifiableSolrParams();
    params.set(CoreAdminParams.ACTION, "UPGRADEINDEX");
    params.set(CoreAdminParams.CORE, core.getName());
    for (int i = 0; i < extra.length; i += 2) params.set(extra[i], extra[i + 1]);
    CoreAdminHandler admin = new CoreAdminHandler(h.getCoreContainer());
    try {
      SolrQueryResponse response = new SolrQueryResponse();
      admin.handleRequestBody(req(params), response);
      assertNull("Upgrade failed: " + response.getException(), response.getException());
      return response.getValues();
    } finally {
      admin.shutdown();
      admin.close();
    }
  }
}
