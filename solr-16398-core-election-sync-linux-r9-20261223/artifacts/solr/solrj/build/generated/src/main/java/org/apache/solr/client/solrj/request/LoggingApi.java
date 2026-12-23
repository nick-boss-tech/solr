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
import org.apache.solr.client.api.model.LogLevelChange;
import org.apache.solr.client.api.model.SetThresholdRequestBody;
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
 * Experimental {@link SolrRequest}s for logging, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class LoggingApi {

  public static class FetchLocalLogMessages
      extends SolrRequest<org.apache.solr.client.api.model.LogMessagesResponse> {
    private Long since;

    /** Create a FetchLocalLogMessages request object. */
    public FetchLocalLogMessages() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("GET"), "/node/logging/messages", SolrRequestType.ADMIN);
    }

    public void setSince(Long since) {
      this.since = since;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (since != null) {

        solrParams.add("since", since.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("since");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.LogMessagesResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.LogMessagesResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.LogMessagesResponse.class);
    }
  }

  public static class ListAllLoggersAndLevels
      extends SolrRequest<org.apache.solr.client.api.model.ListLevelsResponse> {

    /** Create a ListAllLoggersAndLevels request object. */
    public ListAllLoggersAndLevels() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("GET"), "/node/logging/levels", SolrRequestType.ADMIN);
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
    protected org.apache.solr.client.api.model.ListLevelsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ListLevelsResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ListLevelsResponse.class);
    }
  }

  public static class ModifyLocalLogLevel
      extends SolrRequest<org.apache.solr.client.api.model.LoggingResponse> {
    private final List<LogLevelChange> requestBody;
    private String nodes;

    /** Create a ModifyLocalLogLevel request object. */
    public ModifyLocalLogLevel() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("PUT"), "/node/logging/levels", SolrRequestType.ADMIN);

      this.requestBody = new ArrayList<>();
    }

    public void addLogLevelChange(LogLevelChange entry) {
      this.requestBody.add(entry);
    }

    public void setNodes(String nodes) {
      this.nodes = nodes;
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
      if (nodes != null) {

        solrParams.add("nodes", nodes);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("nodes");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.LoggingResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.LoggingResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.LoggingResponse.class);
    }
  }

  public static class SetMessageThreshold
      extends SolrRequest<org.apache.solr.client.api.model.LoggingResponse> {
    private final SetThresholdRequestBody requestBody;

    /** Create a SetMessageThreshold request object. */
    public SetMessageThreshold() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/node/logging/messages/threshold",
          SolrRequestType.ADMIN);

      this.requestBody = new SetThresholdRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setLevel(String level) {
      this.requestBody.level = level;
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
    protected org.apache.solr.client.api.model.LoggingResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.LoggingResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.LoggingResponse.class);
    }
  }
}
