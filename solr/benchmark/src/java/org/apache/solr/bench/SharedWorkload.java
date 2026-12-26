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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SplittableRandom;

/** Seeded benchmark inputs and reference answers, with no Solr query or indexing dependency. */
public final class SharedWorkload {
  private static final long BASE_MILLIS = Instant.parse("2020-01-01T00:00:00Z").toEpochMilli();

  private SharedWorkload() {}

  public record Spec(
      int documents,
      int cardinality,
      int selected,
      int skewPercent,
      int deletes,
      int requestedSegments,
      long seed,
      String locale,
      String zone) {
    public Spec {
      if (documents < 1
          || cardinality < 1
          || cardinality > documents
          || selected < 0
          || selected > documents
          || skewPercent < 0
          || skewPercent > 100
          || deletes < 0
          || deletes > documents
          || requestedSegments < 1
          || requestedSegments > documents) {
        throw new IllegalArgumentException("invalid workload dimensions");
      }
      if (!locale.equals("en-US") && !locale.equals("fr-FR")) {
        throw new IllegalArgumentException("supported locales: en-US, fr-FR");
      }
      ZoneId.of(zone);
    }
  }

  public record DateInput(String kind, String input, String expected) {}

  public record Row(
      int id,
      boolean selected,
      String key,
      double observation,
      Long orderedMillis,
      Long shuffledMillis,
      boolean deleted,
      int requestedSegment,
      DateInput date) {}

  public record Bucket(String key, int count, double variance, double stddev) {}

  /** The values returned by a terms facet sorted on standard deviation. */
  public record StddevBucket(String key, long count, double stddev) {}

  /** Independent data generation. Key cardinality is guaranteed before deletions. */
  public static List<Row> generate(Spec spec) {
    boolean[] selected = choose(spec.documents(), spec.selected(), spec.seed() ^ 0x145L);
    boolean[] deleted = choose(spec.documents(), spec.deletes(), spec.seed() ^ 0x872L);
    SplittableRandom keys = new SplittableRandom(spec.seed() ^ 0x354L);
    List<Long> times = new ArrayList<>();
    for (int i = 0; i < spec.documents(); i++) {
      if (i % 11 != 0) times.add(BASE_MILLIS + 1000L * i);
    }
    List<Long> shuffled = new ArrayList<>(times);
    shuffle(shuffled, new SplittableRandom(spec.seed() ^ 0x981L));
    int timeIndex = 0;
    List<Row> rows = new ArrayList<>(spec.documents());
    for (int i = 0; i < spec.documents(); i++) {
      int key =
          i < spec.cardinality()
              ? i
              : keys.nextInt(100) < spec.skewPercent() ? 0 : keys.nextInt(spec.cardinality());
      boolean hasTime = i % 11 != 0;
      Long ordered = hasTime ? times.get(timeIndex) : null;
      Long disordered = hasTime ? shuffled.get(timeIndex++) : null;
      rows.add(
          new Row(
              i,
              selected[i],
              String.format(Locale.ROOT, "k%06d", key),
              1 + (i % 19),
              ordered,
              disordered,
              deleted[i],
              (int) ((long) i * spec.requestedSegments() / spec.documents()),
              date(i, spec)));
    }
    return List.copyOf(rows);
  }

  private static boolean[] choose(int size, int count, long seed) {
    List<Integer> ids = new ArrayList<>(size);
    for (int i = 0; i < size; i++) ids.add(i);
    shuffle(ids, new SplittableRandom(seed));
    boolean[] chosen = new boolean[size];
    for (int i = 0; i < count; i++) chosen[ids.get(i)] = true;
    return chosen;
  }

  private static <T> void shuffle(List<T> values, SplittableRandom random) {
    for (int i = values.size() - 1; i > 0; i--) {
      int other = random.nextInt(i + 1);
      T previous = values.get(i);
      values.set(i, values.get(other));
      values.set(other, previous);
    }
  }

  private static DateInput date(int id, Spec spec) {
    ZoneId zone = ZoneId.of(spec.zone());
    Locale locale = Locale.forLanguageTag(spec.locale());
    // Expected instants come from the known source dates, not the Solr date parser.
    return switch (id % 8) {
      case 0 -> new DateInput("offset", "2020-01-02T05:04:05+02:00", "2020-01-02T03:04:05Z");
      case 1 ->
          new DateInput(
              "slash-us",
              "01/02/2020",
              LocalDate.of(2020, 1, 2).atStartOfDay(zone).toInstant().toString());
      case 2 ->
          new DateInput(
              "late",
              "2020-02-03",
              LocalDate.of(2020, 2, 3).atStartOfDay(zone).toInstant().toString());
      case 3 ->
          new DateInput(
              "ambiguous-first-us",
              "02/01/2020",
              LocalDate.of(2020, 2, 1).atStartOfDay(zone).toInstant().toString());
      case 4 -> new DateInput("invalid", "not-a-date", "UNCHANGED");
      case 5 -> new DateInput("pretyped", "2020-01-03T00:00:00Z", "2020-01-03T00:00:00Z");
      case 6 ->
          new DateInput(
              "locale",
              DateTimeFormatter.ofPattern("dd MMMM uuuu", locale).format(LocalDate.of(2020, 1, 2)),
              LocalDate.of(2020, 1, 2).atStartOfDay(zone).toInstant().toString());
      default ->
          new DateInput(
              "lenient-overflow",
              "2020-02-30",
              LocalDate.of(2020, 3, 1).atStartOfDay(zone).toInstant().toString());
    };
  }

