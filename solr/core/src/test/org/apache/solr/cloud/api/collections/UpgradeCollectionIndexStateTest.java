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
package org.apache.solr.cloud.api.collections;

import static org.apache.solr.common.params.CommonAdminParams.ASYNC;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.client.solrj.cloud.SolrCloudManager;
import org.apache.solr.client.solrj.response.SolrResponseBase;
import org.apache.solr.cloud.api.collections.UpgradeShardState.Child;
import org.apache.solr.cloud.api.collections.UpgradeShardState.State;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.cloud.ClusterState;
import org.apache.solr.common.cloud.DocCollection;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.cloud.Slice;
import org.apache.solr.common.cloud.ZkNodeProps;
import org.apache.solr.common.cloud.ZkStateReader;
import org.apache.solr.common.params.CollectionParams.CollectionAction;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.handler.component.ShardHandler;
import org.apache.solr.handler.component.ShardHandlerFactory;
import org.apache.solr.handler.component.ShardRequest;
import org.apache.solr.handler.component.ShardResponse;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/** Run the collection command with deterministic policy replies and the actual child tracker. */
public class UpgradeCollectionIndexStateTest extends SolrTestCaseJ4 {
  private static final String COLLECTION = "books";
  private static final String REQUEST = "parent-";
  private final List<String> writes = new ArrayList<>();
  private final List<String> restores = new ArrayList<>();
  private final NamedList<Object> results = new NamedList<>();
  private final RuntimeException lost = new IllegalStateException("reply lost");
  private CollectionCommandContext context;
  private Slice first;
  private String owner;
  private Child active;
  private String current;
  private String dispatched;
  private String preexisting;
  private String lostEnable;
  private String lostSubmit;
  private String lostStatus;
  private String unsupported;
  private String lostRestore;
  private boolean changeLeader;
  private boolean stall;

  @BeforeClass
  public static void checkMockito() {
    assumeWorkingMockito();
  }

  @Before
  public void setupCommand() {
    context = mock(CollectionCommandContext.class);
    var reader = mock(ZkStateReader.class);
    var state = mock(ClusterState.class);
    var collection = mock(DocCollection.class);
    first = shard("first", "a", "b");
    Slice next = shard("next", "c");
    Slice last = shard("last", "d");
    when(collection.getSlices()).thenReturn(List.of(first, next, last));
    for (Slice shard : List.of(first, next, last)) {
      when(collection.getSlice(shard.getName())).thenReturn(shard);
    }
    when(state.getLiveNodes()).thenReturn(Set.of("a-node", "b-node", "c-node", "d-node"));
    when(state.getCollectionOrNull(COLLECTION)).thenReturn(collection);
    when(context.getZkStateReader()).thenReturn(reader);
    when(reader.getClusterState()).thenReturn(state);
    when(reader.getBaseUrlForNodeName(anyString())).thenReturn("http://localhost:8983/solr");
    var manager = mock(SolrCloudManager.class);
    when(context.getSolrCloudManager()).thenReturn(manager);
    var clock = mock(TimeSource.class);
    when(manager.getTimeSource()).thenReturn(clock);
    when(clock.getTimeNs()).thenReturn(0L, 2_000_000_000L);

    var factory = mock(ShardHandlerFactory.class);
    var status = mock(ShardHandler.class);
    when(factory.getShardHandler()).thenReturn(status);
    when(status.takeCompletedOrError())
        .thenAnswer(
            invocation -> {
              assertEquals(State.ACTIVE, active.state());
              if (current.equals(lostStatus)) throw lost;
              return response("completed");
            });
    when(context.newShardHandler())
        .thenAnswer(
            invocation -> {
              var handler = mock(ShardHandler.class);
              when(handler.getShardHandlerFactory()).thenReturn(factory);
              if (current.equals(lostSubmit)) {
                doThrow(lost).when(handler).submit(any(), anyString(), any());
              }
              ShardResponse accepted = response(null);
              when(handler.takeCompletedOrError())
                  .thenAnswer(
                      call -> {
                        assertEquals(State.DISPATCHED, active.state());
                        return accepted;
                      })
                  .thenReturn(null);
              return handler;
            });
  }

