# Specular pilot for Solr

Fork-only setup and evaluation plan · AI-assisted · 22 December 2026

Can a model of one recovery operation explain an outcome already observed on real clusters, and can it help find another reproducible reliability issue? The first gate installs tools and checks a synthetic model. It makes no claim about Solr. Use [the article](https://muratbuffalo.blogspot.com/2026/12/specular-push-button-model-checking-of.html), [Specular 1.7.1](https://github.com/specular-org/Specular/tree/c13474a3c2bc0ac1b8bdc9aaccf770e51b04300d) and its [usage guide](https://github.com/specular-org/Specular/blob/c13474a3c2bc0ac1b8bdc9aaccf770e51b04300d/docs/Usage.md) for background.

## 1. Linux tools gate

Run only under the matching coordination-v3 gate in a clean disposable checkout. Use Linux, Python 3.10+ with venv and pip, Bash, Git and a JDK 21+ on PATH. The gate uses installed Maven or downloads a private [Maven 3.9.11 archive](https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.11/apache-maven-3.9.11-bin.zip.sha512) if missing. Its SHA-512 and the [CLI wheel SHA-256](https://pypi.org/project/specular-cli/1.7.1/#files) are pinned in the runner. Specular itself downloads its Java tools, creates Python environments and builds an analyzer. This requires network access to package and release hosts. Transitive dependencies are resolved at setup time.

Set `SOLR_SPECULAR_DIR` once to a **new, absolute directory outside the checkout** on a volume the subsequent integration worker can use under the same account. Do not pre-create it. Use a simple path without spaces or colons. Use a dedicated account or disposable environment without development credentials. Keep logs outside both source and installation. Replace HEAD_SHA below with the gate's full source commit. The board contains literal commands.

```sh
python3 dev-tools/specular-pilot/setup_gate.py install HEAD_SHA
python3 dev-tools/specular-pilot/setup_gate.py tools HEAD_SHA
python3 dev-tools/specular-pilot/setup_gate.py check HEAD_SHA
python3 dev-tools/specular-pilot/setup_gate.py controls HEAD_SHA
```

The runner checks the parent and clean status, installs the CLI in a private virtual environment, runs `setup --tools-only`, then `setup --check`. A fresh profile can pass without any agent. The last leg uses that installation's TLC and one worker. The same model must finish with two distinct states at limit 1, then violate `AtMostOnce` at limit 2 with deliveries 0, 1, 2 and TLC exit 12. Only this expected violation becomes an outer success. This artificial counter is a tool check, not a Solr guarantee.

Keep the install on that host. To reuse it, set `SPECULAR_HOME` to the absolute `data` subdirectory and invoke `cli/bin/specular` under the same installation. If Maven was installed locally, include `apache-maven-3.9.11/bin` on PATH. A different host or path needs a fresh setup. Publish version, command, status and control evidence only. Keep binaries, profiles, credentials, caches and raw agent sessions off the public fork.

## 2. Agent integration

The [Codex adapter](https://github.com/specular-org/Specular/blob/c13474a3c2bc0ac1b8bdc9aaccf770e51b04300d/docs/agents/codex.md) distinguishes bundled skill access from full MCP integration. Use an isolated project and dedicated profile on an authorized Linux development host. Record CLI versions, effective CPU, memory and free disk. Upstream recommends 32 GB RAM and 100 GB free for real workloads. Account for container limits and TLC temporary storage. Keep one target at a time.

Verify the selected agent's normal login and required MCP tools without exposing account data. Record any missing interactive step. Avoid changing shared profiles. Keep the pipeline workspace separate from all source worktrees. Use a small, local, non-sensitive example for the documented `specular run --dry-run --max-parallel=1 --agent=codex --artifact=/absolute/path/to/example example`. Inspect the plan, output location and isolation. A dry run does not establish live agent access, trace conformance or successful Solr replay. Document how to cap runtime and cost before proposing a live run. No agent invocation belongs in the tools gate.

## 3. Reproduce a known recovery case

Use [the PeerSync rolling-restart report](https://issues.apache.org/jira/browse/SOLR-18756) as a disclosed calibration case, never as a new finding. The [pre-fix tree](https://github.com/apache/solr/tree/713cab1170b4607a21c89170847964e15b366e45) is the parent of [the merged fix](https://github.com/apache/solr/commit/39e85236bc22a3efd8082e8405d5c86d556fc118). The [upstream test](https://github.com/apache/solr/blob/39e85236bc22a3efd8082e8405d5c86d556fc118/solr/core/src/test/org/apache/solr/cloud/PeerSyncSmallGapTest.java) gives an independent reference. Keep the fix and test out of any blind discovery input. Record exactly what the tool saw, including history. A guided replay measures reproducibility only.

Bound the model to version-window selection during replica restart. Start with one shard, two replicas, 100 retained records and 10 missed adds. Compare a leader window containing a commit with a full window containing only adds. Track requested versions, synchronization metrics, the replica's index directory and visible documents. A complete index copy can still recover the correct documents. The regression is unnecessary copying under the specific supported conditions. Never generalize this to a rule that all full copies are incorrect.

Use the same test on both revisions. Match settings and seeds. Check that the pre-fix failure concerns the expected recovery path, that the commit control works and that the fixed revision handles both. Keep real traces, the model and independent replay separate. Reject models that cannot accept observed traces or pass by weakening the property. Record state and time bounds, explored scenarios and inconclusive runs. A finite sample cannot establish correctness on all schedules.

Prepare exact heads and separate executable Linux gates before any Solr build or test. No Gradle on Windows or inside an unattended agent session. If trace capture needs a build, hand off that fixture first. A gate worker executes specified commands and archives results. A development worker interprets them and prepares the next stage.

## 4. Decide what deserves investigation

Search outside the current client retry work. Favor a recurring user report, a real incident or an observed failure in a supported deployment over a conjecture inferred from implementation details. Look at recovery, replica lifecycle, coordination and backup consistency. Shortlist at most three cases. For each, cite the symptom and affected release, expected behavior from an independent source, entry point, default or required settings, trigger, impact, workaround, competing explanation and existing issue or PR. Check whether current main already resolves it. Treat security and unrelated policy questions as out of scope.

Pick one narrow state transition with a realistic workload and a measurable adverse outcome, or explain why none qualifies. Before calling it a new bug require a supported path, a trace the model accepts, a repeatable failure on unchanged production code, a contrasting healthy execution and an independent premise review. Distinguish unsupported states, model errors, ambiguous contracts, duplicates, known regressions and new defects. Do not count the number of model violations as project value. No upstream publication is part of this pilot.
