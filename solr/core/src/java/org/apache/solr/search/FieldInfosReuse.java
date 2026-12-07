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
package org.apache.solr.search;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.lang.invoke.MethodHandles;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;
import org.apache.lucene.index.DocValuesSkipIndexType;
import org.apache.lucene.index.DocValuesType;
import org.apache.lucene.index.FieldInfo;
import org.apache.lucene.index.FieldInfos;
import org.apache.lucene.index.IndexOptions;
import org.apache.lucene.index.IndexReader;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.index.VectorEncoding;
import org.apache.lucene.index.VectorSimilarityFunction;
import org.apache.solr.core.CoreDescriptor;
import org.apache.solr.core.SolrCore;
import org.apache.solr.schema.IndexSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Avoid re-computing per-field metadata for every segment on every searcher open.
 *
 * <p>Stock Solr does three full passes over all fields of all segments every time a searcher is
 * opened (i.e. on every soft commit):
 *
 * <ol>
 *   <li>A1: {@code UninvertingReader.wrap} classifies every field of every segment (schema lookup
 *       per field) and may rebuild a FieldInfos for the segment.
 *   <li>A2: {@code SlowCompositeReaderWrapper} merges all segments' FieldInfos into one.
 *   <li>A3: {@code SolrDocumentFetcher} classifies every merged field (schema lookup per field).
 * </ol>
 *
 * With ~100k distinct (dynamic) field names and ~40 segments this costs seconds per commit.
 *
 * <p>This class lets those three steps reuse their previous result <b>only when the inputs are
 * provably identical</b>; in every other case the original (stock) code path is used. Controlled by
 * system properties:
 *
 * <ul>
 *   <li>{@code -Dsolr.fieldInfosReuse=off|verify|on} (default {@code off} = 100% stock behaviour).
 *       {@code off} is the safe default and rollback switch; {@code verify} also computes and
 *       compares the stock result whenever a cached result would be reused; {@code on} uses the
 *       reuse result without that comparison.
 *   <li>{@code -Dsolr.fieldInfosReuse.collections=forms,other} (optional) = only these collections
 *       (standalone mode: core names). Empty/absent = all collections.
 * </ul>
 *
 * <p>The global mode controls safety and verification; the optional collection list scopes a canary
 * rollout. These controls serve different purposes. Unexpected runtime exceptions in the
 * optimization are logged and fall back to the stock path; fatal JVM errors are allowed to
 * propagate.
 */
public final class FieldInfosReuse {

  private static final Logger log = LoggerFactory.getLogger(MethodHandles.lookup().lookupClass());

  /** Operating modes for the reuse optimization. */
  public enum Mode {
    OFF,
    VERIFY,
    ON
  }

  public static final String MODE_PROP = "solr.fieldInfosReuse";
  public static final String COLLECTIONS_PROP = "solr.fieldInfosReuse.collections";

  private static final Mode MODE = parseMode(System.getProperty(MODE_PROP));
  private static final Set<String> COLLECTIONS =
      parseCollections(System.getProperty(COLLECTIONS_PROP));

  /** How often (in searcher opens per core) a summary line is logged at INFO. */
  private static final int SUMMARY_EVERY =
      Integer.getInteger("solr.fieldInfosReuse.summaryEvery", 1000);

  static {
    if (log.isInfoEnabled()) {
      log.info(
          "FieldInfosReuse configuration: {}={} {}={}",
          MODE_PROP,
          MODE,
          COLLECTIONS_PROP,
          COLLECTIONS.isEmpty() ? "<all>" : COLLECTIONS);
    }
  }

  private FieldInfosReuse() {}

  static Mode parseMode(String v) {
    if (v == null || v.trim().isEmpty()) return Mode.OFF;
    switch (v.trim().toLowerCase(Locale.ROOT)) {
      case "on":
      case "true":
        return Mode.ON;
      case "verify":
        return Mode.VERIFY;
      case "off":
      case "false":
        return Mode.OFF;
      default:
        log.error(
            "Unknown value '{}' for -D{} (expected off|verify|on); FieldInfosReuse stays OFF",
            v,
            MODE_PROP);
        return Mode.OFF;
    }
  }

