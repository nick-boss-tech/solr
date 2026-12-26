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
package org.apache.solr.bench;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.apache.lucene.tests.util.LuceneTestCase;
import org.apache.solr.bench.SharedWorkload.Bucket;
import org.apache.solr.bench.SharedWorkload.DateInput;
import org.apache.solr.bench.SharedWorkload.Row;
import org.apache.solr.bench.SharedWorkload.Spec;
import org.apache.solr.bench.SharedWorkload.StddevBucket;
import org.junit.Test;

public class SharedWorkloadTest extends LuceneTestCase {
  private static final DateInput DATE = new DateInput("invalid", "bad", "UNCHANGED");

  @Test
  public void testHandCalculatedAnswersAndMismatch() {
    List<Row> rows =
        List.of(
            new Row(0, true, "a", 1, 10L, 40L, false, 0, DATE),
            new Row(1, true, "a", 3, 20L, 10L, false, 0, DATE),
            new Row(2, true, "b", 2, 30L, 20L, false, 1, DATE),
            new Row(3, true, "b", 4, 40L, 30L, false, 1, DATE),
            new Row(4, true, "a", 99, null, null, true, 1, DATE),
            new Row(5, true, "c", 6, null, null, false, 1, DATE));
    List<Bucket> expected =
        List.of(
            new Bucket("a", 2, 2, Math.sqrt(2)),
            new Bucket("b", 2, 2, Math.sqrt(2)),
            new Bucket("c", 1, 0, 0));
    SharedWorkload.compareBuckets(expected, SharedWorkload.facetReference(rows), 1e-12);
    List<Bucket> wrong = new ArrayList<>(expected);
    wrong.set(0, new Bucket("a", 3, 2, Math.sqrt(2)));
    expectThrows(
        IllegalArgumentException.class,
        () -> SharedWorkload.compareBuckets(expected, wrong, 1e-12));
    assertEquals(List.of(1, 2), SharedWorkload.rangeReference(rows, 20, 30, false));
    assertEquals(List.of(2, 3), SharedWorkload.rangeReference(rows, 20, 30, true));
    assertEquals(List.of(1), SharedWorkload.rangeReference(rows, 20, 20, false));
    assertEquals(List.of(), SharedWorkload.rangeReference(rows, 41, 50, false));
    assertEquals(List.of(5), SharedWorkload.missingReference(rows));
  }

  @Test
  public void testStddevComparisonHandlesRoundingAndChecksOrder() {
    List<Row> rows =
        List.of(
            new Row(0, true, "a", 1, null, null, false, 0, DATE),
            new Row(1, true, "a", 1, null, null, false, 0, DATE),
            new Row(2, true, "a", 2, null, null, false, 0, DATE),
            new Row(3, true, "b", 2, null, null, false, 0, DATE),
            new Row(4, true, "b", 2, null, null, false, 0, DATE),
            new Row(5, true, "b", 3, null, null, false, 0, DATE));
    List<Bucket> reference = SharedWorkload.facetReference(rows);
    assertEquals("b", reference.get(0).key()); // independent rounding changes this tie
    double tie = Math.sqrt(1.0 / 3.0);
    List<StddevBucket> ordered =
        List.of(new StddevBucket("a", 3, tie), new StddevBucket("b", 3, tie));
    SharedWorkload.compareStddevBuckets(reference, ordered, 1e-12);
    expectThrows(
        IllegalArgumentException.class,
        () ->
            SharedWorkload.compareStddevBuckets(
                reference, List.of(ordered.get(1), ordered.get(0)), 1e-12));
    expectThrows(
        IllegalArgumentException.class,
        () ->
            SharedWorkload.compareStddevBuckets(
                reference,
                List.of(new StddevBucket("a", 3, tie), new StddevBucket("a", 3, tie)),
                1e-12));
    List<Bucket> different = List.of(new Bucket("a", 3, 1, 1), new Bucket("b", 3, 4, 2));
    expectThrows(
        IllegalArgumentException.class,
        () ->
            SharedWorkload.compareStddevBuckets(
                different,
                List.of(new StddevBucket("a", 3, 1), new StddevBucket("b", 3, 2)),
                1e-12));
  }

  @Test
  public void testRepeatabilityAndDimensionInvariants() {
    Spec spec = new Spec(1000, 100, 200, 50, 20, 4, 42, "en-US", "UTC");
    List<Row> first = SharedWorkload.generate(spec);
    List<Row> again = SharedWorkload.generate(spec);
    assertEquals(first, again);
    assertEquals(
        SharedWorkload.digest(SharedWorkload.recordsTsv(first)),
        SharedWorkload.digest(SharedWorkload.recordsTsv(again)));
    assertEquals(SharedWorkload.facetReference(first), SharedWorkload.facetReference(again));
    assertEquals(
        SharedWorkload.rangeReference(first, 0, Long.MAX_VALUE, false),
        SharedWorkload.rangeReference(again, 0, Long.MAX_VALUE, false));
    assertEquals(200, first.stream().filter(Row::selected).count());
    assertEquals(20, first.stream().filter(Row::deleted).count());
    assertEquals(100, first.stream().map(Row::key).distinct().count());
    assertEquals(
        first.stream().map(Row::orderedMillis).filter(Objects::nonNull).sorted().toList(),
        first.stream().map(Row::shuffledMillis).filter(Objects::nonNull).sorted().toList());
    Spec changed = new Spec(1000, 100, 200, 50, 20, 4, 43, "en-US", "UTC");
    List<Row> different = SharedWorkload.generate(changed);
    assertNotEquals(
        first.stream().map(Row::selected).toList(), different.stream().map(Row::selected).toList());
    assertNotEquals(
        SharedWorkload.digest(SharedWorkload.recordsTsv(first)),
        SharedWorkload.digest(SharedWorkload.recordsTsv(different)));
    assertEquals(200, different.stream().filter(Row::selected).count());
    assertEquals(20, different.stream().filter(Row::deleted).count());
    assertEquals(100, different.stream().map(Row::key).distinct().count());
    Spec varied = new Spec(1000, 20, 200, 80, 40, 8, 42, "en-US", "UTC");
    List<Row> otherDimensions = SharedWorkload.generate(varied);
    assertEquals(
        first.stream().map(Row::selected).toList(),
        otherDimensions.stream().map(Row::selected).toList());
    assertEquals(
        first.stream().map(Row::shuffledMillis).toList(),
        otherDimensions.stream().map(Row::shuffledMillis).toList());
  }

  @Test
  public void testDateInputsCarryIndependentExpectations() {
    List<Row> rows = SharedWorkload.generate(new Spec(8, 3, 8, 0, 0, 1, 1, "en-US", "UTC"));
    assertEquals("2020-01-02T03:04:05Z", rows.get(0).date().expected());
    assertEquals("offset", rows.get(0).date().kind());
    assertEquals("slash-us", rows.get(1).date().kind());
    assertEquals("2020-01-02T00:00:00Z", rows.get(1).date().expected());
    assertEquals("2020-02-01T00:00:00Z", rows.get(3).date().expected());
    assertEquals("UNCHANGED", rows.get(4).date().expected());
    assertEquals("2020-03-01T00:00:00Z", rows.get(7).date().expected());
    List<Row> french =
        SharedWorkload.generate(new Spec(8, 3, 8, 0, 0, 1, 1, "fr-FR", "Europe/Paris"));
    assertEquals("2020-01-01T23:00:00Z", french.get(1).date().expected());
    assertNotEquals(rows.get(6).date().input(), french.get(6).date().input());
  }
}
