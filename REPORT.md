# SolrJ closed-channel reproduction, Linux r1, 2026-12-17

Base 58394005b2cb, seed AC04756118EE9E42, JDK 21, Linux aarch64.

Controls: LBSolrClientRetryUnsentTest passed. Merged RecoveryAfterSoftCommitTest 10/10 passed.
Old test file restored from 60407276f0 on same product code: 1 failure in 10.
Failure: SolrServerException IOException talking to cut replica /update;
cause EofException Broken pipe, then Connection refused. Stack through
HttpJettySolrClient.request, LBSolrClient.doRequest, CloudSolrClient.sendRequest.

Classification: HttpJettySolrClient sets committed on Jetty onRequestCommit,
headers written to network. Writing to a pooled connection whose peer proxy
closed can commit headers locally, then fail body write with Broken pipe.
Committed therefore does not prove server receipt, but also cannot prove
non-receipt in general: headers may have reached a real server in other cases.
LB retry for non-idempotent updates requires ConnectException or
RequestNotSentException; Broken pipe after local commit is neither, so no
failover. Broadening retry by exception class alone is unsafe.

Multi-shard: directUpdate splits by route; sequential mode throws on first
shard failure after earlier shards applied; parallel collects exceptions after
all futures. Outer requestWithRetryOnStaleState can resend whole request on
stale-state/unsent conditions, so a completed shard can replay if outer retry
fires after partial direct-update success. Not runtime-probed here; code-read
finding, needs deterministic two-shard increment probe before any fix claim.

Recommendation: regression test at Jetty client level with a socket that
accepts then closes before reading, asserting classification; and a two-shard
direct-update increment probe asserting per-shard attempt counts. Fix sketch:
track body-write completion separately from header commit only if Jetty can
prove no bytes reached peer; otherwise keep no-retry and document.
