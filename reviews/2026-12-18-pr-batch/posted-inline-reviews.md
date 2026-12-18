# Submitted inline reviews

Both reviews were submitted as Comment, after the requested second pass and explicit approval. GitHub's stored review and inline comment were read back separately.

- PR 5537, head 1447996f6b327f7ed3411d4580b56bd3a09cae8a. [Review](https://github.com/apache/solr/pull/5537#pullrequestreview-6419793364), [inline comment](https://github.com/apache/solr/pull/5537#discussion_r4984652369), solr/webapp/web/js/angular/controllers/schema.js line 306, right side. GitHub state COMMENTED. The comment asks about a metadata edit made in a second tab. The Solr Core search CI job failed. The source review does not establish that the failure relates to this comment.
- PR 5526, head 216069184e8c2b6a81d6d0c7d14f516f40575e1c. [Review](https://github.com/apache/solr/pull/5526#pullrequestreview-6419803262), [inline comment](https://github.com/apache/solr/pull/5526#discussion_r4984661124), solr/bin/solr line 563, right side. GitHub state COMMENTED. The comment asks whether a failed or stale dump can be distinguished. Windows CATS CI failed. The source review does not establish that the failure relates to this comment.

PR 5527 remains on hold until the exact-head [gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/review-ensemble-image-cache-linux-r1-20261218.json) produces a result and its evidence is assessed. The gate was unclaimed at the last check. Do not publish the earlier question without reconciling the result and current PR discussion.
