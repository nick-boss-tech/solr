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
package org.apache.solr.bench.search;

import java.io.IOException;
import java.util.Objects;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.NumericDocValuesField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.index.NoMergePolicy;
import org.apache.lucene.search.BooleanClause.Occur;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.BulkScorer;
import org.apache.lucene.search.DocIdSetIterator;
import org.apache.lucene.search.FieldExistsQuery;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.LeafCollector;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.Scorable;
import org.apache.lucene.search.ScoreMode;
import org.apache.lucene.search.Weight;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.apache.lucene.store.Directory;
import org.apache.lucene.util.FixedBitSet;
import org.apache.solr.search.BitDocSet;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;

/** Measures the cost of long BitDocSet runs in Lucene's windowed conjunction scorer. */
@State(Scope.Benchmark)
public class DenseFilterConjunctionCost {
  private static final String COMPANION_FIELD = "present";
  private static final int WINDOW = 4096;

  public enum Shape {
    CONTIGUOUS,
    FRAGMENTED
  }

  @Param({"65536", "262144", "1048576", "4194304"})
  public int docs;

  @Param({"CONTIGUOUS", "FRAGMENTED"})
  public Shape shape;

  private Directory directory;
  private DirectoryReader reader;
  private LeafReaderContext leaf;
  private BitDocSet filter;
  private Weight conjunction;

  @Setup
  public void setup() throws IOException {
    directory = new ByteBuffersDirectory();
    IndexWriterConfig config =
        new IndexWriterConfig()
            .setMergePolicy(NoMergePolicy.INSTANCE)
            .setMaxBufferedDocs(docs + 1)
            .setRAMBufferSizeMB(IndexWriterConfig.DISABLE_AUTO_FLUSH);
    Document empty = new Document();
    Document withCompanion = new Document();
    withCompanion.add(new NumericDocValuesField(COMPANION_FIELD, 1));
    try (IndexWriter writer = new IndexWriter(directory, config)) {
      // The small first leaf ensures the measured iterator translates a nonzero docBase.
      writer.addDocument(empty);
      writer.commit();
      for (int doc = 0; doc < docs; doc++) {
        // Two evenly spaced gaps per 64 IDs. Both 50% filter shapes intersect 31 of 64 docs.
        writer.addDocument(doc % 32 == 1 ? empty : withCompanion);
      }
    }

    reader = DirectoryReader.open(directory);
    if (reader.leaves().size() != 2) {
      throw new IllegalStateException("Expected the sentinel leaf and one measured leaf");
    }
    leaf = reader.leaves().get(1);
    if (leaf.docBase != 1 || leaf.isTopLevel || leaf.reader().maxDoc() != docs) {
      throw new IllegalStateException("Unexpected measured leaf layout");
    }

    FixedBitSet bits = new FixedBitSet(reader.maxDoc());
    if (shape == Shape.CONTIGUOUS) {
      bits.set(leaf.docBase, leaf.docBase + docs / 2);
    } else {
      for (int doc = 0; doc < docs; doc += 64) {
        bits.set(leaf.docBase + doc, leaf.docBase + doc + 32);
      }
    }
    filter = new BitDocSet(bits, docs / 2);
    Query query =
        new BooleanQuery.Builder()
            .add(filter.makeQuery(), Occur.FILTER)
            .add(new FieldExistsQuery(COMPANION_FIELD), Occur.FILTER)
            .build();
    IndexSearcher searcher = new IndexSearcher(reader);
    searcher.setQueryCache(null);
    conjunction = searcher.createWeight(searcher.rewrite(query), ScoreMode.COMPLETE_NO_SCORES, 1f);

    BulkScorer scorer = Objects.requireNonNull(conjunction.bulkScorer(leaf));
    String scorerName = scorer.getClass().getSimpleName();
    if (!scorerName.equals("DenseConjunctionBulkScorer")) {
      throw new IllegalStateException("Unexpected scorer " + scorerName);
    }
    int hits = collectMatches(scorer);
    int expectedHits = (docs / 64) * 31;
    if (hits != expectedHits) {
      throw new IllegalStateException("Expected " + expectedHits + " hits but collected " + hits);
    }
    System.out.printf(
        "Verified scorer=%s docs=%d docBase=%d shape=%s hits=%d%n",
        scorerName, docs, leaf.docBase, shape, hits);
  }

  @Benchmark
  public int scoreConjunction() throws IOException {
    return collectMatches(conjunction.bulkScorer(leaf));
  }

  @Benchmark
  public long scanRunEndsAtWindowStarts() throws IOException {
    DocIdSetIterator iterator = filter.iterator(leaf);
    long ends = 0;
    for (int start = 0; start < docs; start += WINDOW) {
      if (iterator.advance(start) == DocIdSetIterator.NO_MORE_DOCS) {
        break;
      }
      ends += iterator.docIDRunEnd();
    }
    return ends;
  }

  private int collectMatches(BulkScorer scorer) throws IOException {
    CountingLeafCollector collector = new CountingLeafCollector();
    scorer.score(collector, leaf.reader().getLiveDocs(), 0, docs);
    return collector.hits;
  }

  @TearDown
  public void close() throws IOException {
    try {
      if (reader != null) {
        reader.close();
      }
    } finally {
      directory.close();
    }
  }

  private static class CountingLeafCollector implements LeafCollector {
    private int hits;

    @Override
    public void setScorer(Scorable scorer) {}

    @Override
    public void collect(int doc) {
      hits++;
    }
  }
}
