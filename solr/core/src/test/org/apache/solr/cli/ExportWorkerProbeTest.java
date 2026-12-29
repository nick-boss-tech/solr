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
package org.apache.solr.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.solr.common.SolrDocument;
import org.junit.Test;

/** Local, bounded observations of the CLI exporter and its worker failure paths. */
public class ExportWorkerProbeTest extends ExportToolTest {
  private static final String COLLECTION = "exportToolColl";

  protected int runProbe(String[] args, ProbeTool tool) throws Exception {
    return tool.runTool(SolrCLI.parseCmdLine(tool, args));
  }

  protected int runProduction(String[] args, ExportTool tool) throws Exception {
    return tool.runTool(SolrCLI.parseCmdLine(tool, args));
  }

  private String[] args(Path output, String query) {
    return new String[] {
      "export",
      "-c",
      COLLECTION,
      "--solr-url",
      cluster.getJettySolrRunner(0).getBaseUrl().toString(),
      "--format",
      "jsonl",
      "--output",
      output.toString(),
      "--limit",
      "-1",
      "--query",
      query
    };
  }

  @Test(timeout = 120000)
  public void testHealthyWorkerProbe() throws Exception {
    Path output = createTempDir().resolve("healthy.jsonl");
    CLITestHelper.TestingRuntime runtime = new CLITestHelper.TestingRuntime(true);
    ProbeTool tool = new ProbeTool(runtime, false);
    int status = runProbe(args(output, "*:*"), tool);
    List<String> lines = Files.readAllLines(output);
    assertEquals(0, status);
    assertEquals(10, lines.size());
    for (int id = 0; id < 10; id++) {
      String expected = "\"id\":\"" + id + "\"";
      assertTrue("Missing " + expected, lines.stream().anyMatch(line -> line.contains(expected)));
    }
    assertFalse(tool.failed);
    assertTrue("export worker executors did not stop", tool.executorsStopped);
    CLIO.out(
        "HEALTHY status="
            + status
            + " documents="
            + lines.size()
            + " executorsStopped="
            + tool.executorsStopped);
  }

  @Test(timeout = 120000)
  public void testShardReadFailureProbe() throws Exception {
    Path output = createTempDir().resolve("shard-failure.jsonl");
    Files.writeString(output, "disposable-sentinel\n");
    CLITestHelper.TestingRuntime runtime = new CLITestHelper.TestingRuntime(true);
    ProbeTool tool = new ProbeTool(runtime, false);
    int status = runProbe(args(output, "id:["), tool);
    String diagnostic = runtime.getOutput();
    assertTrue(
        "producer path not reached: " + diagnostic,
        diagnostic.contains("Error exporting docs from"));
    assertEquals(1, status);
    assertTrue("export worker executors did not stop", tool.executorsStopped);
    boolean exists = Files.exists(output);
    String contents = exists ? Files.readString(output) : "<deleted>";
    CLIO.out("SHARD diagnostic=" + diagnostic);
    CLIO.out(
        "SHARD status="
            + status
            + " failedFlag="
            + tool.failed
            + " documents="
            + tool.docsWritten
            + " exists="
            + exists
            + " sentinelRetained="
            + contents.contains("disposable-sentinel")
            + " executorsStopped="
            + tool.executorsStopped);
  }

  @Test(timeout = 120000)
  public void testShardReadFailureReturnsNonZeroFromProductionTool() throws Exception {
    Path output = createTempDir().resolve("production-shard-failure.jsonl");
    CLITestHelper.TestingRuntime runtime = new CLITestHelper.TestingRuntime(true);
    int status = runProduction(args(output, "id:["), new ExportTool(runtime));
    assertTrue(runtime.getOutput().contains("Error exporting docs from"));
    assertEquals(1, status);
  }

  @Test(timeout = 120000)
  public void testSinkWriteFailureProbe() throws Exception {
    Path output = createTempDir().resolve("sink-failure.jsonl");
    Files.writeString(output, "disposable-sentinel\n");
    CLITestHelper.TestingRuntime runtime = new CLITestHelper.TestingRuntime(true);
    ProbeTool tool = new ProbeTool(runtime, true);
    int status = runProbe(args(output, "*:*"), tool);
    String diagnostic = runtime.getOutput();
    assertTrue("consumer path not reached", tool.sinkAttempts.get() > 0);
    assertTrue(
        "missing sink diagnostic: " + diagnostic,
        diagnostic.contains("Failed to write to file injected sink write failure"));
    assertEquals(1, status);
    assertTrue(tool.failed);
    assertTrue("export worker executors did not stop", tool.executorsStopped);
    boolean exists = Files.exists(output);
    String contents = exists ? Files.readString(output) : "<deleted>";
    CLIO.out("SINK diagnostic=" + diagnostic);
    CLIO.out(
        "SINK status="
            + status
            + " failedFlag="
            + tool.failed
            + " documents="
            + tool.docsWritten
            + " sinkAttempts="
            + tool.sinkAttempts.get()
            + " exists="
            + exists
            + " sentinelRetained="
            + contents.contains("disposable-sentinel")
            + " executorsStopped="
            + tool.executorsStopped);
  }

  @Test(timeout = 120000)
  public void testSinkCloseFailureStillStopsWorkers() throws Exception {
    Path output = createTempDir().resolve("sink-close-failure.jsonl");
    CLITestHelper.TestingRuntime runtime = new CLITestHelper.TestingRuntime(true);
    ProbeTool tool = new ProbeTool(runtime, false, true);
    int status = runProbe(args(output, "*:*"), tool);
    assertEquals(1, status);
    assertTrue("export worker executors did not stop", tool.executorsStopped);
  }

  static class ProbeTool extends ExportTool {
    final boolean failSink;
    final boolean failEnd;
    final AtomicInteger sinkAttempts = new AtomicInteger();
    boolean failed;
    boolean executorsStopped;
    long docsWritten;

    ProbeTool(ToolRuntime runtime, boolean failSink) {
      this(runtime, failSink, false);
    }

    ProbeTool(ToolRuntime runtime, boolean failSink, boolean failEnd) {
      super(runtime);
      this.failSink = failSink;
      this.failEnd = failEnd;
    }

    @Override
    void export(ExportParams params) throws Exception {
      MultiThreadedRunner info =
          new MultiThreadedRunner(runtime, params.url(), params.credentials()) {
            @Override
            DocsSink getSink() {
              DocsSink delegate = super.getSink();
              if (!failSink && !failEnd) return delegate;
              return new DocsSink() {
                @Override
                void start() throws IOException {
                  delegate.start();
                }

                @Override
                void accept(SolrDocument document) throws IOException {
                  if (failSink) {
                    sinkAttempts.incrementAndGet();
                    throw new IOException("injected sink write failure");
                  }
                  delegate.accept(document);
                }

                @Override
                void end() throws IOException {
                  delegate.end();
                  if (failEnd) {
                    throw new IOException("injected sink close failure");
                  }
                }
              };
            }
          };
      info.query = params.query();
      info.setOutFormat(params.output(), params.format(), params.compress());
      info.fields = params.fields();
      info.setLimit(params.limit());
      try {
        info.exportDocs();
      } finally {
        failed = info.failed;
        docsWritten = info.docsWritten.get();
        executorsStopped =
            info.producerThreadpool != null
                && info.consumerThreadpool != null
                && info.producerThreadpool.awaitTermination(10, TimeUnit.SECONDS)
                && info.consumerThreadpool.awaitTermination(10, TimeUnit.SECONDS);
      }
    }
  }
}
