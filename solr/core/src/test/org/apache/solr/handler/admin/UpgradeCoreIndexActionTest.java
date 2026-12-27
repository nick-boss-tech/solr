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

import static org.hamcrest.CoreMatchers.containsString;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import org.apache.lucene.document.Document;
import org.apache.lucene.index.FilterLeafReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.index.MergePolicy;
import org.apache.lucene.index.SegmentInfo;
import org.apache.lucene.index.SegmentReader;
import org.apache.lucene.util.BytesRef;
import org.apache.lucene.util.Version;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.params.CommonAdminParams;
import org.apache.solr.common.params.CoreAdminParams;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.core.SolrCore;
import org.apache.solr.handler.admin.api.UpgradeCoreIndex;
import org.apache.solr.index.LatestVersionMergePolicy;
import org.apache.solr.request.SolrQueryRequestBase;
import org.apache.solr.response.SolrQueryResponse;
import org.apache.solr.search.SolrIndexSearcher;
import org.apache.solr.update.AddUpdateCommand;
import org.apache.solr.util.RefCounted;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

public class UpgradeCoreIndexActionTest extends SolrTestCaseJ4 {
  private static final int DOCS_PER_SEGMENT = 3;
  private static final String DV_FIELD = "dvonly_i_dvo";
  private static final String UPDATE_LOG_PROP = "enable.update.log";

  private static VarHandle segmentInfoMinVersionHandle;

  @BeforeClass
  public static void beforeClass() throws Exception {
    initCoreWithUpdateLog(true);
    segmentInfoMinVersionHandle =
        MethodHandles.privateLookupIn(SegmentInfo.class, MethodHandles.lookup())
            .findVarHandle(SegmentInfo.class, "minVersion", Version.class);
  }

  private static void initCoreWithUpdateLog(boolean enabled) throws Exception {
    System.setProperty(UPDATE_LOG_PROP, Boolean.toString(enabled));
    initCore("solrconfig-nomergepolicyfactory.xml", "schema.xml");
  }

  @Before
  public void resetIndex() {
    assertU(delQ("*:*"));
    assertU(commit("openSearcher", "true"));
  }

  @After
  public void resetUpgradeFactory() {
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY = UpgradeCoreIndex::new;
  }

  @Test
  public void testUpgradeCoreIndexSelectiveReindexDeletesOldSegments() throws Exception {
    final SolrCore core = h.getCore();
    final String coreName = core.getName();

    final SegmentLayout layout = buildThreeSegments(coreName);
    final Version simulatedOldMinVersion = Version.fromBits(Version.LATEST.major - 1, 0, 0);

    // Simulate:
    // - seg1: "pure 9x" (minVersion=9)
    // - seg2: "pure 10x" (minVersion=10)
    // - seg3: "minVersion 9x, version 10x" (merged segment; minVersion=9)
    setMinVersionForSegments(core, Set.of(layout.seg1, layout.seg3), simulatedOldMinVersion);

    final Set<String> segmentsBeforeUpgrade = listSegmentNames(core);

    CoreAdminHandler admin = new CoreAdminHandler(h.getCoreContainer());
    try {
      final SolrQueryResponse resp = new SolrQueryResponse();
      admin.handleRequestBody(
          req(
              CoreAdminParams.ACTION,
              CoreAdminParams.CoreAdminAction.UPGRADEINDEX.toString(),
              CoreAdminParams.CORE,
              coreName,
              "acknowledgeCopyFieldRisk",
              "true"),
          resp);

      assertNull("Unexpected exception: " + resp.getException(), resp.getException());
      assertEquals(coreName, resp.getValues().get("core"));
      assertEquals(2, resp.getValues().get("numSegmentsEligibleForUpgrade"));
      assertEquals(2, resp.getValues().get("numSegmentsUpgraded"));
      assertEquals("UPGRADE_SUCCESSFUL", resp.getValues().get("upgradeStatus"));
    } finally {
      admin.shutdown();
      admin.close();
    }

    // The action commits internally and reopens the searcher; verify segments on disk.
    final Set<String> segmentsAfter = listSegmentNames(core);
    final Set<String> newSegments = new HashSet<>(segmentsAfter);
    newSegments.removeAll(segmentsBeforeUpgrade);
    assertFalse(
        "Expected at least one new segment to be created by reindexing", newSegments.isEmpty());
    assertTrue("Expected seg2 to remain", segmentsAfter.contains(layout.seg2));
    assertFalse("Expected seg1 to be dropped", segmentsAfter.contains(layout.seg1));
    assertFalse("Expected seg3 to be dropped", segmentsAfter.contains(layout.seg3));

    // Searcher was reopened by the action's commit; verify document count and field values.
    assertQ(req("q", "*:*"), "//result[@numFound='" + (3 * DOCS_PER_SEGMENT) + "']");

    // Validate docValues-only (non-stored) fields were preserved for reindexed documents.
    // seg1 and seg3 were reindexed; seg2 was not.
    assertDocValuesOnlyFieldPreserved();
  }

