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
package org.apache.solr.bench;

import java.io.IOException;
import java.nio.file.Path;
import java.text.ParsePosition;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedStackTrace;
import jdk.jfr.consumer.RecordingFile;
import org.apache.solr.bench.SharedWorkload.DateInput;
import org.apache.solr.bench.SharedWorkload.Row;
import org.apache.solr.bench.SharedWorkload.Spec;
import org.apache.solr.client.solrj.SolrRequest.METHOD;
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.apache.solr.client.solrj.request.GenericSolrRequest;
import org.apache.solr.client.solrj.request.JavaBinRequestWriter;
import org.apache.solr.client.solrj.request.UpdateRequest;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.apache.solr.common.util.NamedList;
import org.apache.solr.common.util.Utils;
import org.apache.solr.core.SolrCore;
import org.apache.solr.request.SolrQueryRequest;
import org.apache.solr.request.SolrQueryRequestBase;
import org.apache.solr.response.SolrQueryResponse;
import org.apache.solr.update.AddUpdateCommand;
import org.apache.solr.update.processor.ParseDateFieldUpdateProcessorFactory;
import org.apache.solr.update.processor.RunUpdateProcessorFactory;
import org.apache.solr.update.processor.UpdateRequestProcessor;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Threads;

/** Processor-only and actual JSON update-chain measurements using the P0 date cases. */
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Threads(1)
public class DateParsingBenchmark {
  private static final String COLLECTION = "p4dates";
  private static final List<String> FORMATS =
      List.of("uuuu-MM-dd'T'HH:mm:ssXXX", "MM/dd/uuuu", "dd/MM/uuuu", "uuuu-MM-dd", "dd MMMM uuuu");

  @State(Scope.Benchmark)
  public static class DateState {
    @Param({
      "first",
      "second",
      "last",
      "late",
      "ambiguous-first-us",
      "offset",
      "locale",
      "lenient-overflow",
      "pretyped",
      "invalid",
      "mixed"
    })
    public String scenario;

    /** Only move the unambiguous offset format. Keep the two slash formats in order. */
    @Param({"false"})
    public boolean offsetLast;

    private List<String> formats;

    @Param({"en_US"})
    public String locale;

    @Param({"UTC"})
    public String zone;

    @Param({"false"})
    public boolean exceptionProfile;

    @Param({"false"})
    public boolean cpuProfile;

    @Param({"p4-exceptions.jfr"})
    public String exceptionFile;

    private SolrBenchState solr;
    private SolrCore core;
    private SolrQueryRequest request;
    private UpdateRequestProcessor processor;
    private CountingSink sink;
    private List<DateInput> inputs;
    private List<DateInput> selectedInputs;
    private Recording exceptionRecording;
    private long profileStartOperations;
    private long jsonOperations;
    private long profileStartJsonOperations;
    private int next;

