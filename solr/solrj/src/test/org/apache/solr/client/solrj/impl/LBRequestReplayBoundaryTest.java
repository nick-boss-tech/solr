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

import java.io.IOException;
import java.util.List;
import org.apache.solr.SolrTestCase;
import org.apache.solr.client.solrj.RequestNotSentException;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.request.JavaBinRequestWriter;
import org.apache.solr.client.solrj.request.QueryRequest;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.util.NamedList;
import org.junit.Test;

/** Matched controls for ambiguous failures and a request that was not sent. */
public class LBRequestReplayBoundaryTest extends SolrTestCase {
  private static final LBSolrClient.Endpoint FIRST = new LBSolrClient.Endpoint("http://one");
  private static final LBSolrClient.Endpoint SECOND = new LBSolrClient.Endpoint("http://two");

  private static class FailFirst extends LBSolrClient {
    private final boolean unsent;
    int attempts;

    FailFirst(boolean unsent) {
      super(List.of(FIRST, SECOND));
      this.unsent = unsent;
      requestWriter = new JavaBinRequestWriter();
    }

    // Also compiles against the comparison base, which did not have this hook.
    @SuppressWarnings("MissingOverride")
    protected boolean isRequestBodyRepeatable(SolrRequest<?> request) {
      return !(request instanceof UpdateRequest update) || update.getDocIterator() == null;
    }

    @Override
    protected SolrClient getClient(Endpoint endpoint) {
      return new SolrClient() {
        @Override
        public NamedList<Object> request(SolrRequest<?> request, String collection)
            throws SolrServerException {
          attempts++;
          if (attempts == 1) {
            IOException io = new IOException("injected fault");
            throw new SolrServerException(
                "first endpoint", unsent ? new RequestNotSentException("unsent", io) : io);
          }
          return new NamedList<>();
        }

        @Override
        public void close() {}
      };
    }
  }

  @Test
  public void testStandaloneAmbiguousUpdateStops() throws Exception {
    try (FailFirst lb = new FailFirst(false)) {
      expectThrows(
          SolrServerException.class, () -> lb.request(new UpdateRequest().add("id", "1"), null));
      assertEquals(1, lb.attempts);
      assertEquals(1, lb.zombieServers.size());
    }
  }

  @Test
  public void testStandaloneQueryStillRetries() throws Exception {
    try (FailFirst lb = new FailFirst(false)) {
      assertNotNull(lb.request(new QueryRequest(), null));
      assertEquals(2, lb.attempts);
    }
  }

  @Test
  public void testUnsentIteratorStops() throws Exception {
    UpdateRequest update = new UpdateRequest();
    update.setDocIterator(List.of(new SolrInputDocument()).iterator());
    try (FailFirst lb = new FailFirst(true)) {
      expectThrows(
          SolrServerException.class,
          () -> lb.request(new LBSolrClient.Req(update, List.of(FIRST, SECOND))));
      assertEquals(1, lb.attempts);
    }
  }

  @Test
  public void testUnsentMaterializedStillRetries() throws Exception {
    try (FailFirst lb = new FailFirst(true)) {
      assertNotNull(
          lb.request(
              new LBSolrClient.Req(new UpdateRequest().add("id", "1"), List.of(FIRST, SECOND))));
      assertEquals(2, lb.attempts);
    }
  }
}
