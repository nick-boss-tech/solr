/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to you under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

// Pass the generated client's built dist/index.js as the first argument.
const assert = require('node:assert/strict');
const { SetConfigPropertyRequestBody } = require(process.argv[2]);

for (const value of ['text', true, false, 0, 123, 1.25, null]) {
  const body = new SetConfigPropertyRequestBody(value);
  assert.deepEqual(JSON.parse(JSON.stringify(body)), { value });
  assert.deepEqual(
    JSON.parse(JSON.stringify(SetConfigPropertyRequestBody.constructFromObject({ value }))),
    { value }
  );
  assert.equal(SetConfigPropertyRequestBody.validateJSON({ value }), true);
}

assert.deepEqual(JSON.parse(JSON.stringify(new SetConfigPropertyRequestBody())), {});
assert.throws(() => SetConfigPropertyRequestBody.validateJSON({}), /required field/);