  static Set<String> parseCollections(String v) {
    if (v == null || v.trim().isEmpty()) return Set.of();
    Set<String> s = new HashSet<>();
    for (String c : v.split(",")) if (!c.trim().isEmpty()) s.add(c.trim());
    return Collections.unmodifiableSet(s);
  }

  /** The mode that applies to this core (OFF if reuse is disabled or this core is not listed). */
  public static Mode modeFor(SolrCore core) {
    if (MODE == Mode.OFF || core == null) return Mode.OFF;
    if (COLLECTIONS.isEmpty()) return MODE;
    String name = null;
    CoreDescriptor cd = core.getCoreDescriptor();
    if (cd != null && cd.getCloudDescriptor() != null) {
      name = cd.getCloudDescriptor().getCollectionName();
    }
    if (name == null) name = core.getName();
    return COLLECTIONS.contains(name) ? MODE : Mode.OFF;
  }

  // ---------------------------------------------------------------------------------------------
  // Exact equality used by VERIFY mode and by the A2 safety check
  // ---------------------------------------------------------------------------------------------

  /** True if both FieldInfo have identical values for every property (incl. number, dvGen). */
  public static boolean sameFieldInfo(FieldInfo a, FieldInfo b) {
    if (a == b) return true;
    if (a == null || b == null) return false;
    return a.name.equals(b.name)
        && a.number == b.number
        && a.getDocValuesGen() == b.getDocValuesGen()
        && sameProperties(a, b);
  }

  /**
   * All properties that FieldInfos.Builder copies or merges, i.e. everything except number/dvGen.
   */
  static boolean sameProperties(FieldInfo a, FieldInfo b) {
    return a.hasTermVectors() == b.hasTermVectors()
        && a.omitsNorms() == b.omitsNorms()
        && a.hasPayloads() == b.hasPayloads()
        && a.getIndexOptions() == b.getIndexOptions()
        && a.getDocValuesType() == b.getDocValuesType()
        && a.docValuesSkipIndexType() == b.docValuesSkipIndexType()
        && a.getPointDimensionCount() == b.getPointDimensionCount()
        && a.getPointIndexDimensionCount() == b.getPointIndexDimensionCount()
        && a.getPointNumBytes() == b.getPointNumBytes()
        && a.getVectorDimension() == b.getVectorDimension()
        && a.getVectorEncoding() == b.getVectorEncoding()
        && a.getVectorSimilarityFunction() == b.getVectorSimilarityFunction()
        && a.isSoftDeletesField() == b.isSoftDeletesField()
        && a.isParentField() == b.isParentField()
        && a.attributes().equals(b.attributes());
  }

  /** True if both FieldInfos contain exactly the same fields with exactly the same properties. */
  public static boolean sameFieldInfos(FieldInfos a, FieldInfos b) {
    if (a == b) return true;
    if (a == null || b == null) return false;
    if (a.size() != b.size()
        || a.hasTermVectors() != b.hasTermVectors()
        || a.hasPostings() != b.hasPostings()
        || a.hasProx() != b.hasProx()
        || a.hasPayloads() != b.hasPayloads()
        || a.hasOffsets() != b.hasOffsets()
        || a.hasFreq() != b.hasFreq()
        || a.hasNorms() != b.hasNorms()
        || a.hasDocValues() != b.hasDocValues()
        || a.hasPointValues() != b.hasPointValues()
        || a.hasVectorValues() != b.hasVectorValues()
        || !Objects.equals(a.getSoftDeletesField(), b.getSoftDeletesField())
        || !Objects.equals(a.getParentField(), b.getParentField())) {
      return false;
    }
    for (FieldInfo fa : a) {
      if (!sameFieldInfo(fa, b.fieldInfo(fa.name))) return false;
      FieldInfo byNumber = b.fieldInfo(fa.number);
      if (byNumber == null || !byNumber.name.equals(fa.name)) return false;
    }
    return true;
  }

  /** Returns the first difference between two FieldInfos (for error logging). */
  public static String firstDifference(FieldInfos a, FieldInfos b) {
    if (a == null || b == null) return "one side is null";
    if (a.size() != b.size()) return "size " + a.size() + " vs " + b.size();
    for (FieldInfo fa : a) {
      FieldInfo fb = b.fieldInfo(fa.name);
      if (!sameFieldInfo(fa, fb)) {
        return "field '" + fa.name + "': " + describe(fa) + " vs " + describe(fb);
      }
    }
    return "FieldInfos-level flags differ";
  }

