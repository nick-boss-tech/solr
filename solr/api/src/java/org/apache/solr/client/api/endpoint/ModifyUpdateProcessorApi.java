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
package org.apache.solr.client.api.endpoint;

import static org.apache.solr.client.api.util.Constants.ADDTL_FIELDS_PROPERTY;
import static org.apache.solr.client.api.util.Constants.INDEX_PATH_PREFIX;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import org.apache.solr.client.api.model.ConfigInfoResponse;
import org.apache.solr.client.api.model.PutConfigComponentRequestBody;
import org.apache.solr.client.api.model.SolrJerseyResponse;
import org.apache.solr.client.api.util.StoreApiParameters;

/** Create, replace, or remove named updateProcessors in the config overlay. */
@Path(INDEX_PATH_PREFIX + "/config/updateProcessors/{componentName}")
public interface ModifyUpdateProcessorApi {
  @GET
  @StoreApiParameters
  @Operation(
      summary = "Fetch a updateprocessor",
      tags = {"config"})
  ConfigInfoResponse getUpdateProcessor(
      @PathParam("componentName") @Parameter(description = "UpdateProcessor name") String name,
      @QueryParam("meta") @DefaultValue("false") boolean meta);

  @PUT
  @StoreApiParameters
  @Operation(
      summary = "Create or replace a updateprocessor",
      tags = {"config"})
  SolrJerseyResponse putUpdateProcessor(
      @PathParam("componentName") @Parameter(description = "UpdateProcessor name") String name,
      @RequestBody(
              description = "UpdateProcessor configuration",
              required = true,
              extensions = {
                @Extension(
                    properties = {@ExtensionProperty(name = ADDTL_FIELDS_PROPERTY, value = "true")})
              })
          PutConfigComponentRequestBody configuration)
      throws Exception;

  @DELETE
  @StoreApiParameters
  @Operation(
      summary = "Delete a updateprocessor from the overlay",
      tags = {"config"})
  SolrJerseyResponse deleteUpdateProcessor(
      @PathParam("componentName") @Parameter(description = "UpdateProcessor name") String name)
      throws Exception;
}
