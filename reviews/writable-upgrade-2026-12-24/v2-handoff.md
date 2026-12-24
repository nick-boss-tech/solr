# V2 collection upgrade candidate and Linux handoff

24 December 2026 · [Design](v2-command-contract.md) · [Source inventory](v2-source-index.md) · [Wish list](wishlist.md) · [Shell acceptance](shell-acceptance.md)

**Historical adapter handoff.** The following results belong to the original adapter. See the [integrated build](upgrade-rc3-20261224/README.md), [completed Cloud rehearsal](disposable-cloud-rehearsal-20261224.md) and [next steps](handoff-after-cloud-rehearsal.md) for the later candidate.

**Implemented. Synthetic Linux tests and packaging passed.** The [source commit](https://github.com/nick-boss-tech/solr/commit/bd6448d4e9cd52d768c05270db124ed8cc92e5af) on [nick-boss-tech/solr · writable-upgrade-v2-command](https://github.com/nick-boss-tech/solr/tree/writable-upgrade-v2-command) is `bd6448d4e9cd52d768c05270db124ed8cc92e5af`. It is based on the [installed baseline source](https://github.com/nick-boss-tech/solr/commit/035261ea7cfd76e863695aa5131bfe60d5eeba78) at `035261ea7cfd76e863695aa5131bfe60d5eeba78`. The existing [slim build and scripting evidence](../writable-upgrade-slim-shell-20261224.md) covers only that parent.

## What changed

- An [annotated collection endpoint](https://github.com/nick-boss-tech/solr/blob/bd6448d4e9cd52d768c05270db124ed8cc92e5af/solr/api/src/java/org/apache/solr/client/api/endpoint/UpgradeCollectionIndexApi.java) and [request model](https://github.com/nick-boss-tech/solr/blob/bd6448d4e9cd52d768c05270db124ed8cc92e5af/solr/api/src/java/org/apache/solr/client/api/model/UpgradeCollectionIndexRequestBody.java) expose `POST /api/collections/{collectionName}/upgrade-index`. Supply a new nonblank `async` ID. The optional positive `replicaConvergenceTimeoutSecs` defaults to 1800 per shard. It does not time-limit the whole job.
- The [handler](https://github.com/nick-boss-tech/solr/blob/bd6448d4e9cd52d768c05270db124ed8cc92e5af/solr/core/src/java/org/apache/solr/handler/admin/api/UpgradeCollectionIndex.java) checks collection edit permission, concrete collection and input before submitting to the existing coordinator. [Usage and recovery limits](https://github.com/nick-boss-tech/solr/blob/bd6448d4e9cd52d768c05270db124ed8cc92e5af/solr/solr-ref-guide/modules/configuration-guide/pages/coreadmin-api.adoc#L1002) show the generated client and non-destructive status read via `GET /api/cluster/commands/{requestId}`. Polling requires collection read permission.
- [Unit tests](https://github.com/nick-boss-tech/solr/blob/bd6448d4e9cd52d768c05270db124ed8cc92e5af/solr/core/src/test/org/apache/solr/handler/admin/api/UpgradeCollectionIndexTest.java), [permissions](https://github.com/nick-boss-tech/solr/blob/bd6448d4e9cd52d768c05270db124ed8cc92e5af/solr/core/src/test/org/apache/solr/security/JaxRsPredefinedPermissionTest.java) and [cloud traffic tests](https://github.com/nick-boss-tech/solr/blob/bd6448d4e9cd52d768c05270db124ed8cc92e5af/solr/core/src/test/org/apache/solr/handler/admin/UpgradeCoreIndexCloudTest.java) cover validation, duplicate rejection, read-only failure, terminal status and concurrent updates using simulated old segment metadata and two NRT replicas. The [Linux report](../writable-upgrade-v2-linux-gate-20261224.md) records the executed tests and their limits.
- No change to the coordinator, core buffer commands, update replication or production SolrJ retry policy. No new guarantee of durable acknowledgements. No independent client recovery, expiry, genuine old index or failover proof yet.

The source passed a local whitespace check and a standalone Java formatter check. Linux owns compilation, OpenAPI generation, tests, Spotless and packaging. A changed source head needs separate Linux proof.

## Linux work

**Later update.** [Private slim and scripting packaging](../writable-upgrade-v2-slim-shell-20261224.md) passed on the source above. The [receipt](https://github.com/nick-boss-tech/solr/blob/5f406c9ed682c013790e489e243e2220724e6a73/records/receipt/writable-upgrade-v2-slim-shell-r1-20261224-receipt.json) covers packaging. The [Linux test receipt](https://github.com/nick-boss-tech/solr/blob/d4cf15d4c305d78ef04ba673052340690181a629/records/receipt/writable-upgrade-v2-linux-r1-20261224-receipt.json) records a pass on that head. See the [coordinator roadmap](upgrade-coordinator-roadmap.md) for remaining work. The [offline rehearsal](workload-rehearsal.md) exercises a simulated endpoint. The original handoff snapshot follows.

Both round-one jobs use the source above. Each was **unclaimed** with no receipt at [board snapshot](https://github.com/nick-boss-tech/solr/tree/b0a8d95d545ab5560c91067cb8b70acb312511f7) `b0a8d95d545ab5560c91067cb8b70acb312511f7`. Check current status with `board.py show <job-id>`. The two gates can run independently. A binary stays private pending same-head proof.

### REST, OpenAPI and SolrJ

[Assignment](https://github.com/nick-boss-tech/solr/blob/b0a8d95d545ab5560c91067cb8b70acb312511f7/records/assignment/writable-upgrade-v2-linux-r1-20261224.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/b0a8d95d545ab5560c91067cb8b70acb312511f7/records/gate/writable-upgrade-v2-linux-r1-20261224.json) · [Live assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-v2-linux-r1-20261224.json)

- Job and gate ID `writable-upgrade-v2-linux-r1-20261224`
- Claim `records/claim/writable-upgrade-v2-linux-r1-20261224.json`
- Receipt `records/receipt/writable-upgrade-v2-linux-r1-20261224-receipt.json`

Use the clean JDK 21 Linux gate pool. Inspect the generated operation, run the targeted V2 traffic test and the combined control suites on distinct seeds, preserve fresh XML per leg and run the two Java formatting checks. A test skipped or absent from the evidence remains unproven.

### Slim distribution with scripting

[Assignment](https://github.com/nick-boss-tech/solr/blob/b0a8d95d545ab5560c91067cb8b70acb312511f7/records/assignment/writable-upgrade-v2-slim-shell-r1-20261224.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/b0a8d95d545ab5560c91067cb8b70acb312511f7/records/gate/writable-upgrade-v2-slim-shell-r1-20261224.json) · [Live assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-v2-slim-shell-r1-20261224.json)

- Job and gate ID `writable-upgrade-v2-slim-shell-r1-20261224`
- Claim `records/claim/writable-upgrade-v2-slim-shell-r1-20261224.json`
- Receipt `records/receipt/writable-upgrade-v2-slim-shell-r1-20261224-receipt.json`

Use an authorized Linux packaging worker with private retention. Check the Node dependency on libatomic and inspect the task graph before building. Verify classes inside jars, archive contents, client version, sizes, SHA-256 and private readback. Retain matching archives for the operator. Report any dependency or audit notices separately. No binary upload to the fork. No installation, launcher edit, restart or live traffic.

## Lost-reply follow-up

[Lost response and second-client recovery](https://github.com/nick-boss-tech/solr/blob/e0cd3c0ec86716cf8e95b3bd273a6b81fca69e2c/records/assignment/writable-upgrade-v2-reply-loss-dev-20261224.json) · `writable-upgrade-v2-reply-loss-dev-20261224` · claim `records/claim/writable-upgrade-v2-reply-loss-dev-20261224.json`. The [integrated Linux run](upgrade-rc3-20261224/README.md) exercised the repaired tests in both command modes, including a separate duplicate-submission control. Dispatch counts still rely on logs. Status deletion is a separate case from natural expiry. Keep the [private workload integration](https://github.com/nick-boss-tech/solr/blob/b0a8d95d545ab5560c91067cb8b70acb312511f7/records/assignment/writable-upgrade-workload-integration-20261224.json) and [stream controls](https://github.com/nick-boss-tech/solr/blob/b0a8d95d545ab5560c91067cb8b70acb312511f7/records/assignment/writable-upgrade-stream-controls-dev-20261224.json) independent.

Before a shell run, verify that the running build matches the tested commit, independently review launcher and logging permissions, use disposable TEST data with a verified recovery path, and follow the live operation's authorization and runbook. Record private evidence separately. See the [readiness report](../writable-upgrade-test-readiness-20261224.md) for the outstanding workload integration.
