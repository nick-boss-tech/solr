# Solr PR 5493 review

**No blocking code findings.** The patch fixes duplicate-key assertions in the update summary and gives delete-by-query its own logging limit. Upstream Gradle and core-test results are still outstanding.

## Reviewed revision and public state

| Item | Snapshot |
| --- | --- |
| PR | [SOLR-18744 update logging fix](https://github.com/apache/solr/pull/5493), Ivan Šarić |
| Review date | December 12, 2026 (Eastern) |
| Reviewed head | `2f82c664a84a21b9dfbdc3efb5c962d30bc9e037`, `SOLR-18744-log-update-repeated-keys` |
| GitHub base | `b0bfef80742599c60c92037535873ca545bfa8b3` on `apache/solr:main` |
| Merge base | `83cce6688542a23d2a29a2d5bce0e5208108df32` |
| Scope | 3 files, 96 additions, 3 deletions, 1 commit |
| State | Open, mergeable, GitHub reports `UNSTABLE`, no human or inline reviews |

## Code and design assessment

- **Correctness.** The old `SimpleOrderedMap.add()` assertion checks for duplicate keys when Java assertions and the unique-key option are enabled. The summary adds a fixed key on each delete-by-query, commit or optimize, rollback and merge command. `NamedList` permits those repeated entries in insertion order. The new counter is scoped to the request and advances only when a delete-by-query is appended. It leaves the separate add and delete-by-ID budgets and update delegation as before. [SOLR-18744](https://issues.apache.org/jira/browse/SOLR-18744), [Unique-key assertion](https://github.com/apache/solr/blob/2f82c664a84a21b9dfbdc3efb5c962d30bc9e037/solr/solrj/src/java/org/apache/solr/common/util/SimpleOrderedMap.java#L101-L117), [Update processor](https://github.com/apache/solr/blob/2f82c664a84a21b9dfbdc3efb5c962d30bc9e037/solr/core/src/java/org/apache/solr/update/processor/LogUpdateProcessorFactory.java#L98-L191).
- **Architectural fit.** The change is to the private command summary. `SimpleOrderedMap` inherits the same `NamedList.toString()` formatting, so repeated `key=value` entries stay in their original format. `PostLogsTool.parseUpdate()` classifies by marker presence and continues to recognize `deleteByQuery=`. Where the corrected limit causes more queries to be logged, the content can change by design. The patch leaves the CrossDC code that exposed the issue outside its scope. [NamedList formatter](https://github.com/apache/solr/blob/2f82c664a84a21b9dfbdc3efb5c962d30bc9e037/solr/solrj/src/java/org/apache/solr/common/util/NamedList.java#L301-L316), [PostLogsTool parser](https://github.com/apache/solr/blob/2f82c664a84a21b9dfbdc3efb5c962d30bc9e037/solr/core/src/java/org/apache/solr/cli/PostLogsTool.java#L439-L454).
- **Maintenance and reuse.** The focused tests use the existing `LogListener` and a request-local processor, with no core or CrossDC fixture needed. One case pins repeated command order and spelling in the emitted text. The second case proves that a commit does not consume a delete-by-query slot and that the third query is omitted with a limit of two. On the parent, the first case only discriminates when the unique-key assertion is enabled, while the counter test also discriminates with that setting off. The repeated merge and optimize keys share the same storage fix and have no direct assertion in this class. [Focused test class](https://github.com/apache/solr/blob/2f82c664a84a21b9dfbdc3efb5c962d30bc9e037/solr/core/src/test/org/apache/solr/update/processor/LogUpdateProcessorFactoryTest.java#L30-L82).

## Verification and description

The author reports a normal and nightly fail-before test, a successful check excluding tests, and 390 passing focused and neighboring tests. The archived GitHub Actions API snapshot shows Gradle Precommit, Solr Core Tests and changelog validation as `action_required`. Sonar checks passed, and the labeler and LLM-triage workflows reported startup failures. The board had no matching assignment or exact-head receipt. No builds or tests were run for this review. [PR test description](https://github.com/apache/solr/pull/5493), [Gradle Precommit](https://github.com/apache/solr/actions/runs/48987003991), [Solr Core Tests](https://github.com/apache/solr/actions/runs/48987004045), [Captured workflow runs](evidence/PR-5493/workflow-runs.json).

The description and changelog explain the change. The log line retains its format, and the separate quota can cause it to contain additional delete-by-query entries in mixed requests.

## Disposition

The source review found no change to request. The reviewed head still needs upstream build and test results. No upstream comment was submitted.
