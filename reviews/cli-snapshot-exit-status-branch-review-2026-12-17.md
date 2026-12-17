# Snapshot CLI exit-status branch review

Reviewed 2026-12-17. Source: `nick-boss-tech/solr:cli-exit-status-audit`, head `12cbf087dd8007ed384c3a017fafc54f060a473e`; base `58394005b2cb595be3d4df1e22855ba4ccf7d476`.

## Verdict

No blocking defect found by static review. The branch is suitable for the existing exact-head Linux gate, subject to its full results and human review. No tests, compilation or formatting were run on this Windows host.

## Premise and control flow

The base catches exceptions from snapshot create, list and describe, prints to the tool output, and returns normally. `ToolBase` consequently reports success. The changed methods wrap the failure with its operation-specific message and original cause; both picocli `call()` and Commons CLI `runTool()` catch that exception, print it to stderr, and return 1. The shell wrappers forward the Java process status for these commands. Normal success still follows the existing path. This is a deliberate observable change to status and error stream, useful for automation but potentially visible to scripts that depended on the old success status or stdout error text. Whether any external scripts depend on either behavior is unknown.

Create and list APIs reject an unknown collection through `AdminAPIBase.resolveCollectionName`. The test cases exercise that request failure using both parser implementations and the packaged CLI; existing lifecycle tests cover ordinary success. CATS merges stderr into command output by default. The test group checks the first failure before later checks, so the gate's fail-before leg proves only the first encountered create case, as its requirements acknowledge. The positive run is needed for all three.

## Scope and limitations

- `snapshot describe` still returns success without output when the collection exists but the requested snapshot is absent: the list request succeeds and no exception is thrown. This predates the patch and is a separate behavior decision, not evidence that the changed failure path is wrong.
- The core test asserts status but does not inspect its cause. The CATS test additionally expects each operation-specific message. No test has executed yet, so their ability to reach the intended server paths remains to be established by the gate.
- The CATS tests run the legacy snapshot spellings under both parsers; the core picocli test exercises the grouped spellings. The Linux gate does not establish Windows shell behavior.
- The export and package concerns in the implementation report are outside this small patch and need their own investigation.

The gate was already posted before this review. At review time it had an assignment and gate record but no claim or receipt. See `coordination-v3` job `cli-snapshot-exit-status-linux-r1-20261217`; refresh live state before execution. No upstream PR or comment is authorized by this review.