    @Setup(Level.Trial)
    public void setup(SolrBenchState solr) throws Exception {
      this.solr = solr;
      System.setProperty("p4.locale", locale);
      System.setProperty("p4.zone", zone);
      formats = new ArrayList<>(FORMATS);
      if (offsetLast) {
        if (!scenario.equals("offset"))
          throw new IllegalArgumentException("order control requires offset");
        formats.add(formats.remove(0));
      }
      for (int i = 0; i < formats.size(); i++) {
        System.setProperty("p4.format." + i, formats.get(i));
      }
      solr.startSolr(1);
      solr.cluster.uploadConfigSet(Path.of("src/resources/configs/p4-date/conf"), "p4-date");
      CollectionAdminRequest.createCollection(COLLECTION, "p4-date", 1, 1)
          .process(solr.cluster.getSolrClient());
      solr.cluster.waitForActiveCollection(COLLECTION, 1, 1);
      if (!(solr.cluster.getSolrClient().getRequestWriter() instanceof JavaBinRequestWriter)) {
        throw new IllegalStateException("pretyped control needs JavaBin request writer");
      }
      System.out.println(
          "P4 binary request writer="
              + solr.cluster.getSolrClient().getRequestWriter().getClass().getName());
      var container = solr.cluster.getJettySolrRunner(0).getCoreContainer();
      String coreName =
          container.getLoadedCoreNames().stream()
              .filter(name -> name.startsWith(COLLECTION + "_"))
              .findFirst()
              .orElseThrow();
      core = container.getCore(coreName);
      var chain = core.getUpdateProcessingChain("p4-date");
      if (chain == null
          || chain.getProcessors().stream()
              .noneMatch(p -> p instanceof ParseDateFieldUpdateProcessorFactory)
          || chain.getProcessors().stream()
              .noneMatch(p -> p instanceof RunUpdateProcessorFactory)) {
        throw new IllegalStateException("p4-date chain is not installed as expected");
      }
      request = new SolrQueryRequestBase(core, new ModifiableSolrParams());
      ParseDateFieldUpdateProcessorFactory factory = new ParseDateFieldUpdateProcessorFactory();
      NamedList<Object> args = new NamedList<>();
      args.add("fieldName", "date_dt");
      args.add("locale", locale);
      args.add("defaultTimeZone", zone);
      for (String format : formats) args.add("format", format);
      factory.init(args);
      factory.inform(core);
      sink = new CountingSink();
      processor = factory.getInstance(request, new SolrQueryResponse(), sink);

      List<Row> rows =
          SharedWorkload.generate(new Spec(8, 3, 8, 0, 0, 1, 42, locale.replace('_', '-'), zone));
      inputs = rows.stream().map(Row::date).toList();
      selectedInputs =
          inputs.stream()
              .filter(
                  item ->
                      switch (scenario) {
                        case "mixed" ->
                            !item.kind().equals("invalid") && !item.kind().equals("pretyped");
                        case "first" -> item.kind().equals("offset");
                        case "second" -> item.kind().equals("slash-us");
                        case "last" -> item.kind().equals("locale");
                        default -> item.kind().equals(scenario);
                      })
              .toList();
      if (selectedInputs.isEmpty()) throw new IllegalStateException("unknown scenario " + scenario);
      verifyFormatOrder();
      verifyProcessor();
      verifyJsonChain();
      verifyBinaryChain();
      if (exceptionProfile && cpuProfile) {
        throw new IllegalArgumentException("profile exceptions and CPU in separate runs");
      }
      if (exceptionProfile || cpuProfile) {
        profileStartOperations = sink.count;
        profileStartJsonOperations = jsonOperations;
        exceptionRecording = new Recording();
        if (exceptionProfile) exceptionRecording.enable("jdk.JavaExceptionThrow").withStackTrace();
        if (cpuProfile)
          exceptionRecording
              .enable("jdk.ExecutionSample")
              .withPeriod(Duration.ofMillis(10))
              .withStackTrace();
        exceptionRecording.start();
      }
      System.out.println(
          "P4 setup verified parser, chain, P0 inputs and answers; locale="
              + locale
              + " zone="
              + zone
              + " scenario="
              + scenario
              + " offsetLast="
              + offsetLast
              + " formats="
              + formats);
    }

    private void verifyFormatOrder() {
      List<DateTimeFormatter> parsers =
          formats.stream()
              .map(
                  format ->
                      new DateTimeFormatterBuilder()
                          .parseLenient()
                          .parseCaseInsensitive()
                          .appendPattern(format)
                          .toFormatter(Locale.forLanguageTag(locale.replace('_', '-')))
                          .withResolverStyle(ResolverStyle.LENIENT)
                          .withZone(ZoneId.of(zone)))
              .toList();
      for (DateInput item : inputs) {
        int expectedIndex =
            switch (item.kind()) {
              case "offset" -> offsetLast ? 4 : 0;
              case "slash-us" -> offsetLast ? 0 : 1;
              case "locale" -> offsetLast ? 3 : 4;
              default -> -1;
            };
        if (expectedIndex < 0) continue;
        int firstMatch = -1;
        for (int i = 0; i < parsers.size(); i++) {
          Object parsed =
              ParseDateFieldUpdateProcessorFactory.parsePossibleDate(
                  item.input(), List.of(parsers.get(i)), new ParsePosition(0));
          if (parsed != null) {
            firstMatch = i;
            break;
          }
        }
        if (firstMatch != expectedIndex) {
          throw new IllegalStateException(
              "unexpected first parser for " + item.kind() + ": " + firstMatch);
        }
        System.out.println(
            "P4 format_order kind=" + item.kind() + " first_match_index=" + firstMatch);
      }
    }