  @Test
  @SuppressWarnings({"unchecked"})
  public void testUpgradeCoreIndexAsyncRequestStatusContainsOperationResponse() throws Exception {
    final SolrCore core = h.getCore();
    final String coreName = core.getName();

    final SegmentLayout layout = buildThreeSegments(coreName);
    final Version simulatedOldMinVersion = Version.fromBits(Version.LATEST.major - 1, 0, 0);
    setMinVersionForSegments(core, Set.of(layout.seg1, layout.seg3), simulatedOldMinVersion);

    final Set<String> segmentsBeforeUpgrade = listSegmentNames(core);

    final String requestId = "upgradeindex_async_1";
    CoreAdminHandler admin = new CoreAdminHandler(h.getCoreContainer());
    try {
      SolrQueryResponse submitResp = new SolrQueryResponse();
      admin.handleRequestBody(
          req(
              CoreAdminParams.ACTION,
              CoreAdminParams.CoreAdminAction.UPGRADEINDEX.toString(),
              CoreAdminParams.CORE,
              coreName,
              "acknowledgeCopyFieldRisk",
              "true",
              CommonAdminParams.ASYNC,
              requestId),
          submitResp);
      assertNull(submitResp.getException());

      SolrQueryResponse statusResp = new SolrQueryResponse();
      int maxRetries = 60;
      while (maxRetries-- > 0) {
        statusResp = new SolrQueryResponse();
        admin.handleRequestBody(
            req(
                CoreAdminParams.ACTION,
                CoreAdminParams.CoreAdminAction.REQUESTSTATUS.toString(),
                CoreAdminParams.REQUESTID,
                requestId),
            statusResp);

        if ("completed".equals(statusResp.getValues().get("STATUS"))) {
          break;
        }
        Thread.sleep(250);
      }

      assertEquals("completed", statusResp.getValues().get("STATUS"));
      Object opResponse = statusResp.getValues().get("response");
      assertNotNull(opResponse);
      assertTrue("Expected map response, got: " + opResponse.getClass(), opResponse instanceof Map);

      Map<String, Object> opResponseMap = (Map<String, Object>) opResponse;
      assertEquals(coreName, opResponseMap.get("core"));
      assertEquals(2, ((Number) opResponseMap.get("numSegmentsEligibleForUpgrade")).intValue());
      assertEquals(2, ((Number) opResponseMap.get("numSegmentsUpgraded")).intValue());
      assertEquals("UPGRADE_SUCCESSFUL", opResponseMap.get("upgradeStatus"));
    } finally {
      admin.shutdown();
      admin.close();
    }

    final Set<String> segmentsAfter = listSegmentNames(core);
    final Set<String> newSegments = new HashSet<>(segmentsAfter);
    newSegments.removeAll(segmentsBeforeUpgrade);
    assertFalse(
        "Expected at least one new segment to be created by reindexing", newSegments.isEmpty());
    assertTrue("Expected seg2 to remain", segmentsAfter.contains(layout.seg2));
    assertFalse("Expected seg1 to be dropped", segmentsAfter.contains(layout.seg1));
    assertFalse("Expected seg3 to be dropped", segmentsAfter.contains(layout.seg3));

    // Validate docValues-only (non-stored) fields were preserved for reindexed documents.
    assertDocValuesOnlyFieldPreserved();
  }

