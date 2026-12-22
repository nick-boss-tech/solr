# Specular agent integration readiness — Linux pilot

**Host:** `vm2` (Linux aarch64 microvm) · **Date:** 22 December 2026
**Source guide:** `nick-boss-tech/solr` `dev-tools/specular-pilot/README.md` at `106946d9cc8e6208ec0670367cc6fe2e5ba9111f`
**Tools gate:** `specular-tools-linux-r1-20261222` — PASS (all four legs); receipt in `records/receipt/specular-tools-linux-r1-20261222-receipt.json`.
**Verdict:** **blocked for a live agent run** — the Specular 1.7.1 tools and documented dry run work in an isolated profile, but the Codex CLI and a supported login are absent. No live agent, paid analysis, Gradle/Solr build, cluster access or upstream change was performed.

Private installation paths and disposable profile paths are intentionally omitted; the host-local install locator stays off the fork.

## Check status

| Check | Status | Evidence |
|---|---|---|
| Same-host tools reuse | PASS | Tools gate PASS; CLI 1.7.1 and all bundled tools are under the retained private install. |
| Specular prerequisites/tools | PASS | `setup --check` exited 0 under isolated `HOME`/`CODEX_HOME`; Python 3.11.17; all 8 tools `ready`. |
| Local Codex CLI | **MISSING** | `codex` is not on `PATH`; `gh` is also absent. `claude` exists but was not selected and its shared profile was not used. |
| Supported existing login | **NOT VERIFIED** | No Codex CLI, no login session, and `CODEX_HOME` remained empty. No credentials were copied or requested. |
| Isolated skills discovery | PARTIAL | Bundled skills live in the read-only runtime; offline plugin generation produced 12 skill directories under a disposable root. Live Codex discovery was not possible without `codex`. |
| Isolated MCP discovery | PARTIAL | Offline plugin generation produced `tracedebugger`, `spec_analyzer`, and `inv_checking_tool` server entries. Live `codex mcp` handshake was not possible without `codex`. |
| Documented dry run | PASS | `specular run --dry-run --max-parallel=1 --agent=codex --artifact=<PILOT_WORK>/example example` exited 0, printed every phase as `[DRY RUN]`, and started no agent. |
| Profile / run isolation | PASS | Empty isolated `HOME`, `CODEX_HOME` and `XDG_CONFIG_HOME` stayed empty; run metadata stayed in a host-local disposable run root; shared install `data/runs` stayed empty. |
| TLC state / isolation | PASS (limited probe) | A tiny TLA model ran under disposable `TLC_STATE_DIR` and `TMPDIR` paths, 1 worker, 512 MiB heap/off-heap; 2 states generated, 1 distinct, exit 0; resource ledger appeared only in the isolated `TMPDIR`. |
| Host capacity | **BELOW upstream recommendation** | 4 CPUs; 8.0 GiB RAM total (7.1 GiB available), 2.0 GiB swap (1.1 GiB used); 25 GiB free on the local `/tmp` filesystem. The upstream guide recommends 32 GiB RAM and 100 GiB free for real workloads. Adequate for tiny controls only. |
| Calibration coordination | PREPARED | Calibration branches, guidance and two exact-head gate records are published; no Solr test or agent run was performed here. Keep fix/regression-test material out of blind input. |

## Sanitized proof

### Reuse and dry run

- The retained install is reused by setting `SPECULAR_HOME` to its `data` directory. Because that directory is on the NFS-backed workspace, a direct dry run without a local run root failed while atomically replacing `tlc-resources.json` (`[Errno 31] Too many links`). No agent ran; the partial run directory was removed. This is an operational limitation of reusing that data path directly, not a tools failure.
- The documented dry run passed in both isolated variants:
  1. a disposable `SPECULAR_HOME` whose `runtime` entry points at the same read-only installed runtime; and
  2. the original installed `data` root with `SPECULAR_RUN_DIR` set to a fresh local-directory path.
- In both cases `setup --check` exited 0, the run exited 0 in under a second, and six phase lines were printed as `[DRY RUN]`. A dry run still writes `run.json`, `pipeline.log`, `pipeline-summary.md`, `tlc-resources.json` and resume metadata; it does not establish live agent access.

Sanitized command shape (placeholders denote host-local paths deliberately not published):

```sh
export HOME=<PILOT_HOME>
export CODEX_HOME=<PILOT_CODEX_HOME>
export XDG_CONFIG_HOME=<PILOT_HOME>/.config
export SPECULAR_HOME=<PRIVATE_INSTALL>/data
export SPECULAR_RUN_DIR=<FRESH_LOCAL_RUN_DIR>
export JAVA_HOME=<JDK_21_HOME>
export PATH="$JAVA_HOME/bin:<PRIVATE_MAVEN_BIN>:$PATH"

<PRIVATE_INSTALL>/cli/bin/specular setup --check
timeout -k 10s 90s \
  <PRIVATE_INSTALL>/cli/bin/specular run --dry-run --max-parallel=1 \
    --agent=codex --artifact=<PILOT_WORK>/example example
```

Observed sanitized lines from `setup --check`:

