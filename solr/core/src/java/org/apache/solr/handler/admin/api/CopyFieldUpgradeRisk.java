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

/** Finds copy-field sources whose original values may not survive reconstruction. */
final class CopyFieldUpgradeRisk {
  static final String UNKNOWN_FIELD_PREFIX = "Unknown current schema field: ";
  static final String WILDCARD_RISK_PREFIX = "Wildcard copy rule may lose values: ";

  private CopyFieldUpgradeRisk() {}

  static List<String> inspect(SolrCore core) throws IOException {
    return core.withSearcher(
        searcher -> {
          IndexSchema schema = core.getLatestSchema();
          var risks = new TreeSet<String>();
          // A copy source need not have a Lucene field at all, and declared fields can also be
          // absent from an older visible searcher. Inspect concrete declarations regardless of
          // whether they appear in FieldInfos.
          for (SchemaField source : schema.getFields().values()) {
            addRisks(schema, source, risks);
          }
          // A concrete name resolved from a dynamic field can be registered outside the explicit
          // field map. Inspect these names even when no index field exists for them.
          for (String sourceName : schema.getCopyFieldsMap().keySet()) {
            addNamedSourceRisks(schema, sourceName, risks);
          }
          for (var copy : schema.getDynamicCopyFields()) {
            String sourceName = copy.getRegex();
            if (sourceName.contains("*")) {
              // The pattern can overlap explicit fields and multiple dynamic prototypes. Treat
              // it as a possible risk without assuming the source prototype or visible names
              // describe every field it can match.
              risks.add(WILDCARD_RISK_PREFIX + sourceName + " -> " + copy.getDestFieldName());
            } else {
              addNamedSourceRisks(schema, sourceName, risks);
            }
          }
          for (var info : FieldInfos.getMergedFieldInfos(searcher.getIndexReader())) {
            SchemaField source = schema.getFieldOrNull(info.name);
            if (source == null) {
              // The current schema cannot describe this indexed field or its former copy rules.
              risks.add(UNKNOWN_FIELD_PREFIX + info.name);
              continue;
            }
            addRisks(schema, source, risks);
          }
          return new ArrayList<>(risks);
        });
  }

  private static void addNamedSourceRisks(
      IndexSchema schema, String sourceName, TreeSet<String> risks) {
    SchemaField source = schema.getFieldOrNull(sourceName);
    if (source == null) {
      risks.add(UNKNOWN_FIELD_PREFIX + sourceName);
    } else {
      addRisks(schema, source, risks);
    }
  }

  private static void addRisks(IndexSchema schema, SchemaField source, TreeSet<String> risks) {
    if (source.stored() || (!source.multiValued() && source.hasDocValues())) return;
    for (var copy : schema.getCopyFieldsList(source.getName())) {
      risks.add(source.getName() + " -> " + copy.getDestination().getName());
    }
  }
}
