# Proposed title: SOLR-16398: Add a v2 reindex collection API

**Draft for Nick.** Base: `apache/solr:main`. Head: `nick-boss-tech:solr-16398-reindex-prep` at `3d9c36276bcc181557a879004e679621930e12f2`. Linux proof is pending. Refresh all links, heads, proof and discussion before proposing a public PR.

---

🤖 *AI text below* 🤖

Draft status: Linux verification is pending.

https://issues.apache.org/jira/browse/SOLR-16398

## What happens today

**Reindexing a collection is available through the v1 Collections API.** The reference guide does not provide a v2 equivalent.

## What this change does

**Add `POST /api/collections/{collectionName}/reindex`.** The request accepts the reindex command and target options. It submits the existing collection operation and returns its status or async request ID. The [reference guide](https://github.com/nick-boss-tech/solr/blob/3d9c36276bcc181557a879004e679621930e12f2/solr/solr-ref-guide/modules/deployment-guide/pages/collection-management.adoc) includes a v2 example.

## Proof

**Linux verification is pending.** The existing `ReindexCollectionTest` includes v1 coverage and two new v2 cases for reindexing, status, and an async request. The planned gate also generates the SolrJ client, compiles with Error Prone, runs tidy and module checks. This is a new API, so the new tests do not provide a meaningful fail-before comparison against a base with no such endpoint.

<details>
<summary>Linux verification requested for 3d9c36276bcc181557a879004e679621930e12f2</summary>

No results are available yet. [Gate assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solr-16398-reindex-prep-linux-gate-r1-20261212.json). Replace this block with the exact-head receipt and results before opening.

</details>

## Limits

**The gate must finish before this draft is ready.** Review the exact test counts and skips in its receipt. This change covers the reindex API only.

Changelog: [SOLR-16398-reindex.yml](https://github.com/nick-boss-tech/solr/blob/3d9c36276bcc181557a879004e679621930e12f2/changelog/unreleased/SOLR-16398-reindex.yml)

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
