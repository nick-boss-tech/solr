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
package org.apache.solr.handler.admin.api;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import org.apache.lucene.index.FieldInfos;
import org.apache.solr.core.SolrCore;
import org.apache.solr.schema.IndexSchema;
import org.apache.solr.schema.SchemaField;

/** Finds present copy-field sources whose original values may not survive reconstruction. */
final class CopyFieldUpgradeRisk {
  static final String UNKNOWN_FIELD_PREFIX = "Unknown current schema field: ";

  private CopyFieldUpgradeRisk() {}

  static List<String> inspect(SolrCore core) throws IOException {
    return core.withSearcher(
        searcher -> {
          IndexSchema schema = core.getLatestSchema();
          var risks = new TreeSet<String>();
          for (var info : FieldInfos.getMergedFieldInfos(searcher.getIndexReader())) {
            SchemaField source = schema.getFieldOrNull(info.name);
            if (source == null) {
              // The current schema cannot describe this indexed field or its former copy rules.
              risks.add(UNKNOWN_FIELD_PREFIX + info.name);
              continue;
            }
            if (source.stored() || (!source.multiValued() && source.hasDocValues())) continue;
            for (var copy : schema.getCopyFieldsList(info.name)) {
              risks.add(info.name + " -> " + copy.getDestination().getName());
            }
          }
          return new ArrayList<>(risks);
        });
  }
}
