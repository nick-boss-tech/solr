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
import java.util.Set;
import org.apache.solr.client.solrj.SolrRequest;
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
 * Experimental {@link SolrRequest}s for fileStore, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class FileStoreApi {

  public static class DeleteFile
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final String filePath;
    private Boolean localDelete;

    /**
     * Create a DeleteFile request object.
     *
     * @param filePath Path param - Path to a file or directory within the filestore
     */
    public DeleteFile(String filePath) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/cluster/filestore/files{filePath}".replace("{" + "filePath" + "}", filePath),
          SolrRequestType.ADMIN);

      this.filePath = filePath;
    }

    /**
     * @param localDelete Indicates whether the deletion should only be done on the receiving node.
     *     For internal use only
     */
    public void setLocalDelete(Boolean localDelete) {
      this.localDelete = localDelete;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (localDelete != null) {

        solrParams.add("localDelete", localDelete.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("localDelete");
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

  public static class FetchFile
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final String path;
    private String getFrom;

    /**
     * Create a FetchFile request object.
     *
     * @param path Path param - Path to a file or directory within the filestore
     */
    public FetchFile(String path) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cluster/filestore/commands/fetch{path}".replace("{" + "path" + "}", path),
          SolrRequestType.ADMIN);

      this.path = path;
    }

    /**
     * @param getFrom An optional Solr node name to fetch the file from, typically in the form
     *     \&quot;host:port_solr\&quot;.
     */
    public void setGetFrom(String getFrom) {
      this.getFrom = getFrom;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (getFrom != null) {

        solrParams.add("getFrom", getFrom);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("getFrom");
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

  public static class GetFile extends SolrRequest<InputStreamResponse> {
    private final String filePath;

    /**
     * Create a GetFile request object.
     *
     * @param filePath Path param - Path to a file or directory within the filestore
     */
    public GetFile(String filePath) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cluster/filestore/files{filePath}".replace("{" + "filePath" + "}", filePath),
          SolrRequestType.ADMIN);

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

  public static class GetMetadata
      extends SolrRequest<org.apache.solr.client.api.model.FileStoreDirectoryListingResponse> {
    private final String path;

    /**
     * Create a GetMetadata request object.
     *
     * @param path Path param - Path to a file or directory within the filestore
     */
    public GetMetadata(String path) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cluster/filestore/metadata{path}".replace("{" + "path" + "}", path),
          SolrRequestType.ADMIN);

      this.path = path;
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
    protected org.apache.solr.client.api.model.FileStoreDirectoryListingResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.FileStoreDirectoryListingResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.FileStoreDirectoryListingResponse.class);
    }
  }

  public static class SyncFile
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final String path;

    /**
     * Create a SyncFile request object.
     *
     * @param path Path param - Path to a file or directory within the filestore
     */
    public SyncFile(String path) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cluster/filestore/commands/sync{path}".replace("{" + "path" + "}", path),
          SolrRequestType.ADMIN);

      this.path = path;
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

  public static class UploadFile
      extends SolrRequest<org.apache.solr.client.api.model.UploadToFileStoreResponse> {
    private final Object requestBody;
    private final String filePath;
    private List<String> sig;

    /**
     * Create a UploadFile request object.
     *
     * @param filePath Path param - File store path
     */
    public UploadFile(String filePath, Object requestBody) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/cluster/filestore/files{filePath}".replace("{" + "filePath" + "}", filePath),
          SolrRequestType.ADMIN);

      this.filePath = filePath;
      this.requestBody = requestBody;
    }

    /**
     * @param sig Signature(s) for the file being uploaded
     */
    public void setSig(List<String> sig) {
      this.sig = sig;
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
      if (sig != null) {
        sig.forEach(v -> solrParams.add("sig", v));
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("sig");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.UploadToFileStoreResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.UploadToFileStoreResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.UploadToFileStoreResponse.class);
    }
  }
}
