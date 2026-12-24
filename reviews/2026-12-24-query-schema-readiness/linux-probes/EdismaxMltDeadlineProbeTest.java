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
package org.apache.solr.search.mlt;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.commons.io.file.PathUtils;
import org.apache.lucene.util.BytesRef;
import org.apache.solr.SolrTestCaseJ4.SuppressSSL;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.cloud.SolrCloudTestCase;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.params.SolrParams;
import org.apache.solr.common.util.Utils;
import org.apache.solr.handler.RealTimeGetHandler;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.request.SolrRequestInfo;
import org.apache.solr.response.SolrQueryResponse;
import org.apache.solr.search.QParser;
import org.apache.solr.search.QueryLimits;
import org.apache.solr.search.TermQParserPlugin;
import org.apache.solr.search.TimeAllowedLimit;
import org.apache.solr.update.UpdateLog;
import org.junit.BeforeClass;
import org.junit.Test;

/** Spend the outer budget in an earlier eDisMax boost. Leave the MLT lookup unmodified. */
@SuppressSSL
public class EdismaxMltDeadlineProbeTest extends SolrCloudTestCase {
  private static final String COLLECTION = "boost_deadline_probe";
  private static final AtomicReference<Observation> LAST = new AtomicReference<>();

  private record Observation(
      String id, boolean fullAdd, long budgetMs, long entryNs, long dispatchNs,
      boolean local, boolean docKey, String foundId, boolean emptyResponse, String exception) {}

  private static long elapsed(QueryLimits limits) {
    return (Long) limits.currentLimitValueFor(TimeAllowedLimit.class).orElseThrow();
  }

  private record Timing(long beforeNs, long afterNs) {}

  private static final AtomicReference<Timing> FIRST = new AtomicReference<>();

  // Delegate to the normal term parser. Only the first bq consumes time deliberately.
  public static class TimedTerm extends TermQParserPlugin {
    @Override
    public QParser createParser(
        String qstr, SolrParams localParams, SolrParams params, SolrQueryRequest req) {
      QueryLimits limits = QueryLimits.getCurrentLimits();
      long before = elapsed(limits);
      if (params.getBool("probeWait", false)) {
        long budget = params.getLong("timeAllowed", -1L);
        long remaining = TimeUnit.MILLISECONDS.toNanos(budget + 25L) - before;
        try {
          if (remaining > 0) TimeUnit.NANOSECONDS.sleep(remaining);
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          throw new IllegalStateException("Interrupted while delaying the first boost", e);
        }
      }
      Timing timing = new Timing(before, elapsed(limits));
      if (!FIRST.compareAndSet(null, timing)) {
        throw new IllegalStateException("Unexpected duplicate first boost");
      }
      System.err.println("PROBE_BOOST " + timing);
      return super.createParser(qstr, localParams, params, req);
    }
  }

  public static class ObservedGet extends RealTimeGetHandler {
    @Override
    public void handleRequestBody(SolrQueryRequest req, SolrQueryResponse rsp) throws Exception {
      var info = SolrRequestInfo.getRequestInfo();
      if (info == null || info.getReq() == req || info.getReq().getParams().get("probeWait") == null) {
        super.handleRequestBody(req, rsp);
        return;
      }
      var outer = info.getReq().getParams();
      if (req.getParams().get("timeAllowed") != null) {
        throw new IllegalStateException("Unexpected inner timeAllowed");
      }
      String id = req.getParams().get("id");
      QueryLimits limits = QueryLimits.getCurrentLimits();
      long budget = outer.getLong("timeAllowed", -1L);
      long entry = elapsed(limits);
      // This schema has a string unique key. Observe the actual full ADD in the tlog.
      Object row = req.getCore().getUpdateHandler().getUpdateLog().lookup(new BytesRef(id));
      boolean fullAdd = row instanceof List<?> logEntry
          && (((Integer) logEntry.get(UpdateLog.FLAGS_IDX)) & UpdateLog.OPERATION_MASK) == UpdateLog.ADD;
      long dispatch = elapsed(limits);
      // Let the production guard make the first timeout decision.
      try {
        super.handleRequestBody(req, rsp);
      } finally {
        var rb = info.getResponseBuilder();
        var values = rsp.getValues();
        String found = values.get("doc") instanceof SolrDocument doc ? req.getSchema().printableUniqueKey(doc) : null;
        Observation o = new Observation(id, fullAdd, budget, entry, dispatch,
            rb != null && rb.req == req && !rb.isDistributed() && rb.shortCircuitedURL != null,
            values.indexOf("doc", 0) >= 0, found,
            values.get("response") instanceof List<?> list && list.isEmpty(),
            String.valueOf(rsp.getException()));
        LAST.set(o);
        System.err.println("PROBE_INNER " + o);
      }
    }
  }

