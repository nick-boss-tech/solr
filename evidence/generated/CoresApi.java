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
import java.util.Map;
import java.util.Set;
import org.apache.solr.client.api.model.CreateCoreParams;
import org.apache.solr.client.api.model.InstallCoreDataRequestBody;
import org.apache.solr.client.api.model.MergeIndexesRequestBody;
import org.apache.solr.client.api.model.PrepareCoreRecoveryRequestBody;
import org.apache.solr.client.api.model.RenameCoreRequestBody;
import org.apache.solr.client.api.model.RestoreCoreRequestBody;
import org.apache.solr.client.api.model.SplitCoreRequestBody;
import org.apache.solr.client.api.model.SwapCoresRequestBody;
import org.apache.solr.client.api.model.UnloadCoreRequestBody;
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
 * Experimental {@link SolrRequest}s for cores, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class CoresApi {

  public static class CreateCore
      extends SolrRequest<org.apache.solr.client.api.model.CreateCoreResponse> {
    private final CreateCoreParams requestBody;

    /** Create a CreateCore request object. */
    public CreateCore() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("POST"), "/cores", SolrRequestType.ADMIN);

      this.requestBody = new CreateCoreParams();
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

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setInstanceDir(String instanceDir) {
      this.requestBody.instanceDir = instanceDir;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setDataDir(String dataDir) {
      this.requestBody.dataDir = dataDir;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setUlogDir(String ulogDir) {
      this.requestBody.ulogDir = ulogDir;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setSchema(String schema) {
      this.requestBody.schema = schema;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setConfig(String config) {
      this.requestBody.config = config;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setConfigSet(String configSet) {
      this.requestBody.configSet = configSet;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setLoadOnStartup(Boolean loadOnStartup) {
      this.requestBody.loadOnStartup = loadOnStartup;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setShard(String shard) {
      this.requestBody.shard = shard;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setCollection(String collection) {
      this.requestBody.collection = collection;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setReplicaType(String replicaType) {
      this.requestBody.replicaType = replicaType;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setProperties(Map<String, String> properties) {
      this.requestBody.properties = properties;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setCollectionProperties(Map<String, String> collectionProperties) {
      this.requestBody.collectionProperties = collectionProperties;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setCoreNodeName(String coreNodeName) {
      this.requestBody.coreNodeName = coreNodeName;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setNumShards(Integer numShards) {
      this.requestBody.numShards = numShards;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setNewCollection(Boolean newCollection) {
      this.requestBody.newCollection = newCollection;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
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
    protected org.apache.solr.client.api.model.CreateCoreResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.CreateCoreResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.CreateCoreResponse.class);
    }
  }

  public static class GetAllCoreStatus
      extends SolrRequest<org.apache.solr.client.api.model.CoreStatusResponse> {
    private Boolean indexInfo;

    /** Create a GetAllCoreStatus request object. */
    public GetAllCoreStatus() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("GET"), "/cores", SolrRequestType.ADMIN);
    }

    public void setIndexInfo(Boolean indexInfo) {
      this.indexInfo = indexInfo;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (indexInfo != null) {

        solrParams.add("indexInfo", indexInfo.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("indexInfo");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.CoreStatusResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.CoreStatusResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.CoreStatusResponse.class);
    }
  }

  public static class GetCoreStatus
      extends SolrRequest<org.apache.solr.client.api.model.CoreStatusResponse> {
    private final String coreName;
    private Boolean indexInfo;

    /**
     * Create a GetCoreStatus request object.
     *
     * @param coreName Path param -
     */
    public GetCoreStatus(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cores/{coreName}".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
    }

    public void setIndexInfo(Boolean indexInfo) {
      this.indexInfo = indexInfo;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (indexInfo != null) {

        solrParams.add("indexInfo", indexInfo.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("indexInfo");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.CoreStatusResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.CoreStatusResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.CoreStatusResponse.class);
    }
  }

  public static class InstallCoreData
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final InstallCoreDataRequestBody requestBody;
    private final String coreName;

    /**
     * Create a InstallCoreData request object.
     *
     * @param coreName Path param -
     */
    public InstallCoreData(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cores/{coreName}/install".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.requestBody = new InstallCoreDataRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setLocation(String location) {
      this.requestBody.location = location;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setRepository(String repository) {
      this.requestBody.repository = repository;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setAsyncId(String asyncId) {
      this.requestBody.asyncId = asyncId;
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

  public static class MergeIndexes
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final MergeIndexesRequestBody requestBody;
    private final String coreName;

    /**
     * Create a MergeIndexes request object.
     *
     * @param coreName Path param - The core that the specified indices are merged into.
     */
    public MergeIndexes(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cores/{coreName}/merge-indices".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.requestBody = new MergeIndexesRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param indexDirs Multi-valued, directories that would be merged.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setIndexDirs(List<String> indexDirs) {
      this.requestBody.indexDirs = indexDirs;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param srcCores Multi-valued, source cores that would be merged.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setSrcCores(List<String> srcCores) {
      this.requestBody.srcCores = srcCores;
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

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setUpdateChain(String updateChain) {
      this.requestBody.updateChain = updateChain;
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

  public static class PrepareCoreRecovery
      extends SolrRequest<org.apache.solr.client.api.model.AsyncJerseyResponse> {
    private final PrepareCoreRecoveryRequestBody requestBody;
    private final String coreName;
    private String async;

    /**
     * Create a PrepareCoreRecovery request object.
     *
     * @param coreName Path param - The name of the receiving core.
     */
    public PrepareCoreRecovery(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cores/{coreName}/prep-recovery".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.requestBody = new PrepareCoreRecoveryRequestBody();
    }

    /**
     * @param async A nonempty ID for the async task.
     */
    public void setAsync(String async) {
      this.async = async;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param nodeName If supplied, must match the replica&#39;s node in cluster state.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setNodeName(String nodeName) {
      this.requestBody.nodeName = nodeName;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param coreNodeName Core node name of the replica whose state is checked.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setCoreNodeName(String coreNodeName) {
      this.requestBody.coreNodeName = coreNodeName;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param state Desired replica state
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setState(String state) {
      this.requestBody.state = state;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param checkLive If true, wait for the replica&#39;s node to be live; if false, wait for it
     *     to be absent from live nodes. If omitted, do not check liveness.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setCheckLive(Boolean checkLive) {
      this.requestBody.checkLive = checkLive;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param onlyIfLeader If true, reject a follower with HTTP 409 before queuing the request.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setOnlyIfLeader(Boolean onlyIfLeader) {
      this.requestBody.onlyIfLeader = onlyIfLeader;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param onlyIfLeaderActive If true, wait for the receiving core to be active both locally and
     *     in shard state. This does not require it to be the leader.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setOnlyIfLeaderActive(Boolean onlyIfLeaderActive) {
      this.requestBody.onlyIfLeaderActive = onlyIfLeaderActive;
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
      if (async != null) {

        solrParams.add("async", async);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("async");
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

  public static class ReloadCore
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final String coreName;

    /**
     * Create a ReloadCore request object.
     *
     * @param coreName Path param - The name of the core to reload.
     */
    public ReloadCore(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cores/{coreName}/reload".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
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

  public static class RenameCore
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final RenameCoreRequestBody requestBody;
    private final String coreName;

    /**
     * Create a RenameCore request object.
     *
     * @param coreName Path param -
     */
    public RenameCore(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cores/{coreName}/rename".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.requestBody = new RenameCoreRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param to The new name for the Solr core.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setTo(String to) {
      this.requestBody.to = to;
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

  public static class RequestApplyCoreUpdates
      extends SolrRequest<org.apache.solr.client.api.model.CoreUpdateBufferResponse> {
    private final String coreName;
    private String async;

    /**
     * Create a RequestApplyCoreUpdates request object.
     *
     * @param coreName Path param - The name of the core.
     */
    public RequestApplyCoreUpdates(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cores/{coreName}/apply-updates".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
    }

    /**
     * @param async The id to associate with the async task.
     */
    public void setAsync(String async) {
      this.async = async;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (async != null) {

        solrParams.add("async", async);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("async");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.CoreUpdateBufferResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.CoreUpdateBufferResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.CoreUpdateBufferResponse.class);
    }
  }

  public static class RequestBufferUpdates
      extends SolrRequest<org.apache.solr.client.api.model.CoreUpdateBufferResponse> {
    private final String coreName;
    private String async;

    /**
     * Create a RequestBufferUpdates request object.
     *
     * @param coreName Path param - The name of the core.
     */
    public RequestBufferUpdates(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cores/{coreName}/buffer-updates".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
    }

    /**
     * @param async The id to associate with the async task.
     */
    public void setAsync(String async) {
      this.async = async;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (async != null) {

        solrParams.add("async", async);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("async");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.CoreUpdateBufferResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.CoreUpdateBufferResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.CoreUpdateBufferResponse.class);
    }
  }

  public static class RequestCoreRecovery
      extends SolrRequest<org.apache.solr.client.api.model.AsyncJerseyResponse> {
    private final String coreName;
    private String async;

    /**
     * Create a RequestCoreRecovery request object.
     *
     * @param coreName Path param - The name of the core.
     */
    public RequestCoreRecovery(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cores/{coreName}/request-recovery".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
    }

    /**
     * @param async A nonempty ID for the async task.
     */
    public void setAsync(String async) {
      this.async = async;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (async != null) {

        solrParams.add("async", async);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("async");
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

  public static class RestoreCore
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final RestoreCoreRequestBody requestBody;
    private final String coreName;

    /**
     * Create a RestoreCore request object.
     *
     * @param coreName Path param - The name of the core to be restored
     */
    public RestoreCore(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cores/{coreName}/restore".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.requestBody = new RestoreCoreRequestBody();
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

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setShardBackupId(String shardBackupId) {
      this.requestBody.shardBackupId = shardBackupId;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setLocation(String location) {
      this.requestBody.location = location;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setAsync(String async) {
      this.requestBody.async = async;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setBackupRepository(String backupRepository) {
      this.requestBody.backupRepository = backupRepository;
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

  public static class SplitCore
      extends SolrRequest<org.apache.solr.client.api.model.SplitCoreResponse> {
    private final SplitCoreRequestBody requestBody;
    private final String coreName;

    /**
     * Create a SplitCore request object.
     *
     * @param coreName Path param - The name of the core to split.
     */
    public SplitCore(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cores/{coreName}/split".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.requestBody = new SplitCoreRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param path Multi-valued, file system paths to write the split pieces to.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setPath(List<String> path) {
      this.requestBody.path = path;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param targetCore Multi-valued, names of the cores to split the index into.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setTargetCore(List<String> targetCore) {
      this.requestBody.targetCore = targetCore;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param splitKey A route key to be used for splitting the index.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setSplitKey(String splitKey) {
      this.requestBody.splitKey = splitKey;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param splitMethod The method to use for splitting the index (e.g. &#39;rewrite&#39; or
     *     &#39;link&#39;).
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setSplitMethod(String splitMethod) {
      this.requestBody.splitMethod = splitMethod;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param getRanges When true, returns the range recommendations for splitting the index.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setGetRanges(Boolean getRanges) {
      this.requestBody.getRanges = getRanges;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param ranges Comma-separated hash ranges to split the index into (e.g. &#39;a-b,c-d&#39;).
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setRanges(String ranges) {
      this.requestBody.ranges = ranges;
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
    protected org.apache.solr.client.api.model.SplitCoreResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SplitCoreResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SplitCoreResponse.class);
    }
  }

  public static class SwapCores
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final SwapCoresRequestBody requestBody;
    private final String coreName;

    /**
     * Create a SwapCores request object.
     *
     * @param coreName Path param -
     */
    public SwapCores(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cores/{coreName}/swap".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.requestBody = new SwapCoresRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param with The name of the other core to be swapped.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setWith(String with) {
      this.requestBody.with = with;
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

  public static class UnloadCore
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final UnloadCoreRequestBody requestBody;
    private final String coreName;

    /**
     * Create a UnloadCore request object.
     *
     * @param coreName Path param -
     */
    public UnloadCore(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cores/{coreName}/unload".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.requestBody = new UnloadCoreRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param deleteIndex If true, will remove the index when unloading the core.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setDeleteIndex(Boolean deleteIndex) {
      this.requestBody.deleteIndex = deleteIndex;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param deleteDataDir If true, removes the data directory and all sub-directories.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setDeleteDataDir(Boolean deleteDataDir) {
      this.requestBody.deleteDataDir = deleteDataDir;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param deleteInstanceDir If true, removes everything related to the core, including the index
     *     directory, configuration files and other related files.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setDeleteInstanceDir(Boolean deleteInstanceDir) {
      this.requestBody.deleteInstanceDir = deleteInstanceDir;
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
