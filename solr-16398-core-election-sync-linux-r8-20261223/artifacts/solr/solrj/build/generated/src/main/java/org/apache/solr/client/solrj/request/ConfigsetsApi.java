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
import java.util.Map;
import java.util.Set;
import org.apache.solr.client.api.model.CloneConfigsetRequestBody;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.request.json.JacksonContentWriter;
import org.apache.solr.client.solrj.response.InputStreamResponse;
import org.apache.solr.client.solrj.response.InputStreamResponseParser;
import org.apache.solr.client.solrj.response.ResponseParser;
import org.apache.solr.client.solrj.response.json.JacksonDataBindResponseParser;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.params.SolrParams;
import org.apache.solr.common.util.NamedList;

// WARNING: This class is generated from a Mustache template; any intended
// changes should be made to the underlying template and not this file directly.

/**
 * Experimental {@link SolrRequest}s for configsets, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class ConfigsetsApi {

  public static class CloneExistingConfigSet
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final CloneConfigsetRequestBody requestBody;

    /** Create a CloneExistingConfigSet request object. */
    public CloneExistingConfigSet() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("POST"), "/configsets", SolrRequestType.ADMIN);

      this.requestBody = new CloneConfigsetRequestBody();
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
    public void setBaseConfigSet(String baseConfigSet) {
      this.requestBody.baseConfigSet = baseConfigSet;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setProperties(Map<String, Object> properties) {
      this.requestBody.properties = properties;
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

  public static class DeleteConfigSet
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final String configSetName;

    /**
     * Create a DeleteConfigSet request object.
     *
     * @param configSetName Path param -
     */
    public DeleteConfigSet(String configSetName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/configsets/{configSetName}".replace("{" + "configSetName" + "}", configSetName),
          SolrRequestType.ADMIN);

      this.configSetName = configSetName;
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

  public static class DownloadConfigSet extends SolrRequest<InputStreamResponse> {
    private final String configSetName;

    /**
     * Create a DownloadConfigSet request object.
     *
     * @param configSetName Path param -
     */
    public DownloadConfigSet(String configSetName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/configsets/{configSetName}/files".replace("{" + "configSetName" + "}", configSetName),
          SolrRequestType.ADMIN);

      this.configSetName = configSetName;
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
    protected InputStreamResponse createResponse(NamedList<Object> namedList) {
      return new InputStreamResponse();
    }

    @Override
    public InputStreamResponseParser getResponseParser() {
      return new InputStreamResponseParser("json");
    }
  }

  public static class GetConfigSetFile extends SolrRequest<InputStreamResponse> {
    private final String configSetName;
    private final String filePath;

    /**
     * Create a GetConfigSetFile request object.
     *
     * @param configSetName Path param -
     * @param filePath Path param -
     */
    public GetConfigSetFile(String configSetName, String filePath) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/configsets/{configSetName}/files/{filePath}"
              .replace("{" + "configSetName" + "}", configSetName)
              .replace("{" + "filePath" + "}", filePath),
          SolrRequestType.ADMIN);

      this.configSetName = configSetName;
      this.filePath = filePath;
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
    protected InputStreamResponse createResponse(NamedList<Object> namedList) {
      return new InputStreamResponse();
    }

    @Override
    public InputStreamResponseParser getResponseParser() {
      return new InputStreamResponseParser("json");
    }
  }

  public static class ListConfigSet
      extends SolrRequest<org.apache.solr.client.api.model.ListConfigsetsResponse> {

    /** Create a ListConfigSet request object. */
    public ListConfigSet() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("GET"), "/configsets", SolrRequestType.ADMIN);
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
    protected org.apache.solr.client.api.model.ListConfigsetsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ListConfigsetsResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ListConfigsetsResponse.class);
    }
  }

  public static class UploadConfigSet
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final Object requestBody;
    private final String configSetName;
    private Boolean overwrite;
    private Boolean cleanup;

    /**
     * Create a UploadConfigSet request object.
     *
     * @param configSetName Path param -
     */
    public UploadConfigSet(String configSetName, Object requestBody) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/configsets/{configSetName}".replace("{" + "configSetName" + "}", configSetName),
          SolrRequestType.ADMIN);

      this.configSetName = configSetName;
      this.requestBody = requestBody;
    }

    public void setOverwrite(Boolean overwrite) {
      this.overwrite = overwrite;
    }

    public void setCleanup(Boolean cleanup) {
      this.cleanup = cleanup;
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
      if (overwrite != null) {

        solrParams.add("overwrite", overwrite.toString());
      }
      if (cleanup != null) {

        solrParams.add("cleanup", cleanup.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("overwrite");
      queryParams.add("cleanup");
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

  public static class UploadConfigSetFile
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final Object requestBody;
    private final String configSetName;
    private final String filePath;

    /**
     * Create a UploadConfigSetFile request object.
     *
     * @param configSetName Path param -
     * @param filePath Path param -
     */
    public UploadConfigSetFile(String configSetName, String filePath, Object requestBody) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/configsets/{configSetName}/files/{filePath}"
              .replace("{" + "configSetName" + "}", configSetName)
              .replace("{" + "filePath" + "}", filePath),
          SolrRequestType.ADMIN);

      this.configSetName = configSetName;
      this.filePath = filePath;
      this.requestBody = requestBody;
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
