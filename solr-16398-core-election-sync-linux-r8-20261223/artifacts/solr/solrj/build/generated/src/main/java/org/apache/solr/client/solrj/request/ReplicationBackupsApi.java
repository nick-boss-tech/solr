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
import org.apache.solr.client.api.model.ReplicationBackupRequestBody;
import org.apache.solr.client.api.model.ReplicationRestoreRequestBody;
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
 * Experimental {@link SolrRequest}s for replicationBackups, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class ReplicationBackupsApi {

  public static class CreateBackup
      extends SolrRequest<org.apache.solr.client.api.model.ReplicationBackupResponse> {
    private final ReplicationBackupRequestBody requestBody;
    private final String coreName;

    /**
     * Create a CreateBackup request object.
     *
     * @param coreName Path param -
     */
    public CreateBackup(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cores/{coreName}/replication/backups".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.requestBody = new ReplicationBackupRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param location The path where the backup will be created
     */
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
    /**
     * @param name The backup will be created in a directory called snapshot.&lt;name&gt;
     */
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
    /**
     * @param numberToKeep The number of backups to keep.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setNumberToKeep(Integer numberToKeep) {
      this.requestBody.numberToKeep = numberToKeep;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param repository The name of the repository to be used for e backup.
     */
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
    /**
     * @param commitName The name of the commit which was used while taking a snapshot using the
     *     CREATESNAPSHOT command.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setCommitName(String commitName) {
      this.requestBody.commitName = commitName;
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
    protected org.apache.solr.client.api.model.ReplicationBackupResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ReplicationBackupResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ReplicationBackupResponse.class);
    }
  }

  public static class DeleteBackup
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final String coreName;
    private final String name;
    private String location;
    private String repository;

    /**
     * Create a DeleteBackup request object.
     *
     * @param coreName Path param -
     * @param name Path param - Name of the backup to delete
     */
    public DeleteBackup(String coreName, String name) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/cores/{coreName}/replication/backups/{name}"
              .replace("{" + "coreName" + "}", coreName)
              .replace("{" + "name" + "}", name),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.name = name;
    }

    /**
     * @param location location of the backup
     */
    public void setLocation(String location) {
      this.location = location;
    }

    /**
     * @param repository name of the backup repository
     */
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

  public static class FetchRestoreStatus
      extends SolrRequest<org.apache.solr.client.api.model.RestoreStatusResponse> {
    private final String coreName;

    /**
     * Create a FetchRestoreStatus request object.
     *
     * @param coreName Path param -
     */
    public FetchRestoreStatus(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cores/{coreName}/replication/restore/status".replace("{" + "coreName" + "}", coreName),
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
    protected org.apache.solr.client.api.model.RestoreStatusResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.RestoreStatusResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.RestoreStatusResponse.class);
    }
  }

  public static class RestoreIndex
      extends SolrRequest<org.apache.solr.client.api.model.ReplicationRestoreResponse> {
    private final ReplicationRestoreRequestBody requestBody;
    private final String coreName;

    /**
     * Create a RestoreIndex request object.
     *
     * @param coreName Path param -
     */
    public RestoreIndex(String coreName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cores/{coreName}/replication/restore".replace("{" + "coreName" + "}", coreName),
          SolrRequestType.ADMIN);

      this.coreName = coreName;
      this.requestBody = new ReplicationRestoreRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param name The name of the backup to restore, i.e. the backup in a directory called
     *     snapshot.&lt;name&gt;. If omitted, the most recent unnamed (timestamped) backup in the
     *     location is used.
     */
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
    /**
     * @param location The location of the backup. Defaults to the core&#39;s data directory when
     *     using the local filesystem repository.
     */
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
    /**
     * @param repository The name of the backup repository holding the backup.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setRepository(String repository) {
      this.requestBody.repository = repository;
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
    protected org.apache.solr.client.api.model.ReplicationRestoreResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ReplicationRestoreResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ReplicationRestoreResponse.class);
    }
  }
}
