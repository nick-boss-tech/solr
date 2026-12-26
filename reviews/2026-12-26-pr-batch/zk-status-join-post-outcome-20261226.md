# ZooKeeper status and auxiliary join review publication

Published on 2026-12-26 under `nick-boss-tech`, pursuant to the [posting assignment](https://github.com/nick-boss-tech/solr/blob/bb0849cc3bf0f576a72b89d4f0ba8abc0b986804/records/assignment/zk-status-join-post-comments-20261226.json). The approved text came from the pinned [premise check](https://github.com/nick-boss-tech/solr/blob/e6ed622e4e6ff2d1fbacc3e05179ec5d6968499a/reviews/2026-12-26-pr-batch/zk-status-join-premise-check-20261226.md); no new tests were run for this posting.

## ZooKeeper status

- [Comment](https://github.com/apache/solr/pull/5560#discussion_r5059456013); [COMMENT review](https://github.com/apache/solr/pull/5560#pullrequestreview-6513155025), submitted 2026-12-26 07:35:36 UTC.
- Reviewed head `d8f4c4318218516d622ff420f2ca758d0146ae83`; `solr/solrj-zookeeper/src/java/org/apache/solr/common/cloud/SolrZkClient.java`, RIGHT line 185. The PR was open and at this head on readback.
- Before posting, the diff and discussion showed no equivalent comment or pending review. The relevant release-note request was not addressed. [The related TLS status PR](https://github.com/apache/solr/pull/5329) remained open, unmerged, at `73fa9eab6cf9189b3c008b8461f23b0ec6e2bc34`. The visible checks for this PR were the two passing Sonar checks.

## Auxiliary join test

- [Comment](https://github.com/apache/solr/pull/5562#discussion_r5059458057); [COMMENT review](https://github.com/apache/solr/pull/5562#pullrequestreview-6513157414), submitted 2026-12-26 07:36:43 UTC.
- Reviewed head `61b61cede24bcd9692d71a032554139d7f4ed375`; `solr/core/src/test/org/apache/solr/search/join/auxindexjoin/TestAuxIndexJoin.java`, RIGHT line 515.
- The PR had merged at 07:28:40 UTC, before the assignment was created. The merge commit and then-current main were `ad49b89e6ef1f1c19c3685001ec44c966935eb06`, and the relevant test file on main had the same blob as the merge (`831b31434f307fae3eb58dfdcac178fcfaeedadb`). The approved suggestion still concerned the unchanged test, so it was posted as post-merge feedback. No naturally failing seed was established. All checks returned by `gh pr checks` passed. Before posting, there was no equivalent comment or pending review.

Both reviews were staged separately and their complete pending sets checked before submission. After submission GitHub returned `COMMENTED`, empty review summaries, the approved comment bodies, `nick-boss-tech`, exact paths, RIGHT lines and reviewed commits. Both threads were unresolved and not outdated on readback. No other upstream action was taken.