  private static String describe(FieldInfo f) {
    if (f == null) return "<missing>";
    return "{num="
        + f.number
        + ",io="
        + f.getIndexOptions()
        + ",dv="
        + f.getDocValuesType()
        + ",dvSkip="
        + f.docValuesSkipIndexType()
        + ",dvGen="
        + f.getDocValuesGen()
        + ",tv="
        + f.hasTermVectors()
        + ",omitNorms="
        + f.omitsNorms()
        + ",payloads="
        + f.hasPayloads()
        + ",pts="
        + f.getPointDimensionCount()
        + "/"
        + f.getPointIndexDimensionCount()
        + "/"
        + f.getPointNumBytes()
        + ",vec="
        + f.getVectorDimension()
        + "/"
        + f.getVectorEncoding()
        + "/"
        + f.getVectorSimilarityFunction()
        + ",soft="
        + f.isSoftDeletesField()
        + ",parent="
        + f.isParentField()
        + ",attrs="
        + f.attributes()
        + "}";
  }

  /**
   * Same check as Lucene's private {@code FieldInfos.getAndValidateParentField} (run by stock
   * {@code getMergedFieldInfos} on every call); throws the same exception for inconsistent leaves.
   */
  static void validateParentField(List<LeafReaderContext> leaves) {
    boolean set = false;
    String theField = null;
    for (LeafReaderContext ctx : leaves) {
      String field = ctx.reader().getFieldInfos().getParentField();
      if (set && Objects.equals(field, theField) == false) {
        throw new IllegalStateException(
            "expected parent doc field to be \""
                + theField
                + " \" across all segments but found a segment with different field \""
                + field
                + "\"");
      } else {
        theField = field;
        set = true;
      }
    }
  }

  // ---------------------------------------------------------------------------------------------
  // A3: the six field-name sets computed by SolrDocumentFetcher
  // ---------------------------------------------------------------------------------------------

  /** Immutable result of SolrDocumentFetcher's per-field classification loop. */
  public static final class FetcherFieldSets {
    final Set<String> nonStoredDVsUsedAsStored;
    final Set<String> allNonStoredDVs;
    final Set<String> nonStoredDVsWithoutCopyTargets;
    final Set<String> largeFields;
    final Set<String> dvsCanSubstituteStored;
    final Set<String> allStored;

    FetcherFieldSets(
        Set<String> nonStoredDVsUsedAsStored,
        Set<String> allNonStoredDVs,
        Set<String> nonStoredDVsWithoutCopyTargets,
        Set<String> largeFields,
        Set<String> dvsCanSubstituteStored,
        Set<String> allStored) {
      this.nonStoredDVsUsedAsStored = Collections.unmodifiableSet(nonStoredDVsUsedAsStored);
      this.allNonStoredDVs = Collections.unmodifiableSet(allNonStoredDVs);
      this.nonStoredDVsWithoutCopyTargets =
          Collections.unmodifiableSet(nonStoredDVsWithoutCopyTargets);
      this.largeFields = Collections.unmodifiableSet(largeFields);
      this.dvsCanSubstituteStored = Collections.unmodifiableSet(dvsCanSubstituteStored);
      this.allStored = Collections.unmodifiableSet(allStored);
    }

