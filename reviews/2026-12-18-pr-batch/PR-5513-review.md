# [PR 5513](https://github.com/apache/solr/pull/5513) · [WIP] SOLR-17665: Bound shared executor work per request

**Coverage gap already acknowledged**

The new probe can pass even if the cap is removed. It checks executor identity at rewrite and equal match counts. The benchmark counts completed work across the pool. Neither measures simultaneous submissions for one command. The author already calls this out. A controlled test could hold one delegated task, submit another from the same command and observe it running inline while a separate command can still delegate.

[SolrIndexSearcher.java, line 195](https://github.com/apache/solr/blob/60b392604da6339d9557e38813d5a99846e5312e/solr/core/src/java/org/apache/solr/search/SolrIndexSearcher.java#L195) · [SOLR-17665](https://issues.apache.org/jira/browse/SOLR-17665) · [Captured diff](evidence/PR-5513/diff.patch)

## Reviewed revision

| Item | Snapshot |
| --- | --- |
| State | Open draft, 8 changed files |
| Head | `60b392604da6339d9557e38813d5a99846e5312e` |
| Base reported by GitHub | `6ed5127fea4e89e26bfe9739c031607fe0587379` |
| Merge base | `9ba1a7d42e4b3dfa225f9db3e7b57418cb33335e` |

## Architecture

`search(QueryCommand)` scopes the counter and restores the previous context in `finally`. Workers propagate it and release the slot. With multithreading off the task executor runs inline. The budget is per command. A fresh nested command installs its own context, so this does not establish a single budget across all work from an HTTP request.

## Maintenance and reuse

The wrapper preserves the shared pool and reuses the existing multithreaded search tests. The dedicated benchmark adds vectors, controlled segments and query variants to the smaller search configuration. Its result digest and iteration counts are useful for comparison, with no concurrency guarantee.

## Verification and description

The stated goal is plausible for competing queries. Throughput, fairness, nested work and the cap itself remain unverified. Upstream edits in the same files concern parameter construction and match-all queries.

[GitHub checks](evidence/PR-5513/checks.txt) at capture showed 10 successful. [Snapshot](evidence/PR-5513/summary.txt) · [Conversation and reviews](evidence/PR-5513/metadata.json) · [Inline discussion](evidence/PR-5513/inline-comments.json)

This is a source review. No compilation, tests or formatting ran on Windows. No source edits or upstream actions were made.
