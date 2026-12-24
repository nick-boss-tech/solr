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
import org.apache.solr.client.api.model.AddReplicaPropertyRequestBody;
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
 * Experimental {@link SolrRequest}s for replicaProperties, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class ReplicaPropertiesApi {

  public static class AddReplicaProperty
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final AddReplicaPropertyRequestBody requestBody;
    private final String collName;
    private final String shardName;
    private final String replicaName;
    private final String propName;

    /**
     * Create a AddReplicaProperty request object.
     *
     * @param collName Path param - The name of the collection the replica belongs to.
     * @param shardName Path param - The name of the shard the replica belongs to.
     * @param replicaName Path param - The replica, e.g., &#x60;core_node1&#x60;.
     * @param propName Path param - The name of the property to add.
     */
    public AddReplicaProperty(
        String collName, String shardName, String replicaName, String propName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("PUT"),
          "/collections/{collName}/shards/{shardName}/replicas/{replicaName}/properties/{propName}"
              .replace("{" + "collName" + "}", collName)
              .replace("{" + "shardName" + "}", shardName)
              .replace("{" + "replicaName" + "}", replicaName)
              .replace("{" + "propName" + "}", propName),
          SolrRequestType.ADMIN);

      this.collName = collName;
      this.shardName = shardName;
      this.replicaName = replicaName;
      this.propName = propName;
      this.requestBody = new AddReplicaPropertyRequestBody();
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param value The value to assign to the property.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setValue(String value) {
      this.requestBody.value = value;
    }

    // TODO find a way to add required parameters in the request body to the class constructor
    // The setter parameter (and the requestBody.<field> access below) both use the
    // "name" var: openapi-generator's Java-safe sanitization of this property's wire
    // name (e.g. the reserved word "class" becomes "propertyClass"). The hand-written
    // requestBody model class's field MUST be named to match exactly, or the field
    // access below fails to compile.
    /**
     * @param shardUnique If &#x60;true&#x60;, then setting this property in one replica will remove
     *     the property from all other replicas in that shard. The default is
     *     &#x60;false&#x60;.\\nThere is one pre-defined property &#x60;preferredLeader&#x60; for
     *     which &#x60;shardUnique&#x60; is forced to &#x60;true&#x60; and an error returned if
     *     &#x60;shardUnique&#x60; is explicitly set to &#x60;false&#x60;.
     */
    // the model field this writes to may itself be deprecated
    @SuppressWarnings("deprecation")
    public void setShardUnique(Boolean shardUnique) {
      this.requestBody.shardUnique = shardUnique;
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

  public static class DeleteReplicaProperty
      extends SolrRequest<org.apache.solr.client.api.model.SolrJerseyResponse> {
    private final String collName;
    private final String shardName;
    private final String replicaName;
    private final String propName;

    /**
     * Create a DeleteReplicaProperty request object.
     *
     * @param collName Path param - The name of the collection the replica belongs to.
     * @param shardName Path param - The name of the shard the replica belongs to.
     * @param replicaName Path param - The replica, e.g., &#x60;core_node1&#x60;.
     * @param propName Path param - The name of the property to delete.
     */
    public DeleteReplicaProperty(
        String collName, String shardName, String replicaName, String propName) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("DELETE"),
          "/collections/{collName}/shards/{shardName}/replicas/{replicaName}/properties/{propName}"
              .replace("{" + "collName" + "}", collName)
              .replace("{" + "shardName" + "}", shardName)
              .replace("{" + "replicaName" + "}", replicaName)
              .replace("{" + "propName" + "}", propName),
          SolrRequestType.ADMIN);

      this.collName = collName;
      this.shardName = shardName;
      this.replicaName = replicaName;
      this.propName = propName;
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
