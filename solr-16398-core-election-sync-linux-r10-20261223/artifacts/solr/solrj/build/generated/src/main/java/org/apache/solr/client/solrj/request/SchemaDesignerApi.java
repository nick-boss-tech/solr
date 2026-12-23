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
import java.util.Map;
import java.util.Set;
import org.apache.solr.client.api.model.SchemaDesignerAddRequestBody;
import org.apache.solr.client.api.model.SchemaDesignerUpdateRequestBody;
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
 * Experimental {@link SolrRequest}s for schemaDesigner, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class SchemaDesignerApi {

  public static class AddSchemaObject
      extends SolrRequest<org.apache.solr.client.api.model.SchemaDesignerAddResponse> {
    private final SchemaDesignerAddRequestBody requestBody;
    private final String configSet;
    private Integer schemaVersion;

    /**
     * Create a AddSchemaObject request object.
     *
     * @param configSet Path param -
     */
    public AddSchemaObject(String configSet) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/schema-designer/{configSet}".replace("{" + "configSet" + "}", configSet),
          SolrRequestType.ADMIN);

      this.configSet = configSet;
      this.requestBody = new SchemaDesignerAddRequestBody();
    }

    public void setSchemaVersion(Integer schemaVersion) {
      this.schemaVersion = schemaVersion;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setAddField(Map<String, Object> addField) {
      this.requestBody.addField = addField;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setAddDynamicField(Map<String, Object> addDynamicField) {
      this.requestBody.addDynamicField = addDynamicField;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setAddCopyField(Map<String, Object> addCopyField) {
      this.requestBody.addCopyField = addCopyField;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setAddFieldType(Map<String, Object> addFieldType) {
      this.requestBody.addFieldType = addFieldType;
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
      if (schemaVersion != null) {

        solrParams.add("schemaVersion", schemaVersion.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("schemaVersion");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaDesignerAddResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaDesignerAddResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaDesignerAddResponse.class);
    }
  }

  public static class Analyze
      extends SolrRequest<org.apache.solr.client.api.model.SchemaDesignerAnalyzeResponse> {
    private final String configSet;
    private Integer schemaVersion;
    private String copyFrom;
    private String uniqueKeyField;
    private List<String> languages;
    private Boolean enableDynamicFields;
    private Boolean enableFieldGuessing;
    private Boolean enableNestedDocs;

    /**
     * Create a Analyze request object.
     *
     * @param configSet Path param -
     */
    public Analyze(String configSet) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/schema-designer/{configSet}/analyze".replace("{" + "configSet" + "}", configSet),
          SolrRequestType.ADMIN);

      this.configSet = configSet;
    }

    public void setSchemaVersion(Integer schemaVersion) {
      this.schemaVersion = schemaVersion;
    }

    public void setCopyFrom(String copyFrom) {
      this.copyFrom = copyFrom;
    }

    public void setUniqueKeyField(String uniqueKeyField) {
      this.uniqueKeyField = uniqueKeyField;
    }

    public void setLanguages(List<String> languages) {
      this.languages = languages;
    }

    public void setEnableDynamicFields(Boolean enableDynamicFields) {
      this.enableDynamicFields = enableDynamicFields;
    }

    public void setEnableFieldGuessing(Boolean enableFieldGuessing) {
      this.enableFieldGuessing = enableFieldGuessing;
    }

    public void setEnableNestedDocs(Boolean enableNestedDocs) {
      this.enableNestedDocs = enableNestedDocs;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (schemaVersion != null) {

        solrParams.add("schemaVersion", schemaVersion.toString());
      }
      if (copyFrom != null) {

        solrParams.add("copyFrom", copyFrom);
      }
      if (uniqueKeyField != null) {

        solrParams.add("uniqueKeyField", uniqueKeyField);
      }
      if (languages != null) {
        languages.forEach(v -> solrParams.add("languages", v));
      }
      if (enableDynamicFields != null) {

        solrParams.add("enableDynamicFields", enableDynamicFields.toString());
      }
      if (enableFieldGuessing != null) {

        solrParams.add("enableFieldGuessing", enableFieldGuessing.toString());
      }
      if (enableNestedDocs != null) {

        solrParams.add("enableNestedDocs", enableNestedDocs.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("schemaVersion");
      queryParams.add("copyFrom");
      queryParams.add("uniqueKeyField");
      queryParams.add("languages");
      queryParams.add("enableDynamicFields");
      queryParams.add("enableFieldGuessing");
      queryParams.add("enableNestedDocs");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaDesignerAnalyzeResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaDesignerAnalyzeResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaDesignerAnalyzeResponse.class);
    }
  }

  public static class CleanupTempSchema
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final String configSet;

    /**
     * Create a CleanupTempSchema request object.
     *
     * @param configSet Path param -
     */
    public CleanupTempSchema(String configSet) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/schema-designer/{configSet}".replace("{" + "configSet" + "}", configSet),
          SolrRequestType.ADMIN);

      this.configSet = configSet;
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
      extends SolrRequest<org.apache.solr.client.api.model.SchemaDesignerResponse> {
    private final String configSet;
    private final String dynamicFieldName;
    private Integer schemaVersion;

    /**
     * Create a DeleteDynamicField request object.
     *
     * @param configSet Path param -
     * @param dynamicFieldName Path param -
     */
    public DeleteDynamicField(String configSet, String dynamicFieldName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/schema-designer/{configSet}/dynamicfields/{dynamicFieldName}"
              .replace("{" + "configSet" + "}", configSet)
              .replace("{" + "dynamicFieldName" + "}", dynamicFieldName),
          SolrRequestType.ADMIN);

      this.configSet = configSet;
      this.dynamicFieldName = dynamicFieldName;
    }

    public void setSchemaVersion(Integer schemaVersion) {
      this.schemaVersion = schemaVersion;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (schemaVersion != null) {

        solrParams.add("schemaVersion", schemaVersion.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("schemaVersion");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaDesignerResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaDesignerResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaDesignerResponse.class);
    }
  }

  public static class DeleteField
      extends SolrRequest<org.apache.solr.client.api.model.SchemaDesignerResponse> {
    private final String configSet;
    private final String fieldName;
    private Integer schemaVersion;

    /**
     * Create a DeleteField request object.
     *
     * @param configSet Path param -
     * @param fieldName Path param -
     */
    public DeleteField(String configSet, String fieldName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/schema-designer/{configSet}/fields/{fieldName}"
              .replace("{" + "configSet" + "}", configSet)
              .replace("{" + "fieldName" + "}", fieldName),
          SolrRequestType.ADMIN);

      this.configSet = configSet;
      this.fieldName = fieldName;
    }

    public void setSchemaVersion(Integer schemaVersion) {
      this.schemaVersion = schemaVersion;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (schemaVersion != null) {

        solrParams.add("schemaVersion", schemaVersion.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("schemaVersion");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaDesignerResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaDesignerResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaDesignerResponse.class);
    }
  }

  public static class DeleteFieldType
      extends SolrRequest<org.apache.solr.client.api.model.SchemaDesignerResponse> {
    private final String configSet;
    private final String fieldTypeName;
    private Integer schemaVersion;

    /**
     * Create a DeleteFieldType request object.
     *
     * @param configSet Path param -
     * @param fieldTypeName Path param -
     */
    public DeleteFieldType(String configSet, String fieldTypeName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/schema-designer/{configSet}/fieldtypes/{fieldTypeName}"
              .replace("{" + "configSet" + "}", configSet)
              .replace("{" + "fieldTypeName" + "}", fieldTypeName),
          SolrRequestType.ADMIN);

      this.configSet = configSet;
      this.fieldTypeName = fieldTypeName;
    }

    public void setSchemaVersion(Integer schemaVersion) {
      this.schemaVersion = schemaVersion;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (schemaVersion != null) {

        solrParams.add("schemaVersion", schemaVersion.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("schemaVersion");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaDesignerResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaDesignerResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaDesignerResponse.class);
    }
  }

  public static class GetInfo
      extends SolrRequest<org.apache.solr.client.api.model.SchemaDesignerInfoResponse> {
    private final String configSet;

    /**
     * Create a GetInfo request object.
     *
     * @param configSet Path param -
     */
    public GetInfo(String configSet) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/schema-designer/{configSet}".replace("{" + "configSet" + "}", configSet),
          SolrRequestType.ADMIN);

      this.configSet = configSet;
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
    protected org.apache.solr.client.api.model.SchemaDesignerInfoResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaDesignerInfoResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaDesignerInfoResponse.class);
    }
  }

  public static class GetSampleValue
      extends SolrRequest<org.apache.solr.client.api.model.FlexibleSolrJerseyResponse> {
    private final String configSet;
    private String field;
    private String uniqueKeyField;
    private String docId;

    /**
     * Create a GetSampleValue request object.
     *
     * @param configSet Path param -
     */
    public GetSampleValue(String configSet) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/schema-designer/{configSet}/sample".replace("{" + "configSet" + "}", configSet),
          SolrRequestType.ADMIN);

      this.configSet = configSet;
    }

    public void setField(String field) {
      this.field = field;
    }

    public void setUniqueKeyField(String uniqueKeyField) {
      this.uniqueKeyField = uniqueKeyField;
    }

    public void setDocId(String docId) {
      this.docId = docId;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (field != null) {

        solrParams.add("field", field);
      }
      if (uniqueKeyField != null) {

        solrParams.add("uniqueKeyField", uniqueKeyField);
      }
      if (docId != null) {

        solrParams.add("docId", docId);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("field");
      queryParams.add("uniqueKeyField");
      queryParams.add("docId");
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

  public static class GetSchemaDiff
      extends SolrRequest<org.apache.solr.client.api.model.SchemaDesignerSchemaDiffResponse> {
    private final String configSet;

    /**
     * Create a GetSchemaDiff request object.
     *
     * @param configSet Path param -
     */
    public GetSchemaDiff(String configSet) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/schema-designer/{configSet}/diff".replace("{" + "configSet" + "}", configSet),
          SolrRequestType.ADMIN);

      this.configSet = configSet;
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
    protected org.apache.solr.client.api.model.SchemaDesignerSchemaDiffResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaDesignerSchemaDiffResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaDesignerSchemaDiffResponse.class);
    }
  }

  public static class ListCollectionsForConfig
      extends SolrRequest<org.apache.solr.client.api.model.ListCollectionsResponse> {
    private final String configSet;

    /**
     * Create a ListCollectionsForConfig request object.
     *
     * @param configSet Path param -
     */
    public ListCollectionsForConfig(String configSet) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/schema-designer/{configSet}/collections".replace("{" + "configSet" + "}", configSet),
          SolrRequestType.ADMIN);

      this.configSet = configSet;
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
    protected org.apache.solr.client.api.model.ListCollectionsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ListCollectionsResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ListCollectionsResponse.class);
    }
  }

  public static class ListDesignerConfigs
      extends SolrRequest<org.apache.solr.client.api.model.SchemaDesignerConfigsResponse> {

    /** Create a ListDesignerConfigs request object. */
    public ListDesignerConfigs() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("GET"), "/schema-designer/configs", SolrRequestType.ADMIN);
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
    protected org.apache.solr.client.api.model.SchemaDesignerConfigsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaDesignerConfigsResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaDesignerConfigsResponse.class);
    }
  }

  public static class PrepNewSchema
      extends SolrRequest<org.apache.solr.client.api.model.SchemaDesignerResponse> {
    private final String configSet;
    private String copyFrom;

    /**
     * Create a PrepNewSchema request object.
     *
     * @param configSet Path param -
     */
    public PrepNewSchema(String configSet) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/schema-designer/{configSet}/prep".replace("{" + "configSet" + "}", configSet),
          SolrRequestType.ADMIN);

      this.configSet = configSet;
    }

    public void setCopyFrom(String copyFrom) {
      this.copyFrom = copyFrom;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (copyFrom != null) {

        solrParams.add("copyFrom", copyFrom);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("copyFrom");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaDesignerResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaDesignerResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaDesignerResponse.class);
    }
  }

  public static class Publish
      extends SolrRequest<org.apache.solr.client.api.model.SchemaDesignerPublishResponse> {
    private final String configSet;
    private Integer schemaVersion;
    private String newCollection;
    private Boolean reloadCollections;
    private Integer numShards;
    private Integer replicationFactor;
    private Boolean indexToCollection;
    private Boolean cleanupTemp;
    private Boolean disableDesigner;

    /**
     * Create a Publish request object.
     *
     * @param configSet Path param -
     */
    public Publish(String configSet) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/schema-designer/{configSet}/publish".replace("{" + "configSet" + "}", configSet),
          SolrRequestType.ADMIN);

      this.configSet = configSet;
    }

    public void setSchemaVersion(Integer schemaVersion) {
      this.schemaVersion = schemaVersion;
    }

    public void setNewCollection(String newCollection) {
      this.newCollection = newCollection;
    }

    public void setReloadCollections(Boolean reloadCollections) {
      this.reloadCollections = reloadCollections;
    }

    public void setNumShards(Integer numShards) {
      this.numShards = numShards;
    }

    public void setReplicationFactor(Integer replicationFactor) {
      this.replicationFactor = replicationFactor;
    }

    public void setIndexToCollection(Boolean indexToCollection) {
      this.indexToCollection = indexToCollection;
    }

    public void setCleanupTemp(Boolean cleanupTemp) {
      this.cleanupTemp = cleanupTemp;
    }

    public void setDisableDesigner(Boolean disableDesigner) {
      this.disableDesigner = disableDesigner;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (schemaVersion != null) {

        solrParams.add("schemaVersion", schemaVersion.toString());
      }
      if (newCollection != null) {

        solrParams.add("newCollection", newCollection);
      }
      if (reloadCollections != null) {

        solrParams.add("reloadCollections", reloadCollections.toString());
      }
      if (numShards != null) {

        solrParams.add("numShards", numShards.toString());
      }
      if (replicationFactor != null) {

        solrParams.add("replicationFactor", replicationFactor.toString());
      }
      if (indexToCollection != null) {

        solrParams.add("indexToCollection", indexToCollection.toString());
      }
      if (cleanupTemp != null) {

        solrParams.add("cleanupTemp", cleanupTemp.toString());
      }
      if (disableDesigner != null) {

        solrParams.add("disableDesigner", disableDesigner.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("schemaVersion");
      queryParams.add("newCollection");
      queryParams.add("reloadCollections");
      queryParams.add("numShards");
      queryParams.add("replicationFactor");
      queryParams.add("indexToCollection");
      queryParams.add("cleanupTemp");
      queryParams.add("disableDesigner");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaDesignerPublishResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaDesignerPublishResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaDesignerPublishResponse.class);
    }
  }

  public static class Query
      extends SolrRequest<org.apache.solr.client.api.model.FlexibleSolrJerseyResponse> {
    private final String configSet;

    /**
     * Create a Query request object.
     *
     * @param configSet Path param -
     */
    public Query(String configSet) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/schema-designer/{configSet}/query".replace("{" + "configSet" + "}", configSet),
          SolrRequestType.ADMIN);

      this.configSet = configSet;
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

  public static class UpdateFileContents
      extends SolrRequest<org.apache.solr.client.api.model.SchemaDesignerFileContentsResponse> {
    private final Object requestBody;
    private final String configSet;
    private String _file;

    /**
     * Create a UpdateFileContents request object.
     *
     * @param configSet Path param -
     */
    public UpdateFileContents(String configSet, Object requestBody) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/schema-designer/{configSet}/file".replace("{" + "configSet" + "}", configSet),
          SolrRequestType.ADMIN);

      this.configSet = configSet;
      this.requestBody = requestBody;
    }

    public void setFile(String _file) {
      this._file = _file;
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
      if (_file != null) {

        solrParams.add("file", _file);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("file");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaDesignerFileContentsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaDesignerFileContentsResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaDesignerFileContentsResponse.class);
    }
  }

  public static class UpdateSchemaObject
      extends SolrRequest<org.apache.solr.client.api.model.SchemaDesignerUpdateResponse> {
    private final SchemaDesignerUpdateRequestBody requestBody;
    private final String configSet;
    private Integer schemaVersion;

    /**
     * Create a UpdateSchemaObject request object.
     *
     * @param configSet Path param -
     */
    public UpdateSchemaObject(String configSet) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/schema-designer/{configSet}".replace("{" + "configSet" + "}", configSet),
          SolrRequestType.ADMIN);

      this.configSet = configSet;
      this.requestBody = new SchemaDesignerUpdateRequestBody();
    }

    public void setSchemaVersion(Integer schemaVersion) {
      this.schemaVersion = schemaVersion;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setName(String name) {
      this.requestBody.name = name;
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
      if (schemaVersion != null) {

        solrParams.add("schemaVersion", schemaVersion.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("schemaVersion");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SchemaDesignerUpdateResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SchemaDesignerUpdateResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SchemaDesignerUpdateResponse.class);
    }
  }
}
