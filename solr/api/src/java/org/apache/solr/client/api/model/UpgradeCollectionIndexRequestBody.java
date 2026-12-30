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

/** Options for upgrading a collection's index. */
public class UpgradeCollectionIndexRequestBody {
  @JsonProperty
  @Schema(description = "Optional request ID for asynchronous execution.")
  public String async;

  @JsonProperty
  @Schema(description = "Resolve a single-collection alias.", defaultValue = "false")
  public Boolean followAliases;

  @JsonProperty
  @Schema(description = "Maximum reindexing passes per core.", minimum = "1", defaultValue = "5")
  public Integer maxPasses;

  @JsonProperty
  @Schema(description = "Update processor chain used to reindex documents.")
  public String updateChain;

  @JsonProperty
  @Schema(
      description = "Seconds to wait per shard for replica convergence after reindexing.",
      minimum = "1",
      defaultValue = "1800")
  public Integer replicaConvergenceTimeoutSecs;
}
