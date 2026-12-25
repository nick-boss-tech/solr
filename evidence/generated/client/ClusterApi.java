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
import org.apache.solr.client.api.model.BalanceReplicasRequestBody;
import org.apache.solr.client.api.model.MigrateReplicasRequestBody;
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
 * Experimental {@link SolrRequest}s for cluster, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class ClusterApi {

  public static class BalanceReplicas
      extends SolrRequest<org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse> {
    private final BalanceReplicasRequestBody requestBody;

    /** Create a BalanceReplicas request object. */
    public BalanceReplicas() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("POST"), "/cluster/replicas/balance", SolrRequestType.ADMIN);

      this.requestBody = new BalanceReplicasRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param nodes The set of nodes across which replicas will be balanced. Defaults to all live
     *     data nodes.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setNodes(Set<String> nodes) {
      this.requestBody.nodes = nodes;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param waitForFinalState If true, the request will complete only when all affected replicas
     *     become active. If false, the API will return the status of the single action, which may
     *     be before the new replica is online and active.
     */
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

  public static class DeleteAllClusterCommandStatuses
      extends SolrRequest<org.apache.solr.client.api.model.DeleteClusterCommandStatusResponse> {

    /** Create a DeleteAllClusterCommandStatuses request object. */
    public DeleteAllClusterCommandStatuses() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("DELETE"), "/cluster/commands", SolrRequestType.ADMIN);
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
    protected org.apache.solr.client.api.model.DeleteClusterCommandStatusResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.DeleteClusterCommandStatusResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.DeleteClusterCommandStatusResponse.class);
    }
  }

  public static class DeleteClusterCommandStatus
      extends SolrRequest<org.apache.solr.client.api.model.DeleteClusterCommandStatusResponse> {
    private final String requestId;

    /**
     * Create a DeleteClusterCommandStatus request object.
     *
     * @param requestId Path param - The user defined request-id whose stored response should be
     *     cleared.
     */
    public DeleteClusterCommandStatus(String requestId) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/cluster/commands/{requestId}".replace("{" + "requestId" + "}", requestId),
          SolrRequestType.ADMIN);

      this.requestId = requestId;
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
    protected org.apache.solr.client.api.model.DeleteClusterCommandStatusResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.DeleteClusterCommandStatusResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.DeleteClusterCommandStatusResponse.class);
    }
  }

  public static class GetClusterCommandStatus
      extends SolrRequest<org.apache.solr.client.api.model.GetClusterCommandStatusResponse> {
    private final String requestId;

    /**
     * Create a GetClusterCommandStatus request object.
     *
     * @param requestId Path param - The user defined request-id for the asynchronous request.
     */
    public GetClusterCommandStatus(String requestId) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cluster/commands/{requestId}".replace("{" + "requestId" + "}", requestId),
          SolrRequestType.ADMIN);

      this.requestId = requestId;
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
    protected org.apache.solr.client.api.model.GetClusterCommandStatusResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.GetClusterCommandStatusResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.GetClusterCommandStatusResponse.class);
    }
  }

  public static class ListClusterNodes
      extends SolrRequest<org.apache.solr.client.api.model.ListClusterNodesResponse> {

    /** Create a ListClusterNodes request object. */
    public ListClusterNodes() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("GET"), "/cluster/nodes", SolrRequestType.ADMIN);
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
    protected org.apache.solr.client.api.model.ListClusterNodesResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ListClusterNodesResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ListClusterNodesResponse.class);
    }
  }

  public static class MigrateReplicas
      extends SolrRequest<org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse> {
    private final MigrateReplicasRequestBody requestBody;

    /** Create a MigrateReplicas request object. */
    public MigrateReplicas() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("POST"), "/cluster/replicas/migrate", SolrRequestType.ADMIN);

      this.requestBody = new MigrateReplicasRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param sourceNodes The set of nodes which all replicas will be migrated off of.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setSourceNodes(Set<String> sourceNodes) {
      this.requestBody.sourceNodes = sourceNodes;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param targetNodes A set of nodes to migrate the replicas to. If this is not provided, then
     *     the API will use the live data nodes not in &#39;sourceNodes&#39;.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setTargetNodes(Set<String> targetNodes) {
      this.requestBody.targetNodes = targetNodes;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param waitForFinalState If true, the request will complete only when all affected replicas
     *     become active. If false, the API will return the status of the single action, which may
     *     be before the new replicas are online and active.
     */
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
