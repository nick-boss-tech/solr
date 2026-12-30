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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.apache.solr.client.api.model.UpgradeCollectionIndexRequestBody;
import org.apache.solr.cloud.OverseerSolrResponse;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.util.NamedList;
import org.junit.Before;
import org.junit.Test;

public class UpgradeCollectionIndexTest extends MockV2APITest {
  private UpgradeCollectionIndex api;

  @Override
  @Before
  public void setUp() throws Exception {
    super.setUp();
    when(mockCoreContainer.isZooKeeperAware()).thenReturn(true);
    api = new UpgradeCollectionIndex(mockCoreContainer, mockQueryRequest, queryResponse);
  }

  @Test
  public void testOptionsAndAsyncReachCoordinator() throws Exception {
    var body = new UpgradeCollectionIndexRequestBody();
    body.async = "upgrade-books";
    body.followAliases = true;
    body.maxPasses = 8;
    body.updateChain = "index-chain";
    body.replicaConvergenceTimeoutSecs = 45;
    assertEquals(body.async, api.upgradeCollectionIndex("books-alias", body).requestId);
    validateRunCommand(
        UPGRADEINDEX,
        body.async,
        message ->
            assertEquals(
                Map.of(
                    "name",
                    "books-alias",
                    "followAliases",
                    true,
                    "maxPasses",
                    8,
                    "update.chain",
                    "index-chain",
                    "replicaConvergenceTimeoutSecs",
                    45),
                message));
  }

  @Test
  public void testSynchronousDefaultsReachCoordinator() throws Exception {
    assertNull(api.upgradeCollectionIndex("books", null).requestId);
    validateRunCommand(UPGRADEINDEX, message -> assertEquals(Map.of("name", "books"), message));
    verify(mockCommandRunner).runCollectionCommand(any(), any(), eq(TimeUnit.HOURS.toMillis(1)));
  }

  @Test
  public void testSynchronousShardResultsAreReturned() throws Exception {
    var results = new NamedList<Object>();
    results.add("shards", Map.of("shard1", "upgraded"));
    when(mockCommandRunner.runCollectionCommand(any(), any(), anyLong()))
        .thenReturn(new OverseerSolrResponse(results));
    assertEquals(Map.of("shard1", "upgraded"), api.upgradeCollectionIndex("books", null).shards);
  }

  @Test
  public void testInvalidOptionsAreRejectedBeforeSubmission() {
    var body = new UpgradeCollectionIndexRequestBody();
    body.maxPasses = 0;
    assertBadRequest(body);
    body.maxPasses = null;
    body.replicaConvergenceTimeoutSecs = -1;
    assertBadRequest(body);
    body.replicaConvergenceTimeoutSecs = null;
    body.async = " ";
    assertBadRequest(body);
    verifyNoInteractions(mockCommandRunner);
  }

  private void assertBadRequest(UpgradeCollectionIndexRequestBody body) {
    assertEquals(
        400,
        expectThrows(SolrException.class, () -> api.upgradeCollectionIndex("books", body)).code());
  }
}
