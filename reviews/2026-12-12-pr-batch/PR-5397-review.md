# Review: PR 5397 Windows auth exit status

Reviewed 2026-12-12. **No actionable defect found for the stated nonzero-on-failure contract.** [PR](https://github.com/apache/solr/pull/5397) is open, not draft, head `9710317791d87f097c0d9c47a837051c7bf784f7`; base and merge base `91ef2d0d501519b3480664b671c99d0deabc4bd5`.

## Correctness and fit

The Windows auth dispatch invokes Java and formerly fell through to `:done`, which unconditionally exits zero. [The change](https://github.com/apache/solr/blob/9710317791d87f097c0d9c47a837051c7bf784f7/solr/bin/solr.cmd) tests `errorlevel 1` immediately after the invocation and exits 1; the success path still reaches `:done`. This matches the existing generic Windows command dispatch and prevents positive failure statuses from being reported as success. It normalizes positive Java failure codes to 1, rather than preserving the exact numeric exit value; the changelog promises nonzero on failure, not exact numeric parity. I found no documented dependency on a more specific auth exit code.

The change enables two existing cross-platform [CATS auth tests](https://github.com/apache/solr/blob/9710317791d87f097c0d9c47a837051c7bf784f7/solr/packaging/src/test/org/apache/solr/shell/AuthTest.java) for invalid Boolean values. Their `runFail` calls check failure and the diagnostic, and the same class has successful auth lifecycle coverage. This reuses existing infrastructure rather than adding a fixture. The cases cover argument validation, not every possible auth failure. An existing reviewer approved the PR; that does not substitute for this source review.

## Verification and limits

CI at capture lists CATS on cmd.exe and bash, Gradle check and the Docker jobs as successful. The author reports matched fail-before/pass-after on Windows ARM64; I did not inspect raw logs or independently run those tests. No tests, compilation or formatting were run for this review. No upstream comment or approval was posted.
