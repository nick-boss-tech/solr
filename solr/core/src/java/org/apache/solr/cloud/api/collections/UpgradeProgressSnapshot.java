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

import java.util.Objects;

/** A bounded operation-specific observation; it is not a recovery or ownership record. */
public final class UpgradeProgressSnapshot {
  public enum Mode {
    DISTRIBUTED,
    OVERSEER
  }

  /** Identity of the running tracker and, for Overseer, its election epoch. */
  public record Generation(Mode mode, long creationZxid, String overseerId) {
    public Generation {
      Objects.requireNonNull(mode);
      if (creationZxid == 0
          || (mode == Mode.OVERSEER && (overseerId == null || overseerId.isBlank()))
          || (overseerId != null && overseerId.length() > 512)
          || (mode == Mode.DISTRIBUTED && overseerId != null)) {
        throw new IllegalArgumentException("Invalid running task generation");
      }
    }
  }

  public enum Phase {
    PENDING,
    PROTECT,
    UPGRADE,
    CONVERGE,
    CLEANUP,
    COMPLETE
  }

  /** A null pending count means it has not been established, not that it is zero. */
  public record Value(
      Generation generation,
      long sequence,
      String shard,
      Phase phase,
      Integer pendingReplicas) {
    public Value {
      Objects.requireNonNull(generation);
      Objects.requireNonNull(phase);
      if (sequence < 1 || shard == null || shard.isBlank() || shard.length() > 128) {
        throw new IllegalArgumentException("Invalid progress observation");
      }
      if (pendingReplicas != null
          && (pendingReplicas < 0 || phase != Phase.CONVERGE)) {
        throw new IllegalArgumentException("Invalid pending replica count");
      }
    }
  }

  private final Generation generation;
  private Value current;

  public UpgradeProgressSnapshot(Generation generation) {
    this.generation = Objects.requireNonNull(generation);
  }

  /** Only a changed observation advances the sequence; it is not a heartbeat. */
  public synchronized Value record(String shard, Phase phase, Integer pendingReplicas) {
    Value candidate =
        new Value(generation, current == null ? 1 : current.sequence(), shard, phase, pendingReplicas);
    if (current != null
        && current.shard().equals(shard)
        && current.phase() == phase
        && Objects.equals(current.pendingReplicas(), pendingReplicas)) {
      return current;
    }
    current =
        current == null
            ? candidate
            : new Value(generation, Math.addExact(current.sequence(), 1), shard, phase, pendingReplicas);
    return current;
  }

  public synchronized Value current() {
    return current;
  }
}
