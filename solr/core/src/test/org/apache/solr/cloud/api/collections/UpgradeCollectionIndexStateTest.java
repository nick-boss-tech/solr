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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.client.solrj.cloud.SolrCloudManager;
import org.apache.solr.client.solrj.response.SolrResponseBase;
import org.apache.solr.cloud.api.collections.UpgradePlan.ShardPlan;
import org.apache.solr.cloud.api.collections.UpgradePlan.Target;
import org.apache.solr.cloud.api.collections.UpgradeShardState.Child;
import org.apache.solr.cloud.api.collections.UpgradeShardState.Phase;
import org.apache.solr.cloud.api.collections.UpgradeShardState.Policy;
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
  private final List<String> enables = new ArrayList<>();
  private final List<String> checks = new ArrayList<>();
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
  private boolean changeLeaderAfterPreflight;
  private String stalledCore;
  private String riskyCore;
  private String missingRiskReply;
  private String unknownFieldCore;
  private boolean acknowledgeRisk;
  private boolean inspectOnly;
  private final List<String> riskChecks = new ArrayList<>();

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
    when(state.getLiveNodes())
        .thenReturn(Set.of("a-node", "b-node", "c-node", "d-node", "t-node", "p-node"));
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
    var executor =
        new UpgradeShardExecutor(context) {
          @Override
          NamedList<Object> send(
              AdminCmdContext cmd, Target replica, ModifiableSolrParams params, Child child) {
            String core = replica.coreName();
            if (child != null) {
              assertEquals(acknowledgeRisk, params.getBool("acknowledgeCopyFieldRisk", false));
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
            if (params.getBool("checkCopyFieldRisk", false)) {
              assertTrue(params.getBool("checkOnly", false));
              riskChecks.add(core);
              if (!core.equals(missingRiskReply)) {
                result.add("copyFieldRiskChecked", true);
                result.add(
                    "copyFieldRisks",
                    core.equals(riskyCore)
                        ? List.of("dv -> dest")
                        : core.equals(unknownFieldCore)
                            ? List.of("Unknown current schema field: old_field")
                            : List.of());
                result.add("indexUpgraded", false);
                result.add("schemaIdentity", "loaded-schema-v1:" + core);
                result.add("schemaResource", "schema.xml");
                result.add("schemaIdentityComplete", false);
              }
              return result;
            }
            if (params.getBool("checkPolicyOwnership", false)) {
              assertTrue(params.getBool("checkOnly", false));
              assertNull(params.get("latestVersionMergePolicy"));
              if (changeLeaderAfterPreflight && core.equals("d")) {
                Replica replacement = first.getReplica("b");
                when(first.getLeader()).thenReturn(replacement);
              }
              if (!core.equals(unsupported))
                result.add("latestVersionMergePolicyOwnerSupported", true);
              return result;
            }
            if (params.getBool("checkOnly", false)) {
              assertEquals(State.COMPLETED, active.state());
              checks.add(core);
              result.add("indexUpgraded", !core.equals(stalledCore));
              return result;
            }
            String token = params.get("latestVersionMergePolicyOwner");
            assertNotNull(token);
            assertNotEquals(REQUEST, token);
            if (owner == null) owner = token;
            assertEquals(owner, token);
            boolean enable = "enable".equals(params.get("latestVersionMergePolicy"));
            if (enable) {
              enables.add(core);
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
    var message = new HashMap<String, Object>();
    message.put("name", COLLECTION);
    message.put("replicaConvergenceTimeoutSecs", "1");
    message.put("acknowledgeCopyFieldRisk", acknowledgeRisk);
    message.put("checkOnly", inspectOnly);
    new UpgradeCollectionIndexCmd(executor)
        .call(
            new AdminCmdContext(CollectionAction.UPGRADEINDEX, REQUEST),
            new ZkNodeProps(message),
            results);
  }

  @Test
  public void testReadOnlyReportsEveryWriterAndIncompleteIdentity() throws Exception {
    inspectOnly = true;
    riskyCore = "d";
    execute();
    assertEquals(List.of("a", "b", "c", "d"), riskChecks);
    assertTrue(enables.isEmpty());
    assertTrue(writes.isEmpty());
    assertEquals(Boolean.FALSE, results.get("planAcknowledgmentAvailable"));
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> inspections =
        (List<Map<String, Object>>) results.get("writerInspections");
    assertEquals(4, inspections.size());
    assertEquals("loaded-schema-v1:d", inspections.getLast().get("schemaIdentity"));
    assertEquals(Boolean.FALSE, inspections.getLast().get("schemaIdentityComplete"));
    assertEquals(List.of("dv -> dest"), inspections.getLast().get("copyFieldRisks"));
  }

  @Test
  public void testReadOnlyRefusesMissingWriterIdentity() {
    inspectOnly = true;
    missingRiskReply = "d";
    var failure = expectThrows(SolrException.class, this::execute);
    assertTrue(failure.getMessage().contains("Cannot inspect schema identity"));
    assertTrue(enables.isEmpty());
    assertTrue(writes.isEmpty());
  }

  @Test
  public void testRiskOnLastWriterStopsBeforeAnyShardChanges() {
    riskyCore = "d";
    SolrException failure = expectThrows(SolrException.class, this::execute);
    assertTrue(failure.getMessage().contains("dv -> dest"));
    assertEquals(List.of("a", "b", "c", "d"), riskChecks);
    assertTrue(enables.isEmpty());
    assertTrue(writes.isEmpty());
  }

  @Test
  public void testMissingRiskReplyCannotBeAcknowledged() {
    missingRiskReply = "d";
    acknowledgeRisk = true;
    SolrException failure = expectThrows(SolrException.class, this::execute);
    assertTrue(failure.getMessage().contains("Cannot inspect copy-field risk"));
    assertTrue(enables.isEmpty());
    assertTrue(writes.isEmpty());
  }

  @Test
  public void testUnknownSchemaFieldCannotBeAcknowledged() {
    unknownFieldCore = "d";
    acknowledgeRisk = true;
    SolrException failure = expectThrows(SolrException.class, this::execute);
    assertTrue(failure.getMessage().contains("Incomplete copy-field inspection"));
    assertTrue(enables.isEmpty());
    assertTrue(writes.isEmpty());
  }

  @Test
  public void testAcknowledgedRiskReachesEachChild() throws Exception {
    riskyCore = "d";
    acknowledgeRisk = true;
    execute();
    assertEquals(List.of("a", "b", "c", "d"), riskChecks);
    assertEquals(List.of("a", "b", "c", "d"), writes);
  }

  private Map<?, ?> shardResult(String name) {
    return (Map<?, ?>) ((Map<?, ?>) results.get("shardResults")).get(name);
  }

  private Map<?, ?> childResult(String name, String core) {
    return (Map<?, ?>) ((Map<?, ?>) shardResult(name).get("children")).get(core);
  }

  @Test
  public void testWritersRunLeaderFirstButConvergenceChecksEveryCopy() throws Exception {
    Replica leader = first.getReplica("b");
    Replica follower = first.getReplica("a");
    Replica tlog = replicatingFollower("t", Replica.Type.TLOG);
    Replica pull = replicatingFollower("p", Replica.Type.PULL);
    when(first.getLeader()).thenReturn(leader);
    when(first.getReplicas()).thenReturn(List.of(tlog, follower, pull, leader));
    execute();
    assertEquals(List.of("b", "a", "c", "d"), enables);
    assertEquals(enables, writes);
    assertEquals(writes, restores);
    assertEquals(List.of("t", "a", "p", "b", "c", "d"), checks);
    assertEquals(List.of("t", "a", "p", "b"), shardResult("first").get("validatedReplicas"));
    assertEquals(
        List.of("b", "a"),
        new ArrayList<>(((Map<?, ?>) shardResult("first").get("children")).keySet()));
  }

  private static Replica replicatingFollower(String name, Replica.Type type) {
    return new Replica(
        name,
        name + "-node",
        COLLECTION,
        "first",
        name,
        Replica.State.ACTIVE,
        type,
        Map.of("base_url", "http://localhost:8983/solr"));
  }

  @Test
  public void testCleanupInProgressIsNotTerminalFailure() {
    ShardPlan plan = ShardPlan.create(first);
    var shard = new UpgradeShardState(plan, "owner");
    for (Target writer : plan.writers()) {
      Child child = shard.child(writer);
      child.policy = Policy.OWNED;
      child.completed();
    }
    shard.validated();
    shard.child(plan.writers().getFirst()).policy = Policy.RESTORED;
    var running = shard.result(/* terminal= */ false);
    assertEquals("CLEANUP", running.get("phase"));
    assertEquals("VALIDATED", running.get("validation"));
    assertEquals("IN_PROGRESS", running.get("cleanup"));
    assertEquals("owner", running.get("policyOwner"));
    assertEquals("FAILED", shard.result(/* terminal= */ true).get("cleanup"));
    shard.child(plan.writers().getLast()).policy = Policy.RESTORED;
    shard.phase = Phase.COMPLETE;
    var done = shard.result(/* terminal= */ true);
    assertEquals("COMPLETE", done.get("cleanup"));
    assertNull(done.get("policyOwner"));
    assertEquals("IN_PROGRESS", running.get("cleanup"));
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
  public void testLeaderChangeAfterLastProbeStopsBeforeProtection() {
    changeLeaderAfterPreflight = true;
    SolrException failure = expectThrows(SolrException.class, this::execute);
    assertTrue(failure.getMessage().contains("topology changed"));
    assertTrue(enables.isEmpty());
    assertTrue(writes.isEmpty());
    assertEquals("PENDING", shardResult("first").get("phase"));
    assertEquals("NOT_REQUIRED", shardResult("first").get("cleanup"));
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
    assertEquals("NOT_REQUIRED", shardResult("last").get("cleanup"));
    assertEquals("UNTOUCHED", childResult("last", "d").get("policy"));
    assertEquals(owner, shardResult("next").get("policyOwner"));
    assertNull(shardResult("next").get("validatedReplicas"));
    Map<?, ?> child = childResult("next", "c");
    assertTrue(dispatched.startsWith(REQUEST));
    assertEquals(dispatched, child.get("id"));
    assertEquals("c-node", child.get("node"));
    assertEquals("ACTIVE", child.get("lastConfirmed"));
    assertEquals("UNKNOWN", child.get("state"));
  }

  @Test
  public void testStalledConvergenceDefersRestoration() {
    stalledCore = "b";
    SolrException failure = expectThrows(SolrException.class, this::execute);
    assertTrue(failure.getCause().getMessage().contains("Timed out"));
    assertTrue(restores.isEmpty());
    assertEquals("CONVERGE", shardResult("first").get("phase"));
    assertEquals("PENDING", shardResult("first").get("validation"));
    assertEquals("COMPLETED", childResult("first", "b").get("state"));
    assertEquals("DEFERRED", shardResult("first").get("cleanup"));
  }

  @Test
  public void testPendingPullFollowerAloneDefersCleanup() {
    List<Replica> copies = new ArrayList<>(first.getReplicas());
    copies.add(replicatingFollower("p", Replica.Type.PULL));
    when(first.getReplicas()).thenReturn(copies);
    stalledCore = "p";
    SolrException failure = expectThrows(SolrException.class, this::execute);
    assertEquals(
        "Timed out waiting for upgraded replicas in shard first: [p]",
        failure.getCause().getMessage());
    assertEquals(List.of("a", "b"), writes);
    assertEquals(List.of("a", "b", "p"), checks);
    assertTrue(restores.isEmpty());
    assertEquals("DEFERRED", shardResult("first").get("cleanup"));
    assertEquals("PENDING", shardResult("next").get("phase"));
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
