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

/**
 * Classifies observations using the observer's clock. Callers must validate each generation against
 * the authoritative running task before passing it here.
 */
final class UpgradeProgressObservation {
  enum State {
    UNKNOWN,
    OBSERVED,
    CHANGED,
    STALE
  }

  private final long staleAfterNanos;
  private UpgradeProgressSnapshot.Value last;
  private long lastChangeNanos;
  private long lastPollNanos;
  private boolean invalid;
  private boolean gap;

  UpgradeProgressObservation(long staleAfterNanos) {
    if (staleAfterNanos <= 0) throw new IllegalArgumentException("Invalid stale threshold");
    this.staleAfterNanos = staleAfterNanos;
  }

  /** STALE means unchanged across observations, not failed or safe to retry. */
  synchronized State observe(UpgradeProgressSnapshot.Value value, long nowNanos) {
    if (value == null) {
      gap = true;
      return State.UNKNOWN;
    }
    if (last == null || !last.generation().equals(value.generation())) {
      last = value;
      lastChangeNanos = lastPollNanos = nowNanos;
      invalid = false;
      gap = false;
      return State.OBSERVED;
    }
    final long sincePoll;
    final long sinceChange;
    try {
      sincePoll = Math.subtractExact(nowNanos, lastPollNanos);
      sinceChange = Math.subtractExact(nowNanos, lastChangeNanos);
    } catch (ArithmeticException overflow) {
      invalid = true;
      return State.UNKNOWN;
    }
    if (invalid || sincePoll < 0 || sinceChange < 0 || value.sequence() < last.sequence()) {
      invalid = true;
      return State.UNKNOWN;
    }
    if (value.sequence() == last.sequence() && !Objects.equals(value, last)) {
      invalid = true;
      return State.UNKNOWN;
    }
    if (gap) {
      last = value;
      lastChangeNanos = lastPollNanos = nowNanos;
      gap = false;
      return State.OBSERVED;
    }
    lastPollNanos = nowNanos;
    if (value.sequence() > last.sequence()) {
      last = value;
      lastChangeNanos = nowNanos;
      return State.CHANGED;
    }
    return sinceChange >= staleAfterNanos ? State.STALE : State.OBSERVED;
  }
}
