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

import java.util.ArrayList;
import java.util.List;
import org.apache.solr.SolrTestCaseJ4;
import org.apache.solr.handler.admin.RewriteBatchWitness.Timing;
import org.apache.solr.handler.admin.RewriteBatchWitness.Write;
import org.junit.Test;

public class RewriteBatchWitnessTest extends SolrTestCaseJ4 {
  @Test
  public void testProgressAndOldTargetAreSeparate() {
    var trace = new RewriteBatchWitness("run", 5);
    trace.returned(0, 1, 10);
    trace.returned(1, 2, 20);
    trace.returned(2, 3, 30);
    trace.finished(40);
    trace.returned(3, 1, 50);
    trace.returned(4, 2, 60);
    trace.finished(70);
    Write hit = new Write("run", 4, 123, 11, 25);
    List<RewriteBatchWitness.Movement> samples = new ArrayList<>();
    assertEquals(Timing.MOVEMENT, trace.timing(hit, samples::add));
    assertEquals(List.of(new RewriteBatchWitness.Movement(0, 1, 1, 10, 15, 20, 30)), samples);
    assertTrue(trace.oldTargetProven(hit, 123));
    assertFalse(trace.oldTargetProven(hit, 124));
    assertFalse(trace.oldTargetProven(new Write("run", 2, 123, 11, 25), 123));
    assertEquals(Timing.CONTAINED, trace.timing(new Write("run", 4, 123, 11, 19)));
    assertEquals(Timing.CONTAINED, trace.timing(new Write("run", 4, 123, 11, 37)));
    assertEquals(Timing.NOT_PROVEN, trace.timing(new Write("run", 4, 123, 10, 25)));
    assertEquals(Timing.NOT_PROVEN, trace.timing(new Write("run", 4, 123, 11, 40)));
    assertEquals(Timing.NOT_PROVEN, trace.timing(new Write("run", 4, 123, 11, 55)));
    assertEquals(Timing.NOT_PROVEN, trace.timing(new Write("run", 4, 123, 71, 75)));
    assertEquals(Timing.UNKNOWN, trace.timing(new Write("run", 4, 123, 25, 11)));
    assertEquals(Timing.UNKNOWN, trace.timing(new Write("old", 4, 123, 11, 25)));
  }

  @Test
  public void testIncompleteAndCorruptTraces() {
    Write write = new Write("run", 2, 123, 11, 25);
    for (int[] invalid : new int[][] {{2, 2, 20}, {0, 2, 20}, {1, 1, 20}, {1, 2, 8}}) {
      var trace = new RewriteBatchWitness("run", 3);
      trace.returned(0, 1, 10);
      trace.returned(invalid[0], invalid[1], invalid[2]);
      trace.returned(2, 3, 30);
      trace.finished(40);
      assertEquals(Timing.UNKNOWN, trace.timing(write));
      assertFalse(trace.oldTargetProven(write, 123));
    }
    var trace = new RewriteBatchWitness("run", 3);
    trace.returned(0, 1, 10);
    trace.returned(1, 2, 20);
    trace.returned(2, 3, 30);
    assertEquals(Timing.UNKNOWN, trace.timing(write));
    trace.finished(40);
    trace.returned(3, 1, 50);
    assertEquals(Timing.UNKNOWN, trace.timing(write));
  }
}