  @Test
  public void testNoUpgradeNeededWhenAllSegmentsCurrent() throws Exception {
    final SolrCore core = h.getCore();
    final String coreName = core.getName();

    // Index documents and commit - all segments will be at the current Lucene version
    for (int i = 0; i < DOCS_PER_SEGMENT; i++) {
      assertU(adoc("id", Integer.toString(i)));
    }
    assertU(commit("openSearcher", "true"));

    final Set<String> segmentsBefore = listSegmentNames(core);
    assertFalse("Expected at least one segment", segmentsBefore.isEmpty());

    CoreAdminHandler admin = new CoreAdminHandler(h.getCoreContainer());
    try {
      final SolrQueryResponse resp = new SolrQueryResponse();
      admin.handleRequestBody(
          req(
              CoreAdminParams.ACTION,
              CoreAdminParams.CoreAdminAction.UPGRADEINDEX.toString(),
              CoreAdminParams.CORE,
              coreName),
          resp);

      assertNull("Unexpected exception: " + resp.getException(), resp.getException());
      assertEquals(coreName, resp.getValues().get("core"));
      assertEquals(0, resp.getValues().get("numSegmentsEligibleForUpgrade"));
      assertEquals("NO_UPGRADE_NEEDED", resp.getValues().get("upgradeStatus"));
    } finally {
      admin.shutdown();
      admin.close();
    }

    // Verify no segments were modified
    final Set<String> segmentsAfter = listSegmentNames(core);
    assertEquals("Segments should remain unchanged", segmentsBefore, segmentsAfter);

    // Verify documents are still queryable
    assertQ(req("q", "*:*"), "//result[@numFound='" + DOCS_PER_SEGMENT + "']");
  }

  @Test
  public void testLatestVersionMergePolicyToggle() throws Exception {
    final SolrCore core = h.getCore();
    final String coreName = core.getName();
    final Class<?> configuredPolicy = currentMergePolicy(core).getClass();

    assertEquals(Boolean.TRUE, toggleMergePolicy(coreName, "enable"));
    assertTrue(currentMergePolicy(core) instanceof LatestVersionMergePolicy);
    // Enabling twice does not wrap the policy again.
    assertEquals(Boolean.TRUE, toggleMergePolicy(coreName, "enable"));
    assertFalse(
        ((LatestVersionMergePolicy) currentMergePolicy(core)).unwrap()
            instanceof LatestVersionMergePolicy);

    // An upgrade run while the policy is enabled leaves it enabled for whoever enabled it.
    final SegmentLayout layout = buildThreeSegments(coreName);
    setMinVersionForSegments(
        core, Set.of(layout.seg1), Version.fromBits(Version.LATEST.major - 1, 0, 0));
    assertEquals("UPGRADE_SUCCESSFUL", upgradeIndex(coreName).get("upgradeStatus"));
    assertTrue(currentMergePolicy(core) instanceof LatestVersionMergePolicy);

    assertEquals(Boolean.FALSE, toggleMergePolicy(coreName, "disable"));
    assertEquals(configuredPolicy, currentMergePolicy(core).getClass());

    SolrException e = assertThrows(SolrException.class, () -> toggleMergePolicy(coreName, "on"));
    assertThat(e.getMessage(), containsString("must be 'enable' or 'disable'"));
  }

  @Test
  public void testTemporaryPolicyBelongsToOneCollectionInvocation() throws Exception {
    SolrCore core = h.getCore();
    String name = core.getName();
    String owner = "latestVersionMergePolicyOwner";
    String policy = "latestVersionMergePolicy";
    String changed = "latestVersionMergePolicyChanged";
    MergePolicy original = currentMergePolicy(core);
    var probe = upgradeIndex(name, "checkOnly", "true", "checkPolicyOwnership", "true");
    assertEquals(Boolean.TRUE, probe.get("latestVersionMergePolicyOwnerSupported"));
    assertSame(original, currentMergePolicy(core));
    assertEquals(Boolean.TRUE, upgradeIndex(name, policy, "enable", owner, "first").get(changed));
    try {
      MergePolicy owned = currentMergePolicy(core);
      assertTrue(owned instanceof LatestVersionMergePolicy);
      for (String action : List.of("enable", "disable")) {
        SolrException conflict =
            expectThrows(
                SolrException.class, () -> upgradeIndex(name, policy, action, owner, "other"));
        assertEquals(409, conflict.code());
      }
      // A stale, unowned cleanup request must not unwrap a successor's policy.
      expectThrows(SolrException.class, () -> toggleMergePolicy(name, "disable"));
      assertSame(owned, currentMergePolicy(core));
    } finally {
      assertEquals(
          Boolean.TRUE, upgradeIndex(name, policy, "disable", owner, "first").get(changed));
    }
    assertSame(original, currentMergePolicy(core));
    expectThrows(SolrException.class, () -> upgradeIndex(name, policy, "disable", owner, "first"));

    // A wrapper enabled before this run must survive its cleanup.
    assertEquals(Boolean.TRUE, toggleMergePolicy(name, "enable"));
    try {
      MergePolicy prior = currentMergePolicy(core);
      assertEquals(
          Boolean.FALSE, upgradeIndex(name, policy, "enable", owner, "second").get(changed));
      expectThrows(
          SolrException.class, () -> upgradeIndex(name, policy, "disable", owner, "second"));
      assertSame(prior, currentMergePolicy(core));
    } finally {
      assertEquals(Boolean.FALSE, toggleMergePolicy(name, "disable"));
    }
    assertSame(original, currentMergePolicy(core));
  }

