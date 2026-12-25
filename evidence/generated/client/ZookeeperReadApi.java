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
import org.apache.solr.client.solrj.response.ResponseParser;
import org.apache.solr.client.solrj.response.json.JacksonDataBindResponseParser;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.params.SolrParams;
import org.apache.solr.common.util.NamedList;

// WARNING: This class is generated from a Mustache template; any intended
// changes should be made to the underlying template and not this file directly.

/**
 * Experimental {@link SolrRequest}s for zookeeperRead, generated from an OAS.
 *
 * <p>See individual request and response classes for more detailed and relevant information.
 *
 * <p>All SolrRequest implementations rely on v2 APIs which may require a SolrClient configured to
 * use the '/api' path prefix, instead of '/solr'.
 *
 * @lucene.experimental
 */
public class ZookeeperReadApi {

  public static class ListNodes
      extends SolrRequest<org.apache.solr.client.api.model.ZooKeeperListChildrenResponse> {
    private final String zkPath;
    private Boolean children;

    /**
     * Create a ListNodes request object.
     *
     * @param zkPath Path param - The path of the ZooKeeper node to stat and list children of
     */
    public ListNodes(String zkPath) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cluster/zookeeper/children{zkPath}".replace("{" + "zkPath" + "}", zkPath),
          SolrRequestType.ADMIN);

      this.zkPath = zkPath;
    }

    /**
     * @param children Controls whether stat information for child nodes is included in the
     *     response. &#39;true&#39; by default.
     */
    public void setChildren(Boolean children) {
      this.children = children;
    }

    @Override
    public ApiVersion getApiVersion() {
      return ApiVersion.V2;
    }

    @Override
    public SolrParams getParams() {
      final ModifiableSolrParams solrParams = new ModifiableSolrParams();
      if (children != null) {

        solrParams.add("children", children.toString());
      }
      return solrParams;
    }

    @Override
    public Set<String> getQueryParams() {
      final var queryParams = new HashSet<String>();
      queryParams.add("children");
      return queryParams;
    }

    @Override
    protected org.apache.solr.client.api.model.ZooKeeperListChildrenResponse createResponse(
        NamedList<Object> namedList) {
      return (org.apache.solr.client.api.model.ZooKeeperListChildrenResponse)
          namedList.get("response");
    }

    @Override
    public ResponseParser getResponseParser() {
      return new JacksonDataBindResponseParser<>(
          org.apache.solr.client.api.model.ZooKeeperListChildrenResponse.class);
    }
  }

  public static class ReadNode extends SolrRequest<InputStreamResponse> {
    private final String zkPath;

    /**
     * Create a ReadNode request object.
     *
     * @param zkPath Path param - The path of the node to read from ZooKeeper
     */
    public ReadNode(String zkPath) {
      // TODO Hardcode request type for now, but in reality we'll want to parse this out of the
      // Operation data somehow
      super(
          SolrRequest.METHOD.valueOf("GET"),
          "/cluster/zookeeper/data{zkPath}".replace("{" + "zkPath" + "}", zkPath),
          SolrRequestType.ADMIN);

      this.zkPath = zkPath;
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
}
