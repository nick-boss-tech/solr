# Two drafts for Nick

25 December 2026 · [Paused handoff](README.md) · Unsent · No pending GitHub review

Use the first draft for test coverage and the second for the retry contract. These replace the combined [roadmap reply](../../solrj-retry-roadmap-reply-20261225.md) and refine the [earlier mail](../../solrj-update-discussion-draft-20261222.md). The [second pass](../../solrj-smiley-reply-second-pass-20261225.md) explains the split. No message promises work during the pause.

## Reply on the merged recovery test

**Destination.** One top-level reply on [PR 5098](https://github.com/apache/solr/pull/5098#issuecomment-7776975230). Use only the text in the block.

```markdown
🤖 *AI text below*

@dsmiley, I see what we lost here. After the proxy closes, my change sends the remaining adds only to the leader. That lets the test reach its recovery checks, but it takes away the chance of picking the disconnected replica.

[PR 5543](https://github.com/apache/solr/pull/5543) isolates one way the connection can drop. Its add case is still marked `@AwaitsFix`. I'd like to keep the randomized Cloud client path covered too, including a check of which writes reached the leader.

Would you prefer restoring that choice in `RecoveryAfterSoftCommitTest` itself or exercising it in a companion Cloud test so a failed add doesn't prevent the recovery assertions from running?
```

**Why this question.** The [merged diff](https://github.com/apache/solr/pull/5098/files) changes the post-cut client. [The later probe](https://github.com/apache/solr/pull/5098#issuecomment-7833242264) and [David's response](https://github.com/apache/solr/pull/5098#issuecomment-7843127261) already address a focused reproducer. [PR 5543's add assertion](https://github.com/apache/solr/blob/0128545ee4afaeb705e6a66e9d66e972c5a9f4ab/solr/solrj-jetty/src/test/org/apache/solr/client/solrj/jetty/LBJettySolrClientDroppedConnectionTest.java#L78-L125) exercises endpoint failover. It does not recreate a random Cloud client choosing a particular replica. Preserve that distinction.

**If a companion test is acceptable**, keep the recovery assertions intact and reuse the Cloud topology, warmed client and proxy cut with both leader and follower eligible. Record the random seed, actual target and leader effects on exceptions as well as successes. Pair it with a forced cut-follower control to prove reachability. Agree on the assertion for ambiguous outcomes first. A test that merely accepts every failure would miss the availability regression.

**If coverage belongs in the original test**, describe how to retain enough successful updates for the recovery phase and still fail visibly on a client regression. Do not catch and ignore the failed add or silently replay it. If the intended assertion remains disputed, bring the two cases and the evidence back for a choice.

## Developer list draft

**Destination.** dev@solr.apache.org. Use the subject below for a new thread only if no active discussion covers this decision. When replying to an existing thread, retain its subject and adapt the opening.

```text
Subject: [DISCUSS] What should SolrJ do after part of an update succeeds?

Hi all,

David suggested discussing retry safety here before changing the implementation. I'd like to start with a case where the client knows that one shard request was never sent.

Suppose a batch increments one counter on each of two shards. Both start at zero. A applies its increment. A test double prevents the first send to B and throws RequestNotSentException. B would accept a second attempt.

In earlier fork tests, retrying the whole batch returned success with A at 2 and B at 1. An experimental guard returned an error with A at 1 and B at 0. I haven't verified that comparison on current main. The injected failure is also different from a dropped connection where the client can't tell whether the write arrived.

Would you accept a partial failure here, or should SolrJ first try to finish B when it can prove B was untouched and can reconstruct the original operation? I'd particularly like examples where stopping would break recovery that applications rely on today.

My preference is to avoid repeating A and to tell the caller which outcomes are still unknown. Refreshing the route can help find B, but it can't tell us what happened to A.

I wrote up the experiment and its limits here.
https://github.com/nick-boss-tech/solr/blob/8fe7ff133f88c368efc110f7c8259efbb2d6f1f5/reviews/solrj-update-survey-20261222.md

The related request policy and transport discussions are in SOLR-18341 and SOLR-18402.
https://issues.apache.org/jira/browse/SOLR-18341
https://issues.apache.org/jira/browse/SOLR-18402

Thanks,
Nick

I used AI assistance for the investigation, tests and this draft.
```

## Before sending either draft

1. **Check for a newer answer.** Refresh the [PR 5098 conversation](https://github.com/apache/solr/pull/5098), the [focused PR](https://github.com/apache/solr/pull/5543), [David's design invitation](https://github.com/apache/solr/pull/4714#pullrequestreview-4875014616), [PR 4829](https://github.com/apache/solr/pull/4829) and linked Jira discussions. Search the [dev archive](https://lists.apache.org/list.html?dev@solr.apache.org) and [SIP index](https://cwiki.apache.org/confluence/spaces/SOLR/pages/135862979/Solr+Improvement+Proposals) for SolrJ, partial updates, retry policy, the two ticket IDs and any successor title. Cite an existing decision or join its thread. A search miss is inconclusive.
2. **Check the evidence.** Reconcile the [split controls](failure-investigation.md#partial-application-across-shards) and confirm the evidence link is readable. Replace the historic comparison only if there are matched current results. Keep the December Gradle up-to-date discussion, upgrade roadmap, issue totals and SIP speculation out of the PR reply. The invitation was to discuss design.
3. **Check intent and authorization.** Ask Nick to review the actual wording and proposed destination before publication. Skip a redundant reply. Sending one draft does not approve the other. After an authorized send, capture its permanent link and verify the rendered text.
4. **Record what changes.** A coverage preference goes to the test owner. A concrete availability counterexample goes to J3. Agreement on a narrow behavior can lead to an issue and test. A shared public default or new caller contract goes to the [SolrJ design brief](sip-solrj.md). Silence leaves the choice open.