  /**
   * Terms facet reference for live selected rows, ordered by sample standard deviation then key.
   */
  public static List<Bucket> facetReference(List<Row> rows) {
    Map<String, List<Double>> values = new HashMap<>();
    for (Row row : rows) {
      if (!row.deleted() && row.selected()) {
        values.computeIfAbsent(row.key(), ignored -> new ArrayList<>()).add(row.observation());
      }
    }
    List<Bucket> result = new ArrayList<>();
    for (Map.Entry<String, List<Double>> entry : values.entrySet()) {
      List<Double> sample = entry.getValue();
      double mean = sample.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
      double squared = 0;
      for (double value : sample) squared += (value - mean) * (value - mean);
      double variance = sample.size() < 2 ? 0 : squared / (sample.size() - 1);
      result.add(new Bucket(entry.getKey(), sample.size(), variance, Math.sqrt(variance)));
    }
    result.sort(Comparator.comparingDouble(Bucket::stddev).reversed().thenComparing(Bucket::key));
    return List.copyOf(result);
  }

  /**
   * Inclusive range reference for the selected tenant; null timestamps and deletes are excluded.
   */
  public static List<Integer> rangeReference(
      List<Row> rows, long lower, long upper, boolean shuffled) {
    List<Integer> ids = new ArrayList<>();
    for (Row row : rows) {
      Long value = shuffled ? row.shuffledMillis() : row.orderedMillis();
      if (!row.deleted() && row.selected() && value != null && value >= lower && value <= upper) {
        ids.add(row.id());
      }
    }
    ids.sort(Integer::compareTo);
    return List.copyOf(ids);
  }

  public static List<Integer> missingReference(List<Row> rows) {
    List<Integer> ids = new ArrayList<>();
    for (Row row : rows) {
      if (!row.deleted() && row.selected() && row.orderedMillis() == null) ids.add(row.id());
    }
    ids.sort(Integer::compareTo);
    return List.copyOf(ids);
  }

  /** Throws on any missing, extra, reordered or numerically different bucket. */
  public static void compareBuckets(List<Bucket> expected, List<Bucket> actual, double tolerance) {
    if (tolerance < 0 || !Double.isFinite(tolerance) || expected.size() != actual.size()) {
      throw new IllegalArgumentException("bucket size or tolerance mismatch");
    }
    for (int i = 0; i < expected.size(); i++) {
      Bucket e = expected.get(i), a = actual.get(i);
      if (!e.key().equals(a.key())
          || e.count() != a.count()
          || !Double.isFinite(a.variance())
          || !Double.isFinite(a.stddev())
          || Math.abs(e.variance() - a.variance()) > tolerance
          || Math.abs(e.stddev() - a.stddev()) > tolerance) {
        throw new IllegalArgumentException(
            "first different bucket at " + i + ": " + e + " != " + a);
      }
    }
  }

  /**
   * Match independent values by key, then validate order using the returned statistics. This avoids
   * treating rounding differences between independent variance formulas as an ordering failure.
   */
  public static void compareStddevBuckets(
      List<Bucket> expected, List<StddevBucket> actual, double tolerance) {
    if (tolerance < 0 || !Double.isFinite(tolerance) || expected.size() != actual.size()) {
      throw new IllegalArgumentException("bucket size or tolerance mismatch");
    }
    Map<String, Bucket> remaining = new HashMap<>();
    for (Bucket bucket : expected) {
      if (remaining.put(bucket.key(), bucket) != null || !Double.isFinite(bucket.stddev())) {
        throw new IllegalArgumentException("invalid reference bucket: " + bucket);
      }
    }
    StddevBucket previous = null;
    for (StddevBucket bucket : actual) {
      Bucket reference = remaining.remove(bucket.key());
      if (reference == null
          || reference.count() != bucket.count()
          || !Double.isFinite(bucket.stddev())
          || Math.abs(reference.stddev() - bucket.stddev()) > tolerance) {
        throw new IllegalArgumentException(
            "different bucket: " + bucket + " expected=" + reference);
      }
      if (previous != null) {
        int cmp = Double.compare(previous.stddev(), bucket.stddev());
        if (cmp < 0 || (cmp == 0 && previous.key().compareTo(bucket.key()) > 0)) {
          throw new IllegalArgumentException(
              "incorrect bucket order: " + previous + " then " + bucket);
        }
      }
      previous = bucket;
    }
    if (!remaining.isEmpty())
      throw new IllegalArgumentException("missing buckets: " + remaining.keySet());
  }

