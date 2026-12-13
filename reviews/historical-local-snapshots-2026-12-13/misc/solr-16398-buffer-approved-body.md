🤖 *AI text below* 🤖 *(posted on behalf of Nick Shanin)*

Human review and understanding of all changes are not yet confirmed. This PR is a draft.

https://issues.apache.org/jira/browse/SOLR-16398

## What happens today

The buffer and apply commands have command-style v2 endpoints that translate JSON into v1 parameters. They have no typed JAX-RS routes or generated SolrJ request classes at the base. The legacy apply operation suppresses an interrupted replay and returns an empty success ([base implementation](https://github.com/apache/solr/blob/b0bfef80742599c60c92037535873ca545bfa8b3/solr/core/src/java/org/apache/solr/handler/admin/RequestApplyUpdatesOp.java#L60)).

## What this change does

Adds `POST /v2/cores/{coreName}/request-buffer-updates` and `request-apply-updates`, with optional query `async`. The existing command-style routes remain registered. Both typed routes return `core` and `status` for synchronous requests. The v1 adapters retain the legacy missing-core and interruption behavior. The new v2 routes return 404 for a missing core and propagate replay interruption. They reject standalone use before queuing ([buffer route](https://github.com/nick-boss-tech/solr/blob/1c40e22c55ae03d0c040dd973fbcf3885398516a/solr/core/src/java/org/apache/solr/handler/admin/api/RequestBufferUpdates.java)).

For asynchronous tasks, `runCoreTask` puts the worker result in the response slot read by command status. The status response can therefore carry `core` and `status` ([helper](https://github.com/nick-boss-tech/solr/blob/1c40e22c55ae03d0c040dd973fbcf3885398516a/solr/core/src/java/org/apache/solr/handler/admin/api/CoreAdminAPIBase.java#L126)).

## Proof

<details>
<summary>Linux verification at 1c40e22c55ae03d0c040dd973fbcf3885398516a</summary>

At seed `16398DEC122026`, the focused run passed 83 tests with no failures, errors or skips. It covered async buffer and replay results and the RECOVERING to ACTIVE transition. Tidy left no tracked diff. OpenAPI generation, Error Prone compile, module checks and the root check with the reference-guide check excluded passed. The runner used Linux aarch64 and Temurin 21.0.12.1+1. [Receipt and exact commands](https://github.com/nick-boss-tech/solr/blob/66f9ebbfdfc6/records/receipt/solr-16398-core-buffer-linux-r8-20261212-receipt.json) · [evidence archive](https://raw.githubusercontent.com/nick-boss-tech/solr/ad7ed369e11615a19677c9fffa621ed46e56b52e/records/evidence/solr-16398-core-buffer-linux-r8-20261212-evidence.tar.gz).

At earlier branch head `938bbd6f33ec617b64b0b869a04e90bfe7ef3a43`, two async assertions failed because the nested response was null. That is an earlier branch comparison, not a fail-before test on the base. The new typed routes do not exist on base. The earlier gate log retained the failures, but its per-class XML was overwritten ([r7 receipt](https://github.com/nick-boss-tech/solr/blob/66f9ebbfdfc6/records/receipt/solr-16398-core-buffer-linux-r7-20261212-receipt.json)).

</details>

## A choice to check

The status endpoint reads the nested response. The patch stores a named list there in a fresh `SolrQueryResponse`. A typed field on `TaskObject` would need a corresponding status-endpoint change. Keeping the named list matches the existing status shape with a smaller change. Is that the preferred representation?

## Limits

**One seed was run, and v1 async dispatch was not directly asserted.** The root check excluded `:solr:solr-ref-guide:check`. No Antora site task ran. This diff adds no reference-guide tabs for the new routes. No load or performance claim is made.

Changelog: [SOLR-16398-buffer-core.yml](https://github.com/nick-boss-tech/solr/blob/1c40e22c55ae03d0c040dd973fbcf3885398516a/changelog/unreleased/SOLR-16398-buffer-core.yml)

## Checklist

- [ ] A human has reviewed and understands all changes in this PR.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*