    private void verifyProcessor() throws IOException {
      for (DateInput item : inputs) {
        Object value = inputValue(item);
        SolrInputDocument doc = document("processor-control", value);
        long before = sink.count;
        process(doc);
        if (sink.count != before + 1)
          throw new IllegalStateException("downstream processor not invoked");
        Object got = doc.getFieldValue("date_dt");
        if (item.expected().equals("UNCHANGED")) {
          if (!value.equals(got)) throw new IllegalStateException("invalid value changed: " + got);
        } else if (!(got instanceof Date)
            || !((Date) got).toInstant().equals(Instant.parse(item.expected()))) {
          throw new IllegalStateException("processor mismatch for " + item + ": " + got);
        }
      }
      SolrInputDocument mixed = document("multi-control", List.of("01/02/2020", "not-a-date"));
      process(mixed);
      if (!new ArrayList<>(mixed.getFieldValues("date_dt"))
          .equals(List.of("01/02/2020", "not-a-date"))) {
        throw new IllegalStateException("rejected multivalue field was changed");
      }
    }

    private void verifyJsonChain() throws Exception {
      int id = 0;
      for (DateInput item : inputs) {
        if (item.kind().equals("invalid") || item.kind().equals("pretyped")) continue;
        String docId = "json-control-" + id++;
        postJson(docId, item.input());
        SolrDocument result = solr.cluster.getSolrClient().getById(COLLECTION, docId);
        if (result == null) throw new IllegalStateException("JSON control missing " + docId);
        Collection<Object> values = result.getFieldValues("date_dt");
        if (values == null || values.size() != 1)
          throw new IllegalStateException("unexpected date values " + values);
        Object value = values.iterator().next();
        Instant got =
            value instanceof Date ? ((Date) value).toInstant() : Instant.parse(value.toString());
        if (!got.equals(Instant.parse(item.expected())))
          throw new IllegalStateException("JSON chain mismatch " + item + ": " + got);
      }
    }

    private void verifyBinaryChain() throws Exception {
      String id = "binary-control";
      Date expected = Date.from(Instant.parse("2020-01-03T00:00:00Z"));
      postBinary(id, expected);
      SolrDocument result = solr.cluster.getSolrClient().getById(COLLECTION, id);
      if (result == null
          || result.getFieldValues("date_dt") == null
          || result.getFieldValues("date_dt").size() != 1) {
        throw new IllegalStateException("binary pretyped control missing date");
      }
      Object value = result.getFieldValues("date_dt").iterator().next();
      Instant got =
          value instanceof Date ? ((Date) value).toInstant() : Instant.parse(value.toString());
      if (!got.equals(expected.toInstant()))
        throw new IllegalStateException("binary pretyped chain mismatch: " + got);
    }

    private DateInput nextInput() {
      return selectedInputs.get(Math.floorMod(next++, selectedInputs.size()));
    }

    private void process(SolrInputDocument doc) throws IOException {
      AddUpdateCommand cmd = new AddUpdateCommand(request);
      cmd.solrDoc = doc;
      processor.processAdd(cmd);
    }

    private Object postJson(String id, String value) throws Exception {
      ModifiableSolrParams params = new ModifiableSolrParams();
      params.set("update.chain", "p4-date");
      GenericSolrRequest update =
          new GenericSolrRequest(METHOD.POST, "/update", params)
              .setRequiresCollection(true)
              .withContent(
                  Utils.toJSON(List.of(Map.of("id", id, "date_dt", value))), "application/json");
      Object response = solr.cluster.getSolrClient().request(update, COLLECTION);
      jsonOperations++;
      return response;
    }

    private Object postBinary(String id, Object value) throws Exception {
      UpdateRequest update = new UpdateRequest();
      update.setParam("update.chain", "p4-date");
      update.add(document(id, value));
      return solr.cluster.getSolrClient().request(update, COLLECTION);
    }

