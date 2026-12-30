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
import org.apache.solr.client.api.endpoint.ModifyInitParamsApi;
import org.apache.solr.client.api.model.PutInitParamsRequestBody;
import org.apache.solr.client.api.model.SolrJerseyResponse;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.util.CommandOperation;
import org.apache.solr.handler.SolrConfigHandler;
import org.apache.solr.jersey.PermissionName;
import org.apache.solr.request.SolrQueryRequest;

/** Writes named initParams to the config overlay. */
public class ModifyInitParams extends JerseyResource implements ModifyInitParamsApi {
  private final SolrQueryRequest request;

  @Inject
  public ModifyInitParams(SolrQueryRequest request) {
    this.request = request;
  }

  @Override
  @PermissionName(CONFIG_EDIT_PERM)
  public SolrJerseyResponse putInitParams(String name, PutInitParamsRequestBody configuration)
      throws Exception {
    ensureRequiredParameterProvided("componentName", name);
    if (configuration == null) {
      throw new SolrException(SolrException.ErrorCode.BAD_REQUEST, "Missing configuration");
    }
    if (configuration.getAdditionalProperties().containsKey("name")
        && !name.equals(configuration.getAdditionalProperties().get("name"))) {
      throw new SolrException(SolrException.ErrorCode.BAD_REQUEST, "Body name must match path");
    }
    Map<String, Object> component = new HashMap<>(configuration.getAdditionalProperties());
    if (configuration.propertyClass != null) {
      component.put("class", configuration.propertyClass);
    }
    component.put("name", name);
    handler().upsertOverlayComponent(new CommandOperation("upsert-initparams", component), request);
    return instantiateJerseyResponse(SolrJerseyResponse.class);
  }

  @Override
  @PermissionName(CONFIG_EDIT_PERM)
  public SolrJerseyResponse deleteInitParams(String name) throws Exception {
    ensureRequiredParameterProvided("componentName", name);
    handler()
        .processOverlayCommands(List.of(new CommandOperation("delete-initparams", name)), request);
    return instantiateJerseyResponse(SolrJerseyResponse.class);
  }

  private SolrConfigHandler handler() {
    final var handler = (SolrConfigHandler) request.getCore().getRequestHandler("/config");
    if (handler == null) {
      throw new SolrException(SolrException.ErrorCode.SERVER_ERROR, "No config handler found");
    }
    return handler;
  }
}
