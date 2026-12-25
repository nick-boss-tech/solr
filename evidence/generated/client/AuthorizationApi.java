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
import java.util.Map;
import java.util.Set;
import org.apache.solr.client.api.model.PermissionDefinition;
import org.apache.solr.client.api.model.SetUserRolesRequestBody;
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
 * Experimental {@link SolrRequest}s for authorization, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class AuthorizationApi {

  public static class CreatePermission
      extends SolrRequest<org.apache.solr.client.api.model.CreatePermissionResponse> {
    private final PermissionDefinition requestBody;

    /** Create a CreatePermission request object. */
    public CreatePermission() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("POST"),
          "/cluster/security/authorization/permissions",
          SolrRequestType.ADMIN);

      this.requestBody = new PermissionDefinition();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param name The name of a predefined permission, e.g. &#39;read&#39;, &#39;update&#39;,
     *     &#39;all&#39;.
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
     * @param role The role(s) this permission is granted to. Use an empty list (or null) to require
     *     no role.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setRole(List<String> role) {
      this.requestBody.role = role;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param collection The collection(s) this permission applies to. Omit to match any collection;
     *     use an empty list (or null) for requests not tied to a collection, such as the
     *     Collections API.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setCollection(List<String> collection) {
      this.requestBody.collection = collection;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param path The request path(s) this permission applies to.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setPath(List<String> path) {
      this.requestBody.path = path;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param method The HTTP method(s) this permission applies to.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setMethod(List<String> method) {
      this.requestBody.method = method;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param params Request parameter values this permission is restricted to matching.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setParams(Map<String, Object> params) {
      this.requestBody.params = params;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param before Place the permission immediately before the permission with this id. Creating
     *     without it appends at the end; updating with it moves the permission.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setBefore(String before) {
      this.requestBody.before = before;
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
    protected org.apache.solr.client.api.model.CreatePermissionResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.CreatePermissionResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.CreatePermissionResponse.class);
    }
  }

  public static class DeletePermission
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final String id;

    /**
     * Create a DeletePermission request object.
     *
     * @param id Path param - The id of the permission to delete.
     */
    public DeletePermission(String id) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/cluster/security/authorization/permissions/{id}".replace("{" + "id" + "}", id),
          SolrRequestType.ADMIN);

      this.id = id;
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

  public static class DeleteUserRoles
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final String username;
    private String scheme;

    /**
     * Create a DeleteUserRoles request object.
     *
     * @param username Path param - The username to revoke roles from.
     */
    public DeleteUserRoles(String username) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/cluster/security/authorization/users/{username}/roles"
              .replace("{" + "username" + "}", username),
          SolrRequestType.ADMIN);

      this.username = username;
    }

    /**
     * @param scheme The MultiAuthRuleBasedAuthorizationPlugin scheme these role assignments belong
     *     to. Required with MultiAuthRuleBasedAuthorizationPlugin; must be omitted otherwise.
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

  public static class GetPermission
      extends SolrRequest<org.apache.solr.client.api.model.GetPermissionResponse> {
    private final String id;

    /**
     * Create a GetPermission request object.
     *
     * @param id Path param - The id of the permission to get.
     */
    public GetPermission(String id) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cluster/security/authorization/permissions/{id}".replace("{" + "id" + "}", id),
          SolrRequestType.ADMIN);

      this.id = id;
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
    protected org.apache.solr.client.api.model.GetPermissionResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.GetPermissionResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.GetPermissionResponse.class);
    }
  }

  public static class GetUserRoles
      extends SolrRequest<org.apache.solr.client.api.model.GetUserRolesResponse> {
    private final String username;
    private String scheme;

    /**
     * Create a GetUserRoles request object.
     *
     * @param username Path param - The username to look up.
     */
    public GetUserRoles(String username) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cluster/security/authorization/users/{username}/roles"
              .replace("{" + "username" + "}", username),
          SolrRequestType.ADMIN);

      this.username = username;
    }

    /**
     * @param scheme The MultiAuthRuleBasedAuthorizationPlugin scheme these role assignments belong
     *     to. Required with MultiAuthRuleBasedAuthorizationPlugin; must be omitted otherwise.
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
    protected org.apache.solr.client.api.model.GetUserRolesResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.GetUserRolesResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.GetUserRolesResponse.class);
    }
  }

  public static class ListPermissions
      extends SolrRequest<org.apache.solr.client.api.model.ListPermissionsResponse> {

    /** Create a ListPermissions request object. */
    public ListPermissions() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cluster/security/authorization/permissions",
          SolrRequestType.ADMIN);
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
    protected org.apache.solr.client.api.model.ListPermissionsResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ListPermissionsResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ListPermissionsResponse.class);
    }
  }

  public static class ListUserRoles
      extends SolrRequest<org.apache.solr.client.api.model.ListUserRolesResponse> {
    private String scheme;

    /** Create a ListUserRoles request object. */
    public ListUserRoles() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cluster/security/authorization/users",
          SolrRequestType.ADMIN);
    }

    /**
     * @param scheme The MultiAuthRuleBasedAuthorizationPlugin scheme these role assignments belong
     *     to. Required with MultiAuthRuleBasedAuthorizationPlugin; must be omitted otherwise.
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
    protected org.apache.solr.client.api.model.ListUserRolesResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ListUserRolesResponse) namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ListUserRolesResponse.class);
    }
  }

  public static class SetUserRoles
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final SetUserRolesRequestBody requestBody;
    private final String username;
    private String scheme;

    /**
     * Create a SetUserRoles request object.
     *
     * @param username Path param - The username to assign roles to.
     */
    public SetUserRoles(String username) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/cluster/security/authorization/users/{username}/roles"
              .replace("{" + "username" + "}", username),
          SolrRequestType.ADMIN);

      this.username = username;
      this.requestBody = new SetUserRolesRequestBody();
    }

    /**
     * @param scheme The MultiAuthRuleBasedAuthorizationPlugin scheme these role assignments belong
     *     to. Required with MultiAuthRuleBasedAuthorizationPlugin; must be omitted otherwise.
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
     * @param roles The roles this user should have, replacing any it already has.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setRoles(List<String> roles) {
      this.requestBody.roles = roles;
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

  public static class UpdatePermission
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final PermissionDefinition requestBody;
    private final String id;

    /**
     * Create a UpdatePermission request object.
     *
     * @param id Path param - The id of the permission to update.
     */
    public UpdatePermission(String id) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/cluster/security/authorization/permissions/{id}".replace("{" + "id" + "}", id),
          SolrRequestType.ADMIN);

      this.id = id;
      this.requestBody = new PermissionDefinition();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param name The name of a predefined permission, e.g. &#39;read&#39;, &#39;update&#39;,
     *     &#39;all&#39;.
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
     * @param role The role(s) this permission is granted to. Use an empty list (or null) to require
     *     no role.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setRole(List<String> role) {
      this.requestBody.role = role;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param collection The collection(s) this permission applies to. Omit to match any collection;
     *     use an empty list (or null) for requests not tied to a collection, such as the
     *     Collections API.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setCollection(List<String> collection) {
      this.requestBody.collection = collection;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param path The request path(s) this permission applies to.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setPath(List<String> path) {
      this.requestBody.path = path;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param method The HTTP method(s) this permission applies to.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setMethod(List<String> method) {
      this.requestBody.method = method;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param params Request parameter values this permission is restricted to matching.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setParams(Map<String, Object> params) {
      this.requestBody.params = params;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param before Place the permission immediately before the permission with this id. Creating
     *     without it appends at the end; updating with it moves the permission.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setBefore(String before) {
      this.requestBody.before = before;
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