    @TearDown(Level.Trial)
    public void close() throws Exception {
      try {
        if (exceptionRecording != null) {
          exceptionRecording.stop();
          Path path = Path.of(exceptionFile);
          exceptionRecording.dump(path);
          exceptionRecording.close();
          long allDateParseExceptions = 0;
          long processorDateParseExceptions = 0;
          long executionSamples = 0;
          long processorExecutionSamples = 0;
          try (RecordingFile events = new RecordingFile(path)) {
            while (events.hasMoreEvents()) {
              RecordedEvent event = events.readEvent();
              if (event.getEventType().getName().equals("jdk.ExecutionSample")) {
                executionSamples++;
                RecordedStackTrace stack = event.getStackTrace();
                if (stack != null
                    && stack.getFrames().stream()
                        .anyMatch(
                            frame ->
                                frame
                                        .getMethod()
                                        .getType()
                                        .getName()
                                        .equals(
                                            ParseDateFieldUpdateProcessorFactory.class.getName())
                                    && frame.getMethod().getName().equals("parsePossibleDate"))) {
                  processorExecutionSamples++;
                }
                continue;
              }
              if (!event.getEventType().getName().equals("jdk.JavaExceptionThrow")
                  || !event
                      .getClass("thrownClass")
                      .getName()
                      .equals("java.time.format.DateTimeParseException")) {
                continue;
              }
              allDateParseExceptions++;
              RecordedStackTrace stack = event.getStackTrace();
              if (stack != null
                  && stack.getFrames().stream()
                      .anyMatch(
                          frame ->
                              frame
                                      .getMethod()
                                      .getType()
                                      .getName()
                                      .equals(ParseDateFieldUpdateProcessorFactory.class.getName())
                                  && frame.getMethod().getName().equals("parsePossibleDate"))) {
                processorDateParseExceptions++;
              }
            }
          }
          System.out.println(
              "P4 exception recording="
                  + path
                  + " date_parse_exceptions="
                  + allDateParseExceptions
                  + " processor_stack_matches="
                  + processorDateParseExceptions
                  + " execution_samples="
                  + executionSamples
                  + " processor_execution_samples="
                  + processorExecutionSamples
                  + " processor_operations="
                  + (sink.count - profileStartOperations)
                  + " json_update_operations="
                  + (jsonOperations - profileStartJsonOperations));
        }
      } finally {
        if (processor != null) processor.close();
        if (request != null) request.close();
        if (core != null) core.close();
        System.clearProperty("p4.locale");
        System.clearProperty("p4.zone");
        for (int i = 0; i < FORMATS.size(); i++) System.clearProperty("p4.format." + i);
      }
    }
  }

  private static class CountingSink extends UpdateRequestProcessor {
    long count;

    CountingSink() {
      super(null);
    }

    @Override
    public void processAdd(AddUpdateCommand command) {
      count++;
    }
  }

  private static Object inputValue(DateInput item) {
    return item.kind().equals("pretyped") ? Date.from(Instant.parse(item.input())) : item.input();
  }

  private static SolrInputDocument document(String id, Object value) {
    SolrInputDocument doc = new SolrInputDocument();
    doc.setField("id", id);
    doc.setField("date_dt", value);
    return doc;
  }

  @Benchmark
  public Object constructionControl(SolrBenchState solrBenchState, DateState state) {
    return document("control", inputValue(state.nextInput()));
  }

  @Benchmark
  public Object processorOnly(SolrBenchState solrBenchState, DateState state) throws IOException {
    SolrInputDocument doc = document("processor", inputValue(state.nextInput()));
    state.process(doc);
    return doc.getFieldValue("date_dt");
  }

  @Benchmark
  public Object jsonUpdateChain(SolrBenchState solrBenchState, DateState state) throws Exception {
    DateInput item = state.nextInput();
    if (item.kind().equals("invalid") || item.kind().equals("pretyped")) {
      throw new IllegalArgumentException(
          "JSON chain requires valid string scenarios; use processorOnly for invalid and"
              + " binaryPretyped for Date inputs");
    }
    return state.postJson("json-" + Math.floorMod(state.next, 1024), item.input());
  }

  @Benchmark
  public Object binaryPretyped(SolrBenchState solrBenchState, DateState state) throws Exception {
    if (!state.scenario.equals("pretyped"))
      throw new IllegalArgumentException("binaryPretyped requires scenario=pretyped");
    DateInput item = state.nextInput();
    return state.postBinary("binary-" + Math.floorMod(state.next, 1024), inputValue(item));
  }
}