  @BeforeClass
  public static void setupProbe() throws Exception {
    var conf = createTempDir("mlt-conf");
    PathUtils.copyDirectory(configset("cloud-dynamic"), conf);
    var xml = conf.resolve("solrconfig.xml");
    String handler = "<requestHandler name=\"/get\" class=\"" + ObservedGet.class.getName() + "\"/>";
    String parser = "<queryParser name=\"timedTerm\" class=\"" + TimedTerm.class.getName() + "\"/>";
    Files.writeString(xml, Files.readString(xml).replace("</config>", handler + parser + "</config>"));
    configureCluster(1).addConfig("mlt", conf).configure();
    var client = cluster.getSolrClient();
    CollectionAdminRequest.createCollection(COLLECTION, "mlt", 1, 1).process(client);
    cluster.waitForActiveCollection(COLLECTION, 1, 1);
    client.add(COLLECTION, sdoc("id", "18", "lowerfilt_u", "brown fox brown fox"));
    client.commit(COLLECTION);
    client.add(COLLECTION, sdoc("id", "17", "lowerfilt_u", "brown fox brown fox"));
  }

  private record Reply(int status, Map<?, ?> body) {}

  private static Reply get(String url) throws IOException {
    HttpURLConnection c = (HttpURLConnection) URI.create(url).toURL().openConnection();
    c.setInstanceFollowRedirects(false);
    c.setConnectTimeout(10000);
    c.setReadTimeout(30000);
    try {
      int status = c.getResponseCode();
      try (var in = status >= 400 ? c.getErrorStream() : c.getInputStream()) {
        if (in == null) throw new IOException("HTTP " + status + " without a body at " + url);
        String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        System.err.println("PROBE_HTTP " + url + " status=" + status + " body=" + json);
        return new Reply(status, (Map<?, ?>) Utils.fromJSONString(json));
      }
    } finally {
      c.disconnect();
    }
  }

  private static void observe(String id, boolean wait, boolean partial) throws IOException {
    LAST.set(null);
    FIRST.set(null);
    String first = URLEncoder.encode("{!timedTerm f=id}18", StandardCharsets.UTF_8);
    String boost = id == null ? "" : "&bq=" + URLEncoder.encode(
        "{!mlt qf=lowerfilt_u mindf=0 mintf=1}" + id, StandardCharsets.UTF_8);
    int budget = wait ? 2000 : 30000;
    String url = cluster.getJettySolrRunner(0).getBaseUrl() + "/" + COLLECTION
        + "/select?wt=json&defType=edismax&q=brown&qf=lowerfilt_u&bq=" + first + boost
        + "&timeAllowed=" + budget + "&partialResults=" + partial + "&probeWait=" + wait;
    Reply r = get(url);
    Timing timing = FIRST.getAndSet(null);
    Observation o = LAST.getAndSet(null);
    System.err.println("PROBE_MLT id=" + id + " delayed=" + wait + " partial=" + partial
        + " status=" + r.status() + " inner=" + o + " header=" + r.body().get("responseHeader")
        + " error=" + r.body().get("error"));
    assertNotNull("Did not parse first eDisMax boost", timing);
    long limit = TimeUnit.MILLISECONDS.toNanos(budget);
    assertTrue(timing.toString(), timing.beforeNs() < limit);
    assertEquals(timing.toString(), wait, timing.afterNs() > limit);
    if (id == null) {
      assertNull("Unexpected lookup without an MLT boost", o);
      return;
    }
    assertNotNull("Did not reach the direct nested /get", o);
    assertEquals(id, o.id());
    assertTrue("Expected local RTG: " + o, o.local());
    assertEquals("null", o.exception());
    assertEquals(id.equals("17"), o.fullAdd());
    assertEquals(budget, o.budgetMs());
    long budgetNs = TimeUnit.MILLISECONDS.toNanos(budget);
    assertTrue(o.toString(), o.entryNs() >= timing.afterNs());
    assertEquals(o.toString(), wait, o.entryNs() > budgetNs);
    assertEquals(o.toString(), wait, o.dispatchNs() > budgetNs);
    if (r.status() == 400) {
      assertTrue(r.toString(), String.valueOf(r.body().get("error")).contains("Could not fetch document with id [" + id + "]"));
    } else {
      assertEquals(r.toString(), 200, r.status());
    }
    if (!wait) {
      assertTrue(o.docKey());
      if (id.equals("17")) {
        assertEquals(id, o.foundId());
        assertEquals(200, r.status());
        assertNull(((Map<?, ?>) r.body().get("responseHeader")).get("partialResults"));
      } else {
        assertNull(o.foundId());
        assertEquals(400, r.status());
      }
    }
  }

  @Test
  public void testBoostDeadline() throws Exception {
    observe("17", false, true);
    observe("999", false, true);
    observe("17", true, true);
    observe("17", true, false);
    observe("17", true, true);
    observe(null, true, true);
    observe(null, true, false);
    observe("17", false, true);
  }
}