  @Test
  public void testUpgradeRemovesMergePolicyItInstalled() throws Exception {
    final SolrCore core = h.getCore();
    final Class<?> configuredPolicy = currentMergePolicy(core).getClass();
    final SegmentLayout layout = buildThreeSegments(core.getName());
    setMinVersionForSegments(
        core, Set.of(layout.seg1), Version.fromBits(Version.LATEST.major - 1, 0, 0));

    final NamedList<Object> rsp = upgradeIndex(core.getName());
    assertEquals("UPGRADE_SUCCESSFUL", rsp.get("upgradeStatus"));
    assertEquals(1, rsp.get("numPasses"));
    assertEquals(configuredPolicy, currentMergePolicy(core).getClass());
  }

  @Test
  public void testInvalidMaxPassesRejected() {
    SolrException e =
        assertThrows(
            SolrException.class, () -> upgradeIndex(h.getCore().getName(), "maxPasses", "0"));
    assertThat(e.getMessage(), containsString("maxPasses must be at least 1"));
  }

  @Test
  public void testReadOnlyCoreRejected() throws Exception {
    final SolrCore core = h.getCore();
    final SegmentLayout layout = buildThreeSegments(core.getName());
    setMinVersionForSegments(
        core, Set.of(layout.seg1), Version.fromBits(Version.LATEST.major - 1, 0, 0));

    core.readOnly = true;
    try {
      SolrException e = assertThrows(SolrException.class, () -> upgradeIndex(core.getName()));
      assertThat(e.getMessage(), containsString("read-only"));
    } finally {
      core.readOnly = false;
    }
  }

  @Test
  public void testCoreWithoutUpdateLogRejectsRewrite() throws Exception {
    deleteCore();
    initCoreWithUpdateLog(false);
    try {
      SolrCore core = h.getCore();
      assertNull(core.getUpdateHandler().getUpdateLog());
      SegmentLayout layout = buildThreeSegments(core.getName());
      assertEquals("NO_UPGRADE_NEEDED", upgradeIndex(core.getName()).get("upgradeStatus"));
      setMinVersionForSegments(
          core, Set.of(layout.seg1), Version.fromBits(Version.LATEST.major - 1, 0, 0));
      Set<String> before = listSegmentNames(core);
      SolrException error = expectThrows(SolrException.class, () -> upgradeIndex(core.getName()));
      assertEquals(SolrException.ErrorCode.BAD_REQUEST.code, error.code());
      assertThat(error.getMessage(), containsString("has no update log"));
      assertEquals(before, listSegmentNames(core));
      assertEquals(
          "UPGRADE_NEEDED", upgradeIndex(core.getName(), "checkOnly", "true").get("upgradeStatus"));
    } finally {
      deleteCore();
      initCoreWithUpdateLog(true);
    }
  }

  @Test
  public void testDocumentWithoutVersionCannotBeReadded() throws Exception {
    SolrCore core = h.getCore();
    assertNotNull(core.getUpdateHandler().getUpdateLog());
    RefCounted<IndexWriter> writer = core.getSolrCoreState().getIndexWriter(core);
    try {
      Document doc = new Document();
      for (var field : core.getLatestSchema().getField("id").createFields("9001")) {
        doc.add(field);
      }
      writer.get().addDocument(doc);
    } finally {
      writer.decref();
    }
    assertU(commit("openSearcher", "true"));
    Set<String> segments = listSegmentNames(core);
    setMinVersionForSegments(core, segments, Version.fromBits(Version.LATEST.major - 1, 0, 0));
    SolrException error = expectThrows(SolrException.class, () -> upgradeIndex(core.getName()));
    assertThat(error.getMessage(), containsString("has no _version_ value"));
    assertQ(req("q", "id:9001"), "//result[@numFound='1']");
  }

