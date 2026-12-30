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

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.client.solrj.SolrRequest;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.beans.Field;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.QueryRequest;
import org.apache.solr.client.solrj.request.SolrQuery;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.util.NamedList;
import org.junit.BeforeClass;
import org.junit.Test;

/** Compare the public addBeans iterator path with and without round-robin failover. */
@SuppressSSL
public class BeanIteratorFailoverTest extends SolrCloudTestCase {
  private static final String COLLECTION = "beanprobe";
  private static final String TAG = "X-Bean-Attempt";
  private static final List<String> posts = new CopyOnWriteArrayList<>();
  private static final List<Integer> heads = new CopyOnWriteArrayList<>();

  @BeforeClass
  public static void setupCluster() throws Exception {
    configureCluster(2)
        .withJettyConfig(builder -> builder.withFilter(ObserveUpdates.class, "/*"))
        .addConfig("conf", getFile("solrj/solr/configsets/ml/conf"))
        .configure();
    CollectionAdminRequest.createCollection(COLLECTION, "conf", 1, 2)
        .process(cluster.getSolrClient());
    cluster.waitForActiveCollection(COLLECTION, 1, 2);
    assertNotEquals(url(0), url(1));
  }

  private static String url(int i) {
    return cluster.getJettySolrRunner(i).getBaseUrl().toString();
  }

