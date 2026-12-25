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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.solr.cloud.api.collections.UpgradePlan.ShardPlan;
import org.apache.solr.cloud.api.collections.UpgradePlan.Target;
import org.apache.solr.common.util.SimpleOrderedMap;

/** Bounded to one entry per writer. Only the executing command mutates this state. */
final class UpgradeShardState {
  enum Phase {
    PENDING,
    PROTECT,
    UPGRADE,
    CONVERGE,
    CLEANUP,
    COMPLETE
  }

  enum Policy {
    UNTOUCHED,
    UNKNOWN,
    PREEXISTING,
    OWNED,
    RESTORED
  }

  enum State {
    PENDING,
    DISPATCHED,
    ACTIVE,
    UNKNOWN,
    COMPLETED,
    VALIDATED
  }

  static final class Child {
    private final String node;
    private String id;
    private State lastConfirmed = State.PENDING;
    private boolean unknown;
    Policy policy = Policy.UNTOUCHED;

    Child(Target target) {
      node = target.nodeName();
    }

    void dispatched(String asyncId) {
      id = asyncId;
      lastConfirmed = State.DISPATCHED;
    }

    void accepted() {
      lastConfirmed = State.ACTIVE;
    }

    void completed() {
      lastConfirmed = State.COMPLETED;
    }

    void lost(String asyncId) {
      id = asyncId;
      unknown = true;
    }

    State state() {
      return unknown ? State.UNKNOWN : lastConfirmed;
    }

    private Map<String, String> result() {
      Map<String, String> result = new LinkedHashMap<>();
      result.put("node", node);
      if (id != null) result.put("id", id);
      result.put("state", state().name());
      if (unknown) result.put("lastConfirmed", lastConfirmed.name());
      result.put("policy", policy.name());
      return result;
    }
  }

  final ShardPlan plan;
  final String owner;
  private final Map<String, Child> children = new LinkedHashMap<>();
  Phase phase = Phase.PENDING;

  UpgradeShardState(ShardPlan plan, String owner) {
    this.plan = plan;
    this.owner = owner;
    for (Target writer : plan.writers()) {
      if (children.put(writer.coreName(), new Child(writer)) != null) {
        throw new IllegalArgumentException("Ambiguous upgrade core " + writer.coreName());
      }
    }
  }

  Child child(Target replica) {
    return children.get(replica.coreName());
  }

  /** Only called after successful checkOnly on every copy with stable topology. */
  void validated() {
    if (children.values().stream().anyMatch(child -> child.state() != State.COMPLETED)) {
      throw new IllegalStateException(
          "Cannot validate an incomplete upgrade of " + plan.shardName());
    }
    children.values().forEach(child -> child.lastConfirmed = State.VALIDATED);
    phase = Phase.CLEANUP;
  }

  List<Target> ownedWriters() {
    return plan.writers().stream()
        .filter(replica -> child(replica).policy == Policy.OWNED)
        .toList();
  }

  /** Only the command's final snapshot can infer failure from an unfinished cleanup. */
  SimpleOrderedMap<Object> result(boolean terminal) {
    var result = new SimpleOrderedMap<Object>();
    result.add("phase", phase.name());
    boolean validated = phase == Phase.CLEANUP || phase == Phase.COMPLETE;
    result.add("validation", validated ? "VALIDATED" : "PENDING");
    if (validated) {
      result.add("validatedReplicas", plan.replicas().stream().map(Target::coreName).toList());
    }
    boolean unresolved =
        children.values().stream()
            .anyMatch(c -> c.policy == Policy.UNKNOWN || c.policy == Policy.OWNED);
    if (unresolved) result.add("policyOwner", owner);
    result.add(
        "cleanup",
        switch (phase) {
          case COMPLETE -> "COMPLETE";
          case CLEANUP -> terminal ? "FAILED" : "IN_PROGRESS";
          default -> {
            if (!unresolved) yield "NOT_REQUIRED";
            yield terminal ? "DEFERRED" : "PENDING";
          }
        });
    Map<String, Object> outcomes = new LinkedHashMap<>();
    children.forEach((core, child) -> outcomes.put(core, child.result()));
    result.add("children", outcomes);
    return result;
  }
}
