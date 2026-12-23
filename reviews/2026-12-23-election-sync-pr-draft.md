# Election and sync PR draft

**For Nick’s review. No public PR has been opened.** Linux validation is pending. Update the verification block from the r10 receipt before submission. Keep the human-review box unchecked until a human confirms review and understanding.

Base: `apache/solr:main` at `4f775f0ac2328aa4d102bb2377ec2ba697acf573`

Head: `nick-boss-tech/solr:solr-16398-core-election-sync-prep` at [`3155fe08bf289619170297c3837e663ebd61304a`](https://github.com/nick-boss-tech/solr/commit/3155fe08bf289619170297c3837e663ebd61304a)

Title: `SOLR-16398: Migrate core sync and leader election v2 APIs to JAX-RS`

[r10 Linux assignment](https://github.com/nick-boss-tech/solr/blob/97d3cc61a8336da5ccf56d755062362f448bef34/records/assignment/solr-16398-core-election-sync-linux-r10-20261223.json) · [Commands and evidence requirements](https://github.com/nick-boss-tech/solr/blob/97d3cc61a8336da5ccf56d755062362f448bef34/records/gate/solr-16398-core-election-sync-linux-r10-20261223.json)

---

🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

**Draft.** Human review and understanding of all changes are still unconfirmed.

https://issues.apache.org/jira/browse/SOLR-16398

## Description

Clients send `request-sync-shard` to `POST /api/cores/{coreName}` and `rejoin-leader-election` to `POST /api/node`. These v2 commands call the v1 core-admin handler. Neither operation has its own JAX-RS endpoint or generated SolrJ request.

## Solution

- `POST /api/cores/{coreName}/request-sync-shard` takes no body. Pass an optional `async` ID in the query string.
- `POST /api/node/rejoin-leader-election` takes `collection`, `coreNodeName` and `core` directly in the JSON body. Optional fields are `rejoinAtHead` (default `false`) and `async`.

Send each request and poll its task on the SolrCloud node hosting the core. Both endpoints reject a missing core with 404 before queueing work. Sync rejects a core without an update log, including a PULL replica, with 400. Rejoin checks the collection, core node name and election eligibility.

The old v2 commands are removed. The v1 actions remain available. The [Solr 11 upgrade notes](https://github.com/nick-boss-tech/solr/blob/3155fe08bf289619170297c3837e663ebd61304a/solr/solr-ref-guide/modules/upgrade-notes/pages/major-changes-in-solr-11.adoc) show how to migrate direct callers.

## Tests

**Linux verification is pending.**

The sync tests withhold a document from the follower and check local reads before and after sync. Separate tests cover PULL rejection in both modes and check that the node has no task for the rejected async ID.

Rejoin tests check election entries and invalid targets. A separate test captures the controller parameters for `rejoinAtHead` set to true, false or left unset.

<details>
<summary>Verification status and earlier results</summary>

The [r10 plan](https://github.com/nick-boss-tech/solr/blob/97d3cc61a8336da5ccf56d755062362f448bef34/records/gate/solr-16398-core-election-sync-linux-r10-20261223.json) for `3155fe08bf289619170297c3837e663ebd61304a` includes a comparison with the previous sync validation, a worker with the sync call removed, focused tests, buffer regressions, uncached compilation with Error Prone and a root check with tests and reference-guide generation excluded. Results are pending.

On 23 December 2026, [r9](https://github.com/nick-boss-tech/solr/blob/826032f88ccf09904412c1479b8c19e7d1b1c47c/records/receipt/solr-16398-core-election-sync-linux-r9-20261223-receipt.json) tested **only** `09ebcdd0764c195608fad56097beb2415592069a`. The [archive](https://github.com/nick-boss-tech/solr/tree/049baf6c604bd149edc2293535d904b64fbc1507/solr-16398-core-election-sync-linux-r9-20261223) records 78 passes, one nightly rebalance skip and zero failures or errors. All ten new tests passed. The sync case started with matching replicas.

Tidy left the tree clean. With Error Prone enabled, core compiled while API compilation, OpenAPI generation and SolrJ compilation came from cache. The focused run rebuilt clients with Error Prone disabled. Error Prone excludes generated SolrJ sources. Core and API checks passed with tests excluded. The root check and guide build did not run.

</details>

## Choice

Keeping the old handlers would preserve legacy behavior, including success for a missing sync core. A temporary adapter could retain the syntax while applying the new checks.

Collection sync and leader rebalance use v1. Given the experimental [v2 contract](https://github.com/nick-boss-tech/solr/blob/3155fe08bf289619170297c3837e663ebd61304a/solr/solr-ref-guide/modules/configuration-guide/pages/v2-api.adoc) and the [buffer migration](https://github.com/apache/solr/pull/5498), I favor retiring both commands now. Are there direct callers that need a transition period?

## Limits

External usage is unknown. Overseer election commands are unchanged. A completed sync task alone does not guarantee that every replica has recovered.

[Changelog](https://github.com/nick-boss-tech/solr/blob/3155fe08bf289619170297c3837e663ebd61304a/changelog/unreleased/SOLR-16398-election-core.yml)

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.
      (Not yet? Open the PR as a draft, and check this when you mark it ready.)

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