  private static ShardResponse response(String status) {
    var response = new ShardResponse();
    response.setShardRequest(new ShardRequest());
    var result = new SolrResponseBase();
    var body = new NamedList<Object>();
    if (status != null) body.add("STATUS", status);
    result.setResponse(body);
    response.setSolrResponse(result);
    return response;
  }

  private static Slice shard(String name, String... cores) {
    Slice shard = mock(Slice.class);
    var replicas = new ArrayList<Replica>();
    for (String core : cores) {
      var replica =
          new Replica(
              core,
              core + "-node",
              COLLECTION,
              name,
              core,
              Replica.State.ACTIVE,
              Replica.Type.NRT,
              Map.of("base_url", "http://localhost:8983/solr"));
      replicas.add(replica);
      when(shard.getReplica(core)).thenReturn(replica);
    }
    when(shard.getName()).thenReturn(name);
    when(shard.getState()).thenReturn(Slice.State.ACTIVE);
    when(shard.getLeader()).thenReturn(replicas.getFirst());
    when(shard.getReplicas()).thenReturn(replicas);
    return shard;
  }

  private void execute() throws Exception {
    var command =
        new UpgradeCollectionIndexCmd(context) {
          @Override
          NamedList<Object> send(
              AdminCmdContext cmd, Replica replica, ModifiableSolrParams params, Child child) {
            String core = replica.getCoreName();
            if (child != null) {
              assertEquals(State.PENDING, child.state());
              writes.add(core);
              current = core;
              active = child;
              try {
                return super.send(cmd, replica, params, child);
              } finally {
                dispatched = params.get(ASYNC);
              }
            }
            var result = new NamedList<Object>();
            if (params.getBool("checkPolicyOwnership", false)) {
              assertTrue(params.getBool("checkOnly", false));
              assertNull(params.get("latestVersionMergePolicy"));
              if (!core.equals(unsupported))
                result.add("latestVersionMergePolicyOwnerSupported", true);
              return result;
            }
            if (params.getBool("checkOnly", false)) {
              assertEquals(State.COMPLETED, active.state());
              result.add("indexUpgraded", !stall);
              return result;
            }
            String token = params.get("latestVersionMergePolicyOwner");
            assertNotNull(token);
            assertNotEquals(REQUEST, token);
            if (owner == null) owner = token;
            assertEquals(owner, token);
            boolean enable = "enable".equals(params.get("latestVersionMergePolicy"));
            if (enable) {
              if (core.equals(lostEnable)) throw lost;
            } else {
              restores.add(core);
              assertEquals(State.VALIDATED, active.state());
              if (changeLeader) {
                Replica replacement = first.getReplica("b");
                when(first.getLeader()).thenReturn(replacement);
              }
              if (core.equals(lostRestore)) throw lost;
            }
            result.add("latestVersionMergePolicyEnabled", enable);
            result.add("latestVersionMergePolicyChanged", !core.equals(preexisting));
            return result;
          }
        };
    command.call(
        new AdminCmdContext(CollectionAction.UPGRADEINDEX, REQUEST),
        new ZkNodeProps("name", COLLECTION, "replicaConvergenceTimeoutSecs", "1"),
        results);
  }

  private Map<?, ?> shardResult(String name) {
    return (Map<?, ?>) ((Map<?, ?>) results.get("shardResults")).get(name);
  }

  private Map<?, ?> childResult(String name, String core) {
    return (Map<?, ?>) ((Map<?, ?>) shardResult(name).get("children")).get(core);
  }

  @Test
  public void testPreexistingProtectionSurvives() throws Exception {
    preexisting = "a";
    execute();
    assertEquals(List.of("a", "b", "c", "d"), writes);
    assertEquals(List.of("b", "c", "d"), restores);
    assertEquals("PREEXISTING", childResult("first", "a").get("policy"));
    assertEquals("RESTORED", childResult("first", "b").get("policy"));
    assertEquals("VALIDATED", childResult("first", "a").get("state"));
    assertEquals(List.of("a", "b"), shardResult("first").get("validatedReplicas"));
    assertEquals("COMPLETE", shardResult("first").get("cleanup"));
    assertNull(shardResult("first").get("policyOwner"));
  }