    boolean sameAs(FetcherFieldSets o) {
      return nonStoredDVsUsedAsStored.equals(o.nonStoredDVsUsedAsStored)
          && allNonStoredDVs.equals(o.allNonStoredDVs)
          && nonStoredDVsWithoutCopyTargets.equals(o.nonStoredDVsWithoutCopyTargets)
          && largeFields.equals(o.largeFields)
          && dvsCanSubstituteStored.equals(o.dvsCanSubstituteStored)
          && allStored.equals(o.allStored);
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Per-core state
  // ---------------------------------------------------------------------------------------------

  /** Sentinel stored in the A1 cache meaning "this segment needs no uninverting wrapper". */
  public static final Object NO_WRAP = new Object();

  /**
   * One instance per SolrCore (a core reload creates a new SolrCore and therefore a new, empty
   * Tracker). All state-changing methods are synchronized; searcher opens are already serialized
   * per core by Solr ({@code SolrCore.openSearcherLock}), so there is no contention in practice.
   */
  public static final class Tracker {

    private final String coreName;

    /**
     * Schema identity scopes all cached data; a schema change resets every schema-dependent cache.
     */
    private IndexSchema schema;

    /**
     * A1 cache: segment's own FieldInfos (by identity, weakly referenced) -> uninverted FieldInfos
     * or NO_WRAP. Caffeine weakKeys() compares keys by identity. Values never reference their key,
     * so entries are garbage-collected when the segment is no longer used by any reader.
     */
    private ConcurrentMap<FieldInfos, Object> uninvertCache = newUninvertCache();

    // ---- A2 state: exact multiset of per-field signatures over the leaves of the last reader ----
    /** leaf FieldInfos (identity) -> number of leaves in the last reader using that object. */
    private IdentityHashMap<FieldInfos, Integer> leafCounts = new IdentityHashMap<>();

    /** field name -> (signature -> number of leaves having that field with that signature). */
    private HashMap<String, SigBag> sigs = new HashMap<>();

    /** number of field names that currently have more than one distinct signature. */
    private int multiSigFields = 0;

    /** set whenever a step changes the set of distinct signatures of any field name. */
    private boolean sigMapChanged = true;

    /** last merged FieldInfos, usable for reuse only while !sigMapChanged and reusable == true. */
    private FieldInfos lastMerged;

    private boolean lastMergedReusable = false;

    // ---- A3 state ----
    private FieldInfos fetcherSetsFor; // identity of the merged FieldInfos the sets were built from
    private FetcherFieldSets fetcherSets;

    /**
     * Fail-safe: set on the first VERIFY mismatch or unexpected runtime exception. This core then
     * uses the stock code path for A1, A2 and A3 until the core is reloaded or Solr is restarted.
     */
    private volatile boolean disabled = false;

    // ---- stats ----
    private long opens, a2Reused, a2Recomputed, a3Reused, a1Hits, a1Misses, verifyMismatches;
    private long errors;
    // why the merged FieldInfos had to be recomputed (stock path)
    private long rcFieldSetChanged, rcMultiSignature, rcNotReusable, rcFewLeaves;

    public Tracker(String coreName) {
      this.coreName = coreName;
    }

    private static ConcurrentMap<FieldInfos, Object> newUninvertCache() {
      return Caffeine.newBuilder().weakKeys().<FieldInfos, Object>build().asMap();
    }

    private void resetIfSchemaChanged(IndexSchema s) {
      if (s != schema) {
        if (schema != null) {
          log.info(
              "[{}] FieldInfosReuse: schema object changed, clearing all cached field metadata",
              coreName);
        }
        schema = s;
        uninvertCache = newUninvertCache();
        resetMergedState();
        fetcherSetsFor = null;
        fetcherSets = null;
      }
    }

    private void resetMergedState() {
      leafCounts = new IdentityHashMap<>();
      sigs = new HashMap<>();
      multiSigFields = 0;
      sigMapChanged = true;
      lastMerged = null;
      lastMergedReusable = false;
    }

    // ------------------------------- A1 -------------------------------

    /** The A1 cache to use for readers built with this schema. */
    public synchronized ConcurrentMap<FieldInfos, Object> uninvertCache(IndexSchema s) {
      resetIfSchemaChanged(s);
      return uninvertCache;
    }

    public synchronized void countA1(boolean hit) {
      if (hit) a1Hits++;
      else a1Misses++;
    }

    public synchronized void recordVerifyMismatch(String what, String detail) {
      verifyMismatches++;
      disable();
      log.error(
          "[{}] FieldInfosReuse VERIFY MISMATCH in {}: {} -- stock result used and reuse is now"
              + " DISABLED for this core until reload/restart. Please report this.",
          coreName,
          what,
          detail);
    }

    public synchronized void recordError(String what, Throwable t) {
      errors++;
      disable();
      log.error(
          "[{}] FieldInfosReuse error in {} -- stock result used and reuse is now DISABLED for this"
              + " core until reload/restart",
          coreName,
          what,
          t);
    }

    private void disable() {
      disabled = true;
      uninvertCache = newUninvertCache();
      resetMergedState();
      fetcherSetsFor = null;
      fetcherSets = null;
    }

    /** True after a mismatch/error: callers must use the stock code path. */
    public boolean isDisabled() {
      return disabled;
    }

    // ------------------------------- A2 -------------------------------

    /**
     * Returns the merged FieldInfos for {@code reader}, identical in content to {@code
     * FieldInfos.getMergedFieldInfos(reader)}. Never returns null.
     */
    public synchronized FieldInfos mergedFieldInfos(IndexReader reader, IndexSchema s, Mode mode) {
      opens++;
      FieldInfos result;
      if (disabled) {
        a2Recomputed++;
        return FieldInfos.getMergedFieldInfos(reader);
      }
      try {
        resetIfSchemaChanged(s);
        result = computeMerged(reader, mode);
      } catch (RuntimeException e) {
        recordError("mergedFieldInfos", e);
        result = FieldInfos.getMergedFieldInfos(reader); // stock: same result or same exception
      }
      if (SUMMARY_EVERY > 0 && opens % SUMMARY_EVERY == 0) logSummary();
      return result;
    }

    private FieldInfos computeMerged(IndexReader reader, Mode mode) {
      final List<LeafReaderContext> leaves = reader.leaves();
      if (leaves.size() < 2) {
        // stock code returns EMPTY or the single leaf's own FieldInfos: cheap, use it directly
        resetMergedState();
        a2Recomputed++;
        rcFewLeaves++;
        return FieldInfos.getMergedFieldInfos(reader);
      }

      // 1) compute the multiset of leaf FieldInfos objects of the new reader
      IdentityHashMap<FieldInfos, Integer> newCounts = new IdentityHashMap<>();
      for (LeafReaderContext ctx : leaves) {
        newCounts.merge(ctx.reader().getFieldInfos(), 1, Integer::sum);
      }
      // 2) apply the difference to the per-field signature multiset (cost ~ fields of changed
      // leaves only). Leaves that were ADDED are applied BEFORE leaves that were REMOVED: when a
      // document moves from a dropped segment to a new one (e.g. an update of a document that was
      // alone in its segment), its fields then never drop to zero occurrences, so the set of
      // distinct signatures is not (falsely) reported as changed. Correctness does not depend on
      // the order: sigMapChanged stays false only if every single step kept the set of distinct
      // signatures of every field unchanged, hence the final set equals the initial one.
      for (Map.Entry<FieldInfos, Integer> e : newCounts.entrySet()) {
        int delta = e.getValue() - leafCounts.getOrDefault(e.getKey(), 0);
        if (delta > 0) applyLeaf(e.getKey(), delta);
      }
      for (Map.Entry<FieldInfos, Integer> e : leafCounts.entrySet()) {
        int delta = newCounts.getOrDefault(e.getKey(), 0) - e.getValue();
        if (delta < 0) applyLeaf(e.getKey(), delta);
      }
      leafCounts = newCounts;

      // 3) decide
      final boolean canReuse =
          lastMergedReusable && !sigMapChanged && multiSigFields == 0 && lastMerged != null;
      if (canReuse) {
        // same validation (and same exception) as stock getMergedFieldInfos
        validateParentField(leaves);
        if (mode == Mode.VERIFY) {
          FieldInfos stock = FieldInfos.getMergedFieldInfos(reader);
          if (!sameFieldInfos(lastMerged, stock)) {
            recordVerifyMismatch("merged FieldInfos (A2)", firstDifference(lastMerged, stock));
            a2Recomputed++;
            return stock;
          }
        }
        a2Reused++;
        return lastMerged; // proven identical content (in VERIFY mode also compared with stock)
      }

      // 4) slow path: exactly the stock computation
      a2Recomputed++;
      if (sigMapChanged) rcFieldSetChanged++; // new/removed field names or changed properties
      else if (multiSigFields > 0) rcMultiSignature++; // field differs between segments
      else rcNotReusable++; // previous result could not be validated
      if (log.isDebugEnabled()) {
        log.debug(
            "[{}] FieldInfosReuse: recomputing merged FieldInfos (fieldSetChanged={}"
                + " multiSignatureFields={} lastReusable={} leaves={})",
            coreName,
            sigMapChanged,
            multiSigFields,
            lastMergedReusable,
            leaves.size());
      }
      FieldInfos stock = FieldInfos.getMergedFieldInfos(reader);
      lastMerged = stock;
      sigMapChanged = false;
      // Reuse is only allowed later if every field has exactly one signature AND the stock result
      // equals that signature map (this also proves there were no field-number collisions).
      lastMergedReusable = multiSigFields == 0 && mergedMatchesSignatures(stock);
      return stock;
    }

    /** Adds (delta>0) or removes (delta<0) one leaf's fields to/from the signature multiset. */
    private void applyLeaf(FieldInfos leafFis, int delta) {
      for (FieldInfo fi : leafFis) {
        Sig sig = new Sig(fi);
        SigBag bag = sigs.get(fi.name);
        if (bag == null) {
          if (delta < 0) throw new IllegalStateException("removing unknown field " + fi.name);
          bag = new SigBag();
          sigs.put(fi.name, bag);
        }
        int before = bag.distinct();
        boolean distinctChanged = bag.add(sig, delta);
        int after = bag.distinct();
        if (distinctChanged) sigMapChanged = true;
        if (before > 1 && after <= 1) multiSigFields--;
        if (before <= 1 && after > 1) multiSigFields++;
        if (after == 0) sigs.remove(fi.name);
      }
    }

    private boolean mergedMatchesSignatures(FieldInfos merged) {
      if (merged.size() != sigs.size()) return false;
      for (FieldInfo m : merged) {
        SigBag bag = sigs.get(m.name);
        if (bag == null || bag.distinct() != 1) return false;
        Sig s = bag.only();
        if (m.number != s.number || m.getDocValuesGen() != -1 || !s.matches(m)) return false;
      }
      return true;
    }

    // ------------------------------- A3 -------------------------------

    /**
     * Returns the SolrDocumentFetcher field sets for the given merged FieldInfos; {@code compute}
     * is the stock computation.
     */
    public synchronized FetcherFieldSets fetcherFieldSets(
        FieldInfos merged, IndexSchema s, Mode mode, Supplier<FetcherFieldSets> compute) {
      if (disabled) {
        return compute.get();
      }
      try {
        resetIfSchemaChanged(s);
        if (merged == fetcherSetsFor && fetcherSets != null) {
          if (mode == Mode.VERIFY) {
            FetcherFieldSets stock = compute.get();
            if (!stock.sameAs(fetcherSets)) {
              recordVerifyMismatch("SolrDocumentFetcher field sets (A3)", "sets differ");
              return stock;
            }
          }
          a3Reused++;
          return fetcherSets;
        }
      } catch (RuntimeException e) {
        recordError("fetcherFieldSets", e);
        return compute.get();
      }
      FetcherFieldSets stock = compute.get();
      fetcherSetsFor = merged;
      fetcherSets = stock;
      return stock;
    }

    // ------------------------------- stats -------------------------------

    private void logSummary() {
      if (log.isInfoEnabled()) {
        log.info(
            "[{}] FieldInfosReuse summary: searcherOpens={} mergedReused={} mergedRecomputed={}"
                + " fetcherSetsReused={} uninvertCacheHits={} uninvertCacheMisses={}"
                + " distinctFields={} verifyMismatches={} errors={} disabled={}"
                + " recomputeReasons[fieldSetChanged={} multiSignature={} notReusable={}"
                + " fewLeaves={}]",
            coreName,
            opens,
            a2Reused,
            a2Recomputed,
            a3Reused,
            a1Hits,
            a1Misses,
            sigs.size(),
            verifyMismatches,
            errors,
            disabled,
            rcFieldSetChanged,
            rcMultiSignature,
            rcNotReusable,
            rcFewLeaves);
      }
    }

    /** For tests/monitoring. */
    public synchronized long[] stats() {
      return new long[] {
        opens, a2Reused, a2Recomputed, a3Reused, a1Hits, a1Misses, verifyMismatches, errors
      };
    }
  }

  /** Everything FieldInfos.Builder uses from a leaf FieldInfo, except dvGen (merged = -1). */
  static final class Sig {
    final int number;
    final boolean termVectors, omitNorms, payloads, soft, parent;
    final IndexOptions indexOptions;
    final DocValuesType dvType;
    final DocValuesSkipIndexType dvSkip;
    final int pDims, pIndexDims, pBytes;
    final int vDim;
    final VectorEncoding vEnc;
    final VectorSimilarityFunction vSim;
    final Map<String, String> attributes;
    final int hash;

    Sig(FieldInfo fi) {
      number = fi.number;
      termVectors = fi.hasTermVectors();
      omitNorms = fi.omitsNorms();
      payloads = fi.hasPayloads();
      soft = fi.isSoftDeletesField();
      parent = fi.isParentField();
      indexOptions = fi.getIndexOptions();
      dvType = fi.getDocValuesType();
      dvSkip = fi.docValuesSkipIndexType();
      pDims = fi.getPointDimensionCount();
      pIndexDims = fi.getPointIndexDimensionCount();
      pBytes = fi.getPointNumBytes();
      vDim = fi.getVectorDimension();
      vEnc = fi.getVectorEncoding();
      vSim = fi.getVectorSimilarityFunction();
      attributes = fi.attributes();
      hash =
          Arrays.hashCode(
              new Object[] {
                number,
                termVectors,
                omitNorms,
                payloads,
                soft,
                parent,
                indexOptions,
                dvType,
                dvSkip,
                pDims,
                pIndexDims,
                pBytes,
                vDim,
                vEnc,
                vSim,
                attributes
              });
    }

    boolean matches(FieldInfo m) {
      return termVectors == m.hasTermVectors()
          && omitNorms == m.omitsNorms()
          && payloads == m.hasPayloads()
          && soft == m.isSoftDeletesField()
          && parent == m.isParentField()
          && indexOptions == m.getIndexOptions()
          && dvType == m.getDocValuesType()
          && dvSkip == m.docValuesSkipIndexType()
          && pDims == m.getPointDimensionCount()
          && pIndexDims == m.getPointIndexDimensionCount()
          && pBytes == m.getPointNumBytes()
          && vDim == m.getVectorDimension()
          && vEnc == m.getVectorEncoding()
          && vSim == m.getVectorSimilarityFunction()
          && attributes.equals(m.attributes());
    }

    @Override
    public int hashCode() {
      return hash;
    }

    @Override
    public boolean equals(Object o) {
      if (this == o) return true;
      if (!(o instanceof Sig s)) return false;
      return hash == s.hash
          && number == s.number
          && termVectors == s.termVectors
          && omitNorms == s.omitNorms
          && payloads == s.payloads
          && soft == s.soft
          && parent == s.parent
          && indexOptions == s.indexOptions
          && dvType == s.dvType
          && dvSkip == s.dvSkip
          && pDims == s.pDims
          && pIndexDims == s.pIndexDims
          && pBytes == s.pBytes
          && vDim == s.vDim
          && vEnc == s.vEnc
          && vSim == s.vSim
          && attributes.equals(s.attributes);
    }
  }

  /** Multiset of signatures for one field name; optimized for the single-signature case. */
  static final class SigBag {
    // invariant: first == null implies others is null or empty
    private Sig first;
    private int firstCount;
    private HashMap<Sig, Integer> others; // only used when >1 distinct signatures exist

    int distinct() {
      return (first == null ? 0 : 1) + (others == null ? 0 : others.size());
    }

    Sig only() {
      return first;
    }

    /** Adds delta (non-zero) occurrences of s. @return true if the distinct set changed */
    boolean add(Sig s, int delta) {
      if (delta == 0) return false;
      if (first != null && first.equals(s)) {
        firstCount += delta;
        if (firstCount < 0) throw new IllegalStateException("negative signature count");
        if (firstCount == 0) {
          first = null;
          promote();
          return true;
        }
        return false;
      }
      Integer c = (others == null) ? null : others.get(s);
      if (c == null) {
        if (delta < 0) throw new IllegalStateException("removing unknown signature");
        if (first == null) {
          first = s;
          firstCount = delta;
        } else {
          if (others == null) others = new HashMap<>();
          others.put(s, delta);
        }
        return true;
      }
      int n = c + delta;
      if (n < 0) throw new IllegalStateException("negative signature count");
      if (n == 0) {
        others.remove(s);
        return true;
      }
      others.put(s, n);
      return false;
    }

    private void promote() {
      if (others != null && !others.isEmpty()) {
        Map.Entry<Sig, Integer> e = others.entrySet().iterator().next();
        first = e.getKey();
        firstCount = e.getValue();
        others.remove(first);
      }
    }
  }
}
