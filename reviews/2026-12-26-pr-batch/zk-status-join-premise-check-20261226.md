# Review decision: ZooKeeper status and auxiliary join drafts

Reviewed 2026-12-26. Drafts only; no upstream review was staged or posted. This is a focused premise check of the two existing conditional comments, not a new full review of either pull request.

## ZooKeeper status — retain, but narrow the remedy

[PR 5560](https://github.com/apache/solr/pull/5560) remains open at head `d8f4c4318218516d622ff420f2ca758d0146ae83`, with merge base `004522363321349776d0082f0573027d718d536b`. The author is addressing a real reconnect failure: Curator's tracker can replace a working TLS connection string with advertised plaintext ports. [SOLR-18781](https://issues.apache.org/jira/browse/SOLR-18781) specifically describes separate plaintext and secure client ports and an advertised plaintext client port. The PR disables tracking for secure clients and explicitly acknowledges the loss of dynamic routing. Preserving the old tracker merely to keep monitoring working could retain the reconnect problem.

The matched R2 diagnostics used the same corrected test overlay and seed, an authenticated local TLS client and separate plaintext and secure loopback ports. The live PR head and base match the [head receipt](https://github.com/nick-boss-tech/solr/blob/e485c2bf799b49157d6be5defbacc3dbc8f76358/records/receipt/zk-dual-port-head-linux-r2-20261226-receipt.json) and [base receipt](https://github.com/nick-boss-tech/solr/blob/e485c2bf799b49157d6be5defbacc3dbc8f76358/records/receipt/zk-dual-port-base-linux-r2-20261226-receipt.json). The prior R1 pair was inconclusive because the original overlay did not compile; R2 adds only a warning suppression in the test and is a separate gate pair. All eight R2 commands exited zero; one method ran without skips on each revision. The [sanitized XML, observations, per-leg records and checksum manifest](https://github.com/nick-boss-tech/solr/tree/870edd18f6996e3166cf2016d80480015c89f9c1/evidence/dual-port-r2) were read back and their manifest checked.

On base, the cached config contained the plaintext port; its real four-letter monitor succeeded, and v1 and v2 handler results were `ok=true`, yellow because the configured TLS and advertised plaintext addresses differed. On head, the cache was empty, the raw status probe targeted the configured TLS port and both handlers returned `ok=false`, red, with an empty response. In both cases the independent TLS client could read `/` after the status calls. The source path explains the observation: disabling Curator's tracker makes `getCurrentConfig()` null; Solr converts that to an empty string, status falls back to `zkHost`, and its monitoring code uses a plain socket. The [documented status endpoint](https://github.com/apache/solr/blob/d8f4c4318218516d622ff420f2ca758d0146ae83/solr/solr-ref-guide/modules/configuration-guide/pages/implicit-requesthandlers.adoc#L243-L248) reports ensemble health and is consumed by the Admin UI, so a false red is a concrete operator-facing concern. The experiment invoked handlers directly with mocked container/controller lookups; it did not test HTTP, a browser, multiple peers or production incidence. Secure-only configurations and missing cache could already have this status limitation before the PR.

**Decision:** a focused inline comment is warranted; the mismatch occurs in the issue's motivating configuration and no duplicate inline thread was visible. The original draft's observation is supported. Narrow its remedy: requesting only an `unavailable` status assumes an API/UI contract that maintainers have not chosen, and it may hide an actual outage. Ask how to preserve meaningful status while retaining the reconnect fix; TLS-capable monitoring, a separate safe config read, or explicit unavailable reporting have different security, accuracy and compatibility costs. Do not suggest re-enabling tracking without addressing reconnects.

The separately forced reset left base without a fresh session/root read within 18 seconds and head with both. This is consistent with the PR's intended benefit in the controlled fixture, but is not a natural session-expiry test, a measured failure rate or proof of permanent failure.

Proposed inline comment on [SolrZkClient.java line 185](https://github.com/apache/solr/blob/d8f4c4318218516d622ff420f2ca758d0146ae83/solr/solrj-zookeeper/src/java/org/apache/solr/common/cloud/SolrZkClient.java#L185):

> 🤖 *AI text below*
>
> Could we preserve meaningful ZooKeeper status for separate plaintext and TLS ports while keeping this reconnect fix? In a local dual-port test, the base status handler used the advertised plaintext port and returned `ok=true` (with a mismatch warning). With tracking disabled, `getConfig()` was empty and the handler sent plaintext `ruok` to the configured TLS port; both v1 and v2 returned red and `ok=false` even though an independent TLS client could still read `/`.
>
> Could status probe over TLS, or otherwise distinguish an unavailable probe from an unhealthy server?

## Auxiliary join — retain as a test-fixture concern

[PR 5562](https://github.com/apache/solr/pull/5562) remains open at head `61b61cede24bcd9692d71a032554139d7f4ed375`. Its production fix aims to invalidate the bitset iterator's cached run after convergence. The new test uses randomized `newIndexWriterConfig` for both writers but selects only the first parent leaf and expects an initial run end of six. Lucene's helper can choose a document buffer between two and fifteen, and its randomized merge policy does not guarantee the flushed segments will be merged before the reader is opened. This is a plausible test fragility, not a demonstrated production-result defect.

The [diagnostic receipt](https://github.com/nick-boss-tech/solr/blob/7247013449c0/records/receipt/aux-join-segments-linux-r1-20261226-receipt.json) matches the assignment, claim, gate and head, with exits `[0, 0, 0, 1, 1, 0, 0]`. The unmodified method passed. A test-only copy with merges disabled produced parents `[3,3]`, children `[3]`, first end `1`; and parents `[6]`, children `[2,1]`, first end `4`. Each failed the expected-six assertion before `matches()`. The `[6]`/`[3]` control passed through exhaustion with run ends six and four. The [sanitized XML and checksum manifest](https://github.com/nick-boss-tech/solr/tree/870e35c7dcd270621614235f0e6e104605f4bebd/evidence/join-segment-observation-20261226) were verified. This controlled NoMergePolicy experiment is not a naturally failing seed or a frequency estimate. The original test passing once and current successful CI do not rule out randomized configurations.

**Decision:** a brief test-only inline comment is warranted; there is no existing substantive inline thread. The prior draft is supported but should identify the controlled copy and avoid implying the original test failed in the run. Setting both document buffers above the fixture sizes is a reasonable targeted fix, with an explicit leaf-count check if desired; maintainers may choose another deterministic setup.

Proposed inline comment on [TestAuxIndexJoin.java line 515](https://github.com/apache/solr/blob/61b61cede24bcd9692d71a032554139d7f4ed375/solr/core/src/test/org/apache/solr/search/join/auxindexjoin/TestAuxIndexJoin.java#L515):

> 🤖 *AI text below*
>
> Could we make both writer configurations produce one segment for this fixture, for example by setting `maxBufferedDocs` above the number of documents? `newIndexWriterConfig` can choose a small buffer, while the first `docIDRunEnd()` assertion assumes one segment on each side.
>
> In a test-only copy with merges disabled, splitting the parents 3 + 3 gave an initial end of `1`; splitting the children 2 + 1 gave `4`. Both failed the expected `6` before `matches()`. The single-segment control passed with ends `6` and `4`. The unmodified method passed in my run; I have not found a naturally failing seed.

## Scope and current discussion

At review time PR 5560 had one approval and no inline comments; PR 5562 had no human reviews or inline comments. The visible checks for PR 5562 succeeded; for PR 5560 only Sonar checks were returned by the check-runs endpoint. Refresh heads and discussions immediately before any later submission. These drafts require Nick's approval; no comment is staged or published.