  @Test
  public void testNoDistribChainCannotOverwriteConcurrentReplacement() throws Exception {
    assertU(adoc("id", "9001", "title", "original"));
    assertU(commit("openSearcher", "true"));
    assertTrue(singleLiveVersion(h.getCore()) > 1);
    SolrCore core = h.getCore();
    setMinVersionForSegments(
        core, listSegmentNames(core), Version.fromBits(Version.LATEST.major - 1, 0, 0));
    long version = singleLiveVersion(core);
    for (String chain : List.of("nodistrib", "runbeforedistrib")) {
      SolrException error =
          expectThrows(
              SolrException.class, () -> upgradeIndex(core.getName(), "update.chain", chain));
      assertEquals(SolrException.ErrorCode.BAD_REQUEST.code, error.code());
      assertThat(error.getMessage(), containsString("standard distributed update processor"));
    }
    assertEquals(version, singleLiveVersion(core));
    assertQ(req("q", "id:9001 AND title:original"), "//result[@numFound='1']");
  }

  @Test
  public void testExactVersionChainPreservesConcurrentReplacement() throws Exception {
    assertU(adoc("id", "9001", "title", "original"));
    assertU(commit("openSearcher", "true"));
    assertTrue(singleLiveVersion(h.getCore()) > 1);
    assertConcurrentChangeIsSafe("exactversion", false, false);
  }

  @Test
  public void testZeroVersionCannotOverwriteConcurrentReplacement() throws Exception {
    indexRawVersion(0);
    assertConcurrentChangeIsSafe("exactversion", false, true);
  }

  @Test
  public void testOneVersionCannotOverwriteConcurrentReplacement() throws Exception {
    indexRawVersion(1);
    assertConcurrentChangeIsSafe("exactversion", false, true);
  }

  @Test
  public void testNegativeVersionCannotResurrectConcurrentDeletion() throws Exception {
    indexRawVersion(-1);
    assertConcurrentChangeIsSafe("exactversion", true, true);
  }

  private void indexRawVersion(long version) throws Exception {
    SolrCore core = h.getCore();
    RefCounted<IndexWriter> writer = core.getSolrCoreState().getIndexWriter(core);
    try {
      Document doc = new Document();
      for (var field : core.getLatestSchema().getField("id").createFields("9001")) doc.add(field);
      for (var field : core.getLatestSchema().getField("_root_").createFields("9001"))
        doc.add(field);
      for (var field : core.getLatestSchema().getField("title").createFields("original"))
        doc.add(field);
      for (var field : core.getLatestSchema().getField("_version_").createFields(version))
        doc.add(field);
      writer.get().addDocument(doc);
    } finally {
      writer.decref();
    }
    assertU(commit("openSearcher", "true"));
    assertEquals(version, singleLiveVersion(core));
  }

  private long singleLiveVersion(SolrCore core) throws Exception {
    return core.withSearcher(
        searcher -> {
          Long value = null;
          for (var leaf : searcher.getIndexReader().leaves()) {
            var live = leaf.reader().getLiveDocs();
            var versions = leaf.reader().getNumericDocValues("_version_");
            for (int i = 0; i < leaf.reader().maxDoc(); i++) {
              if (live != null && !live.get(i)) continue;
              assertNull("Expected exactly one live document", value);
              assertNotNull(versions);
              assertTrue(versions.advanceExact(i));
              value = versions.longValue();
            }
          }
          assertNotNull("Expected one live version", value);
          return value;
        });
  }

