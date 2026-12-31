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
package org.apache.solr.client.solrj.impl;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.AbstractCollection;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import org.apache.solr.SolrTestCase;
import org.apache.solr.client.solrj.RequestNotSentException;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.request.JavaBinRequestWriter;
import org.apache.solr.client.solrj.request.JavaBinUpdateRequestCodec;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.util.NamedList;
import org.junit.Test;

/** Compares a one-shot backing collection with a stable materialized collection. */
public class CollectionReplayBoundaryTest extends SolrTestCase {
  private static final LBSolrClient.Endpoint FIRST = new LBSolrClient.Endpoint("http://one");
  private static final LBSolrClient.Endpoint SECOND = new LBSolrClient.Endpoint("http://two");

  private static class DrainingCollection extends AbstractCollection<String> {
    private final Deque<String> remaining = new ArrayDeque<>(List.of("a", "b"));

    @Override
    public int size() {
      return remaining.size();
    }

    @Override
    public Iterator<String> iterator() {
      return new Iterator<>() {
        @Override
        public boolean hasNext() {
          return !remaining.isEmpty();
        }

        @Override
        public String next() {
          return remaining.removeFirst();
        }
      };
    }
  }

  private static UpdateRequest update(Collection<String> values) {
    SolrInputDocument document = new SolrInputDocument();
    document.setField("id", "1");
    document.setField("tags", values);
    return new UpdateRequest().add(document);
  }

  private static class RecordingLB extends LBSolrClient {
    private final JavaBinRequestWriter writer = new JavaBinRequestWriter();
    private final List<List<String>> bodies = new ArrayList<>();
    private List<String> applied;

    RecordingLB() {
      super(List.of(FIRST, SECOND));
      requestWriter = writer;
    }

    @Override
    protected boolean isRequestBodyRepeatable(SolrRequest<?> request) {
      return writer.isRequestBodyRepeatable(request);
    }

    @Override
    protected SolrClient getClient(Endpoint endpoint) {
      return new SolrClient() {
        @Override
        public NamedList<Object> request(SolrRequest<?> request, String collection)
            throws SolrServerException, IOException {
          ByteArrayOutputStream output = new ByteArrayOutputStream();
          writer.getContentWriter(request).write(output);
          List<String> values = new ArrayList<>();
          new JavaBinUpdateRequestCodec()
              .unmarshal(
                  new ByteArrayInputStream(output.toByteArray()),
                  (doc, update, commitWithin, overwrite) -> {
                    Collection<Object> tags = doc.getFieldValues("tags");
                    if (tags != null) tags.forEach(value -> values.add(String.valueOf(value)));
                  });
          bodies.add(List.copyOf(values));
          if (bodies.size() == 1) {
            throw new SolrServerException(
                "injected before dispatch", new RequestNotSentException("unsent", null));
          }
          applied = List.copyOf(values);
          return new NamedList<>();
        }

        @Override
        public void close() {}
      };
    }
  }

  @Test
  public void testCapabilityCheckDoesNotConsumeUnknownCollection() {
    DrainingCollection values = new DrainingCollection();
    UpdateRequest update = update(values);
    boolean repeatable = update.isRequestBodyRepeatable();
    assertEquals("The capability check must not drain an unknown collection", 2, values.size());
    assertFalse(repeatable);
  }

  @Test
  public void testConsumedCustomCollectionDoesNotReplay() throws Exception {
    try (RecordingLB client = new RecordingLB()) {
      expectThrows(
          SolrServerException.class, () -> client.request(update(new DrainingCollection()), null));
      assertEquals(List.of(List.of("a", "b")), client.bodies);
      assertNull(client.applied);
    }
  }

  @Test
  public void testStableCollectionRecoversWithTheSameBody() throws Exception {
    try (RecordingLB client = new RecordingLB()) {
      assertNotNull(client.request(update(new ArrayList<>(List.of("a", "b"))), null));
      assertEquals(List.of(List.of("a", "b"), List.of("a", "b")), client.bodies);
      assertEquals(List.of("a", "b"), client.applied);
    }
  }
}
