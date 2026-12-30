# Licensed to the Apache Software Foundation (ASF) under one or more
# contributor license agreements. See the NOTICE file distributed with
# this work for additional information regarding copyright ownership.
# The ASF licenses this file to you under the Apache License, Version 2.0
# (the "License"); you may not use this file except in compliance with
# the License. You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

"""Run with the generated Python client and openapi-schema-validator on PYTHONPATH."""

import json
import os
import unittest

from openapi_schema_validator import OAS30Validator
from pydantic import ValidationError
from solr.api_client import ApiClient
from solr.models.set_config_property_request_body import SetConfigPropertyRequestBody


class ConfigPropertyGeneratedClientTest(unittest.TestCase):
    def test_schema_accepts_scalars_and_null_but_requires_a_value(self):
        with open(os.environ["SOLR_OPENAPI_SPEC"], encoding="utf-8") as spec_file:
            spec = json.load(spec_file)
        schema = spec["components"]["schemas"]["SetConfigPropertyRequestBody"]
        validator = OAS30Validator(schema)
        for value in ["text", True, False, 0, 123, 1.25, None]:
            with self.subTest(value=value):
                self.assertTrue(validator.is_valid({"value": value}))
        for body in [{}, {"value": {}}, {"value": []}]:
            with self.subTest(body=body):
                self.assertFalse(validator.is_valid(body))

    def test_python_client_serializes_scalars_and_explicit_null(self):
        client = ApiClient()
        for value in ["text", True, False, 0, 123, 1.25, None]:
            with self.subTest(value=value):
                model = SetConfigPropertyRequestBody(value=value)
                self.assertEqual({"value": value}, model.to_dict())
                self.assertEqual({"value": value}, client.sanitize_for_serialization(model))
                self.assertEqual({"value": value}, json.loads(model.to_json()))
                self.assertEqual({"value": value}, SetConfigPropertyRequestBody.from_dict({"value": value}).to_dict())

    def test_python_client_does_not_turn_missing_into_null(self):
        with self.assertRaises(ValidationError):
            SetConfigPropertyRequestBody()
        with self.assertRaises(KeyError):
            SetConfigPropertyRequestBody.from_dict({})
        with self.assertRaises(KeyError):
            SetConfigPropertyRequestBody.from_json("{}")


if __name__ == "__main__":
    unittest.main()
