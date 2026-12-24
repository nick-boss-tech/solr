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

/**
 * Bounded, per-run trace for the leader of a single pass over an all-live, all-old index. One
 * producer records returned re-add attempts; the reader inspects it after terminal success. Each
 * ordinal in this fixture must be visited exactly once. No callbacks wait for the reader.
 */
final class RewriteBatchWitness {
  enum Timing {
    MOVEMENT,
    CONTAINED,
    NOT_PROVEN,
    UNKNOWN
  }

  record Write(
      String generation, int ordinal, long originalVersion, long sent, long acknowledged) {}

  /** Times are offsets from the first returned attempt in this batch. */
  record Movement(
      int firstOrdinal,
      int duringOrdinal,
      long sendNanos,
      long duringNanos,
      long ackNanos,
      long lastAttemptNanos,
      long endNanos) {}

  private final String generation;
  private final long[] attempts;
  private final long[] ends;
  private int count;
  private int batchStart;
  private boolean invalid;

  RewriteBatchWitness(String generation, int size) {
    this.generation = generation;
    attempts = new long[size];
    ends = new long[size];
  }

  synchronized void returned(int ordinal, int inBatch, long now) {
    if (ordinal != count
        || count >= attempts.length
        || inBatch != count - batchStart + 1
        || (count > 0 && now - (count == batchStart ? ends[count - 1] : attempts[count - 1]) < 0)) {
      invalid = true;
      return;
    }
    attempts[count++] = now;
  }

  synchronized void finished(long now) {
    if (batchStart == count || now == 0 || now - attempts[count - 1] <= 0) {
      invalid = true;
      return;
    }
    ends[count - 1] = now;
    batchStart = count;
  }

  private boolean complete(Write write) {
    return !invalid
        && count == attempts.length
        && count == batchStart
        && count > 0
        && generation.equals(write.generation())
        && write.ordinal() >= 0
        && write.ordinal() < count
        && write.acknowledged() - write.sent() > 0;
  }

  /**
   * Require a returned attempt strictly inside the write and another one after the acknowledgement,
   * in the same batch. A write fitting only inside a blocked finish or pause is weaker evidence.
   */
  synchronized Timing timing(Write write) {
    return timing(write, unused -> {});
  }

  synchronized Timing timing(Write write, java.util.function.Consumer<Movement> observe) {
    if (!complete(write)) return Timing.UNKNOWN;
    int first = 0;
    for (int i = 0; i < count; i++) {
      if (ends[i] == 0) continue;
      if (write.sent() - attempts[first] > 0 && ends[i] - write.acknowledged() > 0) {
        if (attempts[i] - write.acknowledged() > 0) {
          for (int j = first + 1; j < i; j++) {
            if (attempts[j] - write.sent() > 0 && write.acknowledged() - attempts[j] > 0) {
              long start = attempts[first];
              observe.accept(
                  new Movement(
                      first,
                      j,
                      write.sent() - start,
                      attempts[j] - start,
                      write.acknowledged() - start,
                      attempts[i] - start,
                      ends[i] - start));
              return Timing.MOVEMENT;
            }
          }
        }
        return Timing.CONTAINED;
      }
      first = i + 1;
    }
    return Timing.NOT_PROVEN;
  }

  /**
   * The caller checks the old segment in the pass reader, performs a successful exact-version
   * conditional write and rules out other writers and merges. Require a strictly earlier ordinal
   * still returning after the acknowledgement, so the rewrite could not have reached the target.
   */
  synchronized boolean oldTargetProven(Write write, long passVersion) {
    return complete(write)
        && passVersion > 1
        && write.originalVersion() == passVersion
        && write.ordinal() > 0
        && attempts[write.ordinal() - 1] - write.acknowledged() > 0;
  }
}
