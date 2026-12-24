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
import java.util.Map;
import java.util.Set;
import org.apache.solr.client.api.model.CreateCollectionBackupRequestBody;
import org.apache.solr.client.api.model.CreateCollectionRequestBody;
import org.apache.solr.client.api.model.PurgeUnusedFilesRequestBody;
import org.apache.solr.client.api.model.RestoreCollectionRequestBody;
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
 * Experimental {@link SolrRequest}s for collectionBackups, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class CollectionBackupsApi {

  public static class CreateCollectionBackup
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final CreateCollectionBackupRequestBody requestBody;
    private final String collectionName;
    private final String backupName;

    /**
     * Create a CreateCollectionBackup request object.
     *
     * @param collectionName Path param -
     * @param backupName Path param -
     */
    public CreateCollectionBackup(String collectionName, String backupName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/collections/{collectionName}/backups/{backupName}/versions"
              .replace("{" + "collectionName" + "}", collectionName)
              .replace("{" + "backupName" + "}", backupName),
          SolrRequestType.ADMIN);

      this.collectionName = collectionName;
      this.backupName = backupName;
      this.requestBody = new CreateCollectionBackupRequestBody();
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
    public void setBackupStrategy(String backupStrategy) {
      this.requestBody.backupStrategy = backupStrategy;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setBackupConfigset(Boolean backupConfigset) {
      this.requestBody.backupConfigset = backupConfigset;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setMaxNumBackupPoints(Integer maxNumBackupPoints) {
      this.requestBody.maxNumBackupPoints = maxNumBackupPoints;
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
    public void setExtraProperties(Map<String, String> extraProperties) {
      this.requestBody.extraProperties = extraProperties;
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

  public static class DeleteMultipleBackupsByRecency
      extends SolrRequest<org.apache.solr.client.api.model.BackupDeletionResponseBody> {
    private final String backupName;
    private Integer retainLatest;
    private String location;
    private String repository;
    private String async;

    /**
     * Create a DeleteMultipleBackupsByRecency request object.
     *
     * @param backupName Path param -
     */
    public DeleteMultipleBackupsByRecency(String backupName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/backups/{backupName}/versions".replace("{" + "backupName" + "}", backupName),
          SolrRequestType.ADMIN);

      this.backupName = backupName;
    }

    public void setRetainLatest(Integer retainLatest) {
      this.retainLatest = retainLatest;
    }

    public void setLocation(String location) {
      this.location = location;
    }

    public void setRepository(String repository) {
      this.repository = repository;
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
      if (retainLatest != null) {

        solrParams.add("retainLatest", retainLatest.toString());
      }
      if (location != null) {

        solrParams.add("location", location);
      }
      if (repository != null) {

        solrParams.add("repository", repository);
      }
      if (async != null) {

        solrParams.add("async", async);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("retainLatest");
      queryParams.add("location");
      queryParams.add("repository");
      queryParams.add("async");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.BackupDeletionResponseBody createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.BackupDeletionResponseBody)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.BackupDeletionResponseBody.class);
    }
  }

  public static class DeleteSingleBackupById
      extends SolrRequest<org.apache.solr.client.api.model.BackupDeletionResponseBody> {
    private final String backupName;
    private final String backupId;
    private String location;
    private String repository;
    private String async;

    /**
     * Create a DeleteSingleBackupById request object.
     *
     * @param backupName Path param -
     * @param backupId Path param -
     */
    public DeleteSingleBackupById(String backupName, String backupId) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/backups/{backupName}/versions/{backupId}"
              .replace("{" + "backupName" + "}", backupName)
              .replace("{" + "backupId" + "}", backupId),
          SolrRequestType.ADMIN);

      this.backupName = backupName;
      this.backupId = backupId;
    }

    public void setLocation(String location) {
      this.location = location;
    }

    public void setRepository(String repository) {
      this.repository = repository;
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
      if (location != null) {

        solrParams.add("location", location);
      }
      if (repository != null) {

        solrParams.add("repository", repository);
      }
      if (async != null) {

        solrParams.add("async", async);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("location");
      queryParams.add("repository");
      queryParams.add("async");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.BackupDeletionResponseBody createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.BackupDeletionResponseBody)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.BackupDeletionResponseBody.class);
    }
  }

  public static class GarbageCollectUnusedBackupFiles
      extends SolrRequest<org.apache.solr.client.api.model.PurgeUnusedResponse> {
    private final PurgeUnusedFilesRequestBody requestBody;
    private final String backupName;

    /**
     * Create a GarbageCollectUnusedBackupFiles request object.
     *
     * @param backupName Path param -
     */
    public GarbageCollectUnusedBackupFiles(String backupName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/backups/{backupName}/purgeUnused".replace("{" + "backupName" + "}", backupName),
          SolrRequestType.ADMIN);

      this.backupName = backupName;
      this.requestBody = new PurgeUnusedFilesRequestBody();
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
    public void setRepositoryName(String repositoryName) {
      this.requestBody.repositoryName = repositoryName;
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
    protected org.apache.solr.client.api.model.PurgeUnusedResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.PurgeUnusedResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.PurgeUnusedResponse.class);
    }
  }

  public static class ListBackupsAtLocation
      extends SolrRequest<org.apache.solr.client.api.model.ListCollectionBackupsResponse> {
    private final String backupName;
    private String location;
    private String repository;

    /**
     * Create a ListBackupsAtLocation request object.
     *
     * @param backupName Path param -
     */
    public ListBackupsAtLocation(String backupName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/backups/{backupName}/versions".replace("{" + "backupName" + "}", backupName),
          SolrRequestType.ADMIN);

      this.backupName = backupName;
    }

    public void setLocation(String location) {
      this.location = location;
    }

    public void setRepository(String repository) {
      this.repository = repository;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (location != null) {

        solrParams.add("location", location);
      }
      if (repository != null) {

        solrParams.add("repository", repository);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("location");
      queryParams.add("repository");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.ListCollectionBackupsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ListCollectionBackupsResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ListCollectionBackupsResponse.class);
    }
  }

  public static class RestoreCollection
      extends SolrRequest<org.apache.solr.client.api.model.SubResponseAccumulatingJerseyResponse> {
    private final RestoreCollectionRequestBody requestBody;
    private final String backupName;

    /**
     * Create a RestoreCollection request object.
     *
     * @param backupName Path param -
     */
    public RestoreCollection(String backupName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/backups/{backupName}/restore".replace("{" + "backupName" + "}", backupName),
          SolrRequestType.ADMIN);

      this.backupName = backupName;
      this.requestBody = new RestoreCollectionRequestBody();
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
    public void setBackupId(Integer backupId) {
      this.requestBody.backupId = backupId;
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
    public void setCreateCollectionParams(CreateCollectionRequestBody createCollectionParams) {
      this.requestBody.createCollectionParams = createCollectionParams;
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