  private void assertConcurrentChangeIsSafe(String chain, boolean delete, boolean reject)
      throws Exception {
    SolrCore core = h.getCore();
    setMinVersionForSegments(
        core, listSegmentNames(core), Version.fromBits(Version.LATEST.major - 1, 0, 0));
    var changed = new AtomicBoolean();
    var actualVersion = new AtomicLong();
    UpgradeCoreIndexOp.UPGRADE_CORE_INDEX_FACTORY =
        (container, tracker, req, rsp) ->
            new UpgradeCoreIndex(container, tracker, req, rsp) {
              @Override
              protected void beforeReindexPass(
                  SolrCore passCore, int pass, SolrIndexSearcher passReader) {
                if (!changed.compareAndSet(false, true)) return;
                if (delete) assertU(delI("9001"));
                else assertU(adoc("id", "9001", "title", "replacement"));
                assertU(commit("openSearcher", "true"));
                try {
                  if (delete) {
                    assertQ(req("q", "id:9001"), "//result[@numFound='0']");
                    Long version =
                        passCore
                            .getUpdateHandler()
                            .getUpdateLog()
                            .getVersionInfo()
                            .lookupVersion(new BytesRef("9001"));
                    assertNotNull(
                        "Expected a deletion version before the upgrade resumes", version);
                    actualVersion.set(version);
                  } else {
                    assertQ(req("q", "id:9001"), "//result[@numFound='1']");
                    assertQ(req("q", "id:9001 AND title:replacement"), "//result[@numFound='1']");
                    actualVersion.set(singleLiveVersion(passCore));
                  }
                } catch (Exception e) {
                  throw new RuntimeException(e);
                }
              }
            };
    SolrException failure = null;
    try {
      upgradeIndex(core.getName(), "update.chain", chain);
    } catch (SolrException e) {
      failure = e;
    }
    assertTrue("Concurrent change must happen after the pass reader is opened", changed.get());
    if (delete) {
      assertQ(req("q", "id:9001"), "//result[@numFound='0']");
      assertTrue(actualVersion.get() < 0);
    } else {
      assertQ(
          req("q", "id:9001", "fl", "id,title,_version_"),
          "//result[@numFound='1']/doc/arr[@name='title']/str[.='replacement']");
      assertTrue(actualVersion.get() > 1);
      assertEquals(actualVersion.get(), singleLiveVersion(core));
    }
    Long lookupVersion =
        core.getUpdateHandler().getUpdateLog().getVersionInfo().lookupVersion(new BytesRef("9001"));
    assertEquals("Final update-log lookup", Long.valueOf(actualVersion.get()), lookupVersion);
    if (reject) {
      assertNotNull("Unsafe re-add must be rejected", failure);
      assertThat(failure.getMessage(), containsString("unsafe _version_ value"));
    } else {
      assertNull("Exact version chain should complete", failure);
    }
  }

  private NamedList<Object> upgradeIndex(String coreName, String... params) throws Exception {
    final ModifiableSolrParams requestParams = new ModifiableSolrParams();
    requestParams.set(
        CoreAdminParams.ACTION, CoreAdminParams.CoreAdminAction.UPGRADEINDEX.toString());
    requestParams.set(CoreAdminParams.CORE, coreName);
    // This class tests later upgrade behavior with schema.xml's known wildcard copy rules.
    // The separate default-refusal test exercises the unacknowledged request.
    requestParams.set("acknowledgeCopyFieldRisk", "true");
    for (int i = 0; i < params.length; i += 2) {
      requestParams.set(params[i], params[i + 1]);
    }
    CoreAdminHandler admin = new CoreAdminHandler(h.getCoreContainer());
    try {
      final SolrQueryResponse resp = new SolrQueryResponse();
      admin.handleRequestBody(req(requestParams), resp);
      assertNull("Unexpected exception: " + resp.getException(), resp.getException());
      return resp.getValues();
    } finally {
      admin.shutdown();
      admin.close();
    }
  }

  @Test
  public void testDefaultSchemaWildcardRequiresAcknowledgmentBeforePolicyChange() throws Exception {
    SolrCore core = h.getCore();
    SegmentLayout layout = buildThreeSegments(core.getName());
    setMinVersionForSegments(
        core, Set.of(layout.seg1), Version.fromBits(Version.LATEST.major - 1, 0, 0));
    MergePolicy before = currentMergePolicy(core);
    CoreAdminHandler admin = new CoreAdminHandler(h.getCoreContainer());
    try {
      SolrException failure =
          expectThrows(
              SolrException.class,
              () ->
                  admin.handleRequestBody(
                      req(
                          CoreAdminParams.ACTION,
                          CoreAdminParams.CoreAdminAction.UPGRADEINDEX.toString(),
                          CoreAdminParams.CORE,
                          core.getName()),
                      new SolrQueryResponse()));
      assertThat(failure.getMessage(), containsString("Wildcard copy rule may lose values:"));
      assertSame(before, currentMergePolicy(core));
    } finally {
      admin.shutdown();
      admin.close();
    }
  }

  private Object toggleMergePolicy(String coreName, String mode) throws Exception {
    return upgradeIndex(coreName, "latestVersionMergePolicy", mode)
        .get("latestVersionMergePolicyEnabled");
  }

  private MergePolicy currentMergePolicy(SolrCore core) throws Exception {
    RefCounted<IndexWriter> iwRef = core.getSolrCoreState().getIndexWriter(core);
    try {
      return iwRef.get().getConfig().getMergePolicy();
    } finally {
      iwRef.decref();
    }
  }

