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
import java.util.Map;
import java.util.Set;
import org.apache.solr.client.api.model.UpdateAliasPropertiesRequestBody;
import org.apache.solr.client.api.model.UpdateAliasPropertyRequestBody;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.request.json.JacksonContentWriter;
import org.apache.solr.client.solrj.response.ResponseParser;
import org.apache.solr.client.solrj.response.json.JacksonDataBindResponseParser;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.params.SolrParams;
import org.apache.solr.common.util.NamedList;

// WARNING: This class is generated from a Mustache template; any intended
// changes should be made to the underlying template and not this file directly.

/**
 * Experimental {@link SolrRequest}s for aliasProperties, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class AliasPropertiesApi {

  public static class CreateOrUpdateAliasProperty
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final UpdateAliasPropertyRequestBody requestBody;
    private final String aliasName;
    private final String propName;

    /**
     * Create a CreateOrUpdateAliasProperty request object.
     *
     * @param aliasName Path param - Alias Name
     * @param propName Path param - Property Name
     */
    public CreateOrUpdateAliasProperty(String aliasName, String propName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/aliases/{aliasName}/properties/{propName}"
              .replace("{" + "aliasName" + "}", aliasName)
              .replace("{" + "propName" + "}", propName),
          SolrRequestType.ADMIN);

      this.aliasName = aliasName;
      this.propName = propName;
      this.requestBody = new UpdateAliasPropertyRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setValue(Object value) {
      this.requestBody.value = value;
    }

    @Override
    @SuppressWarnings("unchecked")
    public RequestWriter.ContentWriter getContentWriter(String _expectedTypeIGNORE) {
      // v2 only supports JSON request bodies, so we ignore this type coming from the RequestWriter
      return new JacksonContentWriter(requestBody);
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
    protected org.apache.solr.client.api.model.SolrJerseyResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SolrJerseyResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SolrJerseyResponse.class);
    }
  }

  public static class DeleteAliasProperty
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final String aliasName;
    private final String propName;

    /**
     * Create a DeleteAliasProperty request object.
     *
     * @param aliasName Path param - Alias Name
     * @param propName Path param - Property Name
     */
    public DeleteAliasProperty(String aliasName, String propName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/aliases/{aliasName}/properties/{propName}"
              .replace("{" + "aliasName" + "}", aliasName)
              .replace("{" + "propName" + "}", propName),
          SolrRequestType.ADMIN);

      this.aliasName = aliasName;
      this.propName = propName;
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
    protected org.apache.solr.client.api.model.SolrJerseyResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SolrJerseyResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SolrJerseyResponse.class);
    }
  }

  public static class GetAliasProperty
      extends SolrRequest<org.apache.solr.client.api.model.GetAliasPropertyResponse> {
    private final String aliasName;
    private final String propName;

    /**
     * Create a GetAliasProperty request object.
     *
     * @param aliasName Path param - Alias Name
     * @param propName Path param - Property Name
     */
    public GetAliasProperty(String aliasName, String propName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/aliases/{aliasName}/properties/{propName}"
              .replace("{" + "aliasName" + "}", aliasName)
              .replace("{" + "propName" + "}", propName),
          SolrRequestType.ADMIN);

      this.aliasName = aliasName;
      this.propName = propName;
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
    protected org.apache.solr.client.api.model.GetAliasPropertyResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.GetAliasPropertyResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.GetAliasPropertyResponse.class);
    }
  }

  public static class GetAllAliasProperties
      extends SolrRequest<org.apache.solr.client.api.model.GetAllAliasPropertiesResponse> {
    private final String aliasName;

    /**
     * Create a GetAllAliasProperties request object.
     *
     * @param aliasName Path param - Alias Name
     */
    public GetAllAliasProperties(String aliasName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/aliases/{aliasName}/properties".replace("{" + "aliasName" + "}", aliasName),
          SolrRequestType.ADMIN);

      this.aliasName = aliasName;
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
    protected org.apache.solr.client.api.model.GetAllAliasPropertiesResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.GetAllAliasPropertiesResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.GetAllAliasPropertiesResponse.class);
    }
  }

  public static class UpdateAliasProperties
      extends SolrRequest<org.apache.solr.client.api.model.AsyncJerseyResponse> {
    private final UpdateAliasPropertiesRequestBody requestBody;
    private final String aliasName;

    /**
     * Create a UpdateAliasProperties request object.
     *
     * @param aliasName Path param - Alias Name
     */
    public UpdateAliasProperties(String aliasName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/aliases/{aliasName}/properties".replace("{" + "aliasName" + "}", aliasName),
          SolrRequestType.ADMIN);

      this.aliasName = aliasName;
      this.requestBody = new UpdateAliasPropertiesRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param properties Properties and values to be updated on alias.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setProperties(Map<String, Object> properties) {
      this.requestBody.properties = properties;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param async Request ID to track this action which will be processed asynchronously.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setAsync(String async) {
      this.requestBody.async = async;
    }

    @Override
    @SuppressWarnings("unchecked")
    public RequestWriter.ContentWriter getContentWriter(String _expectedTypeIGNORE) {
      // v2 only supports JSON request bodies, so we ignore this type coming from the RequestWriter
      return new JacksonContentWriter(requestBody);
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
    protected org.apache.solr.client.api.model.AsyncJerseyResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.AsyncJerseyResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.AsyncJerseyResponse.class);
    }
  }
}
