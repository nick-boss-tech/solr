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
package org.apache.solr.client.api.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/** Overseer status; statistics are absent when collection commands run distributed. */
public class OverseerStatusResponse extends SolrJerseyResponse {
  @JsonProperty("leader")
  @Schema(description = "Node name of the Overseer leader")
  public String leader;

  @JsonProperty("overseer_queue_size")
  @Schema(description = "Number of entries in the Overseer state update queue")
  public Integer overseerQueueSize;

  @JsonProperty("overseer_collection_queue_size")
  @Schema(description = "Number of entries in the collection command queue")
  public Integer overseerCollectionQueueSize;

  @JsonProperty("overseer_operations")
  @Schema(description = "Operation counts for the Overseer")
  public Object overseerOperations;

  @JsonProperty("collection_operations")
  @Schema(description = "Collection operation counts and recent failure details")
  public Object collectionOperations;

  @JsonProperty("requestid")
  @Schema(description = "Request ID when the operation was submitted asynchronously")
  public String requestId;
}
