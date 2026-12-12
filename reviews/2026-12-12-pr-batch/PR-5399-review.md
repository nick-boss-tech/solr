# Review: PR 5399 Windows example environment

Reviewed 2026-12-12. **The existing mixed-case environment finding remains applicable at the reviewed head.** [PR](https://github.com/apache/solr/pull/5399) is open, head `2d1bdac8ea4aaf25b4e91a3b9919245d185b205b`; base and merge base `91ef2d0d501519b3480664b671c99d0deabc4bd5`.

## Existing finding

Windows environment variable names are case-insensitive, but [RunExampleTool's classification](https://github.com/apache/solr/blob/2d1bdac8ea4aaf25b4e91a3b9919245d185b205b/solr/core/src/java/org/apache/solr/cli/RunExampleTool.java) uses case-sensitive `startsWith`. For example, a saved `CALLER_solr_opts` does not match `CALLER_SOLR_`, and the filtering path drops it. A mixed-case `solr_opts` can also bypass the `SOLR_` exclusion. This undercuts the stated goal of retaining the caller's Windows settings in that configuration. The [existing inline review](https://github.com/apache/solr/pull/5399#discussion_r4719606115) already explains this and asks for case-insensitive classification; do not duplicate it. No live Windows reproduction was performed in this review.

## Other assessment

The code snapshots the caller's variables before the batch file changes its own Solr state and reconstructs a child environment, an appropriate way to avoid forwarding launcher-only working values. It also quotes the JVM option value on Windows. The existing cross-platform example test checks two nodes and a simple property; it does not exercise mixed-case names or all quoting cases. The PR already identifies forwarding `--solr-home` on Windows as out of scope. No additional actionable finding is established from this pass.

## Verification and limits

At capture the cmd.exe and Bash CATS jobs, Gradle check and Docker jobs reported success. The [cloud core job](https://github.com/apache/solr/actions/runs/46001108961/job/140512816656) failed: its log names `TestConfigSetsAPI.testList` (604 tests, one failed, 94 skipped). That job ran on Ubuntu; the failure's cause and relationship to the PR were not established here. The author's Windows VM fail-before/pass-after claim was not independently inspected. This review ran no tests, compilation or formatting. No upstream comment or approval was posted.
