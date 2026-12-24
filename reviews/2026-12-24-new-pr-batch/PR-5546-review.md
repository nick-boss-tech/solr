# [PR 5546](https://github.com/apache/solr/pull/5546) · Current transaction-log size metric

**No actionable finding in the reviewed change.** The gauge exposes an existing synchronized current-log measurement rather than the retained-log total.

| Item | Snapshot |
| --- | --- |
| State | Open |
| Head | [`a2f655f2a4198a9fbe9fe1c1d0d0fdf87718fa49`](https://github.com/apache/solr/commit/a2f655f2a4198a9fbe9fe1c1d0d0fdf87718fa49) |
| GitHub base | `fde6afc9fcb0cc788d90491d6eed9bbbbe5c942e` |
| Merge base with inspected main | `9bc9b0b167a336a5090169ea623ef63502762c6c` |
| Inspected main | `99fcdf42444029d5bca2d9a32ce48baa2d1ef3c3` |

## Correctness, architecture and maintenance

The [new observable gauge](https://github.com/apache/solr/blob/a2f655f2a4198a9fbe9fe1c1d0d0fdf87718fa49/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L661-L667) calls the existing [current log accessor](https://github.com/apache/solr/blob/a2f655f2a4198a9fbe9fe1c1d0d0fdf87718fa49/solr/core/src/java/org/apache/solr/update/UpdateLog.java#L320-L325), which returns zero when no current log exists. It uses the existing per-core metrics context and TLOG attributes, with bytes units. This differs from `size_remaining`, which sums retained logs. The reference guide names the new metric and scope.

The [test](https://github.com/apache/solr/blob/a2f655f2a4198a9fbe9fe1c1d0d0fdf87718fa49/solr/core/src/test/org/apache/solr/update/UpdateLogTest.java#L244-L263) checks zero after commit, a positive and matching size after an add, and zero after the next commit. Its equality assertion addresses an [existing reviewer thread](https://github.com/apache/solr/pull/5546#discussion_r5006650179). It does not independently establish recovery or long-running TLOG replica behavior; the accessor is already used elsewhere and this patch does not change log lifecycle.

## Verification

The captured GitHub checks show nine passes, including core cloud and `gradle check`. The author reports a local manual check; I did not independently inspect that run. No Solr build, tests or formatting ran on Windows. No upstream review was submitted.
