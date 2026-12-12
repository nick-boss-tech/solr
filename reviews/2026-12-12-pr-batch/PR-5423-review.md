# Review: PR 5423 graceful shutdown default

Reviewed 2026-12-12. **Finding: the documented request-drain duration is not wired to `SOLR_STOP_WAIT`.** A separate Windows stop test also failed in CI and needs diagnosis. [PR](https://github.com/apache/solr/pull/5423) is open at head `783dd84778749935629dcf5f1e694f42f4b89c06`; base `5bd0b98c4a8884aa9da5b7f181fbb7d073eb56f8`; merge base `d20e786554e7acb19f0b0d2467d634cd9c3402ec`.

## Request-drain timeout differs from the documented stop wait

The new [reference-guide entry](https://github.com/apache/solr/blob/783dd84778749935629dcf5f1e694f42f4b89c06/solr/solr-ref-guide/modules/configuration-guide/pages/solr-properties.adoc) and changelog say Jetty allows in-flight requests to finish up to `SOLR_STOP_WAIT`. The enabled [graceful module](https://github.com/apache/solr/blob/783dd84778749935629dcf5f1e694f42f4b89c06/solr/server/etc/jetty-graceful.xml#L8-L14), however, sets the server's `stopTimeout` from `jetty.server.stopTimeout` with a default of **5,000 ms**. The reviewed tree has no other reference setting that Jetty property. The shell's [stop logic](https://github.com/apache/solr/blob/783dd84778749935629dcf5f1e694f42f4b89c06/solr/bin/solr#L534-L565) uses `SOLR_STOP_WAIT` for how long the external stop command waits for the process, default 180 seconds; it does not pass that value to the running server's graceful timeout.

Solr uses Jetty 12.1.14 at this head. Its [Server.doStop](https://github.com/jetty/jetty.project/blob/jetty-12.1.14/jetty-core/jetty-server/src/main/java/org/eclipse/jetty/server/Server.java) waits for graceful shutdown using the server stop timeout and then stops connectors. Thus, with default settings, a request still running after roughly five seconds is not assured the documented 180-second drain just because the stop script continues to wait. This is a source trace, not an executed long-request reproduction.

Decide whether the intended contract is a drain budget tied to `SOLR_STOP_WAIT` or an independently configurable Jetty timeout. Wire and test the intended relationship, or correct the docs and changelog to distinguish the values. Account for direct process signals, both launchers, units and explicitly set Jetty properties. The broader choice to enable graceful shutdown by default and its timing tradeoffs are already discussed in the PR and issue.

## Windows CI

The [cmd.exe CATS job](https://github.com/apache/solr/actions/runs/46926935954/job/143624268625) failed `StartSolrTest.stopCommandForSinglePort`: after stopping one node, asserting that the other remained started exited 1. The log reports 141 tests, one failure and 23 skips. Because this is a Windows stop scenario in the changed area, its relationship to the patch is unresolved and should be compared at base and head, rather than presumed flaky. Bash CATS, Gradle check, Docker jobs and changelog validation reported success.

No tests, compilation or formatting were run for this review. The author's manual and beasting results were not independently inspected. No upstream comment or approval was posted.