```text
Specular 1.7.1
Tools: <PILOT_DATA>/runtime/<hash>
Runs: <PILOT_DATA>/runs
  CommunityModules-deps.jar: ready
  cfa: ready
  context_control: ready
  inv_checking_tool: ready
  spec_analyzer: ready
  tla2tools.jar: ready
  tlc_tools: ready
  trace_debugger: ready
No agent integrations recorded for this profile and project.
Codex can read bundled skills. Run 'specular setup' to configure agent integrations.
```

Dry-run summary: one target, `Max parallel: 1`, agent `codex`, phases printed as `[DRY RUN]`, `Pipeline completed in 0m 0s`, exit 0. `HOME`, `CODEX_HOME` and `XDG_CONFIG_HOME` had no files before or after the checks, dry run and offline plugin generation.

### Skills / MCP manifest check (offline only)

Running the pinned `setup_codex_plugin.py --no-install` with a disposable plugin root exited 0 and produced:

- marketplace plus plugin manifests;
- skills: `bug-classification`, `bug-confirmation`, `byom`, `code_analysis`, `harness-generation`, `incremental-modeling`, `spec_generation`, `specular-lite`, `tla-checking-workflow`, `tla-trace-workflow`, `validation-workflow`, `writing-modeling-guidance`;
- MCP servers: `inv_checking_tool`, `spec_analyzer`, `tracedebugger` (paths resolve to the installed runtime tools).

This proves the manifest can be generated without touching a profile; it does **not** prove that Codex loads the plugin, skills or MCP servers.

### TLC isolation probe

With `TLC_STATE_DIR` and `TMPDIR` pointed at disposable local directories, the bundled `run_model_check.sh` admitted one worker at 512 MiB heap and 512 MiB off-heap, then TLC reported `2 states generated, 1 distinct states found` and exited 0. The resource ledger was created under the isolated `TMPDIR` (`specular-tlc-resources-<uid>/<digest>`). The runner creates its TLC state metadir under `${TLC_STATE_DIR:-${TMPDIR:-/tmp}}` and removes it on clean exit; Java's standard-module temp files still appeared under `/tmp` (small, cleaned). Set `JAVA_TOOL_OPTIONS=-Djava.io.tmpdir=<LOCAL_TMP>` for stricter isolation. TLC memory and worker limits are controlled by `--tlc-memory-limit` / `--tlc-worker-limit` (defaults: memory auto at 80% of available memory; worker limit report-only).

## Required human setup before any live run

1. Use a dedicated Linux account or disposable environment and a dedicated Codex configuration directory. Do not copy or reuse a shared agent profile or credentials.
2. Install an approved Codex CLI version in that account and complete its normal interactive login. Verify login without printing account data; record only success/failure.
3. Export the isolated variables shown above. Run `specular setup` against the disposable profile/project to configure the Codex plugin/skills/MCP integration as described by the pinned v1.7.1 adapter guide, or explicitly choose bundled-skills-only operation. If full integration is required, verify with Codex that the three MCP servers and skills are discoverable.
4. Recheck `specular setup --check` and run the dry run again after setup. Resolve any missing `codex`, MCP or authentication step before considering a live run.
5. Confirm provider account, model, approval threshold and cost cap with the owner. No paid analysis is authorized by this readiness work.
6. Use a workspace separate from all source worktrees, one non-sensitive local example/target at a time, and the disclosed guidance boundary for any calibration target. This host is below the upstream RAM/disk recommendation; for more than tiny controls, move to a larger Linux host rather than raising parallelism.

## Bounded single-target execution plan (not executed)

1. **Preflight:** verify isolated variables, login and `setup --check`; run the dry run under `timeout -k 10s 90s`; inspect `run.json`/`pipeline-summary.md` for one target, `Max parallel: 1`, expected phases, and no agent launch.
2. **Live run authorization:** obtain explicit owner approval for the provider/model/cost before running. Start with one target only, `--max-parallel=1`, `--tlc-worker-limit=1`, `--tlc-memory-limit=1G`, `--max-repair-rounds=1`, `--policy-retries=2`, `--transient-resumes=2`, and no review phase. `--max-turns` is accepted by the CLI but the pinned Codex adapter notes it is not currently supported by Codex, so do not rely on it as the runtime cap.
3. **Outer bound:** wrap the invocation in `timeout -k 15s 1800s` (adjust only with owner approval), capture stdout/stderr and start/end times outside source worktrees, and stop the process group on overrun or cost concern. Do not run Gradle or Solr tests inside an agent session.
4. **Review:** inspect phase artifacts, agent logs, run directory and TLC ledger/output; record whether the run was guided or blind and what fix/test material was excluded. Report gaps or errors without promoting results to defects.

## Rollback and cleanup

- Stop only pilot processes; verify no Specular/Codex/Java child remains.
- Delete the disposable `HOME`, `CODEX_HOME`, plugin output, workspace, `SPECULAR_RUN_DIR`, `TLC_STATE_DIR` and isolated `TMPDIR`. Never touch shared profiles or source worktrees.
- If a live login was used, sign out/revoke that dedicated session and remove its isolated configuration.
- The retained private install can be deleted when no longer needed (remove only its private installation directory and local data); no production Solr, upstream repository or shared infrastructure changes were made by this work.
- Calibration state remains as published branches/gate records only; its gate worker owns any later test execution.
