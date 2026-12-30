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
import static org.apache.solr.security.PermissionNameProvider.Name.CONFIG_READ_PERM;

import jakarta.inject.Inject;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.solr.api.JerseyResource;
import org.apache.solr.client.api.endpoint.ModifyValueSourceParserApi;
import org.apache.solr.client.api.model.ConfigInfoResponse;
import org.apache.solr.client.api.model.PutConfigComponentRequestBody;
import org.apache.solr.client.api.model.SolrJerseyResponse;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.util.CommandOperation;
import org.apache.solr.handler.SolrConfigHandler;
import org.apache.solr.jersey.PermissionName;
import org.apache.solr.request.SolrQueryRequest;

/** Writes named value-source parsers to the config overlay. */
public class ModifyValueSourceParser extends JerseyResource implements ModifyValueSourceParserApi {
  private final SolrQueryRequest request;

  @Inject
  public ModifyValueSourceParser(SolrQueryRequest request) {
    this.request = request;
  }

  @Override
  @PermissionName(CONFIG_READ_PERM)
  public ConfigInfoResponse getValueSourceParser(String name, boolean meta) {
    return new GetConfig(request).getConfigComponentByName("valueSourceParsers", name, meta);
  }

  @Override
  @PermissionName(CONFIG_EDIT_PERM)
  public SolrJerseyResponse putValueSourceParser(
      String name, PutConfigComponentRequestBody configuration) throws Exception {
    ensureRequiredParameterProvided("componentName", name);
    if (configuration == null) {
      throw new SolrException(SolrException.ErrorCode.BAD_REQUEST, "Missing configuration");
    }
    if (configuration.getAdditionalProperties().containsKey("name")
        && !name.equals(configuration.getAdditionalProperties().get("name"))) {
      throw new SolrException(SolrException.ErrorCode.BAD_REQUEST, "Body name must match path");
    }
    Map<String, Object> component = new HashMap<>(configuration.getAdditionalProperties());
    component.put("name", name);
    if (configuration.propertyClass != null) component.put("class", configuration.propertyClass);
    handler()
        .upsertOverlayComponent(
            new CommandOperation("upsert-valuesourceparser", component), request);
    return instantiateJerseyResponse(SolrJerseyResponse.class);
  }

  @Override
  @PermissionName(CONFIG_EDIT_PERM)
  public SolrJerseyResponse deleteValueSourceParser(String name) throws Exception {
    ensureRequiredParameterProvided("componentName", name);
    handler()
        .processOverlayCommands(
            List.of(new CommandOperation("delete-valuesourceparser", name)), request);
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
