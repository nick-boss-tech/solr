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

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/** Value to write to an editable configuration property. */
public class SetConfigPropertyRequestBody {
  private static final UnspecifiedValue UNSPECIFIED = new UnspecifiedValue();

  @JsonProperty(required = true)
  @JsonInclude(value = JsonInclude.Include.CUSTOM, valueFilter = UnspecifiedValue.class)
  @Schema(
      description = "Value of the editable property; accepted types depend on the property",
      anyOf = {String.class, Boolean.class, Double.class},
      nullable = true,
      extensions = {
        @Extension(properties = {@ExtensionProperty(name = "solrjAnyValue", value = "true")})
      },
      requiredMode = Schema.RequiredMode.REQUIRED)
  public Object value = UNSPECIFIED;

  @JsonProperty("value")
  public void setValue(Object value) {
    this.value = value;
  }

  @JsonIgnore
  public boolean isValueProvided() {
    return !(value instanceof UnspecifiedValue);
  }

  /** Jackson omits the sentinel but retains a value explicitly set to null. */
  public static final class UnspecifiedValue {
    @Override
    public boolean equals(Object other) {
      return other instanceof UnspecifiedValue;
    }

    @Override
    public int hashCode() {
      return UnspecifiedValue.class.hashCode();
    }
  }
}
