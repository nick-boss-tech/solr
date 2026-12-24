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
import org.apache.solr.client.api.model.BalanceShardUniqueRequestBody;
import org.apache.solr.client.api.model.CreateCollectionRequestBody;
import org.apache.solr.client.api.model.CreateCollectionRouterProperties;
import org.apache.solr.client.api.model.MigrateDocsRequestBody;
import org.apache.solr.client.api.model.RebalanceLeadersRequestBody;
import org.apache.solr.client.api.model.ReindexCollectionRequestBody;
import org.apache.solr.client.api.model.ReloadCollectionRequestBody;
import org.apache.solr.client.api.model.RenameCollectionRequestBody;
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
 * Experimental {@link SolrRequest}s for collections, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class CollectionsApi {

  public static class BalanceShardUnique
      extends SolrRequest<org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse> {
    private final BalanceShardUniqueRequestBody requestBody;
    private final String collectionName;

    /**
     * Create a BalanceShardUnique request object.
     *
     * @param collectionName Path param -
     */
    public BalanceShardUnique(String collectionName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/collections/{collectionName}/balance-shard-unique"
              .replace("{" + "collectionName" + "}", collectionName),
          SolrRequestType.ADMIN);

      this.collectionName = collectionName;
      this.requestBody = new BalanceShardUniqueRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setProperty(String property) {
      this.requestBody.property = property;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setOnlyActiveNodes(Boolean onlyActiveNodes) {
      this.requestBody.onlyActiveNodes = onlyActiveNodes;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setShardUnique(Boolean shardUnique) {
      this.requestBody.shardUnique = shardUnique;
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
    protected org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse.class);
    }
  }

  public static class CreateCollection
      extends SolrRequest<org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse> {
    private final CreateCollectionRequestBody requestBody;

    /** Create a CreateCollection request object. */
    public CreateCollection() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("POST"), "/collections", SolrRequestType.ADMIN);

      this.requestBody = new CreateCollectionRequestBody();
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
    public void setReplicationFactor(Integer replicationFactor) {
      this.requestBody.replicationFactor = replicationFactor;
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
    public void setShardNames(List<String> shardNames) {
      this.requestBody.shardNames = shardNames;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setPullReplicas(Integer pullReplicas) {
      this.requestBody.pullReplicas = pullReplicas;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setTlogReplicas(Integer tlogReplicas) {
      this.requestBody.tlogReplicas = tlogReplicas;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setNrtReplicas(Integer nrtReplicas) {
      this.requestBody.nrtReplicas = nrtReplicas;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setWaitForFinalState(Boolean waitForFinalState) {
      this.requestBody.waitForFinalState = waitForFinalState;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setPerReplicaState(Boolean perReplicaState) {
      this.requestBody.perReplicaState = perReplicaState;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setAlias(String alias) {
      this.requestBody.alias = alias;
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
    public void setRouter(CreateCollectionRouterProperties router) {
      this.requestBody.router = router;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setNodeSet(List<String> nodeSet) {
      this.requestBody.nodeSet = nodeSet;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setCreateReplicas(Boolean createReplicas) {
      this.requestBody.createReplicas = createReplicas;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setShuffleNodes(Boolean shuffleNodes) {
      this.requestBody.shuffleNodes = shuffleNodes;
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
    protected org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse.class);
    }
  }

  public static class DeleteCollection
      extends SolrRequest<org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse> {
    private final String collectionName;
    private Boolean followAliases;
    private String async;

    /**
     * Create a DeleteCollection request object.
     *
     * @param collectionName Path param - The name of the collection to be deleted.
     */
    public DeleteCollection(String collectionName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/collections/{collectionName}".replace("{" + "collectionName" + "}", collectionName),
          SolrRequestType.ADMIN);

      this.collectionName = collectionName;
    }

    public void setFollowAliases(Boolean followAliases) {
      this.followAliases = followAliases;
    }

    /**
     * @param async An ID to track the request asynchronously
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
      if (followAliases != null) {

        solrParams.add("followAliases", followAliases.toString());
      }
      if (async != null) {

        solrParams.add("async", async);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("followAliases");
      queryParams.add("async");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse.class);
    }
  }

  public static class GetCollectionStatus
      extends SolrRequest<org.apache.solr.client.api.model.CollectionStatusResponse> {
    private final String collectionName;
    private Boolean coreInfo;
    private Boolean segments;
    private Boolean fieldInfo;
    private Boolean rawSize;
    private Boolean rawSizeSummary;
    private Boolean rawSizeDetails;
    private Float rawSizeSamplingPercent;
    private Boolean sizeInfo;

    /**
     * Create a GetCollectionStatus request object.
     *
     * @param collectionName Path param - The name of the collection return metadata for
     */
    public GetCollectionStatus(String collectionName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/collections/{collectionName}".replace("{" + "collectionName" + "}", collectionName),
          SolrRequestType.ADMIN);

      this.collectionName = collectionName;
    }

    /**
     * @param coreInfo Boolean flag to include metadata (e.g. index an data directories, IndexWriter
     *     configuration, etc.) about each shard leader&#39;s core
     */
    public void setCoreInfo(Boolean coreInfo) {
      this.coreInfo = coreInfo;
    }

    /**
     * @param segments Boolean flag to include metadata and statistics about the segments used by
     *     each shard leader. Implicitly set to true by &#39;fieldInfo&#39; and &#39;sizeInfo&#39;
     */
    public void setSegments(Boolean segments) {
      this.segments = segments;
    }

    /**
     * @param fieldInfo Boolean flag to include statistics about the indexed fields present on each
     *     shard leader. Implicitly sets the &#39;segments&#39; flag to &#39;true&#39;
     */
    public void setFieldInfo(Boolean fieldInfo) {
      this.fieldInfo = fieldInfo;
    }

    /**
     * @param rawSize Boolean flag to include simple estimates of the disk size taken up by each
     *     field (e.g. \&quot;id\&quot;, \&quot;_version_\&quot;) and by each index data structure
     *     (e.g. &#39;storedFields&#39;, &#39;docValues_numeric&#39;).
     */
    public void setRawSize(Boolean rawSize) {
      this.rawSize = rawSize;
    }

    /**
     * @param rawSizeSummary Boolean flag to include more involved estimates of the disk size taken
     *     up by index data structures, on a per-field basis (e.g. how much data does the
     *     \&quot;id\&quot; field contribute to &#39;storedField&#39; index files). More detail than
     *     &#39;rawSize&#39;, less detail than &#39;rawSizeDetails&#39;.
     */
    public void setRawSizeSummary(Boolean rawSizeSummary) {
      this.rawSizeSummary = rawSizeSummary;
    }

    /**
     * @param rawSizeDetails Boolean flag to include detailed statistics about the disk size taken
     *     up by various fields and data structures. More detail than &#39;rawSize&#39; and
     *     &#39;rawSizeSummary&#39;.
     */
    public void setRawSizeDetails(Boolean rawSizeDetails) {
      this.rawSizeDetails = rawSizeDetails;
    }

    /**
     * @param rawSizeSamplingPercent Percentage (between 0 and 100) of data to read when estimating
     *     index size and statistics. Defaults to 5.0 (i.e. 5%).
     */
    public void setRawSizeSamplingPercent(Float rawSizeSamplingPercent) {
      this.rawSizeSamplingPercent = rawSizeSamplingPercent;
    }

    /**
     * @param sizeInfo Boolean flag to include information about the largest index files for each
     *     Lucene segment.. Implicitly sets the &#39;segment&#39; flag to &#39;true&#39;
     */
    public void setSizeInfo(Boolean sizeInfo) {
      this.sizeInfo = sizeInfo;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (coreInfo != null) {

        solrParams.add("coreInfo", coreInfo.toString());
      }
      if (segments != null) {

        solrParams.add("segments", segments.toString());
      }
      if (fieldInfo != null) {

        solrParams.add("fieldInfo", fieldInfo.toString());
      }
      if (rawSize != null) {

        solrParams.add("rawSize", rawSize.toString());
      }
      if (rawSizeSummary != null) {

        solrParams.add("rawSizeSummary", rawSizeSummary.toString());
      }
      if (rawSizeDetails != null) {

        solrParams.add("rawSizeDetails", rawSizeDetails.toString());
      }
      if (rawSizeSamplingPercent != null) {

        solrParams.add("rawSizeSamplingPercent", rawSizeSamplingPercent.toString());
      }
      if (sizeInfo != null) {

        solrParams.add("sizeInfo", sizeInfo.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("coreInfo");
      queryParams.add("segments");
      queryParams.add("fieldInfo");
      queryParams.add("rawSize");
      queryParams.add("rawSizeSummary");
      queryParams.add("rawSizeDetails");
      queryParams.add("rawSizeSamplingPercent");
      queryParams.add("sizeInfo");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.CollectionStatusResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.CollectionStatusResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.CollectionStatusResponse.class);
    }
  }

  public static class ListCollections
      extends SolrRequest<org.apache.solr.client.api.model.ListCollectionsResponse> {
    private Boolean detailed;
    private String collection;
    private String shard;
    private String route;
    private Boolean prs;

    /** Create a ListCollections request object. */
    public ListCollections() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("GET"), "/collections", SolrRequestType.ADMIN);
    }

    /**
     * @param detailed When true, return the collections, shards, and replicas tree (in
     *     &#39;collectionsDetail&#39;) instead of the plain collection name list.
     */
    public void setDetailed(Boolean detailed) {
      this.detailed = detailed;
    }

    /**
     * @param collection Only used when &#39;detailed&#39; is true. Collection or alias to return.
     *     Omit to return every collection. An alias returns the collections it points at.
     */
    public void setCollection(String collection) {
      this.collection = collection;
    }

    /**
     * @param shard Only used when &#39;detailed&#39; is true. Shard or comma-separated shards to
     *     return. Applied to each selected collection.
     */
    public void setShard(String shard) {
      this.shard = shard;
    }

    /**
     * @param route Only used when &#39;detailed&#39; is true. Route key of a document. Limits the
     *     tree to the shard that would hold that document.
     */
    public void setRoute(String route) {
      this.route = route;
    }

    /**
     * @param prs Only used when &#39;detailed&#39; is true. Include per-replica state when the
     *     collection uses it.
     */
    public void setPrs(Boolean prs) {
      this.prs = prs;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (detailed != null) {

        solrParams.add("detailed", detailed.toString());
      }
      if (collection != null) {

        solrParams.add("collection", collection);
      }
      if (shard != null) {

        solrParams.add("shard", shard);
      }
      if (route != null) {

        solrParams.add("_route_", route);
      }
      if (prs != null) {

        solrParams.add("prs", prs.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("detailed");
      queryParams.add("collection");
      queryParams.add("shard");
      queryParams.add("_route_");
      queryParams.add("prs");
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

  public static class MigrateDocs
      extends SolrRequest<org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse> {
    private final MigrateDocsRequestBody requestBody;
    private final String collectionName;

    /**
     * Create a MigrateDocs request object.
     *
     * @param collectionName Path param -
     */
    public MigrateDocs(String collectionName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/collections/{collectionName}/migrate"
              .replace("{" + "collectionName" + "}", collectionName),
          SolrRequestType.ADMIN);

      this.collectionName = collectionName;
      this.requestBody = new MigrateDocsRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setTarget(String target) {
      this.requestBody.target = target;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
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
     * @param forwardTimeout Seconds to keep forwarding writes for the split key from the source to
     *     the target collection. Defaults to 600.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setForwardTimeout(Integer forwardTimeout) {
      this.requestBody.forwardTimeout = forwardTimeout;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setFollowAliases(Boolean followAliases) {
      this.requestBody.followAliases = followAliases;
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
    protected org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse.class);
    }
  }

  public static class RebalanceLeaders
      extends SolrRequest<org.apache.solr.client.api.model.RebalanceLeadersResponse> {
    private final RebalanceLeadersRequestBody requestBody;
    private final String collectionName;

    /**
     * Create a RebalanceLeaders request object.
     *
     * @param collectionName Path param -
     */
    public RebalanceLeaders(String collectionName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/collections/{collectionName}/rebalance-leaders"
              .replace("{" + "collectionName" + "}", collectionName),
          SolrRequestType.ADMIN);

      this.collectionName = collectionName;
      this.requestBody = new RebalanceLeadersRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param maxAtOnce The maximum number of leader reassignments to have in progress at once.
     *     Defaults to no limit.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setMaxAtOnce(Integer maxAtOnce) {
      this.requestBody.maxAtOnce = maxAtOnce;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param maxWaitSeconds How long to wait, in seconds, for leadership changes to complete.
     *     Defaults to 60.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setMaxWaitSeconds(Integer maxWaitSeconds) {
      this.requestBody.maxWaitSeconds = maxWaitSeconds;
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
    protected org.apache.solr.client.api.model.RebalanceLeadersResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.RebalanceLeadersResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.RebalanceLeadersResponse.class);
    }
  }

  public static class ReindexCollection
      extends SolrRequest<org.apache.solr.client.api.model.ReindexCollectionResponse> {
    private final ReindexCollectionRequestBody requestBody;
    private final String collectionName;

    /**
     * Create a ReindexCollection request object.
     *
     * @param collectionName Path param -
     */
    public ReindexCollection(String collectionName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/collections/{collectionName}/reindex"
              .replace("{" + "collectionName" + "}", collectionName),
          SolrRequestType.ADMIN);

      this.collectionName = collectionName;
      this.requestBody = new ReindexCollectionRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setCmd(String cmd) {
      this.requestBody.cmd = cmd;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setRemoveSource(Boolean removeSource) {
      this.requestBody.removeSource = removeSource;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setTarget(String target) {
      this.requestBody.target = target;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setConfigName(String configName) {
      this.requestBody.configName = configName;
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
    public void setReplicationFactor(Integer replicationFactor) {
      this.requestBody.replicationFactor = replicationFactor;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setNrtReplicas(Integer nrtReplicas) {
      this.requestBody.nrtReplicas = nrtReplicas;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setTlogReplicas(Integer tlogReplicas) {
      this.requestBody.tlogReplicas = tlogReplicas;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setPullReplicas(Integer pullReplicas) {
      this.requestBody.pullReplicas = pullReplicas;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setCreateNodeSet(String createNodeSet) {
      this.requestBody.createNodeSet = createNodeSet;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setCreateNodeSetShuffle(Boolean createNodeSetShuffle) {
      this.requestBody.createNodeSetShuffle = createNodeSetShuffle;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setShards(String shards) {
      this.requestBody.shards = shards;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setRows(Integer rows) {
      this.requestBody.rows = rows;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setQuery(String query) {
      this.requestBody.query = query;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setFields(String fields) {
      this.requestBody.fields = fields;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setFollowAliases(Boolean followAliases) {
      this.requestBody.followAliases = followAliases;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setRouterProperties(Map<String, Object> routerProperties) {
      this.requestBody.routerProperties = routerProperties;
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
    protected org.apache.solr.client.api.model.ReindexCollectionResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ReindexCollectionResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ReindexCollectionResponse.class);
    }
  }

  public static class ReloadCollection
      extends SolrRequest<org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse> {
    private final ReloadCollectionRequestBody requestBody;
    private final String collectionName;

    /**
     * Create a ReloadCollection request object.
     *
     * @param collectionName Path param -
     */
    public ReloadCollection(String collectionName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/collections/{collectionName}/reload"
              .replace("{" + "collectionName" + "}", collectionName),
          SolrRequestType.ADMIN);

      this.collectionName = collectionName;
      this.requestBody = new ReloadCollectionRequestBody();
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
    protected org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse.class);
    }
  }

  public static class RenameCollection
      extends SolrRequest<org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse> {
    private final RenameCollectionRequestBody requestBody;
    private final String collectionName;

    /**
     * Create a RenameCollection request object.
     *
     * @param collectionName Path param -
     */
    public RenameCollection(String collectionName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/collections/{collectionName}/rename"
              .replace("{" + "collectionName" + "}", collectionName),
          SolrRequestType.ADMIN);

      this.collectionName = collectionName;
      this.requestBody = new RenameCollectionRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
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
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setFollowAliases(Boolean followAliases) {
      this.requestBody.followAliases = followAliases;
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
    protected org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse.class);
    }
  }
}
