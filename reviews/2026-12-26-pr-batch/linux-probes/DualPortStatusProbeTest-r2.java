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
package org.apache.solr.handler.admin.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.solr.cloud.ZkController;
import org.apache.solr.common.cloud.SolrZkClient;
import org.apache.solr.core.CoreContainer;
import org.apache.solr.response.SolrQueryResponse;
import org.apache.zookeeper.Watcher;
import org.apache.zookeeper.ZooKeeper;
import org.apache.zookeeper.server.quorum.QuorumPeerConfig;
import org.apache.zookeeper.server.quorum.QuorumPeerMain;
import org.junit.Test;

/** Isolated single-test JVM. Only the container and controller lookups are stubbed. */
public class DualPortStatusProbeTest {
  private static final String HOST = "127.0.0.1";

  private static ServerSocket reserve() throws Exception {
    return new ServerSocket(0, 1, InetAddress.getByName(HOST));
  }

  private static void configureClientAndServer() throws Exception {
    Path files = Path.of("zk-status-fixture").toRealPath();
    for (String store : List.of("keyStore", "trustStore")) {
      String prefix = "zookeeper.ssl." + store;
      System.setProperty(prefix + ".location", files.resolve(store + ".p12").toString());
      System.setProperty(prefix + ".passwordPath", files.resolve("pass").toString());
      System.setProperty(prefix + ".type", "PKCS12");
    }
    System.setProperty("zookeeper.ssl.clientAuth", "NEED");
    System.setProperty("zookeeper.ssl.hostnameVerification", "true");
    System.setProperty("zookeeper.client.secure", "true");
    System.setProperty("zookeeper.client.portUnification", "false");
    System.setProperty("zookeeper.clientCnxnSocket", "org.apache.zookeeper.ClientCnxnSocketNetty");
    System.setProperty("zookeeper.serverCnxnFactory", "org.apache.zookeeper.server.NettyServerCnxnFactory");
    System.setProperty("zookeeper.admin.enableServer", "false");
    System.setProperty("zookeeper.4lw.commands.whitelist", "ruok,mntr,conf");
    System.setProperty("zookeeper.jmx.log4j.disable", "true");
    System.setProperty("io.netty.eventLoopThreads", "2");
  }

  private static void observe(
      String plain, String tls, ZooKeeper control, SolrZkClient solr) throws Exception {
    var curator = solr.getCuratorFramework().getZookeeperClient();
    long initial = curator.getZooKeeper().getSessionId();
    System.out.println("ZK_OPEN connected=" + solr.isConnected() + " session=" + (initial != 0));
    assertTrue("Expected a live initial TLS session", initial != 0);
    // Let the base finish its asynchronous config read. Allow the same interval on the head.
    Thread.sleep(5000);
    String cached = solr.getConfig();
    System.out.println("ZK_CACHE provider=" + curator.getCurrentConnectionString()
        + " connected=" + solr.isConnected() + " config=" + cached.replace('\n', '|'));

    var cc = mock(CoreContainer.class);
    var controller = mock(ZkController.class);
    when(cc.isZooKeeperAware()).thenReturn(true);
    when(cc.getZkController()).thenReturn(controller);
    when(controller.getZkServerAddress()).thenReturn(tls);
    when(controller.getZkClient()).thenReturn(solr);
    var api = new ZookeeperStatus(cc, null, null) {
      @Override
      List<String> getZkRawResponse(String hostPort, String command) {
        System.out.println("ZK_TARGET addr=" + hostPort + " cmd=" + command);
        return super.getZkRawResponse(hostPort, command);
      }
    };
    try {
      var v2 = api.getZooKeeperStatus();
      assertEquals(1, v2.details.size());
      var detail = v2.details.get(0);
      System.out.println("ZK_V2 host=" + detail.host + " ok=" + detail.ok + " health=" + v2.health
          + " dynamic=" + v2.dynamicReconfig + " problems=" + v2.problems);
    } catch (java.io.UncheckedIOException transport) {
      System.out.println("ZK_V2_IO " + transport.getCause().getClass().getName());
    }
    try {
      var response = new SolrQueryResponse();
      ZookeeperStatus.invokeWithV1Params(cc, null, response);
      var v1 = (Map<?, ?>) response.getValues().get("zkStatus");
      var first = (Map<?, ?>) ((List<?>) v1.get("details")).get(0);
      System.out.println("ZK_V1 host=" + first.get("host") + " ok=" + first.get("ok")
          + " status=" + v1.get("status") + " dynamic=" + v1.get("dynamicReconfig")
          + " errors=" + v1.get("errors"));
    } catch (java.io.UncheckedIOException transport) {
      System.out.println("ZK_V1_IO " + transport.getCause().getClass().getName());
    }
    assertNotNull(control.exists("/", false));
    assertTrue(new String(control.getConfig(false, null), StandardCharsets.UTF_8).contains(plain));
    System.out.println("ZK_CONTROL afterStatus=true connected=" + solr.isConnected()
        + " provider=" + curator.getCurrentConnectionString());

    // Force a new handle only after observing status. This is not a real session expiry.
    curator.reset();
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(18);
    boolean read = false;
    boolean fresh = false;
    while (System.nanoTime() < deadline) {
      if (curator.isConnected()) {
        var renewed = curator.getZooKeeper();
        fresh = renewed.getSessionId() != 0 && renewed.getSessionId() != initial;
        if (fresh && renewed.exists("/", false) != null) {
          read = true;
          break;
        }
      }
      Thread.sleep(100);
    }
    assertNotNull(control.exists("/", false));
    System.out.println("ZK_RESET provider=" + curator.getCurrentConnectionString()
        + " freshSession=" + fresh + " read=" + read + " controlRead=true");
  }

