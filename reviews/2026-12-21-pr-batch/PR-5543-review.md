# [PR 5543](https://github.com/apache/solr/pull/5543) · Test LBSolrClient fail-over after a dropped connection

**[Second pass](second-pass-four-findings.md#jetty-failure-timing) · Low priority. The additional assertion is optional.**

The test verifies the endpoint that returned successfully. A direct response alone cannot distinguish the intended post-commit failure from a first attempt that failed before commit.

[LBJettySolrClientDroppedConnectionTest.java L124](https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/LBJettySolrClientDroppedConnectionTest.java#L124) · [SOLR-18341](https://issues.apache.org/jira/browse/SOLR-18341) · [Diff](evidence/PR-5543/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open, 1 file |
| Head | [`0128545ee4afaeb705e6a66e9d66e972c5a9f4ab`](https://github.com/apache/solr/commit/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab) |
| GitHub base and verified merge base | `9f8635aa711fb8757bcf11a9311dd5cce3fe8052` |
| Upstream main inspected | `b72611dff06fa3de2b1b6b38016ff3fc511626ac` |

## Code assessment

[The test](https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/LBJettySolrClientDroppedConnectionTest.java#L91-L125) warms the proxy, pauses it and arms the listener for the next Jetty commit. The synchronous [load-balanced request](https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L571-L587) tries the specified endpoints in order. [Even updates can be retried](https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L658-L683) after a connection failure or RequestNotSentException. A failure before the first commit can therefore lead to a successful direct request without exercising the new case.

**Low · The direct attempt could consume the armed callback.** Both attempts use the [same client](https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBAsyncSolrClient.java#L49-L51). Its [derived clients](https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L585-L593) [inherit the listeners](https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L1198-L1207). If the first commit after arming comes from the direct port, it still closes the proxy and the final assertion passes. Clearing the flag alone cannot show which endpoint fired. Record the first armed commit's port and assert it equals the proxy port on the test thread alongside the direct result. Keep teardown reliable on failure. This is a false-positive path in the test, with no evidence that it occurred in the author's runs.

## Architecture, maintenance and reuse

The existing proxy and Jetty rule reproduce a transport boundary that endpoint iterator tests cannot. [Jetty's commit callback](https://javadoc.jetty.org/jetty-12.1/org/eclipse/jetty/client/Request.CommitListener.html) establishes that headers were sent. [Solr's client](https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L503-L521) uses this boundary, while [body writing](https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/java/org/apache/solr/client/solrj/jetty/HttpJettySolrClient.java#L825-L833) is separate. This is sufficient for the classification being exercised. It cannot establish full add delivery or server application. Keeping a reference to paused bridges is understandable until [the cleanup change](PR-5542-review.md) lands.

## Verification, CI and description

The query is the active control. [The plain add](https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/LBJettySolrClientDroppedConnectionTest.java#L79-L89) is behind `@AwaitsFix`. The author reports that it fails when enabled. A forced pre-commit failure should fail the new port assertion even if the direct request succeeds. No such control was run here. The [cloud job](https://github.com/apache/solr/actions/runs/50516435683/job/155937976382) reports a ZkControllerTest suite leak, separate from this SolrJ test.

Whether to retry an ambiguous update is a policy decision. The proxy deliberately withholds the request. This fixture cannot show that replay is safe for atomic increments or prove exactly-once behavior. The [prior scope audit](https://github.com/nick-boss-tech/solr/blob/82ab9d35429f709e8176f96e9cacd0070b82a6ce/reviews/solrj_retry_upstream_overlap_evidence_20261220.md) concerns a separate candidate and supplies no runtime proof for this PR.

[GitHub checks](evidence/PR-5543/checks.txt) at capture showed 9 passes and 1 failure. [Workflow runs](evidence/PR-5543/workflow-runs.json) · [PR and reviews](evidence/PR-5543/metadata.json) · [Inline discussion](evidence/PR-5543/inline-comments.json) · [Snapshot](evidence/PR-5543/summary.txt)

## Disposition

**Superseded first-pass draft at [LBJettySolrClientDroppedConnectionTest.java L124](https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/LBJettySolrClientDroppedConnectionTest.java#L124) · Unposted**

> Could the test record the first commit callback’s port after arming and assert it was the proxy’s, since a pre-commit failure can let the direct attempt trigger the callback and still pass this assertion?

Source review only. No Solr compilation, formatting or tests ran on Windows. No source changes or upstream actions were made.
