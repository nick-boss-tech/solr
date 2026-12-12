# Review: v2 reindex and core commands

Verdict: changes needed on both candidates. This is a static review; no build or test ran on Windows.

- Base: `b0bfef80742599c60c92037535873ca545bfa8b3`.
- Reindex head: `3d9c36276bcc181557a879004e679621930e12f2` (`solr-16398-reindex-prep`).
- Core head: `e4fb358a4a29647a96b1e25ce20eafdcdf3dacd0` (`solr-16398-core-commands-prep`).
- Board snapshot: `a10e294b5239b008e562216ec26453a5a62b78b1`. Neither round-one Linux gate had a claim or receipt at that snapshot. Even a later green result at these heads would not resolve the review findings below; repaired heads require new gates.

## Findings

1. **P1 — Existing v2 core command requests lose their endpoints.** [CoreAdminHandler registration](https://github.com/nick-boss-tech/solr/blob/e4fb358a4a29647a96b1e25ce20eafdcdf3dacd0/solr/core/src/java/org/apache/solr/handler/admin/CoreAdminHandler.java#L318) removes the annotated handlers for five commands on `POST /v2/cores/{core}` and for `POST /v2/node` with `rejoin-leader-election`. The new registrations only serve individual subpaths with different bodies. For example, the existing `POST /v2/cores/coreName` body `{"request-recovery":{}}` is no longer dispatched by the removed handler; moving to `/v2/cores/coreName/request-recovery` is a different wire contract. Existing v2 users and mixed-version clients may therefore fail. These were described as internal APIs, so confirm Solr's compatibility policy and callers, and preserve the legacy routes as adapters if they must remain supported. The removed `V2CoreAPIMappingTest` and rejoin mapping test are not replaced with tests for the old routes.

2. **P1 — Reindex failures lose their explanation.** [ReindexCollection response mapping](https://github.com/nick-boss-tech/solr/blob/3d9c36276bcc181557a879004e679621930e12f2/solr/core/src/java/org/apache/solr/handler/admin/api/ReindexCollection.java#L122) copies only `reindexStatus` from the collection command response. `ReindexCollectionCmd` catches exceptions during processing and adds a separate top-level `error` string, rather than throwing it. A target that already exists is a concrete example, asserted in the pre-existing `ReindexCollectionTest.testFailure`. The new endpoint returns the aborted state but drops the reason. Propagate the command's failure information with the intended v2 error semantics and cover a v2 failure case.

3. **P2 — Replacing request parameters drops response format selection.** [CoreAdminAPIBase](https://github.com/nick-boss-tech/solr/blob/e4fb358a4a29647a96b1e25ce20eafdcdf3dacd0/solr/core/src/java/org/apache/solr/handler/admin/api/CoreAdminAPIBase.java#L141) replaces the original request parameters with only the operation map and `async`, without restoring them. The Jersey response filter reads `wt` from that same request after the handler, and the exception mapper reads it on errors. For example a request relying on `?wt=xml` without an explicit Accept header can receive the default JSON rather than XML. Preserve or restore request-level parameters without letting caller-controlled values override the selected core operation, and verify success and error responses.

4. **P2 — Core asynchronous operations are missing from the v2 API contract.** [PrepareCoreRecoveryApi](https://github.com/nick-boss-tech/solr/blob/e4fb358a4a29647a96b1e25ce20eafdcdf3dacd0/solr/api/src/java/org/apache/solr/client/api/endpoint/PrepareCoreRecoveryApi.java#L27) and the other new endpoint interfaces and request bodies do not declare an async field or query parameter. The implementation recognizes only the undeclared `async` query parameter, while an established core JAX-RS API such as ReloadCore accepts `async` in the typed body. Consequently a normal generated client cannot select the asynchronous form through the modeled contract. Add the supported async shape consistently and test actual submission and status, including buffering responses; the mock parameter test only proves copying a query parameter.

## Coverage and scope

- The route tests assert only that one error string is absent; unrelated 400/500 failures can pass. Beyond the buffer/apply example, they do not demonstrate successful execution of the operations or exercise existing v2 wire compatibility. Add representative positive, negative, format, and async tests to the next Linux gate.
- Reindex tests exercise a simple successful copy, a status request and an async status request, but not the failure case or nondefault query, fields, router and layout options through v2. Existing v1 coverage does not test the new mapping.
- The core candidate combines six endpoint migrations; review its size against the ticket's one-or-two APIs guidance before submission.
- The new resources pin a concrete operation and construct operation parameters rather than selecting an action from the caller's parameters. The previously identified private concern about an existing upstream route is outside this review and has not been reproduced or disclosed here. No security clearance is implied.
- Both proposed PR descriptions are preliminary. No upstream PR, comment, or issue update was submitted by this review.
