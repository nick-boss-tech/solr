# Contributor review comment audit

December 11, 2026. Four findings still apply and two were fixed. The browser was signed out. No GitHub reviews or inline comments were posted during this pass. Recheck each PR head and discussion before posting. No local builds or tests ran.

## Ready for a comment-only review

### PR 5481

Reviewed head `b9d87f15b81ea881e2436d2e3f1ba10cd270d819`. At this head the source applies the native query, while the target receives the matched root unique key as a delete-by-ID. The source update handler honors the opt-out. The target uses _root_ when constructing the delete term. Public Gradle precommit and Ops Modules tests passed. The opt-out behavior was traced in source. [Reviewed line](https://github.com/apache/solr/blob/b9d87f15b81ea881e2436d2e3f1ba10cd270d819/solr/modules/cross-dc/src/java/org/apache/solr/crossdc/update/processor/MirroringUpdateProcessor.java#L450)

🤖 *AI text below* 🤖

A delete-by-query that matches a root document with `withDescendants=false` leaves its children in place on the source. The mirrored delete-by-ID uses the root ID, so it deletes the whole block at the target. The target can lose children that the source kept. Could expansion preserve that option, or skip expansion for that query?

### PR 5484

Reviewed head `b4bdfbdea227d83eaffbf1e99a2eecad5fd87f5c`. The server reads live nodes from ZooKeeper before resolving the requested name in CLUSTERSTATUS. For an alias key the client has no physical collection entry, and alias resolution only runs after the lookup returns null. The browser review can cite this as source inspection. The public Gradle, core and SolrJ checks passed. [Reviewed line](https://github.com/apache/solr/blob/b4bdfbdea227d83eaffbf1e99a2eecad5fd87f5c/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L1155)

🤖 *AI text below* 🤖

With the HTTP provider, `resolveAliases` calls `getDocCollection` on the alias name before looking in the alias cache. During a ZooKeeper outage, `CLUSTERSTATUS` fails and this branch rethrows because the alias has no collection cache entry of its own. That leaves queries through a cached alias failing even when its target collection is cached. Could we check the cached alias mapping when the collection lookup fails?

### PR 5480

Reviewed head `8612774f9f3e10a682cdeacef772b97ae52125ed`. The first and second model steps fetch PR data independently. The automatic path skips a PR when its bot comment marker already exists. Python workflow tests and Gradle precommit passed, and Sonar reported failures. No end-to-end workflow run was observed for this interleaving. [Reviewed line](https://github.com/apache/solr/blob/8612774f9f3e10a682cdeacef772b97ae52125ed/.github/workflows/pr-merge-ready.yml#L129)

🤖 *AI text below* 🤖

The merge-message step and this step fetch PR data separately. If the author pushes while the first model call is running, the comment can pair a merge message for the old commit with readiness judgements for the new one. Once that comment exists, future approval-triggered runs skip it. Could both steps use a single PR revision and check that it is still current before posting?

### PR 5467

Reviewed head `ed768d504ae56b249ff48f494b6a976abe1fb41a`. The exact-head Gradle precommit log names :solr:core:spotlessJavaCheck and shows the formatter deleting the whitespace-only line above this method. The separate search job failed in TestTaskManagement. [Reviewed line](https://github.com/apache/solr/blob/ed768d504ae56b249ff48f494b6a976abe1fb41a/solr/core/src/java/org/apache/solr/api/ContainerPluginsRegistry.java#L264)

🤖 *AI text below* 🤖

The [precommit job](https://github.com/apache/solr/actions/runs/48029108424/job/147443793739) fails in `:solr:core:spotlessJavaCheck` on the whitespace-only line just above this method. Could you remove that line to clear the formatting failure?

## Fixed before posting

- PR 5483 at `c9ac32f6efa98e01a6859901695b8d249ac3872d` skips preprocessing an empty result page and adds `testEmptyIndex`. The author documented the fix on the PR. [Author thread](https://github.com/apache/solr/pull/5483#discussion_r4883855208)
- PR 5469 at `614c9d77de4fef80658fba1e033f652fe7362ad1` forwards one quoted `--solr-home` argument on Windows and adds CATS coverage. Windows CATS remained red at this head. The source-level quoting premise is fixed. [Maintainer update](https://github.com/apache/solr/pull/5469#issuecomment-7624602968)