  @Test
  public void testUnsupportedLastWriterStopsBeforeFirstMutation() {
    unsupported = "d";
    SolrException failure = expectThrows(SolrException.class, this::execute);
    assertEquals(400, failure.code());
    assertNull(owner);
    assertTrue(writes.isEmpty());
    assertTrue(restores.isEmpty());
    assertEquals("PENDING", shardResult("first").get("phase"));
    assertEquals("UNTOUCHED", childResult("first", "a").get("policy"));
  }

  @Test
  public void testEnableReplyLostBeforeDispatch() {
    lostEnable = "b";
    assertSame(lost, expectThrows(SolrException.class, this::execute).getCause());
    assertTrue(writes.isEmpty());
    assertTrue(restores.isEmpty());
    assertEquals("PROTECT", shardResult("first").get("phase"));
    assertEquals("OWNED", childResult("first", "a").get("policy"));
    assertEquals("UNKNOWN", childResult("first", "b").get("policy"));
    assertEquals("PENDING", childResult("first", "a").get("state"));
    assertEquals(owner, shardResult("first").get("policyOwner"));
  }

  @Test
  public void testDispatchThrowsAfterTrackerAllocatesId() {
    lostSubmit = "a";
    assertSame(lost, expectThrows(SolrException.class, this::execute).getCause());
    assertEquals(List.of("a"), writes);
    assertTrue(restores.isEmpty());
    assertTrue(dispatched.startsWith(REQUEST));
    assertEquals(dispatched, childResult("first", "a").get("id"));
    assertEquals("UNKNOWN", childResult("first", "a").get("state"));
    assertEquals("PENDING", childResult("first", "b").get("state"));
    assertEquals("DEFERRED", shardResult("first").get("cleanup"));
  }

  @Test
  public void testStatusLostAfterAcceptancePreservesPartialResults() {
    lostStatus = "c";
    assertSame(lost, expectThrows(SolrException.class, this::execute).getCause());
    assertEquals(List.of("a", "b", "c"), writes);
    assertEquals(List.of("a", "b"), restores);
    assertEquals("COMPLETE", shardResult("first").get("phase"));
    assertEquals("UPGRADE", shardResult("next").get("phase"));
    assertEquals("DEFERRED", shardResult("next").get("cleanup"));
    assertEquals("PENDING", shardResult("last").get("phase"));
    Map<?, ?> child = childResult("next", "c");
    assertTrue(dispatched.startsWith(REQUEST));
    assertEquals(dispatched, child.get("id"));
    assertEquals("c-node", child.get("node"));
    assertEquals("ACTIVE", child.get("lastConfirmed"));
    assertEquals("UNKNOWN", child.get("state"));
  }

  @Test
  public void testStalledConvergenceDefersRestoration() {
    stall = true;
    SolrException failure = expectThrows(SolrException.class, this::execute);
    assertTrue(failure.getCause().getMessage().contains("Timed out"));
    assertTrue(restores.isEmpty());
    assertEquals("CONVERGE", shardResult("first").get("phase"));
    assertEquals("PENDING", shardResult("first").get("validation"));
    assertEquals("COMPLETED", childResult("first", "b").get("state"));
    assertEquals("DEFERRED", shardResult("first").get("cleanup"));
  }

  @Test
  public void testCleanupFailureDoesNotEraseValidation() {
    lostRestore = "a";
    assertSame(lost, expectThrows(SolrException.class, this::execute).getCause());
    assertEquals(List.of("a", "b"), restores);
    assertEquals("CLEANUP", shardResult("first").get("phase"));
    assertEquals("VALIDATED", shardResult("first").get("validation"));
    assertEquals("FAILED", shardResult("first").get("cleanup"));
    assertEquals("UNKNOWN", childResult("first", "a").get("policy"));
    assertEquals("RESTORED", childResult("first", "b").get("policy"));
  }

  @Test
  public void testLeaderChangeDuringRestoreProtectsNextWriter() {
    changeLeader = true;
    expectThrows(SolrException.class, this::execute);
    assertEquals(List.of("a"), restores);
    assertEquals("FAILED", shardResult("first").get("cleanup"));
    assertEquals("OWNED", childResult("first", "b").get("policy"));
  }
}