  private SegmentLayout buildThreeSegments(String coreName) throws Exception {
    final SolrCore core = h.getCore();

    Set<String> segmentsBefore = listSegmentNames(core);
    indexDocs(0);
    final String seg1 = commitAndGetNewSegment(core, segmentsBefore);
    segmentsBefore = listSegmentNames(core);

    indexDocs(1000);
    final String seg2 = commitAndGetNewSegment(core, segmentsBefore);
    segmentsBefore = listSegmentNames(core);

    indexDocs(2000);
    final String seg3 = commitAndGetNewSegment(core, segmentsBefore);

    Set<String> allSegments = listSegmentNames(core);
    assertTrue(allSegments.contains(seg1));
    assertTrue(allSegments.contains(seg2));
    assertTrue(allSegments.contains(seg3));

    return new SegmentLayout(coreName, seg1, seg2, seg3);
  }

  private void indexDocs(int baseId) {
    for (int i = 0; i < DOCS_PER_SEGMENT; i++) {
      // schema.xml copies id into numeric fields; use numeric IDs to avoid parsing errors
      final String id = Integer.toString(baseId + i);
      assertU(adoc("id", id, DV_FIELD, Integer.toString(baseId + i + 10_000), "title", "t" + id));
    }
  }

  private void assertDocValuesOnlyFieldPreserved() {
    // Assert one doc that must have been reindexed (seg1) and one from seg3.
    assertDocHasDvFieldValue(0, 10_000);
    assertDocHasDvFieldValue(2000, 12_000);

    // Also sanity-check a doc from the untouched segment (seg2) still has its value.
    assertDocHasDvFieldValue(1000, 11_000);
  }

  private void assertDocHasDvFieldValue(int id, int expected) {
    assertQ(
        req("q", "id:" + id, "fl", "id," + DV_FIELD),
        "//result[@numFound='1']",
        "//result/doc/int[@name='" + DV_FIELD + "'][.='" + expected + "']");
  }

  private String commitAndGetNewSegment(SolrCore core, Set<String> segmentsBefore)
      throws Exception {
    assertU(commit("openSearcher", "true"));
    Set<String> segmentsAfter = new HashSet<>(listSegmentNames(core));
    segmentsAfter.removeAll(new HashSet<>(segmentsBefore));
    assertEquals("Expected exactly one new segment", 1, segmentsAfter.size());
    return segmentsAfter.iterator().next();
  }

  private Set<String> listSegmentNames(SolrCore core) throws Exception {
    return core.withSearcher(
        searcher -> {
          final Set<String> segmentNames = new HashSet<>();
          for (LeafReaderContext ctx : searcher.getTopReaderContext().leaves()) {
            SegmentReader segmentReader = (SegmentReader) FilterLeafReader.unwrap(ctx.reader());
            segmentNames.add(segmentReader.getSegmentName());
          }
          return segmentNames;
        });
  }

  private void setMinVersionForSegments(SolrCore core, Set<String> segments, Version minVersion) {
    RefCounted<SolrIndexSearcher> searcherRef = core.getSearcher();
    try {
      final List<LeafReaderContext> leaves = searcherRef.get().getTopReaderContext().leaves();
      for (LeafReaderContext ctx : leaves) {
        SegmentReader segmentReader = (SegmentReader) FilterLeafReader.unwrap(ctx.reader());
        if (!segments.contains(segmentReader.getSegmentName())) {
          continue;
        }
        final SegmentInfo segmentInfo = segmentReader.getSegmentInfo().info;
        segmentInfoMinVersionHandle.set(segmentInfo, minVersion);
      }
    } finally {
      searcherRef.decref();
    }
  }

  private record SegmentLayout(String coreName, String seg1, String seg2, String seg3) {}

  @Test
  public void testUpgradeCoreIndexFailsWithChildDocuments() throws Exception {
    final SolrCore core = h.getCore();
    final String coreName = core.getName();

    // Create a parent document with a child document
    SolrInputDocument parentDoc = new SolrInputDocument();
    parentDoc.addField("id", "100");
    parentDoc.addField("title", "Parent Document");

    SolrInputDocument childDoc = new SolrInputDocument();
    childDoc.addField("id", "101");
    childDoc.addField("title", "Child Document");

    parentDoc.addChildDocument(childDoc);

    // Index the parent+child document
    try (SolrQueryRequestBase req = new SolrQueryRequestBase(core, new ModifiableSolrParams())) {
      AddUpdateCommand cmd = new AddUpdateCommand(req);
      cmd.solrDoc = parentDoc;
      core.getUpdateHandler().addDoc(cmd);
    }
    assertU(commit("openSearcher", "true"));

    // Verify documents were indexed (parent + child = 2 docs)
    assertQ(req("q", "*:*"), "//result[@numFound='2']");

    // Attempt to upgrade the index - should fail because of child documents
    CoreAdminHandler admin = new CoreAdminHandler(h.getCoreContainer());
    try {
      final SolrQueryResponse resp = new SolrQueryResponse();
      SolrException thrown =
          assertThrows(
              SolrException.class,
              () ->
                  admin.handleRequestBody(
                      req(
                          CoreAdminParams.ACTION,
                          CoreAdminParams.CoreAdminAction.UPGRADEINDEX.toString(),
                          CoreAdminParams.CORE,
                          coreName),
                      resp));

      // Verify the exception message indicates child documents are not supported
      assertThat(
          thrown.getMessage(),
          containsString("does not support indexes containing child/nested documents"));
    } finally {
      admin.shutdown();
      admin.close();
    }
  }

