# Election and sync PR draft

Status: **Draft for Nick's review. Linux verification is pending for this head.** No human review or understanding of all changes has been confirmed. Do not open a public PR until Nick authorizes it.

Base: `apache/solr:main` at `4f775f0ac2328aa4d102bb2377ec2ba697acf573`

Head: `nick-boss-tech/solr:solr-16398-core-election-sync-prep` at `09ebcdd0764c195608fad56097beb2415592069a`

Title: `SOLR-16398: Migrate core sync and leader election v2 APIs to JAX-RS`

---

🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

Draft: Human review and understanding of all changes are not yet confirmed. Linux verification is pending for this head.

https://issues.apache.org/jira/browse/SOLR-16398

## What happens today

**Core sync and election rejoin use command-style v2 requests.**

Clients send `request-sync-shard` to `POST /api/cores/{coreName}` and `rejoin-leader-election` to `POST /api/node`. Both pass through the v1 core-admin handler. They have no JAX-RS routes or generated SolrJ request classes. See the [sync](https://github.com/apache/solr/blob/4f775f0ac2328aa4d102bb2377ec2ba697acf573/solr/core/src/java/org/apache/solr/handler/admin/api/RequestSyncShardAPI.java) and [rejoin](https://github.com/apache/solr/blob/4f775f0ac2328aa4d102bb2377ec2ba697acf573/solr/core/src/java/org/apache/solr/handler/admin/api/RejoinLeaderElectionAPI.java) handlers at the base commit.

## What this change does

**The operations have JAX-RS routes and generated clients.**

- `POST /api/cores/{coreName}/request-sync-shard` takes an optional `async` query parameter.
- `POST /api/node/rejoin-leader-election` takes `collection`, `coreNodeName`, and `core` in a JSON body. It also accepts `rejoinAtHead` and `async` in that body.

The v1 actions remain available. The new v2 routes reject standalone mode and invalid targets before queueing work. Rejoin also checks the target identity and leader eligibility. The old command-style v2 routes are removed. The [v2 guide](https://github.com/nick-boss-tech/solr/blob/09ebcdd0764c195608fad56097beb2415592069a/solr/solr-ref-guide/modules/configuration-guide/pages/v2-api.adoc) names the replacement routes.

## Proof

**Linux verification is pending for this head.**

<details>
<summary>Verification for 09ebcdd0764c195608fad56097beb2415592069a</summary>

The [r9 gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/solr-16398-core-election-sync-linux-r9-20261223.json) is pending. It covers generated clients, route removal, v1 behavior, permissions, buffer regression, formatting and module checks. No fail-before run has been recorded.

The prior [r8 receipt](https://github.com/nick-boss-tech/solr/blob/f3529dc05c732cacf21bfab89eff8fdb3571cd20/records/receipt/solr-16398-core-election-sync-linux-r8-20261223-receipt.json) applies to the earlier head `89bee815a03804c51f4b363df4d3be3d20e01553`, which still retained the old commands. It cannot prove this removal. It recorded 67 election/sync tests with one nightly skip and 14 buffer tests with no skips.

</details>

## A choice to check

**The old v2 commands are removed rather than retained as aliases.**

Keeping them would protect existing direct callers, but it would leave two v2 interfaces with different validation and async behavior. The v2 API is experimental, and the merged [buffer migration](https://github.com/apache/solr/pull/5498) removed its old command routes. The in-tree sync and rebalance callers use v1 actions, which remain available. External use of the old v2 forms is unknown.

If known clients need a transition, retaining the old routes for a defined period would avoid breaking them. Otherwise, removing them completes the migration and avoids maintaining both paths. Is removal the right choice for these two APIs?

## Limits

**The current head still needs Linux proof and human review.**

The two-replica sync test starts with replicas in sync. It does not establish repair of a divergent replica. This change does not migrate overseer election commands. It does not establish whether external clients use the removed v2 forms.

Changelog: [SOLR-16398-election-core.yml](https://github.com/nick-boss-tech/solr/blob/09ebcdd0764c195608fad56097beb2415592069a/changelog/unreleased/SOLR-16398-election-core.yml)

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.
      (Not yet? Open the PR as a draft, and check this when you mark it ready.)

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
