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
 * Experimental {@link SolrRequest}s for paramSets, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class ParamSetsApi {

  public static class GetParamSet
      extends SolrRequest<org.apache.solr.client.api.model.ParamSetsResponse> {
    private final IndexType indexType;
    private final String indexName;
    private final String paramSetName;

    /**
     * Create a GetParamSet request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param paramSetName Path param - Name of the paramset
     */
    public GetParamSet(IndexType indexType, String indexName, String paramSetName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/config/paramsets/{paramSetName}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "paramSetName" + "}", paramSetName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.paramSetName = paramSetName;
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
    protected org.apache.solr.client.api.model.ParamSetsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ParamSetsResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ParamSetsResponse.class);
    }
  }

  public static class ListParamSets
      extends SolrRequest<org.apache.solr.client.api.model.ParamSetsResponse> {
    private final IndexType indexType;
    private final String indexName;

    /**
     * Create a ListParamSets request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public ListParamSets(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/config/paramsets"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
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
    protected org.apache.solr.client.api.model.ParamSetsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ParamSetsResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ParamSetsResponse.class);
    }
  }
}
