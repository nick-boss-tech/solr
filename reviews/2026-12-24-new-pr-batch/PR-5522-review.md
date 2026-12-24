# [PR 5522](https://github.com/apache/solr/pull/5522) · Embedded ZooKeeper port help

Merged. Head `626f2bed6f83d94f7f1350b2c0dea69da9e8a22d`; base and merge base `5ba0785b606f02e552604c069c76b8de327e175a`.

The functional edit changes the CLI help from `PORT+10000` to `PORT+1000`, matching the default in `SolrZkServer`; the regenerated help pages also remove blank lines. **No code defect found in the reviewed help change**, but I did not run the CLI or independently exercise both launch scripts. The bash CATS check passed; Windows CATS failed with 14 failures and 25 skips, including SSL startup cases. The failure's relationship to this documentation-only change was not established. Other captured core and precommit checks passed. No tests ran on Windows during this review and no upstream action was taken.
