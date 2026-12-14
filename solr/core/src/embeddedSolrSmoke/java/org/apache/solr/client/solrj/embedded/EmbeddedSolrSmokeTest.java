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
package org.apache.solr.client.solrj.embedded;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.apache.lucene.util.IOUtils;
import org.apache.lucene.util.Version;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.request.SolrQuery;
import org.apache.solr.common.SolrInputDocument;

/** Exercises the public embedded client using only the production runtime dependencies. */
public final class EmbeddedSolrSmokeTest {
  private static final String CORE_NAME = "smoke";

  private EmbeddedSolrSmokeTest() {}

  public static void main(String[] args) throws IOException, SolrServerException {
    Path solrHome = Files.createTempDirectory("embedded-solr-smoke-");
    try {
      writeSolrHome(solrHome);
      try (var client = new EmbeddedSolrServer(solrHome, CORE_NAME)) {
        var doc = new SolrInputDocument();
        doc.addField("id", "1");
        doc.addField("text", "embedded solr");
        client.add(doc);
        client.commit();

        var query = new SolrQuery("text:embedded");
        query.addHighlightField("text");
        query.set("hl.method", "unified");
        var response = client.query(query);
        var results = response.getResults();
        if (results.getNumFound() != 1 || !"1".equals(results.getFirst().getFieldValue("id"))) {
          throw new AssertionError("Expected the indexed document, got " + results);
        }

        var highlighting = response.getHighlighting();
        if (highlighting == null
            || !List.of("<em>embedded</em> solr")
                .equals(highlighting.getOrDefault("1", Map.of()).get("text"))) {
          throw new AssertionError(
              "Expected the indexed term to be highlighted, got " + highlighting);
        }
      }
    } finally {
      IOUtils.rm(solrHome);
    }
  }

  private static void writeSolrHome(Path solrHome) throws IOException {
    Path core = solrHome.resolve(CORE_NAME);
    Path conf = Files.createDirectories(core.resolve("conf"));
    Files.writeString(solrHome.resolve("solr.xml"), "<solr/>");
    Files.writeString(core.resolve("core.properties"), "name=" + CORE_NAME);
    Files.writeString(
        conf.resolve("solrconfig.xml"),
        """
        <config>
          <luceneMatchVersion>%s</luceneMatchVersion>
          <schemaFactory class="ClassicIndexSchemaFactory"/>
          <requestHandler name="/select" class="solr.SearchHandler"/>
        </config>
        """
            .formatted(Version.LATEST));
    Files.writeString(
        conf.resolve("schema.xml"),
        """
        <schema name="smoke" version="1.6">
          <fieldType name="string" class="solr.StrField"/>
          <fieldType name="text" class="solr.TextField">
            <analyzer>
              <tokenizer name="standard"/>
              <filter name="lowercase"/>
            </analyzer>
          </fieldType>
          <field name="id" type="string" indexed="true" stored="true" required="true"/>
          <field name="text" type="text" indexed="true" stored="true"/>
          <uniqueKey>id</uniqueKey>
        </schema>
        """);
  }
}
