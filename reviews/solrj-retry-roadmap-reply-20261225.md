# SolrJ retry discussion

[Proposed follow-up to David Smiley](https://github.com/apache/solr/pull/5098#issuecomment-7776975230) · 25 December 2026 · Draft only

## Proposed top-level comment

```markdown
🤖 *AI text below*

@dsmiley, my change took the disconnected replica out of the client's choices after the proxy cut. I'd like to keep randomized coverage alongside [the dropped-connection test in PR 5543](https://github.com/apache/solr/pull/5543).

I mapped [22 related Jira issues](https://github.com/nick-boss-tech/solr/blob/e475183a76a1532f6bab18f724d468d7ec81f939/reviews/solrj-retry-and-reconnect-20261225.md), including past fixes. On the SolrJ side, I'm checking what actually gets sent and what can safely be retried. For writable index upgrades, the goal is to let operators check `UPGRADEINDEX` from another node after a lost reply without submitting it again.

In a separate experiment, shard A applied an increment and the test blocked the first send to shard B. Retrying the batch returned success but incremented A twice. Stopping left B untouched.

I think the SolrJ retry contract warrants a SIP. I'd start the discussion on `dev@solr.apache.org` with this case. Should SolrJ report partial failure or retry just B when it can prove that's safe?
```

## Scope and sources

- The [merged test change](https://github.com/apache/solr/pull/5098/files) removed a chance to hit this path. The [controlled Jetty reproducer](https://github.com/apache/solr/pull/5543) and [split-update experiment](https://github.com/nick-boss-tech/solr/blob/e20d55787b692956a29613e5bf7b44708d87ebb7/reviews/solrj-update-survey-20261222.md) exercise different failures. The counter results are from prior experiments, with an injected unsent attempt on B.
- The [two-track plan](https://github.com/nick-boss-tech/solr/blob/e20d55787b692956a29613e5bf7b44708d87ebb7/reviews/upgrade-solrj/README.md) keeps [the test comparisons](https://github.com/nick-boss-tech/solr/blob/e20d55787b692956a29613e5bf7b44708d87ebb7/reviews/upgrade-solrj/reference-checks.md) within the existing work. The [issue map](https://github.com/nick-boss-tech/solr/blob/e475183a76a1532f6bab18f724d468d7ec81f939/reviews/solrj-retry-and-reconnect-20261225.md) lists the 22 tickets behind the count.
- [David suggested a design discussion](https://github.com/apache/solr/pull/4714#pullrequestreview-4875014616). The SIP recommendation here is Nick's proposed position. The [hold on overlapping implementation](https://github.com/apache/solr/pull/4829#issuecomment-5920255594) still applies. This draft makes no request for a code review or a change to the merged PR.