  @Test
  public void testChildDocsDetection_noChildDocs() throws Exception {
    addDocsWithRandomUpdatesAndDeletes();

    final String coreName = h.getCore().getName();
    CoreAdminHandler admin = new CoreAdminHandler(h.getCoreContainer());
    try {
      final SolrQueryResponse resp = new SolrQueryResponse();
      admin.handleRequestBody(
          req(
              CoreAdminParams.ACTION,
              CoreAdminParams.CoreAdminAction.UPGRADEINDEX.toString(),
              CoreAdminParams.CORE,
              coreName),
          resp);
      assertNull("Unexpected exception: " + resp.getException(), resp.getException());
    } finally {
      admin.shutdown();
      admin.close();
    }
  }

  @Test
  public void testChildDocsDetection_withChildDocs() throws Exception {
    addChildDoc("100", "101");
    addDocsWithRandomUpdatesAndDeletes();

    final String coreName = h.getCore().getName();
    CoreAdminHandler admin = new CoreAdminHandler(h.getCoreContainer());
    try {
      final SolrQueryResponse resp = new SolrQueryResponse();
      SolrException thrown =
          assertThrows(
              SolrException.class,
              () ->
                  admin.handleRequestBody(
                      req(
                          CoreAdminParams.ACTION,
                          CoreAdminParams.CoreAdminAction.UPGRADEINDEX.toString(),
                          CoreAdminParams.CORE,
                          coreName),
                      resp));
      assertThat(
          thrown.getMessage(),
          containsString("does not support indexes containing child/nested documents"));
    } finally {
      admin.shutdown();
      admin.close();
    }
  }

  /**
   * Add non-child docs with a random number of within-commit updates and deletes. This exercises
   * the false-positive scenario for child doc detection: updates and deletes leave behind deleted
   * entries in the same segment, causing multiple docs to share the same {@code _root_} value.
   *
   * <p>With NoMergePolicy and a 100MB RAM buffer (from SolrIndexConfig defaults), no flush or merge
   * occurs mid-batch, guaranteeing co-location in a single segment.
   */
  private void addDocsWithRandomUpdatesAndDeletes() {
    int numDocs = 10;
    for (int i = 0; i < numDocs; i++) {
      assertU(adoc("id", String.valueOf(i), "title", "doc" + i));
    }
    int numUpdates = random().nextInt(4);
    for (int i = 0; i < numUpdates; i++) {
      assertU(adoc("id", String.valueOf(i), "title", "updated_doc" + i));
    }
    int numDeletes = random().nextInt(4);
    for (int i = 0; i < numDeletes; i++) {
      assertU(delI(String.valueOf(numDocs - 1 - i)));
    }
    assertU(commit("openSearcher", "true"));
  }

  /** Index a parent document with a single child via the update handler. */
  private void addChildDoc(String parentId, String childId) throws Exception {
    SolrCore core = h.getCore();
    SolrInputDocument parentDoc = new SolrInputDocument();
    parentDoc.addField("id", parentId);
    parentDoc.addField("title", "Parent " + parentId);

    SolrInputDocument childDoc = new SolrInputDocument();
    childDoc.addField("id", childId);
    childDoc.addField("title", "Child " + childId);
    parentDoc.addChildDocument(childDoc);

    try (SolrQueryRequestBase solrReq =
        new SolrQueryRequestBase(core, new ModifiableSolrParams())) {
      AddUpdateCommand cmd = new AddUpdateCommand(solrReq);
      cmd.solrDoc = parentDoc;
      core.getUpdateHandler().addDoc(cmd);
    }
  }
}
