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
import java.util.List;
import java.util.Set;
import org.apache.solr.client.api.model.AddPackageVersionRequestBody;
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
 * Experimental {@link SolrRequest}s for _package, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class PackageApi {

  public static class AddPackageVersion
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final AddPackageVersionRequestBody requestBody;
    private final String packageName;

    /**
     * Create a AddPackageVersion request object.
     *
     * @param packageName Path param - The name of the package.
     */
    public AddPackageVersion(String packageName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cluster/packages/{packageName}/versions"
              .replace("{" + "packageName" + "}", packageName),
          SolrRequestType.ADMIN);

      this.packageName = packageName;
      this.requestBody = new AddPackageVersionRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param version The version string for this package version.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setVersion(String version) {
      this.requestBody.version = version;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param files File paths from the file store to include in this version.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setFiles(List<String> files) {
      this.requestBody.files = files;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param manifest Optional path to a manifest file in the file store.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setManifest(String manifest) {
      this.requestBody.manifest = manifest;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param manifestSHA512 Optional SHA-512 hash of the manifest file.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setManifestSHA512(String manifestSHA512) {
      this.requestBody.manifestSHA512 = manifestSHA512;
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

  public static class DeletePackageVersion
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final String packageName;
    private final String version;

    /**
     * Create a DeletePackageVersion request object.
     *
     * @param packageName Path param - The name of the package.
     * @param version Path param - The version of the package to delete.
     */
    public DeletePackageVersion(String packageName, String version) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/cluster/packages/{packageName}/versions/{version}"
              .replace("{" + "packageName" + "}", packageName)
              .replace("{" + "version" + "}", version),
          SolrRequestType.ADMIN);

      this.packageName = packageName;
      this.version = version;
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

  public static class GetPackage
      extends SolrRequest<org.apache.solr.client.api.model.GetPackageResponse> {
    private final String packageName;
    private Integer expectedVersion;

    /**
     * Create a GetPackage request object.
     *
     * @param packageName Path param - The name of the package.
     */
    public GetPackage(String packageName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cluster/packages/{packageName}".replace("{" + "packageName" + "}", packageName),
          SolrRequestType.ADMIN);

      this.packageName = packageName;
    }

    /**
     * @param expectedVersion If provided, the node waits until its package data matches this
     *     ZooKeeper version before responding.
     */
    public void setExpectedVersion(Integer expectedVersion) {
      this.expectedVersion = expectedVersion;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (expectedVersion != null) {

        solrParams.add("expectedVersion", expectedVersion.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("expectedVersion");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.GetPackageResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.GetPackageResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.GetPackageResponse.class);
    }
  }

  public static class ListPackages
      extends SolrRequest<org.apache.solr.client.api.model.ListPackagesResponse> {
    private Integer expectedVersion;

    /** Create a ListPackages request object. */
    public ListPackages() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("GET"), "/cluster/packages", SolrRequestType.ADMIN);
    }

    /**
     * @param expectedVersion If provided, the node waits until its package data matches this
     *     ZooKeeper version.
     */
    public void setExpectedVersion(Integer expectedVersion) {
      this.expectedVersion = expectedVersion;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (expectedVersion != null) {

        solrParams.add("expectedVersion", expectedVersion.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("expectedVersion");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.ListPackagesResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ListPackagesResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ListPackagesResponse.class);
    }
  }

  public static class RefreshPackage
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final String packageName;
    private Boolean localOnly;

    /**
     * Create a RefreshPackage request object.
     *
     * @param packageName Path param - The name of the package to refresh.
     */
    public RefreshPackage(String packageName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cluster/packages/{packageName}/refresh".replace("{" + "packageName" + "}", packageName),
          SolrRequestType.ADMIN);

      this.packageName = packageName;
    }

    /**
     * @param localOnly Indicates whether the refresh should only be done on the receiving node. For
     *     internal use only.
     */
    public void setLocalOnly(Boolean localOnly) {
      this.localOnly = localOnly;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (localOnly != null) {

        solrParams.add("localOnly", localOnly.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("localOnly");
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

  public static class SyncPackages
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final Integer expectedVersion;

    /**
     * Create a SyncPackages request object.
     *
     * @param expectedVersion Path param - The ZooKeeper version that the receiving node should
     *     catch up to.
     */
    public SyncPackages(Integer expectedVersion) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("POST"), "/cluster/packages/sync", SolrRequestType.ADMIN);

      this.expectedVersion = expectedVersion;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (expectedVersion != null) {

        solrParams.add("expectedVersion", expectedVersion.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("expectedVersion");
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
