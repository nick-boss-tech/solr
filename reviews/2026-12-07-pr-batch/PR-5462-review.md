# Solr PR 5462 review

**Not ready.** CI cannot compile the draft. Real mirrored creates can use a different key, and the executor can admit later work after a failure.

## Reviewed revision and public state

| Item | Snapshot |
| --- | --- |
| Date | December 7, 2026 (Eastern) |
| PR | [SOLR-18720: CrossDC consumer - apply batches of a collection in offset order](https://github.com/apache/solr/pull/5462) |
| State | OPEN, draft |
| Author | `sigram` |
| Target and base tip | `apache/solr:main` at `adaed2fe3cbb73e988c14b3f81da5f0b1cb7680c` |
| Merge base | `83c12a291439ba7edfabe45b51eed9099f96806a` |
| Reviewed head | `62d667f8fdb6623972ba6a3d04714330f5974956` |
| Tree | `288538441faf3d10871ae6d6ccff0170127bb467` |
| Scope | 6 files, 522 additions, 23 deletions |
| Discussion | 0 conversation comments, 0 reviews, 0 inline comments |
| Mergeability | MERGEABLE / UNSTABLE |
| Evidence | [Local snapshot](evidence/PR-5462/summary.txt), [coordination board](https://github.com/nick-boss-tech/solr/tree/44eb19a2302d16c3ea3d26edcf2de8add0abf58b) |

## Code and regression assessment

Key-preserving batch splits and a serial drain preserve order for successfully submitted updates on the same key. The invariant does not extend to creates keyed as null by the producer, or to work admitted after a failed drain retires its key. `FAILED_RESUBMIT` remains the separate known retry behavior described in the body and Jira.

## Architectural fit

A bounded keyed drain fits the single poll producer and preserves cross-collection concurrency. `PartitionManager` orders commits and checks futures at polling boundaries. It does not stop a later batch from executing during submission of the same polled records.

## Maintenance and reuse

The new test for flushing before `ADMIN` gives both synthetic records the same key and verifies `sendBatch` call order. A test with producer-derived keys and completion ordering would cover the create boundary. The current executor failure test also submits fresh work right after the final future fails, though the old drain can still own the queue at that point. Reuse the existing consumer and sink tests for those distinctions.

## Inline review findings

### [P1] Fix the Error Prone compile failure

Both CI jobs stop at this mixed `||` and `&&` condition. Error Prone’s `[OperatorPrecedence]` warning becomes an error under `-Werror`, so the consumer tests never run. Please group the entire update branch explicitly. [Diff line 436](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5462&path=solr%2Fcross-dc-manager%2Fsrc%2Fjava%2Forg%2Fapache%2Fsolr%2Fcrossdc%2Fmanager%2Fconsumer%2FKafkaCrossDcConsumer.java&line=436&side=right) [Supporting source 1](https://github.com/apache/solr/actions/runs/47869926382/job/146806335218)

### [P2] Keep a mirrored CREATE ahead of its updates

The real producer gets the key via `SolrRequest.getCollection()`, which reads `collection`. A mirrored Collections API `CREATE` names its target with `name`, so it can take the null-key lane or a different Kafka partition while updates use the collection key. An update can reach the target before the create finishes. The test supplies identical keys by hand. Could it use producer-derived keys and check application order, or could the documented guarantee be limited to keyed updates? [Diff line 599](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5462&path=solr%2Fcross-dc-manager%2Fsrc%2Fjava%2Forg%2Fapache%2Fsolr%2Fcrossdc%2Fmanager%2Fconsumer%2FKafkaCrossDcConsumer.java&line=599&side=right) [Supporting source 1](https://github.com/apache/solr/blob/62d667f8fdb6623972ba6a3d04714330f5974956/solr/modules/cross-dc/src/java/org/apache/solr/crossdc/common/KafkaMirroringSink.java#L89-L105) [Supporting source 2](https://github.com/apache/solr/blob/62d667f8fdb6623972ba6a3d04714330f5974956/solr/modules/cross-dc/src/java/org/apache/solr/crossdc/handler/MirroringCollectionsHandler.java#L111-L139)

### [P2] Block later batches after a fatal batch failure

An unchecked batch failure only poisons its current drain. Once that drain empties and removes the key, the poll thread can still be submitting later records from the same partition. One of them can start a fresh drain and mutate the target before `checkOffsetsAndUpdate()` observes the failed future. The offset stays uncommitted but the later mutation has already happened. Can the consumer keep that key failed until it stops or explicitly recovers? [Diff line 109](codex://review?pr=https%3A%2F%2Fgithub.com%2Fapache%2Fsolr%2Fpull%2F5462&path=solr%2Fcross-dc-manager%2Fsrc%2Fjava%2Forg%2Fapache%2Fsolr%2Fcrossdc%2Fmanager%2Fconsumer%2FKeyedSerialExecutor.java&line=109&side=right) [Supporting source 1](https://github.com/apache/solr/blob/62d667f8fdb6623972ba6a3d04714330f5974956/solr/cross-dc-manager/src/java/org/apache/solr/crossdc/manager/consumer/KafkaCrossDcConsumer.java#L521-L536)

## Verification evidence and CI

Both precommit and Ops Modules Tests stop during `:solr:cross-dc-manager:compileJava` with `[OperatorPrecedence]` at line 436 and `-Werror`. No Ops test results were uploaded. The PR reports an author-side module check and an integration test run. [Gradle Precommit](https://github.com/apache/solr/actions/runs/47869926075/job/146806333205), [Ops Modules Tests](https://github.com/apache/solr/actions/runs/47869926382/job/146806335218).

| Check | Observed result |
| --- | --- |
| [gradle check](https://github.com/apache/solr/actions/runs/47869926075/job/146806333205) | FAILURE |
| [Run Ops Modules Tests](https://github.com/apache/solr/actions/runs/47869926382/job/146806335218) | FAILURE |
| [Check changelog entry](https://github.com/apache/solr/actions/runs/47869926071/job/146806333295) | SUCCESS |

Additional workflow snapshot included [PR Triage (LLM)](https://github.com/apache/solr/actions/runs/47869926502) (startup_failure), [Pull Request Labeler](https://github.com/apache/solr/actions/runs/47869923543) (startup_failure).

The pinned diff passed the whitespace check. This was a Windows source review. No local build or test was run.

## Description assessment

Qualify the guide’s "always applied" assertion to the supported keyed update ordering and the known retry behavior. Jira already notes that collection admin requests often have no collection key. [SOLR-18720](https://issues.apache.org/jira/browse/SOLR-18720).

## Disposition

Not ready. Review recorded locally.