  @Test(timeout = 180000)
  @SuppressWarnings("try") // ZooKeeper.close() may throw InterruptedException.
  public void testDualPortStatus() throws Exception {
    Properties saved = (Properties) System.getProperties().clone();
    boolean standalone = QuorumPeerConfig.isStandaloneEnabled();
    var server = new QuorumPeerMain();
    var failure = new AtomicReference<Throwable>();
    Thread runner = null;
    try {
      configureClientAndServer();
      var data = Files.createTempDirectory("zk-dual-port-");
      Files.writeString(data.resolve("myid"), "1\n");
      var config = new QuorumPeerConfig();
      final String plain;
      final String tls;
      try (var p = reserve(); var s = reserve(); var q = reserve(); var e = reserve()) {
        plain = HOST + ":" + p.getLocalPort();
        tls = HOST + ":" + s.getLocalPort();
        var file = data.resolve("zoo.cfg");
        Files.writeString(file,
            "tickTime=2000\ninitLimit=10\nsyncLimit=5\nstandaloneEnabled=false\n"
                + "dataDir=" + data + "\nsecureClientPortAddress=" + HOST
                + "\nsecureClientPort=" + s.getLocalPort()
                + "\nserver.1=" + HOST + ":" + q.getLocalPort() + ":" + e.getLocalPort()
                + ":participant;" + plain + "\n");
        config.parse(file.toString());
      }
      assertTrue(config.isDistributed());
      System.out.println("ZK_PORTS plain=" + plain + " tls=" + tls);
      runner = new Thread(() -> {
        try {
          server.runFromConfig(config);
        } catch (Throwable t) {
          failure.set(t);
        }
      }, "loopback-quorum");
      runner.setDaemon(true);
      runner.start();
      var ready = new CountDownLatch(1);
      try (var control = new ZooKeeper(tls, 30000, event -> {
        if (event.getState() == Watcher.Event.KeeperState.SyncConnected) ready.countDown();
      })) {
        assertTrue("TLS control did not connect", ready.await(40, TimeUnit.SECONDS));
        assertNotNull(control.exists("/", false));
        var raw = new String(control.getConfig(false, null), StandardCharsets.UTF_8);
        System.out.println("ZK_CONFIG " + raw.replace('\n', '|'));
        assertTrue("Expected the advertised plaintext port", raw.contains(plain));
        var check = new ZookeeperStatus(null, null, null).getZkStatus(plain, null);
        var serverDetail = (Map<?, ?>) ((List<?>) check.get("details")).get(0);
        System.out.println("ZK_PLAIN host=" + serverDetail.get("host") + " ok="
            + serverDetail.get("ok") + " role=" + serverDetail.get("zk_server_state"));
        assertEquals(Boolean.TRUE, serverDetail.get("ok"));
        assertEquals("leader", serverDetail.get("zk_server_state"));
        try (var solr = new SolrZkClient.Builder().withUrl(tls)
            .withTimeout(30000, TimeUnit.MILLISECONDS)
            .withConnTimeOut(30000, TimeUnit.MILLISECONDS).build()) {
          observe(plain, tls, control, solr);
        }
      }
    } finally {
      try {
        server.close();
        if (runner != null) {
          runner.join(10000);
          assertTrue("Quorum did not stop", !runner.isAlive());
        }
        if (failure.get() != null) throw new AssertionError("Quorum startup failed", failure.get());
      } finally {
        QuorumPeerConfig.setStandaloneEnabled(standalone);
        System.setProperties(saved);
      }
    }
  }
}
