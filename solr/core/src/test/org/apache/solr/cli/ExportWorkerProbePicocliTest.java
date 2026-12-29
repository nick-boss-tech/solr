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

import java.util.Arrays;
import picocli.CommandLine;

/** Runs the same worker probes through Picocli. */
public class ExportWorkerProbePicocliTest extends ExportWorkerProbeTest {
  @Override
  protected int runProbe(String[] args, ProbeTool tool) {
    return new CommandLine(tool)
        .setDefaultValueProvider(new CliDefaultValueProvider())
        .execute(Arrays.copyOfRange(args, 1, args.length));
  }

  @Override
  protected int runProduction(String[] args, ExportTool tool) {
    return new CommandLine(tool)
        .setDefaultValueProvider(new CliDefaultValueProvider())
        .execute(Arrays.copyOfRange(args, 1, args.length));
  }
}