  /** Record arrival at Jetty independently of client attempts, commits and internal forwarding. */
  public static class ObserveUpdates implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
        throws IOException, ServletException {
      HttpServletRequest http = (HttpServletRequest) request;
      if (http.getRequestURI().endsWith("/" + COLLECTION + "/update")) {
        String tag = http.getHeader(TAG);
        if ("POST".equals(http.getMethod()) && tag != null) {
          posts.add(tag + "@" + http.getLocalPort() + "/" + http.getProtocol());
        } else if ("HEAD".equals(http.getMethod())) {
          heads.add(http.getLocalPort());
        }
      }
      chain.doFilter(request, response);
    }
  }

  public static class Bean {
    private String id;
    private final RuntimeException fault;
    private volatile boolean threw;

    Bean(String id, RuntimeException fault) {
      this.id = id;
      this.fault = fault;
    }

    @Field("id")
    public void setId(String id) {
      this.id = id;
    }

    public String getId() {
      if (fault != null) {
        threw = true;
        throw fault;
      }
      return id;
    }
  }

  private static class Batch implements Iterator<Bean> {
    final String label;
    final Bean middle;
    final Iterator<Bean> beans;
    final List<String> consumed = new CopyOnWriteArrayList<>();

    Batch(String label, boolean broken) {
      this.label = label;
      middle = new Bean(label + "B", broken ? new IllegalStateException("bad bean B") : null);
      beans = List.of(new Bean(label + "A", null), middle, new Bean(label + "C", null)).iterator();
    }

    @Override
    public boolean hasNext() {
      return beans.hasNext();
    }

    @Override
    public Bean next() {
      Bean bean = beans.next();
      consumed.add(bean.id);
      return bean;
    }

    String describe(Exception failure) {
      Throwable root = SolrException.getRootCause(failure);
      return failure.getClass().getSimpleName()
          + "/"
          + root.getClass().getSimpleName()
          + "/sameFault="
          + (root == middle.fault);
    }
  }

  /** Observe the ordinary HTTP calls. Only the separate query control injects a transport error. */
  private static class ObservedClient extends HttpJdkSolrClient {
    final Batch batch;
    final List<String> targets = new ArrayList<>();
    final List<Integer> offsets = new ArrayList<>();
    final List<String> results = new ArrayList<>();
    final List<SolrRequest<?>> requests = new ArrayList<>();

    ObservedClient(Batch batch, boolean http1) {
      super(
          url(0),
          new HttpJdkSolrClient.Builder(url(0))
              .useHttp1_1(http1)
              .withRequestTimeout(30, TimeUnit.SECONDS));
      this.batch = batch;
    }

    @Override
    public NamedList<Object> requestWithBaseUrl(
        String baseUrl, SolrRequest<?> request, String collection)
        throws SolrServerException, IOException {
      targets.add(baseUrl == null ? url(0) : baseUrl);
      offsets.add(batch.consumed.size());
      requests.add(request);
      if (request instanceof QueryRequest && targets.size() == 1) {
        throw new IOException("query control before send");
      }
      request.addHeader(TAG, batch.label + "-" + targets.size());
      try {
        NamedList<Object> result = super.requestWithBaseUrl(baseUrl, request, collection);
        results.add("returned");
        return result;
      } catch (IOException | SolrServerException | RuntimeException e) {
        results.add(batch.describe(e));
        throw e;
      }
    }
  }

  private static LBSolrClient balance(ObservedClient http, int first) {
    return new LBSolrClient.Builder<>(
            http, new LBSolrClient.Endpoint(url(first)), new LBSolrClient.Endpoint(url(1 - first)))
        .setAliveCheckInterval(10, TimeUnit.MINUTES)
        .build();
  }

  @Test
  public void testQueryFailover() throws Exception {
    try (var http = new ObservedClient(new Batch("query", false), true);
        var lb = balance(http, 0)) {
      assertEquals(0, lb.query(COLLECTION, new SolrQuery("*:*")).getStatus());
      assertEquals(List.of(url(0), url(1)), http.targets);
      assertTrue(lb.zombieServers.containsKey(url(0)));
    }
  }

  @Test
  public void testValidUpdates() throws Exception {
    for (int first = 0; first < 2; first++) {
      observe("validh1" + first, true, false, true, first);
      observe("validauto" + first, false, false, true, first);
    }
  }

  @Test
  public void testDirectWriterFailure() throws Exception {
    // The old pipe may expose a server response instead of the getter exception. Record both.
    observe("directh1", true, true, false, 0);
    observe("directauto", false, true, false, 0);
  }

  @Test
  public void testBrokenBatchHttp1() throws Exception {
    observe("lbh1", true, true, true, 0);
  }

  @Test
  public void testBrokenBatchNegotiated() throws Exception {
    observe("lbauto", false, true, true, 0);
  }

  private static void observe(String label, boolean http1, boolean broken, boolean balanced, int first)
      throws Exception {
    Batch batch = new Batch(label, broken);
    try (var http = new ObservedClient(batch, http1); var lb = balance(http, first)) {
      SolrClient client = balanced ? lb : http;
      heads.clear();
      String caller;
      try {
        caller = "status=" + client.addBeans(COLLECTION, batch).getStatus();
      } catch (IOException | SolrServerException | RuntimeException e) {
        caller = batch.describe(e);
      }
      var down = List.copyOf(lb.zombieServers.keySet());
      var arrivals = posts.stream().filter(s -> s.startsWith(label + "-")).toList();
      var probes = List.copyOf(heads);
      boolean reused = http.requests.size() == 2 && http.requests.get(0) == http.requests.get(1);

      // Use an independent client. Query the individual IDs even when addBeans threw.
      SolrClient verifier = cluster.getSolrClient();
      verifier.commit(COLLECTION);
      var ids =
          verifier.query(COLLECTION, new SolrQuery("id:" + label + "*")).getResults().stream()
              .map(doc -> doc.getFieldValue("id").toString())
              .sorted()
              .toList();
      String row =
          ("BEAN_PROBE %s threw=%s consumed=%s targets=%s offsets=%s sameRequest=%s "
                  + "results=%s caller=%s down=%s posts=%s heads=%s ids=%s")
              .formatted(
                  label, batch.middle.threw, batch.consumed, http.targets, http.offsets, reused,
                  http.results, caller, down, arrivals, probes, ids);
      System.err.println(row);
      assertEquals(row, broken, batch.middle.threw);
      if (!broken) {
        assertEquals(row, "status=0", caller);
        assertEquals(row, List.of(label + "A", label + "B", label + "C"), ids);
        assertEquals(row, List.of(url(first)), http.targets);
        assertEquals(row, 1, arrivals.size());
        assertTrue(row, down.isEmpty());
      } else {
        assertFalse(row, ids.contains(label + "B"));
        if (balanced) {
          assertNotEquals("ACKNOWLEDGED_FAILED_BEAN " + row, "status=0", caller);
        } else {
          assertEquals(row, List.of(url(0)), http.targets);
          assertEquals(row, List.of(label + "A", label + "B"), batch.consumed);
          assertFalse(row, ids.contains(label + "C"));
        }
      }
    }
  }
}
