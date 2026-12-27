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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.update.SolrCmdDistributor.Node;
import org.apache.solr.update.processor.DistributedUpdateProcessor.LeaderRequestReplicationTracker;
import org.apache.solr.update.processor.DistributedUpdateProcessor.RollupRequestReplicationTracker;
import org.apache.solr.util.ErrorLogMuter;
import org.junit.BeforeClass;
import org.junit.Test;

/** Exercises synchronous response accounting without a network or an update retry. */
public class SynchronousReplicationTrackerTest extends SolrTestCaseJ4 {
  private static final String BASE_URL = "http://example.invalid/solr";
  private static final String CORE = "core";

  @BeforeClass
  public static void checkMockito() {
    assumeWorkingMockito();
  }

  private static class Fixture implements AutoCloseable {
    final StreamingSolrClients clients = mock(StreamingSolrClients.class);
    final HttpJettySolrClient http = mock(HttpJettySolrClient.class);
    final Node node = mock(Node.class);
    final LeaderRequestReplicationTracker leader = new LeaderRequestReplicationTracker("shard1");
    final RollupRequestReplicationTracker rollup = new RollupRequestReplicationTracker();
    final SolrCmdDistributor distributor;

    Fixture() {
      when(clients.getUpdateExecutor()).thenReturn(mock(ExecutorService.class));
      when(clients.getHttpClient()).thenReturn(http);
      when(clients.getErrors()).thenReturn(Collections.emptyList());
      when(node.getBaseUrl()).thenReturn(BASE_URL);
      when(node.getCoreName()).thenReturn(CORE);
      distributor = new SolrCmdDistributor(clients, 0);
    }

    void send() throws Exception {
      AddUpdateCommand add = new AddUpdateCommand(null);
      add.solrDoc = sdoc("id", "test");
      distributor.distribAdd(add, List.of(node), new ModifiableSolrParams(), true, rollup, leader);
      distributor.finish();
      verify(http, times(1)).requestWithBaseUrl(eq(BASE_URL), any(UpdateRequest.class), eq(CORE));
    }

    @Override
    public void close() {
      distributor.close();
    }
  }

  @Test
  public void testLeaderResponseIsRolledUpWithoutCountingReplicaTwice() throws Exception {
    try (Fixture fixture = new Fixture()) {
      NamedList<Object> response = new NamedList<>();
      NamedList<Object> header = new NamedList<>();
      header.add(UpdateRequest.REPFACT, 2);
      response.add("responseHeader", header);
      when(fixture.http.requestWithBaseUrl(eq(BASE_URL), any(UpdateRequest.class), eq(CORE)))
          .thenReturn(response);
      fixture.send();
      assertTrue(fixture.distributor.getErrors().isEmpty());
      assertEquals(1, fixture.leader.getAchievedRf());
      assertEquals(2, fixture.rollup.getAchievedRf());
    }
  }

  @Test
  public void testMissingRfCountsOneSuccessfulReplicaOnly() throws Exception {
    try (Fixture fixture = new Fixture()) {
      when(fixture.http.requestWithBaseUrl(eq(BASE_URL), any(UpdateRequest.class), eq(CORE)))
          .thenReturn(new NamedList<>());
      fixture.send();
      assertTrue(fixture.distributor.getErrors().isEmpty());
      assertEquals(2, fixture.leader.getAchievedRf());
      assertEquals(Integer.MAX_VALUE, fixture.rollup.getAchievedRf());
    }
  }

  @Test
  @SuppressWarnings("try")
  public void testSynchronousExceptionDoesNotCountReplicaOrRollup() throws Exception {
    try (ErrorLogMuter ignored = ErrorLogMuter.regex("Exception making request");
        Fixture fixture = new Fixture()) {
      when(fixture.http.requestWithBaseUrl(eq(BASE_URL), any(UpdateRequest.class), eq(CORE)))
          .thenThrow(new IOException("synthetic send failure"));
      fixture.send();
      assertEquals(1, fixture.distributor.getErrors().size());
      assertEquals(1, fixture.leader.getAchievedRf());
      assertEquals(Integer.MAX_VALUE, fixture.rollup.getAchievedRf());
    }
  }
}
