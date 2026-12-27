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
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.lucene.index.FieldInfos;
import org.apache.lucene.index.FilterLeafReader;
import org.apache.lucene.index.SegmentInfo;
import org.apache.lucene.index.SegmentReader;
import org.apache.lucene.util.Version;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.client.api.model.UpgradeCoreIndexRequestBody;
import org.apache.solr.client.api.model.UpgradeCoreIndexResponse;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.params.CoreAdminParams;
import org.apache.solr.handler.admin.api.UpgradeCoreIndex;
import org.apache.solr.response.SolrQueryResponse;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

public class UpgradeCopyFieldRiskTest extends SolrTestCaseJ4 {
  @BeforeClass
  public static void setupCore() throws Exception {
    initCore("solrconfig.xml", "schema-upgrade-copy-risk.xml");
  }

  @After
  public void restoreFactory() {
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY = UpgradeCoreIndex::new;
  }

  @Test
  public void testCoreAcknowledgmentReachesUpgradeRequest() throws Exception {
    var received = new AtomicReference<Boolean>();
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
        (container, tracker, req, rsp) ->
            new UpgradeCoreIndex(container, tracker, req, rsp) {
              @Override
              public UpgradeCoreIndexResponse upgradeCoreIndex(
                  String coreName, UpgradeCoreIndexRequestBody body) {
                received.set(body.acknowledgeCopyFieldRisk);
                return new UpgradeCoreIndexResponse();
              }
            };
    CoreAdminHandler admin = new CoreAdminHandler(h.getCoreContainer());
    try {
      admin.handleRequestBody(
          req(
              CoreAdminParams.ACTION,
              "UPGRADEINDEX",
              CoreAdminParams.CORE,
              h.getCore().getName(),
              "acknowledgeCopyFieldRisk",
              "true"),
          new SolrQueryResponse());
      assertEquals(Boolean.TRUE, received.get());
    } finally {
      admin.shutdown();
      admin.close();
    }
  }

  @Test
  public void testRiskInspectionIncludesDynamicCopyAndExcludesStoredTwin() throws Exception {
    assertU(delQ("*:*"));
    assertU(
        adoc(
            "id",
            "1",
            "source",
            "z",
            "source",
            "a",
            "source",
            "z",
            "twin",
            "z",
            "twin",
            "a",
            "twin",
            "z",
            "dynamic_source",
            "z"));
    assertU(commit());
    CoreAdminHandler admin = new CoreAdminHandler(h.getCoreContainer());
    try {
      var response = new SolrQueryResponse();
      admin.handleRequestBody(
          req(
              CoreAdminParams.ACTION,
              "UPGRADEINDEX",
              CoreAdminParams.CORE,
              h.getCore().getName(),
              "checkOnly",
              "true",
              "checkCopyFieldRisk",
              "true"),
          response);
      assertNull(response.getException());
      assertEquals(Boolean.TRUE, response.getValues().get("copyFieldRiskChecked"));
      assertEquals(
          List.of(
              "dynamic_source -> dynamic_copy",
              "source -> source_copy",
              "unrecorded -> unrecorded_copy"),
          response.getValues().get("copyFieldRisks"));
      assertEquals(Boolean.TRUE, response.getValues().get("indexUpgraded"));
    } finally {
      admin.shutdown();
      admin.close();
    }
  }

  @Test
  public void testDeclaredCopySourceWithoutFieldInfosIsReported() throws Exception {
    assertU(delQ("*:*"));
    assertU(adoc("id", "invisible", "unrecorded", "z"));
    assertU(commit());
    assertQ(req("q", "unrecorded_copy:z"), "//result[@numFound='1']");
    var searcher = h.getCore().getSearcher();
    try {
      assertNull(
          FieldInfos.getMergedFieldInfos(searcher.get().getIndexReader()).fieldInfo("unrecorded"));
    } finally {
      searcher.decref();
    }
    CoreAdminHandler admin = new CoreAdminHandler(h.getCoreContainer());
    try {
      var response = new SolrQueryResponse();
      admin.handleRequestBody(
          req(
              CoreAdminParams.ACTION,
              "UPGRADEINDEX",
              CoreAdminParams.CORE,
              h.getCore().getName(),
              "checkOnly",
              "true",
              "checkCopyFieldRisk",
              "true"),
          response);
      assertNull(response.getException());
      @SuppressWarnings("unchecked")
      List<String> risks = (List<String>) response.getValues().get("copyFieldRisks");
      assertTrue(risks.contains("unrecorded -> unrecorded_copy"));
    } finally {
      admin.shutdown();
      admin.close();
    }
  }

  @Test
  public void testUnacknowledgedRiskStopsBeforeChangingMergePolicy() throws Exception {
    assertU(delQ("*:*"));
    assertU(adoc("id", "risk", "unrecorded", "z", "unrecorded", "z"));
    assertU(commit());
    var core = h.getCore();
    var searcher = core.getSearcher();
    var writer = core.getSolrCoreState().getIndexWriter(core);
    CoreAdminHandler admin = new CoreAdminHandler(h.getCoreContainer());
    try {
      var leaf = searcher.get().getIndexReader().leaves().getFirst();
      var segment = (SegmentReader) FilterLeafReader.unwrap(leaf.reader());
      var info = segment.getSegmentInfo().info;
      var minVersion =
          MethodHandles.privateLookupIn(SegmentInfo.class, MethodHandles.lookup())
              .findVarHandle(SegmentInfo.class, "minVersion", Version.class);
      var original = info.getMinVersion();
      var policy = writer.get().getConfig().getMergePolicy();
      try {
        minVersion.set(info, Version.fromBits(Version.LATEST.major - 1, 0, 0));
        var response = new SolrQueryResponse();
        SolrException failure =
            expectThrows(
                SolrException.class,
                () ->
                    admin.handleRequestBody(
                        req(
                            CoreAdminParams.ACTION,
                            "UPGRADEINDEX",
                            CoreAdminParams.CORE,
                            core.getName()),
                        response));
        assertTrue(failure.getMessage().contains("unrecorded -> unrecorded_copy"));
        assertSame(policy, writer.get().getConfig().getMergePolicy());
      } finally {
        minVersion.set(info, original);
      }
    } finally {
      admin.shutdown();
      admin.close();
      writer.decref();
      searcher.decref();
    }
  }
}
