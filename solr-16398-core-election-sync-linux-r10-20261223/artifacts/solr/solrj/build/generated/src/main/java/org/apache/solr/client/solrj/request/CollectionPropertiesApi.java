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
import org.apache.solr.client.api.model.UpdateCollectionPropertyRequestBody;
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
 * Experimental {@link SolrRequest}s for collectionProperties, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class CollectionPropertiesApi {

  public static class CreateOrUpdateCollectionProperty
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final UpdateCollectionPropertyRequestBody requestBody;
    private final String collName;
    private final String propName;

    /**
     * Create a CreateOrUpdateCollectionProperty request object.
     *
     * @param collName Path param -
     * @param propName Path param -
     */
    public CreateOrUpdateCollectionProperty(String collName, String propName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/collections/{collName}/properties/{propName}"
              .replace("{" + "collName" + "}", collName)
              .replace("{" + "propName" + "}", propName),
          SolrRequestType.ADMIN);

      this.collName = collName;
      this.propName = propName;
      this.requestBody = new UpdateCollectionPropertyRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setValue(String value) {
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

  public static class DeleteCollectionProperty
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final String collName;
    private final String propName;

    /**
     * Create a DeleteCollectionProperty request object.
     *
     * @param collName Path param -
     * @param propName Path param -
     */
    public DeleteCollectionProperty(String collName, String propName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/collections/{collName}/properties/{propName}"
              .replace("{" + "collName" + "}", collName)
              .replace("{" + "propName" + "}", propName),
          SolrRequestType.ADMIN);

      this.collName = collName;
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

  public static class GetCollectionProperty
      extends SolrRequest<org.apache.solr.client.api.model.GetCollectionPropertyResponse> {
    private final String collName;
    private final String propName;

    /**
     * Create a GetCollectionProperty request object.
     *
     * @param collName Path param -
     * @param propName Path param -
     */
    public GetCollectionProperty(String collName, String propName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/collections/{collName}/properties/{propName}"
              .replace("{" + "collName" + "}", collName)
              .replace("{" + "propName" + "}", propName),
          SolrRequestType.ADMIN);

      this.collName = collName;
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
    protected org.apache.solr.client.api.model.GetCollectionPropertyResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.GetCollectionPropertyResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.GetCollectionPropertyResponse.class);
    }
  }

  public static class ListCollectionProperties
      extends SolrRequest<org.apache.solr.client.api.model.ListCollectionPropertiesResponse> {
    private final String collName;

    /**
     * Create a ListCollectionProperties request object.
     *
     * @param collName Path param -
     */
    public ListCollectionProperties(String collName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/collections/{collName}/properties".replace("{" + "collName" + "}", collName),
          SolrRequestType.ADMIN);

      this.collName = collName;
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
    protected org.apache.solr.client.api.model.ListCollectionPropertiesResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ListCollectionPropertiesResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ListCollectionPropertiesResponse.class);
    }
  }
}