  public static String recordsTsv(List<Row> rows) {
    StringBuilder text =
        new StringBuilder(
            "id\tselected\tkey\tobservation\tordered_ms\tshuffled_ms\tdeleted\trequested_segment"
                + "\tdate_kind\tdate_input\tdate_expected\n");
    for (Row row : rows) {
      text.append(row.id())
          .append('\t')
          .append(row.selected())
          .append('\t')
          .append(row.key())
          .append('\t')
          .append(row.observation())
          .append('\t')
          .append(row.orderedMillis())
          .append('\t')
          .append(row.shuffledMillis())
          .append('\t')
          .append(row.deleted())
          .append('\t')
          .append(row.requestedSegment())
          .append('\t')
          .append(row.date().kind())
          .append('\t')
          .append(row.date().input())
          .append('\t')
          .append(row.date().expected())
          .append('\n');
    }
    return text.toString();
  }

  public static String digest(String text) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Writes a deterministic preset; pass the full checked-out revision explicitly. */
  public static void main(String[] args) throws IOException {
    if (args.length != 4 && args.length != 12)
      throw new IllegalArgumentException(
          "usage: tiny|large output-dir seed revision OR custom output-dir seed revision docs"
              + " cardinality selected skew deletes segments locale zone");
    long seed = Long.parseLong(args[2]);
    Spec spec =
        switch (args[0]) {
          case "tiny" -> {
            if (args.length != 4) throw new IllegalArgumentException("tiny takes four arguments");
            yield new Spec(8, 3, 4, 25, 1, 2, seed, "en-US", "UTC");
          }
          case "large" -> {
            if (args.length != 4) throw new IllegalArgumentException("large takes four arguments");
            yield new Spec(50000, 1000, 5000, 70, 1000, 4, seed, "en-US", "UTC");
          }
          case "custom" -> {
            if (args.length != 12)
              throw new IllegalArgumentException("custom requires all dimensions");
            yield new Spec(
                Integer.parseInt(args[4]),
                Integer.parseInt(args[5]),
                Integer.parseInt(args[6]),
                Integer.parseInt(args[7]),
                Integer.parseInt(args[8]),
                Integer.parseInt(args[9]),
                seed,
                args[10],
                args[11]);
          }
          default -> throw new IllegalArgumentException("unknown preset");
        };
    List<Row> rows = generate(spec);
    String records = recordsTsv(rows);
    Path output = Path.of(args[1]);
    Files.createDirectories(output);
    Files.writeString(output.resolve("records.tsv"), records, StandardCharsets.UTF_8);
    StringBuilder buckets = new StringBuilder("key\tcount\tvariance\tstddev\n");
    for (Bucket bucket : facetReference(rows))
      buckets
          .append(bucket.key())
          .append('\t')
          .append(bucket.count())
          .append('\t')
          .append(bucket.variance())
          .append('\t')
          .append(bucket.stddev())
          .append('\n');
    Files.writeString(output.resolve("facet-reference.tsv"), buckets, StandardCharsets.UTF_8);
    long lower = BASE_MILLIS + 1000, upper = BASE_MILLIS + 4000;
    String ranges =
        "lower="
            + lower
            + "\nupper="
            + upper
            + "\nordered="
            + rangeReference(rows, lower, upper, false)
            + "\nshuffled="
            + rangeReference(rows, lower, upper, true)
            + "\nordered_boundary="
            + rangeReference(rows, lower, lower, false)
            + "\nshuffled_boundary="
            + rangeReference(rows, lower, lower, true)
            + "\nordered_broad="
            + rangeReference(rows, Long.MIN_VALUE, Long.MAX_VALUE, false)
            + "\nshuffled_broad="
            + rangeReference(rows, Long.MIN_VALUE, Long.MAX_VALUE, true)
            + "\nempty="
            + rangeReference(rows, Long.MAX_VALUE, Long.MAX_VALUE, false)
            + "\nmissing="
            + missingReference(rows)
            + "\n";
    Files.writeString(output.resolve("range-reference.txt"), ranges, StandardCharsets.UTF_8);
    String manifest =
        "revision="
            + args[3]
            + "\npreset="
            + args[0]
            + "\nspec="
            + spec
            + "\nrecords_sha256="
            + digest(records)
            + "\nfacet_sha256="
            + digest(buckets.toString())
            + "\nrange_sha256="
            + digest(ranges)
            + "\n"
            + "format_order=uuuu-MM-dd'T'HH:mm:ssXXX,MM/dd/uuuu,dd/MM/uuuu,uuuu-MM-dd,dd MMMM"
            + " uuuu\n"
            + "requested_segments_are_not_realized_segments=true\n";
    Files.writeString(output.resolve("manifest.txt"), manifest, StandardCharsets.UTF_8);
    System.out.print(manifest);
  }
}
