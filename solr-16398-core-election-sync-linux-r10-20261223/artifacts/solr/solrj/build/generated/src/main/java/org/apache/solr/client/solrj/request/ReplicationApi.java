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
import org.apache.solr.client.api.model.ReplicationEnabledRequestBody;
import org.apache.solr.client.api.model.ReplicationPollingRequestBody;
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
 * Experimental {@link SolrRequest}s for replication, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class ReplicationApi {

  public static class FetchCommits
      extends SolrRequest<org.apache.solr.client.api.model.CommitsResponse> {
    private final String coreName;

    /**
     * Create a FetchCommits request object.
     *
     * @param coreName Path param -
     */
    public FetchCommits(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cores/{coreName}/replication/commits".replace("{" + "coreName" + "}", coreName),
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
    protected org.apache.solr.client.api.model.CommitsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.CommitsResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.CommitsResponse.class);
    }
  }

  public static class FetchFile extends SolrRequest<InputStreamResponse> {
    private final String coreName;
    private final String filePath;
    private final String dirType;
    private String offset;
    private String len;
    private Boolean compression;
    private Boolean checksum;
    private Double maxWriteMBPerSec;
    private Long generation;

    /**
     * Create a FetchFile request object.
     *
     * @param coreName Path param -
     * @param filePath Path param -
     * @param dirType Path param - Directory type for specific filePath (cf or tlogFile). Defaults
     *     to Lucene index (file) directory if empty
     */
    public FetchFile(String coreName, String filePath, String dirType) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cores/{coreName}/replication/files/{filePath}"
              .replace("{" + "coreName" + "}", coreName)
              .replace("{" + "filePath" + "}", filePath),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.filePath = filePath;
      this.dirType = dirType;
    }

    /**
     * @param offset Output stream read/write offset
     */
    public void setOffset(String offset) {
      this.offset = offset;
    }

    public void setLen(String len) {
      this.len = len;
    }

    /**
     * @param compression Compress file output
     */
    public void setCompression(Boolean compression) {
      this.compression = compression;
    }

    /**
     * @param checksum Write checksum with output stream
     */
    public void setChecksum(Boolean checksum) {
      this.checksum = checksum;
    }

    /**
     * @param maxWriteMBPerSec Limit data write per seconds. Defaults to no throttling
     */
    public void setMaxWriteMBPerSec(Double maxWriteMBPerSec) {
      this.maxWriteMBPerSec = maxWriteMBPerSec;
    }

    /**
     * @param generation The generation number of the index
     */
    public void setGeneration(Long generation) {
      this.generation = generation;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (dirType != null) {

        solrParams.add("dirType", dirType);
      }
      if (offset != null) {

        solrParams.add("offset", offset);
      }
      if (len != null) {

        solrParams.add("len", len);
      }
      if (compression != null) {

        solrParams.add("compression", compression.toString());
      }
      if (checksum != null) {

        solrParams.add("checksum", checksum.toString());
      }
      if (maxWriteMBPerSec != null) {

        solrParams.add("maxWriteMBPerSec", maxWriteMBPerSec.toString());
      }
      if (generation != null) {

        solrParams.add("generation", generation.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("dirType");
      queryParams.add("offset");
      queryParams.add("len");
      queryParams.add("compression");
      queryParams.add("checksum");
      queryParams.add("maxWriteMBPerSec");
      queryParams.add("generation");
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

  public static class FetchFileList
      extends SolrRequest<org.apache.solr.client.api.model.FileListResponse> {
    private final String coreName;
    private final Long generation;

    /**
     * Create a FetchFileList request object.
     *
     * @param coreName Path param -
     * @param generation Path param - The generation number of the index
     */
    public FetchFileList(String coreName, Long generation) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cores/{coreName}/replication/files".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.generation = generation;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (generation != null) {

        solrParams.add("generation", generation.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("generation");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.FileListResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.FileListResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.FileListResponse.class);
    }
  }

  public static class FetchIndexVersion
      extends SolrRequest<org.apache.solr.client.api.model.IndexVersionResponse> {
    private final String coreName;

    /**
     * Create a FetchIndexVersion request object.
     *
     * @param coreName Path param -
     */
    public FetchIndexVersion(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cores/{coreName}/replication/indexversion".replace("{" + "coreName" + "}", coreName),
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
    protected org.apache.solr.client.api.model.IndexVersionResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.IndexVersionResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.IndexVersionResponse.class);
    }
  }

  public static class FetchReplicationDetails
      extends SolrRequest<org.apache.solr.client.api.model.ReplicationDetailsResponse> {
    private final String coreName;
    private Boolean follower;

    /**
     * Create a FetchReplicationDetails request object.
     *
     * @param coreName Path param -
     */
    public FetchReplicationDetails(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cores/{coreName}/replication".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
    }

    /**
     * @param follower When true on a follower, include nested details fetched from leader
     */
    public void setFollower(Boolean follower) {
      this.follower = follower;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (follower != null) {

        solrParams.add("follower", follower.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("follower");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.ReplicationDetailsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ReplicationDetailsResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ReplicationDetailsResponse.class);
    }
  }

  public static class SetReplicationEnabled
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final ReplicationEnabledRequestBody requestBody;
    private final String coreName;

    /**
     * Create a SetReplicationEnabled request object.
     *
     * @param coreName Path param -
     */
    public SetReplicationEnabled(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/cores/{coreName}/replication".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.requestBody = new ReplicationEnabledRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setEnabled(Boolean enabled) {
      this.requestBody.enabled = enabled;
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

  public static class SetReplicationPolling
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final ReplicationPollingRequestBody requestBody;
    private final String coreName;

    /**
     * Create a SetReplicationPolling request object.
     *
     * @param coreName Path param -
     */
    public SetReplicationPolling(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/cores/{coreName}/replication/polling".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.requestBody = new ReplicationPollingRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setEnabled(Boolean enabled) {
      this.requestBody.enabled = enabled;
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
