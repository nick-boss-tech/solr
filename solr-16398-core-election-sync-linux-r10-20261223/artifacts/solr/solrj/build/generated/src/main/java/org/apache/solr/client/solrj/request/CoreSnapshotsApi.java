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
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.response.ResponseParser;
import org.apache.solr.client.solrj.response.json.JacksonDataBindResponseParser;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.params.SolrParams;
import org.apache.solr.common.util.NamedList;

// WARNING: This class is generated from a Mustache template; any intended
// changes should be made to the underlying template and not this file directly.

/**
 * Experimental {@link SolrRequest}s for coreSnapshots, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class CoreSnapshotsApi {

  public static class CreateSnapshot
      extends SolrRequest<org.apache.solr.client.api.model.CreateCoreSnapshotResponse> {
    private final String coreName;
    private final String snapshotName;
    private String async;

    /**
     * Create a CreateSnapshot request object.
     *
     * @param coreName Path param - The name of the core to snapshot.
     * @param snapshotName Path param - The name to associate with the core snapshot.
     */
    public CreateSnapshot(String coreName, String snapshotName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cores/{coreName}/snapshots/{snapshotName}"
              .replace("{" + "coreName" + "}", coreName)
              .replace("{" + "snapshotName" + "}", snapshotName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.snapshotName = snapshotName;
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
    protected org.apache.solr.client.api.model.CreateCoreSnapshotResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.CreateCoreSnapshotResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.CreateCoreSnapshotResponse.class);
    }
  }

  public static class DeleteSnapshot
      extends SolrRequest<org.apache.solr.client.api.model.DeleteSnapshotResponse> {
    private final String coreName;
    private final String snapshotName;
    private String async;

    /**
     * Create a DeleteSnapshot request object.
     *
     * @param coreName Path param - The name of the core for which to delete a snapshot.
     * @param snapshotName Path param - The name of the core snapshot to delete.
     */
    public DeleteSnapshot(String coreName, String snapshotName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/cores/{coreName}/snapshots/{snapshotName}"
              .replace("{" + "coreName" + "}", coreName)
              .replace("{" + "snapshotName" + "}", snapshotName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.snapshotName = snapshotName;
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
    protected org.apache.solr.client.api.model.DeleteSnapshotResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.DeleteSnapshotResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.DeleteSnapshotResponse.class);
    }
  }

  public static class ListSnapshots
      extends SolrRequest<org.apache.solr.client.api.model.ListCoreSnapshotsResponse> {
    private final String coreName;

    /**
     * Create a ListSnapshots request object.
     *
     * @param coreName Path param - The name of the core for which to retrieve snapshots.
     */
    public ListSnapshots(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cores/{coreName}/snapshots".replace("{" + "coreName" + "}", coreName),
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
    protected org.apache.solr.client.api.model.ListCoreSnapshotsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ListCoreSnapshotsResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ListCoreSnapshotsResponse.class);
    }
  }
}
