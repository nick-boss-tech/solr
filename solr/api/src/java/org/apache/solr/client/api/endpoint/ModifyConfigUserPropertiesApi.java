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

import static org.apache.solr.client.api.util.Constants.INDEX_PATH_PREFIX;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import org.apache.solr.client.api.model.SetConfigPropertyRequestBody;
import org.apache.solr.client.api.model.SolrJerseyResponse;
import org.apache.solr.client.api.util.StoreApiParameters;

/** APIs for modifying user-defined solrconfig properties. */
@Path(INDEX_PATH_PREFIX + "/config/userproperties/{propertyName}")
public interface ModifyConfigUserPropertiesApi {
  @PUT
  @StoreApiParameters
  @Operation(
      summary = "Set a user-defined config property",
      tags = {"config"})
  SolrJerseyResponse setUserProperty(
      @PathParam("propertyName") String propertyName,
      @RequestBody(description = "Non-null value to set for the property", required = true)
          SetConfigPropertyRequestBody body)
      throws Exception;

  @DELETE
  @StoreApiParameters
  @Operation(
      summary = "Unset a user-defined config property",
      tags = {"config"})
  SolrJerseyResponse unsetUserProperty(@PathParam("propertyName") String propertyName)
      throws Exception;
}
