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

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.apache.solr.client.api.model.GetClusterCommandStatusResponse;
import org.apache.solr.client.api.model.GetClusterCommandStatusResponse.CommandStatus.RequestState;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.jetty.HttpJettySolrClient;
import org.apache.solr.client.solrj.request.ClusterApi;
import org.apache.solr.common.util.TimeSource;
import org.apache.solr.common.util.Utils;
import org.apache.solr.util.TimeOut;

/** Read-only upgrade status checks. The request budget must match the observer's timeout. */
record UpgradeStatusReader(Duration timeout, Duration requestTimeout) {
  UpgradeStatusReader {
    assertTrue("Invalid status request timeout", requestTimeout.isPositive());
    assertTrue("Request exceeds poll budget", timeout.compareTo(requestTimeout) >= 0);
  }

  /** Includes both terminal GETs and the independent JSON GET in the read count. */
  record Result(int reads, Object shardResults) {
    Map<?, ?> onlyShard(String name) {
      var shards = resultMap(shardResults);
      assertEquals(Set.of(name), shards.keySet());
      return resultMap(shards.get(name));
    }
  }

  static Map<?, ?> resultMap(Object value) {
    assertTrue("Expected an object, got " + value, value instanceof Map<?, ?>);
    return (Map<?, ?>) value;
  }

  static RequestState readStatus(SolrClient observer, String id) throws Exception {
    return readResponse(observer, id).status.state;
  }

  private static GetClusterCommandStatusResponse readResponse(SolrClient observer, String id)
      throws Exception {
    var result = new ClusterApi.GetClusterCommandStatus(id).process(observer);
    assertNull("Lookup error for " + id, result.error);
    assertNotNull("Missing status for " + id, result.status);
    assertNotNull("Missing state for " + id, result.status.state);
    if (result.status.state == RequestState.COMPLETED) {
      assertNotNull(
          "Missing upgrade result for " + id, result.unknownProperties().get("shardResults"));
    }
    return result;
  }

  static void assertStableShardResults(RequestState state, Object first, Object second) {
    assertEquals("Retained shard results changed", first, second);
    // A preflight failure has no shards. Later failures can include partial results.
    if (state == RequestState.COMPLETED) {
      var shards = resultMap(first);
      assertFalse("Missing shard results", shards.isEmpty());
      for (var shard : shards.values()) {
        assertTrue(resultMap(shard).get("validatedReplicas") instanceof List<?>);
      }
    }
  }

  boolean canStartRead(long remainingNanos) {
    return remainingNanos >= requestTimeout.toNanos();
  }

  Result await(HttpJettySolrClient observer, String id, RequestState expected) throws Exception {
    var deadline = new TimeOut(timeout, TimeSource.NANO_TIME);
    int reads = 0;
    while (canStartRead(deadline.timeLeft(NANOSECONDS))) {
      var first = readResponse(observer, id);
      reads++;
      assertTrue("Status read exceeded deadline for " + id, deadline.timeLeft(NANOSECONDS) > 0);
      var state = first.status.state;
      if (state == RequestState.COMPLETED || state == RequestState.FAILED) {
        assertEquals(id, expected, state);
        assertTrue(
            "No time for retained status read for " + id,
            canStartRead(deadline.timeLeft(NANOSECONDS)));
        var second = readResponse(observer, id);
        reads++;
        assertTrue("Retained read exceeded deadline for " + id, deadline.timeLeft(NANOSECONDS) > 0);
        assertEquals(id, expected, second.status.state);
        Object shards = first.unknownProperties().get("shardResults");
        assertStableShardResults(state, shards, second.unknownProperties().get("shardResults"));

        // Bypass generated paths and SolrJ parsing for the wire comparison.
        var url =
            URI.create(observer.getBaseURL()).resolve("/api/cluster/commands/" + id + "?wt=json");
        assertTrue("No time for JSON read for " + id, canStartRead(deadline.timeLeft(NANOSECONDS)));
        var response =
            observer
                .getHttpClient()
                .newRequest(url)
                .timeout(requestTimeout.toMillis(), TimeUnit.MILLISECONDS)
                .send();
        assertEquals(200, response.getStatus());
        var json = resultMap(Utils.fromJSON(response.getContent()));
        reads++;
        assertTrue("JSON read exceeded deadline for " + id, deadline.timeLeft(NANOSECONDS) > 0);
        assertNull("JSON lookup error for " + id, json.get("error"));
        var status = resultMap(json.get("status"));
        assertEquals(state.getKey(), status.get("state"));
        assertEquals(first.status.msg, status.get("msg"));
        assertEquals("JSON and generated client disagree", shards, json.get("shardResults"));
        return new Result(reads, shards);
      }
      assertTrue(
          "Unexpected state for " + id + ": " + state,
          state == RequestState.RUNNING || state == RequestState.SUBMITTED);
      // The status API has no completion signal. Bound the poll interval by the remaining time.
      long remaining = deadline.timeLeft(MILLISECONDS);
      if (remaining <= 0) break;
      deadline.sleep(Math.min(250, remaining));
    }
    throw new AssertionError("No terminal status for " + id);
  }
}
