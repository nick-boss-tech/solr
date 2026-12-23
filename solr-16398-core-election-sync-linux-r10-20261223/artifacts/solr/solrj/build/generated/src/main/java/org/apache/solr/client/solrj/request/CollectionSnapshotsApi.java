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
import org.apache.solr.client.api.model.CreateCollectionSnapshotRequestBody;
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
 * Experimental {@link SolrRequest}s for collectionSnapshots, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class CollectionSnapshotsApi {

  public static class CreateCollectionSnapshot
      extends SolrRequest<org.apache.solr.client.api.model.CreateCollectionSnapshotResponse> {
    private final CreateCollectionSnapshotRequestBody requestBody;
    private final String collName;
    private final String snapshotName;

    /**
     * Create a CreateCollectionSnapshot request object.
     *
     * @param collName Path param - The name of the collection.
     * @param snapshotName Path param - The name of the snapshot to be created.
     */
    public CreateCollectionSnapshot(String collName, String snapshotName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/collections/{collName}/snapshots/{snapshotName}"
              .replace("{" + "collName" + "}", collName)
              .replace("{" + "snapshotName" + "}", snapshotName),
          SolrRequestType.ADMIN);

      this.collName = collName;
      this.snapshotName = snapshotName;
      this.requestBody = new CreateCollectionSnapshotRequestBody();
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
    public void setFollowAliases(Boolean followAliases) {
      this.requestBody.followAliases = followAliases;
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
    protected org.apache.solr.client.api.model.CreateCollectionSnapshotResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.CreateCollectionSnapshotResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.CreateCollectionSnapshotResponse.class);
    }
  }

  public static class DeleteCollectionSnapshot
      extends SolrRequest<org.apache.solr.client.api.model.DeleteCollectionSnapshotResponse> {
    private final String collName;
    private final String snapshotName;
    private Boolean followAliases;
    private String async;

    /**
     * Create a DeleteCollectionSnapshot request object.
     *
     * @param collName Path param - The name of the collection.
     * @param snapshotName Path param - The name of the snapshot to be deleted.
     */
    public DeleteCollectionSnapshot(String collName, String snapshotName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/collections/{collName}/snapshots/{snapshotName}"
              .replace("{" + "collName" + "}", collName)
              .replace("{" + "snapshotName" + "}", snapshotName),
          SolrRequestType.ADMIN);

      this.collName = collName;
      this.snapshotName = snapshotName;
    }

    /**
     * @param followAliases A flag that treats the collName parameter as a collection alias.
     */
    public void setFollowAliases(Boolean followAliases) {
      this.followAliases = followAliases;
    }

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
    protected org.apache.solr.client.api.model.DeleteCollectionSnapshotResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.DeleteCollectionSnapshotResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.DeleteCollectionSnapshotResponse.class);
    }
  }

  public static class ListSnapshots
      extends SolrRequest<org.apache.solr.client.api.model.ListCollectionSnapshotsResponse> {
    private final String collName;

    /**
     * Create a ListSnapshots request object.
     *
     * @param collName Path param - The name of the collection.
     */
    public ListSnapshots(String collName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/collections/{collName}/snapshots".replace("{" + "collName" + "}", collName),
          SolrRequestType.ADMIN);

      this.collName = collName;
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
    protected org.apache.solr.client.api.model.ListCollectionSnapshotsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ListCollectionSnapshotsResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ListCollectionSnapshotsResponse.class);
    }
  }
}
