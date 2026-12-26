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

import static org.apache.solr.SolrTestCaseJ4.assumeWorkingMockito;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.solr.SolrTestCase;
import org.apache.solr.client.api.model.PrepareCoreRecoveryRequestBody;
import org.apache.solr.cloud.CloudDescriptor;
import org.apache.solr.cloud.ZkController;
import org.apache.solr.cloud.ZkShardTerms;
import org.apache.solr.common.cloud.CollectionStatePredicate;
import org.apache.solr.common.cloud.DocCollection;
import org.apache.solr.common.cloud.DocRouter;
import org.apache.solr.common.cloud.PerReplicaStates;
import org.apache.solr.common.cloud.Replica;
import org.apache.solr.common.cloud.Slice;
import org.apache.solr.common.cloud.ZkStateReader;
import org.apache.solr.core.CoreContainer;
import org.apache.solr.core.CoreDescriptor;
import org.apache.solr.core.SolrCore;
import org.junit.BeforeClass;
import org.junit.Test;

/** Test-only Linux probe. Hold the same collection and change its PRS during one callback. */
public class CoreRecoveryPrsSnapshotProbeTest extends SolrTestCase {
  @BeforeClass
  public static void checkMockito() {
    assumeWorkingMockito();
  }

  @Test
  public void testStablePrsSnapshots() throws Exception {
    exercise(false);
  }

  @Test
  public void testPrsChangeDuringDecision() throws Exception {
    exercise(true);
  }

  private static Replica replica(String id) {
    return new Replica(
        id,
        id + "-node",
        "books",
        "shard1",
        id + "-core",
        Replica.State.DOWN,
        Replica.Type.NRT,
        Map.of(Replica.ReplicaStateProps.BASE_URL, "http://" + id + "-node/solr"));
  }

  private static PerReplicaStates prs(int version, Replica.State a, Replica.State b) {
    return new PerReplicaStates(
        "/collections/books/state.json",
        version,
        List.of(
            new PerReplicaStates.State("a", a, false, version).asString,
            new PerReplicaStates.State("b", b, false, version).asString,
            new PerReplicaStates.State("c", Replica.State.ACTIVE, true, 1).asString));
  }

  private static void exercise(boolean switchDuringCall) throws Exception {
    var a = replica("a");
    var b = replica("b");
    var slice = new Slice("shard1", Map.of("a", a, "b", b, "c", replica("c")), Map.of(), "books");
    var initial = prs(1, Replica.State.RECOVERING, Replica.State.DOWN);
    var middle = prs(2, Replica.State.ACTIVE, Replica.State.DOWN);
    var end = prs(3, Replica.State.ACTIVE, Replica.State.ACTIVE);
    var joint = prs(4, Replica.State.RECOVERING, Replica.State.ACTIVE);
    var collection =
        DocCollection.create(
            "books",
            Map.of("shard1", slice),
            Map.of(DocCollection.CollectionStateProps.PER_REPLICA_STATE, true),
            DocRouter.DEFAULT,
            1,
            Instant.EPOCH,
            () -> initial);
    assertTrue(collection.isPerReplicaState());
    assertSame(initial, collection.getPerReplicaStates());
    assertEquals(Replica.State.RECOVERING, a.getState());
    assertEquals(Replica.State.DOWN, b.getState());

    var container = mock(CoreContainer.class);
    var core = mock(SolrCore.class);
    var descriptor = mock(CoreDescriptor.class);
    var cloud = mock(CloudDescriptor.class);
    var controller = mock(ZkController.class);
    var reader = mock(ZkStateReader.class);
    var terms = mock(ZkShardTerms.class);
    when(container.isZooKeeperAware()).thenReturn(true);
    when(container.getCore("b-core")).thenReturn(core);
    when(container.getZkController()).thenReturn(controller);
    when(core.getCoreDescriptor()).thenReturn(descriptor);
    when(descriptor.getCloudDescriptor()).thenReturn(cloud);
    when(cloud.getCollectionName()).thenReturn("books");
    when(cloud.getShardId()).thenReturn("shard1");
    when(cloud.getCoreNodeName()).thenReturn("b");
    when(cloud.getLastPublished()).thenReturn(Replica.State.ACTIVE);
    when(controller.getZkStateReader()).thenReturn(reader);
    when(terms.registered("a")).thenReturn(false);

    // The unmodified handler looks up the terms between reading A and testing B.
    var armed = new AtomicBoolean();
    var visited = new AtomicBoolean();
    when(controller.getShardTerms("books", "shard1"))
        .thenAnswer(
            invocation -> {
              if (armed.compareAndSet(true, false)) {
                assertSame(initial, collection.getPerReplicaStates());
                collection.setPerReplicaStates(middle);
                assertEquals(Replica.State.ACTIVE, a.getState());
                assertEquals(Replica.State.DOWN, b.getState());
                collection.setPerReplicaStates(end);
              }
              return terms;
            });

    doAnswer(
            invocation -> {
              CollectionStatePredicate predicate = invocation.getArgument(3);
              var live = Set.of("a-node", "b-node", "c-node");
              assertFalse("B is still DOWN", predicate.matches(live, collection));
              if (switchDuringCall) {
                armed.set(true);
                boolean matched = predicate.matches(live, collection);
                assertFalse("The terms hook did not fire", armed.get());
                assertSame(end, collection.getPerReplicaStates());
                assertEquals(Replica.State.ACTIVE, a.getState());
                assertEquals(Replica.State.ACTIVE, b.getState());
                assertFalse("PRS mixed versions matched without a joint state", matched);
              } else {
                collection.setPerReplicaStates(middle);
                assertFalse("A has left RECOVERING", predicate.matches(live, collection));
                collection.setPerReplicaStates(end);
              }
              assertFalse("A and B are both ACTIVE", predicate.matches(live, collection));
              collection.setPerReplicaStates(joint);
              assertTrue("A RECOVERING with B ACTIVE", predicate.matches(live, collection));
              visited.set(true);
              return null;
            })
        .when(reader)
        .waitForState(
            eq("books"), anyLong(), eq(TimeUnit.MILLISECONDS), any(CollectionStatePredicate.class));

    var body = new PrepareCoreRecoveryRequestBody();
    body.coreNodeName = "a";
    body.state = "recovering";
    body.onlyIfLeaderActive = true;
    var api = new PrepareCoreRecovery(null, null, container, null);
    assertNotNull(api.prepareCoreRecovery("b-core", null, body));
    assertTrue("The complete predicate sequence must run", visited.get());
  }
}
