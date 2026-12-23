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
import org.apache.solr.client.api.model.DeleteNodeRequestBody;
import org.apache.solr.client.api.model.RejoinLeaderElectionRequestBody;
import org.apache.solr.client.api.model.ReplaceNodeRequestBody;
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
 * Experimental {@link SolrRequest}s for node, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class NodeApi {

  public static class DeleteNode
      extends SolrRequest<org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse> {
    private final DeleteNodeRequestBody requestBody;
    private final String nodeName;

    /**
     * Create a DeleteNode request object.
     *
     * @param nodeName Path param - The name of the node to be cleared. Usually of the form
     *     &#39;host:1234_solr&#39;.
     */
    public DeleteNode(String nodeName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cluster/nodes/{nodeName}/clear".replace("{" + "nodeName" + "}", nodeName),
          SolrRequestType.ADMIN);

      this.nodeName = nodeName;
      this.requestBody = new DeleteNodeRequestBody();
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

  public static class GetCommandStatus
      extends SolrRequest<org.apache.solr.client.api.model.GetNodeCommandStatusResponse> {
    private final String requestId;

    /**
     * Create a GetCommandStatus request object.
     *
     * @param requestId Path param - The user defined request-id for the asynchronous request.
     */
    public GetCommandStatus(String requestId) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/node/commands/{requestId}".replace("{" + "requestId" + "}", requestId),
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
    protected org.apache.solr.client.api.model.GetNodeCommandStatusResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.GetNodeCommandStatusResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.GetNodeCommandStatusResponse.class);
    }
  }

  public static class GetNodeProperties
      extends SolrRequest<org.apache.solr.client.api.model.NodePropertiesResponse> {

    /** Create a GetNodeProperties request object. */
    public GetNodeProperties() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("GET"), "/node/properties", SolrRequestType.ADMIN);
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
    protected org.apache.solr.client.api.model.NodePropertiesResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.NodePropertiesResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.NodePropertiesResponse.class);
    }
  }

  public static class GetNodeProperty
      extends SolrRequest<org.apache.solr.client.api.model.NodePropertiesResponse> {
    private final String propertyName;

    /**
     * Create a GetNodeProperty request object.
     *
     * @param propertyName Path param - Name of the system property to return.
     */
    public GetNodeProperty(String propertyName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/node/properties/{propertyName}".replace("{" + "propertyName" + "}", propertyName),
          SolrRequestType.ADMIN);

      this.propertyName = propertyName;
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
    protected org.apache.solr.client.api.model.NodePropertiesResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.NodePropertiesResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.NodePropertiesResponse.class);
    }
  }

  public static class GetPublicKey
      extends SolrRequest<org.apache.solr.client.api.model.PublicKeyResponse> {

    /** Create a GetPublicKey request object. */
    public GetPublicKey() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("GET"), "/node/key", SolrRequestType.ADMIN);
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
    protected org.apache.solr.client.api.model.PublicKeyResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.PublicKeyResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.PublicKeyResponse.class);
    }
  }

  public static class Healthcheck
      extends SolrRequest<org.apache.solr.client.api.model.NodeHealthResponse> {
    private Boolean requireHealthyCores;
    private Integer maxGenerationLag;

    /** Create a Healthcheck request object. */
    public Healthcheck() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("GET"), "/node/health", SolrRequestType.ADMIN);
    }

    public void setRequireHealthyCores(Boolean requireHealthyCores) {
      this.requireHealthyCores = requireHealthyCores;
    }

    /**
     * @param maxGenerationLag Maximum number of index generations a follower replica may lag behind
     *     its leader before the health check reports FAILURE. Only relevant when running in
     *     Standalone mode with leader/follower replication.
     */
    public void setMaxGenerationLag(Integer maxGenerationLag) {
      this.maxGenerationLag = maxGenerationLag;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (requireHealthyCores != null) {

        solrParams.add("requireHealthyCores", requireHealthyCores.toString());
      }
      if (maxGenerationLag != null) {

        solrParams.add("maxGenerationLag", maxGenerationLag.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("requireHealthyCores");
      queryParams.add("maxGenerationLag");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.NodeHealthResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.NodeHealthResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.NodeHealthResponse.class);
    }
  }

  public static class RejoinLeaderElection
      extends SolrRequest<org.apache.solr.client.api.model.AsyncJerseyResponse> {
    private final RejoinLeaderElectionRequestBody requestBody;

    /** Create a RejoinLeaderElection request object. */
    public RejoinLeaderElection() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/node/rejoin-leader-election",
          SolrRequestType.ADMIN);

      this.requestBody = new RejoinLeaderElectionRequestBody();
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
    public void setCore(String core) {
      this.requestBody.core = core;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setRejoinAtHead(Boolean rejoinAtHead) {
      this.requestBody.rejoinAtHead = rejoinAtHead;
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

  public static class ReplaceNode
      extends SolrRequest<org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse> {
    private final ReplaceNodeRequestBody requestBody;
    private final String sourceNodeName;

    /**
     * Create a ReplaceNode request object.
     *
     * @param sourceNodeName Path param - The name of the node to be replaced.
     */
    public ReplaceNode(String sourceNodeName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cluster/nodes/{sourceNodeName}/replace"
              .replace("{" + "sourceNodeName" + "}", sourceNodeName),
          SolrRequestType.ADMIN);

      this.sourceNodeName = sourceNodeName;
      this.requestBody = new ReplaceNodeRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param targetNodeName The target node where replicas will be copied. If this parameter is not
     *     provided, Solr will identify nodes automatically based on policies or number of cores in
     *     each node.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setTargetNodeName(String targetNodeName) {
      this.requestBody.targetNodeName = targetNodeName;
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
}
