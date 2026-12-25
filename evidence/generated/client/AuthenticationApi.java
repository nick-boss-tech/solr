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
import org.apache.solr.client.api.model.SetUserRequestBody;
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
 * Experimental {@link SolrRequest}s for authentication, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class AuthenticationApi {

  public static class CreateOrUpdateUser
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final SetUserRequestBody requestBody;
    private final String username;
    private String scheme;

    /**
     * Create a CreateOrUpdateUser request object.
     *
     * @param username Path param - The username to create or update.
     */
    public CreateOrUpdateUser(String username) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/cluster/security/authentication/users/{username}"
              .replace("{" + "username" + "}", username),
          SolrRequestType.ADMIN);

      this.username = username;
      this.requestBody = new SetUserRequestBody();
    }

    /**
     * @param scheme The MultiAuthPlugin scheme these users belong to. Required with
     *     MultiAuthPlugin; must be omitted otherwise.
     */
    public void setScheme(String scheme) {
      this.scheme = scheme;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param password The new password for this user.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setPassword(String password) {
      this.requestBody.password = password;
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
      if (scheme != null) {

        solrParams.add("scheme", scheme);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("scheme");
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

  public static class DeleteUser
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final String username;
    private String scheme;

    /**
     * Create a DeleteUser request object.
     *
     * @param username Path param - The username to delete.
     */
    public DeleteUser(String username) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/cluster/security/authentication/users/{username}"
              .replace("{" + "username" + "}", username),
          SolrRequestType.ADMIN);

      this.username = username;
    }

    /**
     * @param scheme The MultiAuthPlugin scheme these users belong to. Required with
     *     MultiAuthPlugin; must be omitted otherwise.
     */
    public void setScheme(String scheme) {
      this.scheme = scheme;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (scheme != null) {

        solrParams.add("scheme", scheme);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("scheme");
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

  public static class GetUser
      extends SolrRequest<org.apache.solr.client.api.model.GetUserResponse> {
    private final String username;
    private String scheme;

    /**
     * Create a GetUser request object.
     *
     * @param username Path param - The username to look up.
     */
    public GetUser(String username) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cluster/security/authentication/users/{username}"
              .replace("{" + "username" + "}", username),
          SolrRequestType.ADMIN);

      this.username = username;
    }

    /**
     * @param scheme The MultiAuthPlugin scheme these users belong to. Required with
     *     MultiAuthPlugin; must be omitted otherwise.
     */
    public void setScheme(String scheme) {
      this.scheme = scheme;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (scheme != null) {

        solrParams.add("scheme", scheme);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("scheme");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.GetUserResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.GetUserResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.GetUserResponse.class);
    }
  }

  public static class ListUsers
      extends SolrRequest<org.apache.solr.client.api.model.ListUsersResponse> {
    private String scheme;

    /** Create a ListUsers request object. */
    public ListUsers() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cluster/security/authentication/users",
          SolrRequestType.ADMIN);
    }

    /**
     * @param scheme The MultiAuthPlugin scheme these users belong to. Required with
     *     MultiAuthPlugin; must be omitted otherwise.
     */
    public void setScheme(String scheme) {
      this.scheme = scheme;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (scheme != null) {

        solrParams.add("scheme", scheme);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("scheme");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.ListUsersResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ListUsersResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ListUsersResponse.class);
    }
  }
}
