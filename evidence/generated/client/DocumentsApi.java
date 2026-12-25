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
 * Experimental {@link SolrRequest}s for documents, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class DocumentsApi {

  public static class GetDocument
      extends SolrRequest<org.apache.solr.client.api.model.GetDocumentResponse> {
    private final IndexType indexType;
    private final String indexName;
    private final String id;
    private String fl;

    /**
     * Create a GetDocument request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param id Path param - The unique id of the document to fetch.
     */
    public GetDocument(IndexType indexType, String indexName, String id) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/documents/{id}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "id" + "}", id),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.id = id;
    }

    /**
     * @param fl Comma-separated list of fields to return.
     */
    public void setFl(String fl) {
      this.fl = fl;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (fl != null) {

        solrParams.add("fl", fl);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("fl");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.GetDocumentResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.GetDocumentResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.GetDocumentResponse.class);
    }
  }

  public static class ListDocuments
      extends SolrRequest<org.apache.solr.client.api.model.ListDocumentsResponse> {
    private final IndexType indexType;
    private final String indexName;
    private final List<String> ids;
    private String fl;
    private List<String> fq;

    /**
     * Create a ListDocuments request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param ids Path param - Unique ids of the documents to fetch. Each value may itself be a
     *     comma-separated list.
     */
    public ListDocuments(IndexType indexType, String indexName, List<String> ids) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/documents"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.ids = ids;
    }

    /**
     * @param fl Comma-separated list of fields to return.
     */
    public void setFl(String fl) {
      this.fl = fl;
    }

    /**
     * @param fq Filter queries; documents not matching all of them are omitted.
     */
    public void setFq(List<String> fq) {
      this.fq = fq;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (ids != null) {
        ids.forEach(v -> solrParams.add("ids", v));
      }
      if (fl != null) {

        solrParams.add("fl", fl);
      }
      if (fq != null) {
        fq.forEach(v -> solrParams.add("fq", v));
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("ids");
      queryParams.add("fl");
      queryParams.add("fq");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.ListDocumentsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ListDocumentsResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ListDocumentsResponse.class);
    }
  }
}
