/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
import java.nio.file.Path;
import java.util.HexFormat;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.FilterLeafReader;
import org.apache.lucene.index.PostingsEnum;
import org.apache.lucene.index.SegmentReader;
import org.apache.lucene.index.Terms;
import org.apache.lucene.store.FSDirectory;
import org.apache.lucene.util.Bits;
import org.apache.lucene.util.BytesRef;

/** Read-only, committed-index witness. Output is one tab-separated row per requested ID. */
public final class OldSegmentInspector {
  public static void main(String[] args) throws Exception {
    if (args.length < 2) throw new IllegalArgumentException("index directory and IDs required");
    try (var dir = FSDirectory.open(Path.of(args[0]));
        var reader = DirectoryReader.open(dir)) {
      for (int i = 1; i < args.length; i++) {
        String id = args[i];
        if (!id.matches("old_[0-9]{4}")) throw new IllegalArgumentException("invalid witness ID");
        String found = null;
        for (var leaf : reader.leaves()) {
          SegmentReader segment = (SegmentReader) FilterLeafReader.unwrap(leaf.reader());
          Terms terms = segment.terms("id");
          if (terms == null) continue;
          var iterator = terms.iterator();
          if (!iterator.seekExact(new BytesRef(id))) continue;
          PostingsEnum docs = iterator.postings(null, PostingsEnum.NONE);
          Bits live = segment.getLiveDocs();
          for (int doc = docs.nextDoc(); doc != PostingsEnum.NO_MORE_DOCS; doc = docs.nextDoc()) {
            if (live != null && !live.get(doc)) continue;
            var info = segment.getSegmentInfo().info;
            if (info.getVersion().major != 9
                || info.getMinVersion() == null
                || info.getMinVersion().major != 9
                || found != null) {
              throw new IllegalStateException("not exactly one live old document: " + id);
            }
            found = HexFormat.of().formatHex(info.getId());
          }
        }
        if (found == null) throw new IllegalStateException("missing old document: " + id);
        System.out.println(id + "\t" + found + "\t9\t9");
      }
    }
  }
}
