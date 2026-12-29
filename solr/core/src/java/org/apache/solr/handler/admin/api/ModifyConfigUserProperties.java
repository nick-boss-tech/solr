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

import static org.apache.solr.security.PermissionNameProvider.Name.CONFIG_EDIT_PERM;

import jakarta.inject.Inject;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.solr.api.JerseyResource;
import org.apache.solr.client.api.endpoint.ModifyConfigUserPropertiesApi;
import org.apache.solr.client.api.model.SetConfigPropertyRequestBody;
import org.apache.solr.client.api.model.SolrJerseyResponse;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.util.CommandOperation;
import org.apache.solr.handler.SolrConfigHandler;
import org.apache.solr.jersey.PermissionName;
import org.apache.solr.request.SolrQueryRequest;

/** Modifies user-defined properties in the config overlay. */
public class ModifyConfigUserProperties extends JerseyResource
    implements ModifyConfigUserPropertiesApi {
  private final SolrQueryRequest request;

  @Inject
  public ModifyConfigUserProperties(SolrQueryRequest request) {
    this.request = request;
  }

  @Override
  @PermissionName(CONFIG_EDIT_PERM)
  public SolrJerseyResponse setUserProperty(String propertyName, SetConfigPropertyRequestBody body)
      throws Exception {
    ensureRequiredParameterProvided("propertyName", propertyName);
    if (body == null || !body.isValueProvided()) {
      throw new SolrException(SolrException.ErrorCode.BAD_REQUEST, "Missing property value");
    }
    if (body.value == null) {
      throw new SolrException(
          SolrException.ErrorCode.BAD_REQUEST, "User property value cannot be null");
    }
    Map<String, Object> property = new HashMap<>();
    property.put(propertyName, body.value);
    return apply(new CommandOperation(SolrConfigHandler.SET_USER_PROPERTY, property));
  }

  @Override
  @PermissionName(CONFIG_EDIT_PERM)
  public SolrJerseyResponse unsetUserProperty(String propertyName) throws Exception {
    ensureRequiredParameterProvided("propertyName", propertyName);
    return apply(new CommandOperation(SolrConfigHandler.UNSET_USER_PROPERTY, propertyName));
  }

  private SolrJerseyResponse apply(CommandOperation op) throws Exception {
    final var handler = (SolrConfigHandler) request.getCore().getRequestHandler("/config");
    if (handler == null) {
      throw new SolrException(SolrException.ErrorCode.SERVER_ERROR, "No config handler found");
    }
    handler.processOverlayCommands(List.of(op), request);
    return instantiateJerseyResponse(SolrJerseyResponse.class);
  }
}
