# [PR 5562](https://github.com/apache/solr/pull/5562) · Auxiliary join convergence

**Needs work on the test.** The production change resets Lucene's cached run at the right point. The regression test can fail before it exercises the reset.

| Reviewed revision | Value |
| --- | --- |
| Head · mkhludnev | [61b61cede24bcd9692d71a032554139d7f4ed375](https://github.com/apache/solr/commit/61b61cede24bcd9692d71a032554139d7f4ed375) |
| main at capture | `004522363321349776d0082f0573027d718d536b` |
| Merge base | `9f8635aa711fb8757bcf11a9311dd5cce3fe8052` |
| Scope | [Both changed files](evidence/PR-5562/diff.patch). No intervening changes to either path or the Lucene version. |
| Discussion | [SOLR-18307](https://issues.apache.org/jira/browse/SOLR-18307) covers the original join. The PR had only automated comments, no reviews or inline threads at capture. |

## Medium · The test assumes one segment on each side

[Both writers](https://github.com/apache/solr/blob/61b61cede24bcd9692d71a032554139d7f4ed375/solr/core/src/test/org/apache/solr/search/join/auxindexjoin/TestAuxIndexJoin.java#L511-L525) use `newIndexWriterConfig`. Even with a plain `IndexWriter`, [Lucene 10.6.1 can set maxBufferedDocs as low as two](https://github.com/apache/lucene/blob/releases/lucene/10.6.1/lucene/test-framework/src/java/org/apache/lucene/tests/util/LuceneTestCase.java#L1012-L1022). A [flush by document count](https://github.com/apache/lucene/blob/releases/lucene/10.6.1/lucene/core/src/java/org/apache/lucene/index/FlushByRamOrCountsPolicy.java#L32-L42) can therefore split either tiny index. Opening a reader does not guarantee these segments merge. For example, [a randomized log merge policy](https://github.com/apache/lucene/blob/releases/lucene/10.6.1/lucene/test-framework/src/java/org/apache/lucene/tests/util/LuceneTestCase.java#L1099-L1110) can require [ten segments](https://github.com/apache/lucene/blob/releases/lucene/10.6.1/lucene/core/src/java/org/apache/lucene/index/LogMergePolicy.java#L602-L608) before merging.

- With six parents flushed in groups of three and no merge, [the scorer uses only leaf zero](https://github.com/apache/solr/blob/61b61cede24bcd9692d71a032554139d7f4ed375/solr/core/src/test/org/apache/solr/search/join/auxindexjoin/TestAuxIndexJoin.java#L534-L544). Its bitset is bounded by [that leaf's maxDoc](https://github.com/apache/solr/blob/61b61cede24bcd9692d71a032554139d7f4ed375/solr/core/src/java/org/apache/solr/search/join/auxindexjoin/JoinIndexScorerSupplier.java#L701-L705). A run ending at six is impossible.
- Even with one parent leaf, flushing the three children after two splits the references into `{0,3}` and `{5}`. The range union is then `[0,4)` plus `[5,6)`, so the initial run ends at four. This also fails at line 544 before convergence.

Set `.setMaxBufferedDocs(10)` on **both** configurations for this fixture, or otherwise ensure one leaf on each side before opening the readers. Preserve the run assertions. A check of both leaf counts would make future setup failures easier to diagnose. These are supported configurations inferred from source. I did not reproduce a failing seed.

## Correctness

The [parser](https://github.com/apache/solr/blob/61b61cede24bcd9692d71a032554139d7f4ed375/solr/core/src/java/org/apache/solr/search/join/AuxIndexJoinQParserPlugin.java#L436-L452) leads through the [per-leaf weight](https://github.com/apache/solr/blob/61b61cede24bcd9692d71a032554139d7f4ed375/solr/core/src/java/org/apache/solr/search/join/auxindexjoin/JoinIndexWeight.java#L93-L118) to [the scorer supplier](https://github.com/apache/solr/blob/61b61cede24bcd9692d71a032554139d7f4ed375/solr/core/src/java/org/apache/solr/search/join/auxindexjoin/JoinIndexScorerSupplier.java#L1115-L1133). A finite lead cost selects lazy confirmation. The unfiltered `Long.MAX_VALUE` path drains eagerly and is unchanged.

With both indexes in one segment, the initial approximation spans all six parents. Confirming document 0 leaves work pending. Document 1 misses and drains the last cell, leaving `{0,3,5}`. [Both branches in convergence](https://github.com/apache/solr/blob/61b61cede24bcd9692d71a032554139d7f4ed375/solr/core/src/java/org/apache/solr/search/join/auxindexjoin/JoinIndexScorerSupplier.java#L268-L292) can change the bitset while the cursor is still on the rejected document. [Lucene's iterator](https://github.com/apache/lucene/blob/releases/lucene/10.6.1/lucene/core/src/java/org/apache/lucene/util/BitSetIterator.java#L81-L119) finds the next set bit correctly, but the old cached exclusive end of six can survive at document 3. Setting the same doc ID clears the cached bounds, so the recomputed end is four. The [second run assertion](https://github.com/apache/solr/blob/61b61cede24bcd9692d71a032554139d7f4ed375/solr/core/src/test/org/apache/solr/search/join/auxindexjoin/TestAuxIndexJoin.java#L543-L553) distinguishes these cases.

The iterator contract is a sufficient reason for the fix. A wrong end on the approximation alone does not establish a wrong Solr hit. For example, [dense conjunction scoring](https://github.com/apache/lucene/blob/releases/lucene/10.6.1/lucene/core/src/java/org/apache/lucene/search/DenseConjunctionBulkScorer.java#L47-L53) consults the [two-phase iterator's conservative run boundary](https://github.com/apache/lucene/blob/releases/lucene/10.6.1/lucene/core/src/java/org/apache/lucene/search/TwoPhaseIterator.java#L119-L132) when present. I found no demonstrated incorrect result count or measured speed change.

## Architectural fit, maintenance and reuse

The private typed reference points to the very iterator given to Lucene. Resetting it after either mutation leaves ordinary confirmations and eager scoring alone. The new test reuses the existing manager and document builders. The [randomized parent and child helper](https://github.com/apache/solr/blob/61b61cede24bcd9692d71a032554139d7f4ed375/solr/core/src/test/org/apache/solr/search/join/auxindexjoin/TestAuxIndexJoin.java#L140-L165) deliberately creates separate segments, so a small dedicated fixture is justified here. It needs the explicit writer settings above.

## Verification and description

All [nine visible checks](evidence/PR-5562/checks.txt) passed, including [core search](https://github.com/apache/solr/actions/runs/51752576037/job/159988654265). A passing run is compatible with both indexes staying in one segment. For runtime confirmation, compare the same single-segment test on the two production revisions and check for failure specifically at the second run-end assertion on base. The [body](evidence/PR-5562/body.txt) has a placeholder Jira link. The title identifies the actual issue. Source and CI review only. No local builds, tests or formatting, no live cluster access, no source patch and no upstream post.
