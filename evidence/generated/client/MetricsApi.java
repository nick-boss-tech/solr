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
import org.apache.solr.client.solrj.response.InputStreamResponse;
import org.apache.solr.client.solrj.response.InputStreamResponseParser;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.params.SolrParams;
import org.apache.solr.common.util.NamedList;

// WARNING: This class is generated from a Mustache template; any intended
// changes should be made to the underlying template and not this file directly.

/**
 * Experimental {@link SolrRequest}s for metrics, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class MetricsApi {

  public static class GetMetrics extends SolrRequest<InputStreamResponse> {
    private String accept;
    private String node;
    private String name;
    private String category;
    private String core;
    private String collection;
    private String shard;
    private String replicaType;

    /** Create a GetMetrics request object. */
    public GetMetrics() {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(SolrRequest.METHOD.valueOf("GET"), "/metrics", SolrRequestType.ADMIN);
    }

    public void setAccept(String accept) {
      this.accept = accept;
    }

    public void setNode(String node) {
      this.node = node;
    }

    public void setName(String name) {
      this.name = name;
    }

    public void setCategory(String category) {
      this.category = category;
    }

    public void setCore(String core) {
      this.core = core;
    }

    public void setCollection(String collection) {
      this.collection = collection;
    }

    public void setShard(String shard) {
      this.shard = shard;
    }

    public void setReplicaType(String replicaType) {
      this.replicaType = replicaType;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (node != null) {

        solrParams.add("node", node);
      }
      if (name != null) {

        solrParams.add("name", name);
      }
      if (category != null) {

        solrParams.add("category", category);
      }
      if (core != null) {

        solrParams.add("core", core);
      }
      if (collection != null) {

        solrParams.add("collection", collection);
      }
      if (shard != null) {

        solrParams.add("shard", shard);
      }
      if (replicaType != null) {

        solrParams.add("replica_type", replicaType);
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("node");
      queryParams.add("name");
      queryParams.add("category");
      queryParams.add("core");
      queryParams.add("collection");
      queryParams.add("shard");
      queryParams.add("replica_type");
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
}
