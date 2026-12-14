# PR 5500 review

[Upstream PR](https://github.com/apache/solr/pull/5500)

Reviewed head: `10193954ce6e6d6a0f05934a86cca4c3caa266e6`

Base at capture: `f199ff122ffc85ea292bd3a334036e25cb7828fa`

State: OPEN; draft: False

## Disposition

P2: Windows command-file assignments do not quote paths containing cmd metacharacters.

## Correctness, architecture, maintenance and reuse

[RunExampleTool.java:1025-1028](https://github.com/apache/solr/blob/10193954ce6e6d6a0f05934a86cca4c3caa266e6/solr/core/src/java/org/apache/solr/cli/RunExampleTool.java#L1025-L1028) emits `set NAME=value` for Windows. The generated include contains `SOLR_PID_DIR`, `SOLR_OPTS`, and TLS store paths derived from the absolute example home, including the explicitly supported `--solr-home`; solr.cmd CALLs that file. A valid home under `C:\Team & Data\...` makes cmd treat `&` as a command separator, truncating the assignment and attempting a second command. This can prevent secure-example startup and can interpret part of the path as a command. Use cmd-safe assignments and account for cmd expansion rules. This is source reasoning, not a reproduced execution. The generator originates in the stacked prerequisite PR 5495, but this PR makes the Windows route available. Its documented fork CATS run used the nightly test, whereas regular CI skips it; that run was not independently inspected.

## Verification and limits

Captured CI includes successful CATS bash and cmd.exe, Gradle check, and other suites. A Windows run using metacharacters in the installation or home path is not recorded.

This is a source review, not proof of runtime behavior. No tests, compilation or formatting were run on Windows. Security and design aspects beyond the specific observations above have not been exhaustively assessed. The evidence snapshot includes the PR body, diff, discussion, CI, and metadata. No upstream action was taken.

## Captured state

```text
PR #5500: SOLR-18754: Run the secure example on Windows
State: OPEN (draft: False)
Author: epugh
Captured at: 2026-12-14T18:36:57.1502939Z
Base: main at f199ff122ffc85ea292bd3a334036e25cb7828fa
Head: secure-example-windows at 10193954ce6e6d6a0f05934a86cca4c3caa266e6
PR updated at: 12/13/2026 22:48:40
Files: 42, additions 536, deletions 234, commits 4
Mergeable: UNKNOWN / UNKNOWN
Maintainer edits allowed: True
Conversation comments: 1; reviews: 0; inline comments: 0
Coordination ref: coordination-v3
Checks:
  - Run Admin UI browser tests: SUCCESS
  - Build and test Docker image (full): SUCCESS
  - Run Extraction Module Tests: SUCCESS
  - gradle check: SUCCESS
  - Run Misc Tests: SUCCESS
  - Run Ops Modules Tests: SUCCESS
  - Run Search Modules Tests: SUCCESS
  - CATS (bash): SUCCESS
  - Run Solr Core Tests (cloud): SUCCESS
  - Run SolrJ Tests: SUCCESS
  - Check changelog entry: SUCCESS
  - Build and test Docker image (slim): SUCCESS
  - CATS (cmd.exe): SUCCESS
  - Run Solr Core Tests (search): SUCCESS
  - Run Solr Core Tests (handler): SUCCESS
  - Run Solr Core Tests (other): SUCCESS
  - SonarCloud: SUCCESS
  - SonarCloud Code Analysis: SUCCESS
Body: 2489 raw characters, 2315 visible (link URLs not counted)
Fork receipt: skipped: no ticket (pass -Ticket)
Diff size: 81895 characters
```
