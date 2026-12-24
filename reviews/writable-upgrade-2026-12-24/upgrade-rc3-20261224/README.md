# Integrated writable upgrade candidate

[Source commit](https://github.com/nick-boss-tech/solr/commit/3ba93ef8d8700945b28ce0ac49e2ff53ec394cc7) · [Commands, timestamps and checksums](checksums.json) · [Previous root-check failure](../upgrade-rc2-20261224/README.md)

Direct isolated Linux run with Java 21.0.13, one test JVM, at most two Gradle workers and a warm dependency cache. The positive and negative checkouts were separate. No installed cluster or production data was involved. This records development evidence, not an upstream compatibility commitment.

## What the tests actually exercised

| Run | Result |
| --- | --- |
| DEC24031 with Overseer | 5 passed including the opt-in Solr 9 fixture. Logs showed OverseerCollectionMessageHandler. |
| DEC24031 with distributed command execution | 4 passed. Logs showed DistributedCollectionConfigSetCommandRunner. |
| DEC24032 | 47 passed. Five shard-plan checks, 21 Cloud upgrade tests, ten action tests, four cluster command tests, three collection API tests and four permission tests. |
| DEC24041 | Three overlap tests passed. Only the intentionally paused case placed a whole acknowledged write inside an open rewrite batch. |
| Formatting and root validation | Core Java formatting, tidy with a clean tree, and root check excluding tests passed. |
| Injected duplicate | The mutation requires HTTP 400 on the extra submission. The one focused test failed as intended at UpgradeReplyProbe.assertTraffic, expecting one POST and seeing two. The original checkout remained clean. |

The 59 positive executions include repeated methods. None was skipped. The duplicate is a separate negative control. The test counts requests routed through its probe and checks logs for dispatch. It does not count literal executor starts or establish safe replay.

### Real standalone conversion

The [Solr 9 fixture](https://github.com/nick-boss-tech/solr/tree/ef1921419f8a3e2d48e7b5e4e61e3156599ba513/dev-tools/real-upgrade) verified the release archive SHA-512, indexed three documents in two commits, deleted one and stopped. The consumer verified the copied input. Two live 9.12.3 segments with one deletion survived load. The rewrite produced one new 10.6.1 segment with two live documents. The test checked original ID removal, content, deleted ID absence and a second call returning NO_UPGRADE_NEEDED. This is distinct from testing the collection command and concurrent writes.

### Overlap limit

The unpaused simulated-eligibility run measured a 3,835,481 ns batch and a write interval of 2,277,338 through 11,374,458 ns from batch start. Its verdict was NOT_PROVEN. No throughput, recovery, or general coordination guarantee follows from this test.

## Package

The slim distribution was built with the UI from source and reference guide disabled in the packaging graph. The separate root check ran its normal verification tasks. The distribution omitted optional modules and examples. The scripting module was assembled and archived separately from the same revision. Both core and scripting manifests matched the full revision. Client version reported 10.2.0. The V2 resource, request model, generated client and shard plan were present. npm reported five high and one low advisory. Runtime exposure has not been assessed.

| Artifact | Bytes | SHA-256 |
| --- | ---: | --- |
| Experimental slim snapshot | 87,156,593 | `d9cba2567c713ee4077f9d1eba85d9f2c54da021cd5e5f8c3ad6b809b1b396d1` |
| Scripting archive | 33,099 | `7b35d29419dc7b2e61463e46df4b0b11412ccf608bc53caed73bf9db31ee5bf0` |
| Scripting JAR | 34,018 | `37a04ca6378d0e707610fc2b019dc729f13991c7bd95d0b3cf3f4ee9f47bc0c4` |

The retained archives passed checksum verification. Packaging took 188 seconds by wall clock and the initial archive check took three seconds. The accompanying JSON gives the separate test windows and log digests. Raw logs are private.
