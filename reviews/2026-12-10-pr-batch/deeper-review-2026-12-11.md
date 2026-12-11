# Follow-up reviews for December 11, 2026

Both PRs were open and unchanged at the final GitHub refresh. This was a static review of the exact heads below. CI results are from GitHub. I ran no builds or tests. The three inline comment drafts are held for Nick’s review.

## PR 5480 · Pre-merge pass

Head `8612774f9f3e10a682cdeacef772b97ae52125ed`. The pass focused on the approval trigger, assembly of the two model outputs, and comment publication. The Python and Gradle checks passed. SonarCloud failed, and the approval job was skipped. The PR reports no end-to-end approval-to-comment run. The separate issue about mixing revisions already has a thread. [PR](https://github.com/apache/solr/pull/5480) · [Checks](https://github.com/apache/solr/pull/5480/checks) · [Existing revision thread](https://github.com/apache/solr/pull/5480#discussion_r4890168236)

### P2 · Partial output suppresses later automatic retries

Each model command can fail without failing its step. The compose step accepts either output, and the publishing step adds the standard marker even when the merge-message step did not produce one. The automatic path treats any bot comment with that marker as complete. A transient failure in one model step can therefore leave a permanently partial automatic result. A manual dispatch can still update it. This failure is independent of any change to the PR head. For verification, let either output be missing in turn, then confirm a later qualifying approval can fill the missing section in the existing comment. [Compose](https://github.com/apache/solr/blob/8612774f9f3e10a682cdeacef772b97ae52125ed/.github/workflows/pr-merge-ready.yml#L123-L159) · [Marker insertion](https://github.com/apache/solr/blob/8612774f9f3e10a682cdeacef772b97ae52125ed/.github/workflows/pr-merge-ready.yml#L175-L188) · [Automatic skip](https://github.com/apache/solr/blob/8612774f9f3e10a682cdeacef772b97ae52125ed/.github/workflows/pr-merge-ready.yml#L80-L82)

**Draft inline comment** · `.github/workflows/pr-merge-ready.yml:155`

> 🤖 *AI text below* 🤖
>
> If the merge-message step fails but readiness succeeds, this still posts a comment with the marker that makes later approval-triggered runs skip it. A transient failure can leave the merge message missing until someone runs the workflow by hand. Could the skip logic require both sections so the next approval can fill in a partial result?

## PR 5481 · CrossDC delete-by-query deep review

Head `b9d87f15b81ea881e2436d2e3f1ba10cd270d819`. The Ops Modules and Gradle checks passed. I traced shard selection, the realtime snapshot, the native delete, ID extraction, Kafka submission, and replay. The existing thread covers `withDescendants=false`. [PR](https://github.com/apache/solr/pull/5481) · [Ops Modules checks](https://github.com/apache/solr/actions/runs/48633318267/job/149462808545) · [Existing descendants thread](https://github.com/apache/solr/pull/5481#discussion_r4890154768)

### P1 · A failed send leaves later pages outside the dead-letter queue

The source now applies the full shard delete before expansion submits the first page. Consider three pages from that shard: page one is enqueued, page two throws, and iteration stops. The Kafka handler can attempt a dead-letter write for page two when configured. There is no request for page three, so it never reaches either queue. Retrying the original query cannot reconstruct IDs already removed from the source. The old path deleted and submitted one page at a time, so later pages on that path were still available after a synchronous failure. The guide acknowledges that clients cannot retry the new path and the new failure test injects a failure on the first page. Neither provides a recovery path for all unsent pages. The asynchronous Kafka callback logs a terminal send failure without passing it back to the update request, so a complete recovery design also needs to cover late delivery failures. [Delete and page loop](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/modules/cross-dc/src/java/org/apache/solr/crossdc/update/processor/MirroringUpdateProcessor.java#L346-L354) · [Page submission](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/modules/cross-dc/src/java/org/apache/solr/crossdc/update/processor/MirroringUpdateProcessor.java#L425-L459) · [Dead-letter handling](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/modules/cross-dc/src/java/org/apache/solr/crossdc/update/processor/KafkaRequestMirroringHandler.java#L53-L65) · [Kafka callback](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/modules/cross-dc/src/java/org/apache/solr/crossdc/common/KafkaMirroringSink.java#L100-L111) · [Prior path](https://github.com/apache/solr/blob/430afbfc3754a7e8507c9b923dda6239183a0e00/solr/modules/cross-dc/src/java/org/apache/solr/crossdc/update/processor/MirroringUpdateProcessor.java#L314-L343) · [Failure test](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/modules/cross-dc/src/test/org/apache/solr/crossdc/update/processor/MirroringDbqExpansionCloudTest.java#L177-L189)

Verification case: process at least three one-ID pages on one source shard, fail the second submission once, recover delivery, and compare source and target IDs after the retry or recovery path.

**Draft inline comment** · `MirroringUpdateProcessor.java:426`

> 🤖 *AI text below* 🤖
>
> If sending page two throws, the source has already deleted every match on this shard. The dead-letter queue can receive page two, but page three and later never reach the handler. Retrying the query cannot recover those IDs from the source. Could the unsent IDs be made recoverable before applying the source delete?

### P2 · An unreadable unique key is detected after the delete

Solr accepts an indexed `uniqueKey` without stored fields or doc values. `solrDoc` retrieves stored fields and doc values, so the key lookup returns null for such a field. Expansion calls the native delete before reading those keys. The request fails after modifying the source and before emitting the corresponding mirrored deletes, even when Kafka is healthy. The old expansion read each page’s IDs before deleting that page. Verification case: use an indexed string key with `stored=false` and `docValues=false`, then assert that a matching delete either fails before changing the source or preserves parity. [Call order](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/modules/cross-dc/src/java/org/apache/solr/crossdc/update/processor/MirroringUpdateProcessor.java#L346-L354) · [Key lookup](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/modules/cross-dc/src/java/org/apache/solr/crossdc/update/processor/MirroringUpdateProcessor.java#L409-L424) · [Schema validation](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/core/src/java/org/apache/solr/schema/IndexSchema.java#L614-L626) · [Field retrieval](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/core/src/java/org/apache/solr/search/SolrDocumentFetcher.java#L332-L342)

**Draft inline comment** · `MirroringUpdateProcessor.java:418`

> 🤖 *AI text below* 🤖
>
> Solr allows an indexed unique key with neither stored fields nor doc values. For that schema, this lookup returns null after the source delete has already run. The request fails and the target keeps the documents even when Kafka is healthy. Could expansion check that it can read the IDs before deleting on the source?

### Ordering and replay scope

The real-Kafka tests cover the same-document ordering within two-shard update requests, including a commit in the request. The guide already describes the gap between snapshot and local delete under concurrent requests, and the ordering limits across leader changes and for unexpanded deletes. The replay path keeps the source command’s version filter when collecting snapshot matches. The emitted deletes use target-side versions, so that filter does not establish cross-cluster ordering after a leader change. I left those documented limits out of the drafts. [Kafka integration tests](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/cross-dc-manager/src/test/org/apache/solr/crossdc/manager/SolrAndKafkaIntegrationTest.java#L461-L485) · [Guide limitations](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/solr-ref-guide/modules/deployment-guide/pages/cross-dc-replication.adoc#L222-L239) · [Replay version filter](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/modules/cross-dc/src/java/org/apache/solr/crossdc/update/processor/MirroringUpdateProcessor.java#L382-L402)
