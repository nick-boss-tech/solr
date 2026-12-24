🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

Human review and understanding of all changes are not yet confirmed.

https://issues.apache.org/jira/browse/SOLR-18745

## What happens today

**MultiAuth authorization requires at least two schemes.** A cluster that uses only Basic auth cannot move its legacy `security.json` to a single-scheme MultiAuth configuration.

## What this change does

**New clusters use MultiAuth when all live nodes advertise support.** `bin/solr auth enable` writes one `basic` scheme with `formatVersion: 2` on those clusters. Otherwise it writes legacy Basic.

After the rolling upgrade, `bin/solr auth migrate --confirm-upgraded --zk-host <HOST>` checks live-node support and replica placement. ZooKeeper rechecks the sampled node registrations and security file revision before writing `formatVersion: 2`.

Before restarting older nodes, pause security edits and run `bin/solr auth rollback --zk-host <HOST>` with the upgraded CLI. Rollback preserves changes to passwords, roles, and permissions made after migration. Legacy Basic commands still work. For the [resource-oriented v2 Users and Roles APIs](https://github.com/nick-boss-tech/solr/blob/b61215f89c9181711c06d1b5786d246e771d3224/solr/solr-ref-guide/modules/deployment-guide/pages/authentication-and-authorization-plugins.adoc#L149-L155), add `?scheme=basic` after migration and omit it after rollback. Retry edits that return HTTP 409 during conversion. [CLI implementation](https://github.com/nick-boss-tech/solr/blob/b61215f89c9181711c06d1b5786d246e771d3224/solr/core/src/java/org/apache/solr/cli/AuthTool.java)

## Proof

**The revised Docker test has yet to run at [b61215f89c9](https://github.com/nick-boss-tech/solr/commit/b61215f89c9181711c06d1b5786d246e771d3224).** Linux checks are in progress. The [test](https://github.com/nick-boss-tech/solr/blob/b61215f89c9181711c06d1b5786d246e771d3224/solr/docker/src/test/org/apache/solr/docker/RollingUpgradeTest.java#L328-L390) checks document access on an upgraded node after rollback. On the old node it checks password rotation, role removal and a new permission that denies `LIST` to a reader who can still get `CLUSTERSTATUS`.

[Eric's December 23 Docker run](https://github.com/apache/solr/pull/5487#issuecomment-8008105873) at `c6857fe3099` used `solr:10-slim` and 11.0.0-SNAPSHOT with seed `382B89F0A91579E8`. The unsecured test passed. The secured test verified both stored formats, then hit HTTP 400 when node 4 forwarded a query to an upgraded node. The revised test no longer sends that query through the old node. The cause of the 400 remains open.

<details>
<summary>Earlier Linux verification at 4c402a8ed83793e5678a22edd499c07112737319, December 11</summary>

Seed `DEC102026`. These results predate the December 23 changes.

- `AuthToolTest` 9/9.
- `AuthToolPicocliTest` 9/9.
- `SecurityConfHandlerTest` 3/3.
- `MultiAuthPluginTest` 7/7.
- `BasicAuthStandaloneTest` 2/2.

`testMultiAuthWithSinglePlugin` failed with the base authorization guard restored because the configuration had only one scheme. It passed with the guard changed. Tidy and the root check with tests and the guide site tasks excluded also passed. The secured and unsecured Docker methods did not run. [Linux receipt](https://github.com/nick-boss-tech/solr/blob/e0a4499bf1ff7ec0ebe8c77367fa8648c90f6ecb/records/receipt/multiauth-rollback-policy-docker-linux-gate-r7-20261211-receipt.json)

</details>

## A choice to check

**Keep conversion as an explicit step after the rolling upgrade?** Automatic conversion saves a step. I recommend keeping the explicit command so operators can first prevent older binaries from rejoining. [Upgrade discussion](https://github.com/apache/solr/pull/5487#issuecomment-7624819842)

## Limits

**Cutover requires stable membership and replica placement.** Deployment controls must keep older binaries out after migration. With `blockUnknown=false`, an unsupported authorization scheme now gets HTTP 401 under MultiAuth. The local policy checks cannot establish whether queries through a replica-free older node succeed.

Changelog [SOLR-18745-multiauth-single-scheme.yml](https://github.com/nick-boss-tech/solr/blob/b61215f89c9181711c06d1b5786d246e771d3224/changelog/unreleased/SOLR-18745-multiauth-single-scheme.yml)

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
