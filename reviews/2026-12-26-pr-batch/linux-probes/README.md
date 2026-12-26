# Linux review probes · 26 December 2026

For the tested inputs, steps and observed results, see [ZooKeeper status with separate ports](dual-port-status.md) and [join test segment layouts](join-layout.md). The first ZooKeeper probe failed to compile. Both successful runs used the corrected R2 file, installed as `DualPortStatusProbeTest.java`. The source revisions stayed the same.

| Review | Gate | Fork ref | Exact source |
| --- | --- | --- | --- |
| [5560](../PR-5560-review.md) | [base R2](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/zk-dual-port-base-linux-r2-20261226.json) | `observe-zk-dual-port-base-r1` | `004522363321349776d0082f0573027d718d536b` |
| [5560](../PR-5560-review.md) | [head R2](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/zk-dual-port-head-linux-r2-20261226.json) | `observe-zk-dual-port-head-r1` | `d8f4c4318218516d622ff420f2ca758d0146ae83` |
| [5562](../PR-5562-review.md) | [segments](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/aux-join-segments-linux-r1-20261226.json) | `observe-aux-join-segments-r1` | `61b61cede24bcd9692d71a032554139d7f4ed375` |

## ZooKeeper status

[DualPortStatusProbeTest](DualPortStatusProbeTest-r2.java) starts a single voting peer in distributed mode on loopback. Its server list advertises the plain port, while the two clients use the separate TLS port. The [fixture script](fixture.sh) creates a short-lived private identity under the test working directory. Include neither the directory nor key material in evidence. Clean it after the test, including on failure.

The plain control must return a healthy leader over the real four-letter commands. An independent TLS client reads the root and checks the advertised configuration. The test constructs the real SolrZkClient and calls both ZooKeeper status handlers. Mockito supplies only the CoreContainer and ZkController lookups. The v2 override records the selected address and delegates to the real socket code. The experiment covers the handlers and transport, leaving HTTP, the UI, a multi-member failover and production incidence unmeasured.

Compare the cache, provider, probe destinations, per-host result and overall status before forcing a new Curator handle. The base may already warn about differing port lists. A working base probe and a failed secure-port probe on the head, while the independent TLS control succeeds, support the monitoring concern. An uncached base, broken control or missing output is inconclusive. An I/O exception is a distinct outcome from a returned red status. The final reset checks whether the new handle can read the root within the observation period. It simulates reopening a connection and does not establish what happens on every session expiry.

## Join test layout

[The patch](join-layout.patch) adds three diagnostics to TestAuxIndexJoin while preserving the original method and production sources. Both writers use NoMergePolicy so flush boundaries survive a reader refresh. Compare the observed leaf sizes, first run end, failing assertion and, where reached, the refined run end.

| Method | Parents | Children | Prediction |
| --- | --- | --- | --- |
| testProbeParentSplit | 3 + 3 | 3 | Leaf zero contains only parent 0 among the matches. Initial end 1 fails the expectation of 6. |
| testProbeChildSplit | 6 | 2 + 1 | Child ranges cover 0 through 3 and 5. Initial end 4 fails the expectation of 6. |
| testProbeSingleSegment | 6 | 3 | Initial end 6, refined end 4 and all remaining assertions pass. |

The two negative cases test sensitivity to legal layouts. They do not estimate randomized failure frequency or demonstrate incorrect search results. Run each filter separately and archive the fresh XML and output before the next command. A failing Gradle exit without the intended assertion and layout is insufficient.
