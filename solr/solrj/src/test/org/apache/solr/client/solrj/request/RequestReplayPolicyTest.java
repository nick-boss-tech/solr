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
package org.apache.solr.client.solrj.request;

import java.util.AbstractMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.solr.SolrTestCase;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.WrappedSolrRequest;
import org.apache.solr.common.SolrInputDocument;
import org.junit.Test;

/** Request and writer declarations for retrying after a failed attempt. */
public class RequestReplayPolicyTest extends SolrTestCase {
  @Test
  public void testDefaultsAndWrappedDeclarations() {
    GenericSolrRequest inner = new GenericSolrRequest(SolrRequest.METHOD.GET, "/select");
    WrappedSolrRequest<?> wrapped = new WrappedSolrRequest<>(inner);
    assertTrue(wrapped.isRequestBodyRepeatable());
    wrapped.setRequestBodyRepeatable(false);
    assertFalse(inner.isRequestBodyRepeatable());
    assertFalse(wrapped.isRequestBodyRepeatable());
    wrapped.setRetryOnAmbiguousFailure(true);
    assertTrue(inner.isRetryOnAmbiguousFailure());
    assertTrue(wrapped.isRetryOnAmbiguousFailure());

    GenericSolrRequest opaque = new GenericSolrRequest(SolrRequest.METHOD.POST, "/update");
    opaque.setContentWriter(new RequestWriter.StringPayloadContentWriter("payload", "text/plain"));
    assertFalse(opaque.isRequestBodyRepeatable());
    opaque.setRequestBodyRepeatable(true);
    assertTrue(opaque.isRequestBodyRepeatable());
    assertFalse(new JavaBinRequestWriter() {}.isRequestBodyRepeatable(opaque));
    assertTrue(new JavaBinRequestWriter().isRequestBodyRepeatable(opaque));

    GenericSolrRequest bytes = new GenericSolrRequest(SolrRequest.METHOD.POST, "/select");
    bytes.withContent(new byte[] {1, 2, 3}, "application/octet-stream");
    assertTrue(bytes.isRequestBodyRepeatable());
    bytes.setContentWriter(new RequestWriter.StringPayloadContentWriter("other", "text/plain"));
    assertFalse(bytes.isRequestBodyRepeatable());
  }

  @Test
  public void testUpdateOperationsRequireExplicitSemanticOptIn() {
    SolrInputDocument nested = new SolrInputDocument();
    nested.setField("id", "child");
    nested.setField("counter_i", Map.of("inc", 1));
    SolrInputDocument doc = new SolrInputDocument();
    doc.setField("id", "parent");
    doc.setField("_version_", 2L);
    doc.setField("nested", Map.of("add", List.of(nested)));
    UpdateRequest update = new UpdateRequest().add(doc).deleteById("other").deleteByQuery("id:x");
    update.commit();
    assertTrue(update.isRequestBodyRepeatable());
    assertFalse(update.isRetryOnAmbiguousFailure());
    update.setRetryOnAmbiguousFailure(true);
    assertTrue(update.isRetryOnAmbiguousFailure());
  }

  @Test
  public void testNestedIteratorCannotBeDeclaredRepeatable() {
    SolrInputDocument child = new SolrInputDocument();
    child.setField("id", "child");
    child.setField("value", Map.of("set", List.of("one", "two").iterator()));
    SolrInputDocument parent = new SolrInputDocument();
    parent.setField("id", "parent");
    parent.addChildDocument(child);
    UpdateRequest update = new UpdateRequest().add(parent).setRequestBodyRepeatable(true);
    assertFalse(update.isRequestBodyRepeatable());
  }

  @Test
  public void testAtomicOperationNamesDoNotImplyReplayPermission() {
    for (String operation : List.of("set", "inc", "add", "add-distinct", "remove", "removeregex")) {
      SolrInputDocument doc = new SolrInputDocument();
      doc.setField("id", operation);
      doc.setField("field", Map.of(operation, "value"));
      UpdateRequest update = new UpdateRequest().add(doc);
      assertTrue(operation, update.isRequestBodyRepeatable());
      assertFalse(operation, update.isRetryOnAmbiguousFailure());
      update.setRetryOnAmbiguousFailure(true);
      assertTrue(operation, update.isRetryOnAmbiguousFailure());
    }
    UpdateRequest optimize = new UpdateRequest();
    optimize.commitAndOptimize(1);
    assertTrue(optimize.isRequestBodyRepeatable());
    assertFalse(optimize.isRetryOnAmbiguousFailure());
  }

  @Test
  public void testUnknownMapIsNotInspectedWithoutADeclaration() {
    AtomicInteger traversals = new AtomicInteger();
    Map<String, Object> custom =
        new AbstractMap<>() {
          @Override
          public Set<Entry<String, Object>> entrySet() {
            traversals.incrementAndGet();
            return Map.<String, Object>of("set", "value").entrySet();
          }
        };
    SolrInputDocument doc = new SolrInputDocument();
    doc.setField("id", "1");
    doc.setField("field", custom);
    UpdateRequest update = new UpdateRequest().add(doc);
    traversals.set(0);
    assertFalse(update.isRequestBodyRepeatable());
    assertEquals(0, traversals.get());
    update.setRequestBodyRepeatable(true);
    assertTrue(update.isRequestBodyRepeatable());
    assertEquals(0, traversals.get());
  }
}
