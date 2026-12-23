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

package org.apache.solr.client.solrj.request;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.solr.client.api.model.IndexType;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.response.ResponseParser;
import org.apache.solr.client.solrj.response.json.JacksonDataBindResponseParser;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.params.SolrParams;
import org.apache.solr.common.util.NamedList;

// WARNING: This class is generated from a Mustache template; any intended
// changes should be made to the underlying template and not this file directly.

/**
 * Experimental {@link SolrRequest}s for querying, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class QueryingApi {

  public static class JsonQuery
      extends SolrRequest<org.apache.solr.client.api.model.FlexibleSolrJerseyResponse> {
    private final Object requestBody;
    private final IndexType indexType;
    private final String indexName;

    /**
     * Create a JsonQuery request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public JsonQuery(IndexType indexType, String indexName, Object requestBody) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/{indexType}/{indexName}/select"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.requestBody = requestBody;
    }

    @Override
    @SuppressWarnings("unchecked")
    public RequestWriter.ContentWriter getContentWriter(String _expectedTypeIGNORE) {
      // v2 only supports JSON request bodies, so we ignore this type coming from the RequestWriter
      return new RequestWriter.ContentWriter() {
        @Override
        public void write(OutputStream os) throws IOException {
          ((InputStream) requestBody).transferTo(os);
        }

        @Override
        public String getContentType() {
          return "application/octet-stream";
        }
      };
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.FlexibleSolrJerseyResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.FlexibleSolrJerseyResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.FlexibleSolrJerseyResponse.class);
    }
  }

  public static class Query
      extends SolrRequest<org.apache.solr.client.api.model.FlexibleSolrJerseyResponse> {
    private final IndexType indexType;
    private final String indexName;
    private String q;
    private List<String> fq;
    private String fl;
    private Integer rows;

    /**
     * Create a Query request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public Query(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/select"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
    }

    public void setQ(String q) {
      this.q = q;
    }

    public void setFq(List<String> fq) {
      this.fq = fq;
    }

    public void setFl(String fl) {
      this.fl = fl;
    }

    public void setRows(Integer rows) {
      this.rows = rows;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (q != null) {

        solrParams.add("q", q);
      }
      if (fq != null) {
        fq.forEach(v -> solrParams.add("fq", v));
      }
      if (fl != null) {

        solrParams.add("fl", fl);
      }
      if (rows != null) {

        solrParams.add("rows", rows.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("q");
      queryParams.add("fq");
      queryParams.add("fl");
      queryParams.add("rows");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.FlexibleSolrJerseyResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.FlexibleSolrJerseyResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.FlexibleSolrJerseyResponse.class);
    }
  }
}
