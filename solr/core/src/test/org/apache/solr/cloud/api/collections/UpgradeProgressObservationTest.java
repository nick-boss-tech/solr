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

import static org.apache.solr.cloud.api.collections.UpgradeProgressObservation.State.CHANGED;
import static org.apache.solr.cloud.api.collections.UpgradeProgressObservation.State.OBSERVED;
import static org.apache.solr.cloud.api.collections.UpgradeProgressObservation.State.STALE;
import static org.apache.solr.cloud.api.collections.UpgradeProgressObservation.State.UNKNOWN;
import static org.apache.solr.cloud.api.collections.UpgradeProgressSnapshot.Mode.DISTRIBUTED;
import static org.apache.solr.cloud.api.collections.UpgradeProgressSnapshot.Mode.OVERSEER;
import static org.apache.solr.cloud.api.collections.UpgradeProgressSnapshot.Phase.CONVERGE;
import static org.apache.solr.cloud.api.collections.UpgradeProgressSnapshot.Phase.PROTECT;
import static org.apache.solr.cloud.api.collections.UpgradeProgressSnapshot.Phase.UPGRADE;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.apache.solr.SolrTestCase;
import org.apache.solr.cloud.api.collections.UpgradeProgressSnapshot.Generation;
import org.apache.solr.cloud.api.collections.UpgradeProgressSnapshot.Value;
import org.junit.Test;

/** Tests bounded progress and conservative observer-local staleness. */
public class UpgradeProgressObservationTest extends SolrTestCase {
  private final Generation first = new Generation(DISTRIBUTED, 101, null);

  @Test
  public void testOnlyAChangedSnapshotAdvancesAndZeroIsNotUnknown() {
    var progress = new UpgradeProgressSnapshot(first);
    assertNull(progress.current());
    Value protect = progress.record("shard1", PROTECT, null);
    assertEquals(1, protect.sequence());
    assertSame(protect, progress.record("shard1", PROTECT, null));
    Value converge = progress.record("shard1", CONVERGE, null);
    assertEquals(2, converge.sequence());
    assertNull(converge.pendingReplicas());
    Value completeSweep = progress.record("shard1", CONVERGE, 0);
    assertEquals(3, completeSweep.sequence());
    assertEquals(Integer.valueOf(0), completeSweep.pendingReplicas());
    assertSame(completeSweep, progress.current());
  }

  @Test
  public void testMissingDataBreaksTheObservationInterval() {
    var progress = new UpgradeProgressSnapshot(first);
    Value value = progress.record("shard1", UPGRADE, null);
    var observer = new UpgradeProgressObservation(10);
    assertEquals(UNKNOWN, observer.observe(null, 0));
    assertEquals(OBSERVED, observer.observe(value, 1));
    assertEquals(STALE, observer.observe(value, 11));
    assertEquals(UNKNOWN, observer.observe(null, 12));
    assertEquals(OBSERVED, observer.observe(value, 100));
    assertEquals(OBSERVED, observer.observe(value, 109));
    assertEquals(STALE, observer.observe(value, 110));
    assertEquals(CHANGED, observer.observe(progress.record("shard1", CONVERGE, null), 111));
  }

  @Test
  public void testRegressionAndConflictingSequenceStayUnknownUntilNewGeneration() {
    var observer = new UpgradeProgressObservation(10);
    Value newer = new Value(first, 2, "shard1", UPGRADE, null);
    Value older = new Value(first, 1, "shard1", PROTECT, null);
    assertEquals(OBSERVED, observer.observe(newer, 1));
    assertEquals(UNKNOWN, observer.observe(older, 2));
    assertEquals(UNKNOWN, observer.observe(null, 3));
    assertEquals(UNKNOWN, observer.observe(newer, 4));
    Generation next = new Generation(DISTRIBUTED, 102, null);
    Value replacement = new Value(next, 1, "shard1", PROTECT, null);
    assertEquals(OBSERVED, observer.observe(replacement, 5));
    assertEquals(UNKNOWN, observer.observe(new Value(next, 1, "shard1", UPGRADE, null), 6));
  }

  @Test
  public void testClockReversalAndOverflowAreUnknown() {
    Value value = new Value(first, 1, "shard1", PROTECT, null);
    var observer = new UpgradeProgressObservation(10);
    assertEquals(OBSERVED, observer.observe(value, 100));
    assertEquals(UNKNOWN, observer.observe(value, 99));
    assertEquals(UNKNOWN, observer.observe(value, 101));
    var overflow = new UpgradeProgressObservation(10);
    assertEquals(OBSERVED, overflow.observe(value, Long.MIN_VALUE));
    assertEquals(UNKNOWN, overflow.observe(value, Long.MAX_VALUE));
  }

  @Test
  public void testInvalidIdentityAndCountsCannotBecomeObservations() {
    expectThrows(IllegalArgumentException.class, () -> new Generation(DISTRIBUTED, 0, null));
    expectThrows(IllegalArgumentException.class, () -> new Generation(OVERSEER, 1, null));
    expectThrows(IllegalArgumentException.class, () -> new Generation(DISTRIBUTED, 1, "owner"));
    expectThrows(IllegalArgumentException.class, () -> new Value(first, 0, "shard1", PROTECT, null));
    expectThrows(IllegalArgumentException.class, () -> new Value(first, 1, "", PROTECT, null));
    expectThrows(IllegalArgumentException.class, () -> new Value(first, 1, "shard1", CONVERGE, -1));
    expectThrows(IllegalArgumentException.class, () -> new Value(first, 1, "shard1", UPGRADE, 0));
    expectThrows(IllegalArgumentException.class, () -> new UpgradeProgressObservation(0));
  }

  @Test
  public void testNewOverseerEpochStartsANewObservation() {
    Generation a = new Generation(OVERSEER, 42, "leader-a");
    Generation b = new Generation(OVERSEER, 42, "leader-b");
    var observer = new UpgradeProgressObservation(10);
    assertEquals(OBSERVED, observer.observe(new Value(a, 1, "shard1", UPGRADE, null), 1));
    assertEquals(STALE, observer.observe(new Value(a, 1, "shard1", UPGRADE, null), 11));
    assertEquals(OBSERVED, observer.observe(new Value(b, 1, "shard1", PROTECT, null), 12));
  }

  @Test
  public void testConcurrentChangedObservationsHaveDistinctSequences() throws Exception {
    var progress = new UpgradeProgressSnapshot(first);
    var start = new CountDownLatch(1);
    var pool = Executors.newFixedThreadPool(2);
    try {
      var a = pool.submit(() -> recordChanges(progress, start, "a"));
      var b = pool.submit(() -> recordChanges(progress, start, "b"));
      start.countDown();
      a.get(10, TimeUnit.SECONDS);
      b.get(10, TimeUnit.SECONDS);
      assertEquals(200, progress.current().sequence());
    } finally {
      pool.shutdownNow();
      assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
    }
  }

  private static Void recordChanges(
      UpgradeProgressSnapshot progress, CountDownLatch start, String prefix) throws Exception {
    assertTrue(start.await(10, TimeUnit.SECONDS));
    for (int i = 0; i < 100; i++) progress.record(prefix + i, PROTECT, null);
    return null;
  }
}
