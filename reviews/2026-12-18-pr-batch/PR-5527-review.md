# [PR 5527](https://github.com/apache/solr/pull/5527) · Add a Docker test for SolrCloud on an external ZooKeeper ensemble

**Medium · Gradle can reuse a result for different Docker images**

The test reads `SOLR_ZK_IMAGE` at runtime and gets the Solr image ID from `doFirst`. Neither image selection is declared as a test input. After a passing run, changing only the ZooKeeper image can leave the test UP-TO-DATE and skip the new ensemble. A rebuilt Solr image with unchanged test inputs has the same risk. `dependsOn` schedules the build, while [Gradle checks task inputs before executing actions](https://docs.gradle.org/current/userguide/incremental_build.html).

[build.gradle, line 321](https://github.com/apache/solr/blob/b7ba6d0bc3d970b650f33471c357c424db32d4e4/solr/docker/build.gradle#L321) · [SOLR-18094](https://issues.apache.org/jira/browse/SOLR-18094) · [Captured diff](evidence/PR-5527/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open draft, 4 changed files |
| Head | `b7ba6d0bc3d970b650f33471c357c424db32d4e4` |
| Base reported by GitHub | `5ba0785b606f02e552604c069c76b8de327e175a` |
| Merge base | `5ba0785b606f02e552604c069c76b8de327e175a` |

## Architecture

The new task checks writes before and after loss of the leader with a surviving majority. The test is separate from the default suite. `tests.neverUpToDate` defaults to false and `gradle/testing/randomization.gradle` deliberately excludes a random seed from inputs. A forced rerun or a changed classpath can mask the issue.

## Maintenance and reuse

Register the image ID file on the shared task and the effective ZooKeeper image on the ensemble task, or always rerun this opt-in integration check. The rolling test already used a late image lookup. The new task extends that pattern to an additional image.

## Verification and description

The author reports both Docker tasks locally. Ordinary PR checks do not run them. Convergence timing, image overrides and the stopped-server status were not independently exercised. The discriminating check is a second invocation with only `SOLR_ZK_IMAGE` changed, confirming the test actually executes.

[GitHub checks](evidence/PR-5527/checks.txt) at capture showed 7 successful. [Snapshot](evidence/PR-5527/summary.txt) · [Conversation and reviews](evidence/PR-5527/metadata.json) · [Inline discussion](evidence/PR-5527/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.

## Suggested inline comment · Unposted

Could the test declare the built image ID file and `SOLR_ZK_IMAGE` as inputs, or always rerun, so changing just the image cannot leave the ensemble check `UP-TO-DATE`?
