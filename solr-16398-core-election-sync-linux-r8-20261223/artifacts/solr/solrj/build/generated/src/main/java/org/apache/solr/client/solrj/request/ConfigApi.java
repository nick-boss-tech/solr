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
 * Experimental {@link SolrRequest}s for config, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class ConfigApi {

  public static class GetConfig
      extends SolrRequest<org.apache.solr.client.api.model.ConfigInfoResponse> {
    private final IndexType indexType;
    private final String indexName;
    private Boolean expandParams;

    /**
     * Create a GetConfig request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public GetConfig(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/config"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
    }

    /**
     * @param expandParams Expand request handler useParams and effective parameters
     */
    public void setExpandParams(Boolean expandParams) {
      this.expandParams = expandParams;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (expandParams != null) {

        solrParams.add("expandParams", expandParams.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("expandParams");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.ConfigInfoResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ConfigInfoResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ConfigInfoResponse.class);
    }
  }

  public static class GetConfigComponent
      extends SolrRequest<org.apache.solr.client.api.model.ConfigInfoResponse> {
    private final IndexType indexType;
    private final String indexName;
    private final String component;

    /**
     * Create a GetConfigComponent request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param component Path param - Name of the config component
     */
    public GetConfigComponent(IndexType indexType, String indexName, String component) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/config/{component}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "component" + "}", component),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.component = component;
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
    protected org.apache.solr.client.api.model.ConfigInfoResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ConfigInfoResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ConfigInfoResponse.class);
    }
  }

  public static class GetConfigComponentByName
      extends SolrRequest<org.apache.solr.client.api.model.ConfigInfoResponse> {
    private final IndexType indexType;
    private final String indexName;
    private final String component;
    private final String componentName;
    private Boolean meta;

    /**
     * Create a GetConfigComponentByName request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param component Path param - Name of the config component
     * @param componentName Path param - Name of the entry within the section
     */
    public GetConfigComponentByName(
        IndexType indexType, String indexName, String component, String componentName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/config/{component}/{componentName}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "component" + "}", component)
              .replace("{" + "componentName" + "}", componentName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.component = component;
      this.componentName = componentName;
    }

    /**
     * @param meta Include package metadata (_packageinfo_)
     */
    public void setMeta(Boolean meta) {
      this.meta = meta;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (meta != null) {

        solrParams.add("meta", meta.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("meta");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.ConfigInfoResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ConfigInfoResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ConfigInfoResponse.class);
    }
  }

  public static class GetOverlay
      extends SolrRequest<org.apache.solr.client.api.model.ConfigOverlayResponse> {
    private final IndexType indexType;
    private final String indexName;

    /**
     * Create a GetOverlay request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public GetOverlay(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/config/overlay"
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
    protected org.apache.solr.client.api.model.ConfigOverlayResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ConfigOverlayResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ConfigOverlayResponse.class);
    }
  }

  public static class GetRequestHandler
      extends SolrRequest<org.apache.solr.client.api.model.ConfigInfoResponse> {
    private final IndexType indexType;
    private final String indexName;
    private String componentName;
    private Boolean expandParams;
    private Boolean meta;

    /**
     * Create a GetRequestHandler request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public GetRequestHandler(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/config/requestHandlers"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
    }

    /**
     * @param componentName Name of the specific request handler
     */
    public void setComponentName(String componentName) {
      this.componentName = componentName;
    }

    /**
     * @param expandParams Expand request handler useParams and effective parameters
     */
    public void setExpandParams(Boolean expandParams) {
      this.expandParams = expandParams;
    }

    /**
     * @param meta Include package metadata (_packageinfo_)
     */
    public void setMeta(Boolean meta) {
      this.meta = meta;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (componentName != null) {

        solrParams.add("componentName", componentName);
      }
      if (expandParams != null) {

        solrParams.add("expandParams", expandParams.toString());
      }
      if (meta != null) {

        solrParams.add("meta", meta.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("componentName");
      queryParams.add("expandParams");
      queryParams.add("meta");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.ConfigInfoResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ConfigInfoResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ConfigInfoResponse.class);
    }
  }

  public static class GetZnodeVersion
      extends SolrRequest<org.apache.solr.client.api.model.ConfigZnodeVersionResponse> {
    private final IndexType indexType;
    private final String indexName;
    private Integer overlay;
    private Integer params;

    /**
     * Create a GetZnodeVersion request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public GetZnodeVersion(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/config/znodeVersion"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
    }

    /**
     * @param overlay Expected overlay znode version
     */
    public void setOverlay(Integer overlay) {
      this.overlay = overlay;
    }

    /**
     * @param params Expected request-params znode version
     */
    public void setParams(Integer params) {
      this.params = params;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (overlay != null) {

        solrParams.add("overlay", overlay.toString());
      }
      if (params != null) {

        solrParams.add("params", params.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("overlay");
      queryParams.add("params");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.ConfigZnodeVersionResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ConfigZnodeVersionResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ConfigZnodeVersionResponse.class);
    }
  }
}
