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
package org.apache.solr.handler.admin.api;

import static org.apache.solr.common.params.CollectionParams.CollectionAction.UPGRADEINDEX;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Map;
import org.apache.solr.client.api.model.UpgradeCollectionIndexRequestBody;
import org.apache.solr.common.SolrException;
import org.junit.Before;
import org.junit.Test;

public class UpgradeCollectionIndexTest extends MockV2APITest {
  private UpgradeCollectionIndex api;

  @Override
  @Before
  public void setUp() throws Exception {
    super.setUp();
    when(mockCoreContainer.isZooKeeperAware()).thenReturn(true);
    when(mockClusterState.hasCollection("books")).thenReturn(true);
    api = new UpgradeCollectionIndex(mockCoreContainer, mockQueryRequest, queryResponse);
  }

  @Test
  public void testAsyncIdAndConvergenceTimeout() throws Exception {
    var body = new UpgradeCollectionIndexRequestBody();
    body.async = "upgrade-books";
    body.replicaConvergenceTimeoutSecs = 45;
    assertEquals(body.async, api.upgradeCollectionIndex("books", body).requestId);
    validateRunCommand(
        UPGRADEINDEX,
        body.async,
        message ->
            assertEquals(Map.of("name", "books", "replicaConvergenceTimeoutSecs", 45), message));
  }

  @Test
  public void testCoordinatorOwnsDefaultTimeout() throws Exception {
    var body = new UpgradeCollectionIndexRequestBody();
    body.async = "upgrade-default";
    api.upgradeCollectionIndex("books", body);
    validateRunCommand(
        UPGRADEINDEX, body.async, message -> assertEquals(Map.of("name", "books"), message));
  }

  @Test
  public void testReadOnlyObservationReachesCollectionCommand() throws Exception {
    var body = new UpgradeCollectionIndexRequestBody();
    body.async = "inspect-schema";
    body.checkOnly = true;
    api.upgradeCollectionIndex("books", body);
    validateRunCommand(
        UPGRADEINDEX,
        body.async,
        message -> assertEquals(Map.of("name", "books", "checkOnly", true), message));
  }

  @Test
  public void testAcknowledgmentReachesCollectionCommand() throws Exception {
    var body = new UpgradeCollectionIndexRequestBody();
    body.async = "upgrade-acknowledged";
    body.acknowledgeCopyFieldRisk = true;
    api.upgradeCollectionIndex("books", body);
    validateRunCommand(
        UPGRADEINDEX,
        body.async,
        message ->
            assertEquals(Map.of("name", "books", "acknowledgeCopyFieldRisk", true), message));
  }

  @Test
  public void testRejectBeforeSubmission() {
    var body = new UpgradeCollectionIndexRequestBody();
    assertBadRequest(null);
    assertBadRequest(body);
    body.async = "  ";
    assertBadRequest(body);
    body.async = "invalid-timeout";
    body.replicaConvergenceTimeoutSecs = 0;
    assertBadRequest(body);
    body.replicaConvergenceTimeoutSecs = -1;
    assertBadRequest(body);
    body.replicaConvergenceTimeoutSecs = null;
    assertEquals(
        404,
        expectThrows(SolrException.class, () -> api.upgradeCollectionIndex("missing", body))
            .code());
    when(mockCoreContainer.isZooKeeperAware()).thenReturn(false);
    assertBadRequest(body);
    verifyNoInteractions(mockCommandRunner);
  }

  private void assertBadRequest(UpgradeCollectionIndexRequestBody body) {
    assertEquals(
        400,
        expectThrows(SolrException.class, () -> api.upgradeCollectionIndex("books", body)).code());
  }
}
