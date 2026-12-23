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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.solr.client.api.model.CopyFieldDestination;
import org.apache.solr.client.api.model.IndexType;
import org.apache.solr.client.api.model.SchemaChange;
import org.apache.solr.client.api.model.UpsertDynamicFieldOperation;
import org.apache.solr.client.api.model.UpsertFieldOperation;
import org.apache.solr.client.api.model.UpsertFieldTypeOperation;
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
 * Experimental {@link SolrRequest}s for schema, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class SchemaApi {

  public static class AddDynamicField
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final UpsertDynamicFieldOperation requestBody;
    private final IndexType indexType;
    private final String indexName;
    private final String dynamicFieldName;

    /**
     * Create a AddDynamicField request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param dynamicFieldName Path param -
     */
    public AddDynamicField(IndexType indexType, String indexName, String dynamicFieldName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/{indexType}/{indexName}/schema/dynamicfields/{dynamicFieldName}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "dynamicFieldName" + "}", dynamicFieldName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.dynamicFieldName = dynamicFieldName;
      this.requestBody = new UpsertDynamicFieldOperation();
    }

    /** Set additional properties to be included in the request body. */
    public void setAdditionalProperty(String property, Object value) {
      requestBody.setAdditionalProperty(property, value);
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

  public static class AddField
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final UpsertFieldOperation requestBody;
    private final IndexType indexType;
    private final String indexName;
    private final String fieldName;

    /**
     * Create a AddField request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param fieldName Path param -
     */
    public AddField(IndexType indexType, String indexName, String fieldName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/{indexType}/{indexName}/schema/fields/{fieldName}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "fieldName" + "}", fieldName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.fieldName = fieldName;
      this.requestBody = new UpsertFieldOperation();
    }

    /** Set additional properties to be included in the request body. */
    public void setAdditionalProperty(String property, Object value) {
      requestBody.setAdditionalProperty(property, value);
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

  public static class AddFieldType
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final UpsertFieldTypeOperation requestBody;
    private final IndexType indexType;
    private final String indexName;
    private final String fieldTypeName;

    /**
     * Create a AddFieldType request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param fieldTypeName Path param -
     */
    public AddFieldType(IndexType indexType, String indexName, String fieldTypeName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/{indexType}/{indexName}/schema/fieldtypes/{fieldTypeName}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "fieldTypeName" + "}", fieldTypeName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.fieldTypeName = fieldTypeName;
      this.requestBody = new UpsertFieldTypeOperation();
    }

    /** Set additional properties to be included in the request body. */
    public void setAdditionalProperty(String property, Object value) {
      requestBody.setAdditionalProperty(property, value);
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

  public static class AppendCopyFields
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final List<CopyFieldDestination> requestBody;
    private final IndexType indexType;
    private final String indexName;
    private final String sourceField;

    /**
     * Create a AppendCopyFields request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param sourceField Path param -
     */
    public AppendCopyFields(IndexType indexType, String indexName, String sourceField) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/{indexType}/{indexName}/schema/copyfields/{sourceField}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "sourceField" + "}", sourceField),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.sourceField = sourceField;
      this.requestBody = new ArrayList<>();
    }

    public void addCopyFieldDestination(CopyFieldDestination entry) {
      this.requestBody.add(entry);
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

  public static class BulkSchemaModification
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final List<SchemaChange> requestBody;
    private final IndexType indexType;
    private final String indexName;

    /**
     * Create a BulkSchemaModification request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public BulkSchemaModification(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/{indexType}/{indexName}/schema/bulk"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.requestBody = new ArrayList<>();
    }

    public void addSchemaChange(SchemaChange entry) {
      this.requestBody.add(entry);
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

  public static class DeleteCopyFields
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final IndexType indexType;
    private final String indexName;
    private final String sourceField;

    /**
     * Create a DeleteCopyFields request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param sourceField Path param -
     */
    public DeleteCopyFields(IndexType indexType, String indexName, String sourceField) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/{indexType}/{indexName}/schema/copyfields/{sourceField}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "sourceField" + "}", sourceField),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.sourceField = sourceField;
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

  public static class DeleteCopyFieldsByDestination
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final IndexType indexType;
    private final String indexName;
    private final String sourceField;
    private final String destinationFields;

    /**
     * Create a DeleteCopyFieldsByDestination request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param sourceField Path param -
     * @param destinationFields Path param -
     */
    public DeleteCopyFieldsByDestination(
        IndexType indexType, String indexName, String sourceField, String destinationFields) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/{indexType}/{indexName}/schema/copyfields/{sourceField}/{destinationFields}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "sourceField" + "}", sourceField)
              .replace("{" + "destinationFields" + "}", destinationFields),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.sourceField = sourceField;
      this.destinationFields = destinationFields;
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

  public static class DeleteDynamicField
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final IndexType indexType;
    private final String indexName;
    private final String dynamicFieldName;

    /**
     * Create a DeleteDynamicField request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param dynamicFieldName Path param -
     */
    public DeleteDynamicField(IndexType indexType, String indexName, String dynamicFieldName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/{indexType}/{indexName}/schema/dynamicfields/{dynamicFieldName}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "dynamicFieldName" + "}", dynamicFieldName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.dynamicFieldName = dynamicFieldName;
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

  public static class DeleteField
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final IndexType indexType;
    private final String indexName;
    private final String fieldName;

    /**
     * Create a DeleteField request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param fieldName Path param -
     */
    public DeleteField(IndexType indexType, String indexName, String fieldName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/{indexType}/{indexName}/schema/fields/{fieldName}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "fieldName" + "}", fieldName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.fieldName = fieldName;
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

  public static class DeleteFieldType
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final IndexType indexType;
    private final String indexName;
    private final String fieldTypeName;

    /**
     * Create a DeleteFieldType request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param fieldTypeName Path param -
     */
    public DeleteFieldType(IndexType indexType, String indexName, String fieldTypeName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/{indexType}/{indexName}/schema/fieldtypes/{fieldTypeName}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "fieldTypeName" + "}", fieldTypeName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.fieldTypeName = fieldTypeName;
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

  public static class GetDynamicFieldInfo
      extends SolrRequest<org.apache.solr.client.api.model.SchemaGetDynamicFieldInfoResponse> {
    private final IndexType indexType;
    private final String indexName;
    private final String dynamicFieldName;
    private Boolean includeMetadata;
    private Boolean showSolrMetadata;

    /**
     * Create a GetDynamicFieldInfo request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param dynamicFieldName Path param -
     */
    public GetDynamicFieldInfo(IndexType indexType, String indexName, String dynamicFieldName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/schema/dynamicfields/{dynamicFieldName}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "dynamicFieldName" + "}", dynamicFieldName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.dynamicFieldName = dynamicFieldName;
    }

    /**
     * @param includeMetadata Whether to include metadata. Defaults to false.
     */
    public void setIncludeMetadata(Boolean includeMetadata) {
      this.includeMetadata = includeMetadata;
    }

    /**
     * @param showSolrMetadata With includeMetadata, whether to include the solr: metadata keys that
     *     Solr derives for the schema and for the fields it uses itself. Defaults to false.
     */
    public void setShowSolrMetadata(Boolean showSolrMetadata) {
      this.showSolrMetadata = showSolrMetadata;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (includeMetadata != null) {

        solrParams.add("includeMetadata", includeMetadata.toString());
      }
      if (showSolrMetadata != null) {

        solrParams.add("showSolrMetadata", showSolrMetadata.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("includeMetadata");
      queryParams.add("showSolrMetadata");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaGetDynamicFieldInfoResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaGetDynamicFieldInfoResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaGetDynamicFieldInfoResponse.class);
    }
  }

  public static class GetFieldInfo
      extends SolrRequest<org.apache.solr.client.api.model.SchemaGetFieldInfoResponse> {
    private final IndexType indexType;
    private final String indexName;
    private final String fieldName;
    private Boolean includeMetadata;
    private Boolean showSolrMetadata;

    /**
     * Create a GetFieldInfo request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param fieldName Path param -
     */
    public GetFieldInfo(IndexType indexType, String indexName, String fieldName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/schema/fields/{fieldName}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "fieldName" + "}", fieldName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.fieldName = fieldName;
    }

    /**
     * @param includeMetadata Whether to include metadata. Defaults to false.
     */
    public void setIncludeMetadata(Boolean includeMetadata) {
      this.includeMetadata = includeMetadata;
    }

    /**
     * @param showSolrMetadata With includeMetadata, whether to include the solr: metadata keys that
     *     Solr derives for the schema and for the fields it uses itself. Defaults to false.
     */
    public void setShowSolrMetadata(Boolean showSolrMetadata) {
      this.showSolrMetadata = showSolrMetadata;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (includeMetadata != null) {

        solrParams.add("includeMetadata", includeMetadata.toString());
      }
      if (showSolrMetadata != null) {

        solrParams.add("showSolrMetadata", showSolrMetadata.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("includeMetadata");
      queryParams.add("showSolrMetadata");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaGetFieldInfoResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaGetFieldInfoResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaGetFieldInfoResponse.class);
    }
  }

  public static class GetFieldTypeInfo
      extends SolrRequest<org.apache.solr.client.api.model.SchemaGetFieldTypeInfoResponse> {
    private final IndexType indexType;
    private final String indexName;
    private final String fieldTypeName;
    private Boolean includeMetadata;
    private Boolean showSolrMetadata;

    /**
     * Create a GetFieldTypeInfo request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param fieldTypeName Path param -
     */
    public GetFieldTypeInfo(IndexType indexType, String indexName, String fieldTypeName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/schema/fieldtypes/{fieldTypeName}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "fieldTypeName" + "}", fieldTypeName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.fieldTypeName = fieldTypeName;
    }

    /**
     * @param includeMetadata Whether to include metadata. Defaults to false.
     */
    public void setIncludeMetadata(Boolean includeMetadata) {
      this.includeMetadata = includeMetadata;
    }

    /**
     * @param showSolrMetadata With includeMetadata, whether to include the solr: metadata keys that
     *     Solr derives for the schema and for the fields it uses itself. Defaults to false.
     */
    public void setShowSolrMetadata(Boolean showSolrMetadata) {
      this.showSolrMetadata = showSolrMetadata;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (includeMetadata != null) {

        solrParams.add("includeMetadata", includeMetadata.toString());
      }
      if (showSolrMetadata != null) {

        solrParams.add("showSolrMetadata", showSolrMetadata.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("includeMetadata");
      queryParams.add("showSolrMetadata");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaGetFieldTypeInfoResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaGetFieldTypeInfoResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaGetFieldTypeInfoResponse.class);
    }
  }

  public static class GetSchemaInfo
      extends SolrRequest<org.apache.solr.client.api.model.SchemaInfoResponse> {
    private final IndexType indexType;
    private final String indexName;
    private Boolean includeMetadata;
    private Boolean showSolrMetadata;

    /**
     * Create a GetSchemaInfo request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public GetSchemaInfo(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/schema"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
    }

    /**
     * @param includeMetadata Whether to include metadata. Defaults to false.
     */
    public void setIncludeMetadata(Boolean includeMetadata) {
      this.includeMetadata = includeMetadata;
    }

    /**
     * @param showSolrMetadata With includeMetadata, whether to include the solr: metadata keys that
     *     Solr derives for the schema and for the fields it uses itself. Defaults to false.
     */
    public void setShowSolrMetadata(Boolean showSolrMetadata) {
      this.showSolrMetadata = showSolrMetadata;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (includeMetadata != null) {

        solrParams.add("includeMetadata", includeMetadata.toString());
      }
      if (showSolrMetadata != null) {

        solrParams.add("showSolrMetadata", showSolrMetadata.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("includeMetadata");
      queryParams.add("showSolrMetadata");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaInfoResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaInfoResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaInfoResponse.class);
    }
  }

  public static class GetSchemaName
      extends SolrRequest<org.apache.solr.client.api.model.SchemaNameResponse> {
    private final IndexType indexType;
    private final String indexName;

    /**
     * Create a GetSchemaName request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public GetSchemaName(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/schema/name"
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
    protected org.apache.solr.client.api.model.SchemaNameResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaNameResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaNameResponse.class);
    }
  }

  public static class GetSchemaSimilarity
      extends SolrRequest<org.apache.solr.client.api.model.SchemaSimilarityResponse> {
    private final IndexType indexType;
    private final String indexName;

    /**
     * Create a GetSchemaSimilarity request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public GetSchemaSimilarity(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/schema/similarity"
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
    protected org.apache.solr.client.api.model.SchemaSimilarityResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaSimilarityResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaSimilarityResponse.class);
    }
  }

  public static class GetSchemaUniqueKey
      extends SolrRequest<org.apache.solr.client.api.model.SchemaUniqueKeyResponse> {
    private final IndexType indexType;
    private final String indexName;

    /**
     * Create a GetSchemaUniqueKey request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public GetSchemaUniqueKey(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/schema/uniquekey"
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
    protected org.apache.solr.client.api.model.SchemaUniqueKeyResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaUniqueKeyResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaUniqueKeyResponse.class);
    }
  }

  public static class GetSchemaVersion
      extends SolrRequest<org.apache.solr.client.api.model.SchemaVersionResponse> {
    private final IndexType indexType;
    private final String indexName;

    /**
     * Create a GetSchemaVersion request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public GetSchemaVersion(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/schema/version"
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
    protected org.apache.solr.client.api.model.SchemaVersionResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaVersionResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaVersionResponse.class);
    }
  }

  public static class GetSchemaZkVersion
      extends SolrRequest<org.apache.solr.client.api.model.SchemaZkVersionResponse> {
    private final IndexType indexType;
    private final String indexName;
    private Integer refreshIfBelowVersion;

    /**
     * Create a GetSchemaZkVersion request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public GetSchemaZkVersion(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/schema/zkversion"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
    }

    public void setRefreshIfBelowVersion(Integer refreshIfBelowVersion) {
      this.refreshIfBelowVersion = refreshIfBelowVersion;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (refreshIfBelowVersion != null) {

        solrParams.add("refreshIfBelowVersion", refreshIfBelowVersion.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("refreshIfBelowVersion");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaZkVersionResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaZkVersionResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaZkVersionResponse.class);
    }
  }

  public static class ListCopyFields
      extends SolrRequest<org.apache.solr.client.api.model.SchemaListCopyFieldsResponse> {
    private final IndexType indexType;
    private final String indexName;

    /**
     * Create a ListCopyFields request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public ListCopyFields(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/schema/copyfields"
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
    protected org.apache.solr.client.api.model.SchemaListCopyFieldsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaListCopyFieldsResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaListCopyFieldsResponse.class);
    }
  }

  public static class ListCopyFieldsBySource
      extends SolrRequest<org.apache.solr.client.api.model.SchemaListCopyFieldsResponse> {
    private final IndexType indexType;
    private final String indexName;
    private final String sourceField;

    /**
     * Create a ListCopyFieldsBySource request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param sourceField Path param -
     */
    public ListCopyFieldsBySource(IndexType indexType, String indexName, String sourceField) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/schema/copyfields/{sourceField}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "sourceField" + "}", sourceField),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.sourceField = sourceField;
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
    protected org.apache.solr.client.api.model.SchemaListCopyFieldsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaListCopyFieldsResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaListCopyFieldsResponse.class);
    }
  }

  public static class ListDynamicFields
      extends SolrRequest<org.apache.solr.client.api.model.SchemaListDynamicFieldsResponse> {
    private final IndexType indexType;
    private final String indexName;
    private Boolean includeMetadata;
    private Boolean showSolrMetadata;

    /**
     * Create a ListDynamicFields request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public ListDynamicFields(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/schema/dynamicfields"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
    }

    /**
     * @param includeMetadata Whether to include metadata. Defaults to false.
     */
    public void setIncludeMetadata(Boolean includeMetadata) {
      this.includeMetadata = includeMetadata;
    }

    /**
     * @param showSolrMetadata With includeMetadata, whether to include the solr: metadata keys that
     *     Solr derives for the schema and for the fields it uses itself. Defaults to false.
     */
    public void setShowSolrMetadata(Boolean showSolrMetadata) {
      this.showSolrMetadata = showSolrMetadata;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (includeMetadata != null) {

        solrParams.add("includeMetadata", includeMetadata.toString());
      }
      if (showSolrMetadata != null) {

        solrParams.add("showSolrMetadata", showSolrMetadata.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("includeMetadata");
      queryParams.add("showSolrMetadata");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaListDynamicFieldsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaListDynamicFieldsResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaListDynamicFieldsResponse.class);
    }
  }

  public static class ListSchemaFieldTypes
      extends SolrRequest<org.apache.solr.client.api.model.SchemaListFieldTypesResponse> {
    private final IndexType indexType;
    private final String indexName;
    private Boolean includeMetadata;
    private Boolean showSolrMetadata;

    /**
     * Create a ListSchemaFieldTypes request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public ListSchemaFieldTypes(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/schema/fieldtypes"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
    }

    /**
     * @param includeMetadata Whether to include metadata. Defaults to false.
     */
    public void setIncludeMetadata(Boolean includeMetadata) {
      this.includeMetadata = includeMetadata;
    }

    /**
     * @param showSolrMetadata With includeMetadata, whether to include the solr: metadata keys that
     *     Solr derives for the schema and for the fields it uses itself. Defaults to false.
     */
    public void setShowSolrMetadata(Boolean showSolrMetadata) {
      this.showSolrMetadata = showSolrMetadata;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (includeMetadata != null) {

        solrParams.add("includeMetadata", includeMetadata.toString());
      }
      if (showSolrMetadata != null) {

        solrParams.add("showSolrMetadata", showSolrMetadata.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("includeMetadata");
      queryParams.add("showSolrMetadata");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaListFieldTypesResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaListFieldTypesResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaListFieldTypesResponse.class);
    }
  }

  public static class ListSchemaFields
      extends SolrRequest<org.apache.solr.client.api.model.SchemaListFieldsResponse> {
    private final IndexType indexType;
    private final String indexName;
    private Boolean includeMetadata;
    private Boolean showSolrMetadata;

    /**
     * Create a ListSchemaFields request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     */
    public ListSchemaFields(IndexType indexType, String indexName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/{indexType}/{indexName}/schema/fields"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
    }

    /**
     * @param includeMetadata Whether to include metadata. Defaults to false.
     */
    public void setIncludeMetadata(Boolean includeMetadata) {
      this.includeMetadata = includeMetadata;
    }

    /**
     * @param showSolrMetadata With includeMetadata, whether to include the solr: metadata keys that
     *     Solr derives for the schema and for the fields it uses itself. Defaults to false.
     */
    public void setShowSolrMetadata(Boolean showSolrMetadata) {
      this.showSolrMetadata = showSolrMetadata;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (includeMetadata != null) {

        solrParams.add("includeMetadata", includeMetadata.toString());
      }
      if (showSolrMetadata != null) {

        solrParams.add("showSolrMetadata", showSolrMetadata.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("includeMetadata");
      queryParams.add("showSolrMetadata");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaListFieldsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaListFieldsResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaListFieldsResponse.class);
    }
  }

  public static class UpsertCopyFields
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final List<CopyFieldDestination> requestBody;
    private final IndexType indexType;
    private final String indexName;
    private final String sourceField;

    /**
     * Create a UpsertCopyFields request object.
     *
     * @param indexType Path param -
     * @param indexName Path param -
     * @param sourceField Path param -
     */
    public UpsertCopyFields(IndexType indexType, String indexName, String sourceField) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/{indexType}/{indexName}/schema/copyfields/{sourceField}"
              .replace("{" + "indexType" + "}", indexType.toString())
              .replace("{" + "indexName" + "}", indexName)
              .replace("{" + "sourceField" + "}", sourceField),
          SolrRequestType.ADMIN);

      this.indexType = indexType;
      this.indexName = indexName;
      this.sourceField = sourceField;
      this.requestBody = new ArrayList<>();
    }

    public void addCopyFieldDestination(CopyFieldDestination entry) {
      this.requestBody.add(entry);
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
}
