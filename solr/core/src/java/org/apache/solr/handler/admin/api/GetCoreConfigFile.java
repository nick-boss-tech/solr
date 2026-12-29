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
package org.apache.solr.handler.admin.api;

import static org.apache.solr.security.PermissionNameProvider.Name.CONFIG_READ_PERM;

import jakarta.inject.Inject;
import jakarta.ws.rs.core.StreamingOutput;
import java.io.InputStream;
import org.apache.solr.api.JerseyResource;
import org.apache.solr.client.api.endpoint.GetCoreConfigFileApi;
import org.apache.solr.common.SolrException;
import org.apache.solr.handler.admin.ShowFileRequestHandler;
import org.apache.solr.jersey.PermissionName;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.response.RawResponseWriter;
import org.apache.solr.response.SolrQueryResponse;
import org.apache.solr.util.ContentStream;

/** Streams files using the configured core file handler's access controls. */
public class GetCoreConfigFile extends JerseyResource implements GetCoreConfigFileApi {
  private final SolrQueryRequest request;

  @Inject
  public GetCoreConfigFile(SolrQueryRequest request) {
    this.request = request;
  }

  @Override
  @PermissionName(CONFIG_READ_PERM)
  public StreamingOutput getCoreConfigFile(String file) throws Exception {
    ensureRequiredParameterProvided("file", file);
    var configuredHandler = request.getCore().getRequestHandler("/admin/file");
    if (!(configuredHandler instanceof ShowFileRequestHandler handler)) {
      throw new SolrException(SolrException.ErrorCode.SERVER_ERROR, "No config file handler found");
    }
    SolrQueryResponse response = new SolrQueryResponse();
    handler.handleRequest(request, response);
    if (response.getException() != null) throw response.getException();
    Object content = response.getValues().get(RawResponseWriter.CONTENT);
    if (!(content instanceof ContentStream stream)) {
      throw new SolrException(SolrException.ErrorCode.BAD_REQUEST, "Path is not a file");
    }
    return output -> {
      try (InputStream input = stream.getStream()) {
        input.transferTo(output);
      }
    };
  }
}
