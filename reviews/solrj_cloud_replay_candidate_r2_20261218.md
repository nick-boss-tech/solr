# SolrJ Cloud retry candidate, 18 December 2026

[Source assignment](https://github.com/nick-boss-tech/solr/blob/4d9a0336d9634c2069168f9be1ef586712e6c51e/records/assignment/solrj-cloud-replay-boundary-dev-r2-20261218.json) · [Production change](https://github.com/nick-boss-tech/solr/commit/75e10fddfffc253912f4ba04a389273526f7cce9) · [Six tests](https://github.com/nick-boss-tech/solr/commit/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3) · [Combined diff](https://github.com/nick-boss-tech/solr/compare/4ddf60e1cf75c8c5b655dd2683ffbaaec546a619...5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3)

**Recommendation for review.** Stop automatic replay of a split update once any route may have applied it. Report the existing error and refresh stale routing information. A caller may need to reconcile the documents before retrying. This choice can turn a transparent recovery into an application error. Linux results are pending.

Consider an increment on A and another on B. A completes. B fails before sending and would recover on its next attempt. Repeating both can return success with A incremented twice. This candidate leaves A at one and B at zero and reports failure. The fixture injects B's failure at the load balancer. It does not measure the frequency of this sequence during a shutdown.

## Decisions in the candidate

| Situation | Cloud behavior |
| --- | --- |
| First sequential route fails before send on a single eligible endpoint | Allow the existing retry rules to run. A second planned route does not count as an attempt. |
| A route completed, then a later route failed | Stop. Preserve the exception and its cause. |
| Parallel dispatch | Wait for the submitted futures as before. Allow replay of a split request only when every route failed with evidence it was unsent. Inspect every cause for stale state. |
| Caller interrupted while waiting | Restore the interrupt flag and return an error. Outstanding routes may still finish. |
| Commit or delete-by-query fails after routed writes | Return the failure without repeating the earlier writes. |
| First route in a split request returns 503, 404 or invalid state | Refresh routing as appropriate and return the error. The status alone cannot establish delivery. |
| Single route, ordinary queries, endpoint failover | Keep the existing retry policy. Ambiguous single-route delivery remains a separate issue. |

The [route check](https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L256-L279) accepts a connection refusal, unknown host or a typed `RequestNotSentException` only for one eligible endpoint and without a Solr error in the cause chain. The built-in [load balancer](https://github.com/nick-boss-tech/solr/blob/5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3/solr/solrj/src/java/org/apache/solr/client/solrj/impl/LBSolrClient.java#L571-L593) can return just the last error. With multiple endpoints the candidate stops even when all failures might have occurred before send. That can reduce availability for replicated collections. Test the single-endpoint case separately from this conservative choice.

The rule assumes the transport classifies failures correctly. It cannot account for hidden attempts inside a transport or a custom load balancer. It introduces no new retry loop. The existing default allows five Cloud retries after the initial attempt, each with its own endpoint selection. There is no shared deadline across those layers. Body reconstruction, server deduplication and application retries remain outside this patch.

**Alternative for maintainers.** Retry B alone when its whole attempt history proves non-delivery. This would return success with both counters at one. It needs a stable mapping from original operations to unfinished work after leader changes, preserved request bodies and version constraints, and a rule for deferring commit or delete-by-query until every route has finished. Compare that complexity with the lost recovery under 503 and multiple endpoints.

## Verification

The candidate is `solrj-cloud-replay-boundary-r2` at `5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3`. The production-only commit is `75e10fddfffc253912f4ba04a389273526f7cce9`. The two original core test files match the [test-only baseline](https://github.com/nick-boss-tech/solr/commit/4ddf60e1cf75c8c5b655dd2683ffbaaec546a619) byte for byte. Git whitespace and standalone Java formatting checks passed locally. No Windows build or test ran.

The [one-line mutation](https://github.com/nick-boss-tech/solr/commit/f6e13864cad76186380565715a997c35d7b5d497) removes only the completed-response check in sequential dispatch. It is for testing only. All test files match the candidate. The following are expectations for the transient failure cases.

| Run | Sequential | Parallel |
| --- | --- | --- |
| Baseline | Look for caller success with A=2, B=1 | Look for the same duplicate |
| Candidate | Error with A=1, B=0 | Error with A=1, B=0 |
| Mutation | Expect the A=2 assertion failure | Expect the safe result to remain |

Check the precise assertion, stored counters, caller result, attempts, and first-route control. A compile error, missing output or skipped test leaves the comparison open. Keep results from each command separate. The build job waits for successful candidate compilation.

## Linux gate handoffs

[Board snapshot 4d9a0336d9634c2069168f9be1ef586712e6c51e](https://github.com/nick-boss-tech/solr/tree/4d9a0336d9634c2069168f9be1ef586712e6c51e). Use the live board to check claims and receipts. Serialize builds and preserve the XML and test output before the next invocation.

### Cloud diagnostic baseline with transient second route control

[Assignment](https://github.com/nick-boss-tech/solr/blob/4d9a0336d9634c2069168f9be1ef586712e6c51e/records/assignment/solrj-routing-diagnostics-linux-r2-20261218.json) and [commands and evidence requirements](https://github.com/nick-boss-tech/solr/blob/4d9a0336d9634c2069168f9be1ef586712e6c51e/records/gate/solrj-routing-diagnostics-linux-r2-20261218.json)

```text
Gate handoff: solrj-routing-diagnostics-linux-r2-20261218
  assignment: records/assignment/solrj-routing-diagnostics-linux-r2-20261218.json
  gate record: records/gate/solrj-routing-diagnostics-linux-r2-20261218.json
  claim path: records/claim/solrj-routing-diagnostics-linux-r2-20261218.json
  source: nick-boss-tech/solr branch solrj-cloud-replay-controls-r2
  head: 4ddf60e1cf75c8c5b655dd2683ffbaaec546a619
  base: 58394005b2cb595be3d4df1e22855ba4ccf7d476
  receipt path: records/receipt/solrj-routing-diagnostics-linux-r2-20261218-receipt.json
```

### Cloud candidate behavior and regression suites

[Assignment](https://github.com/nick-boss-tech/solr/blob/4d9a0336d9634c2069168f9be1ef586712e6c51e/records/assignment/solrj-cloud-boundary-linux-r2-20261218.json) and [commands and evidence requirements](https://github.com/nick-boss-tech/solr/blob/4d9a0336d9634c2069168f9be1ef586712e6c51e/records/gate/solrj-cloud-boundary-linux-r2-20261218.json)

```text
Gate handoff: solrj-cloud-boundary-linux-r2-20261218
  assignment: records/assignment/solrj-cloud-boundary-linux-r2-20261218.json
  gate record: records/gate/solrj-cloud-boundary-linux-r2-20261218.json
  claim path: records/claim/solrj-cloud-boundary-linux-r2-20261218.json
  source: nick-boss-tech/solr branch solrj-cloud-replay-boundary-r2
  head: 5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3
  base: 4ddf60e1cf75c8c5b655dd2683ffbaaec546a619
  receipt path: records/receipt/solrj-cloud-boundary-linux-r2-20261218-receipt.json
```

### Focused negative control for sequential Cloud replay

[Assignment](https://github.com/nick-boss-tech/solr/blob/4d9a0336d9634c2069168f9be1ef586712e6c51e/records/assignment/solrj-cloud-boundary-mutation-linux-r2-20261218.json) and [commands and evidence requirements](https://github.com/nick-boss-tech/solr/blob/4d9a0336d9634c2069168f9be1ef586712e6c51e/records/gate/solrj-cloud-boundary-mutation-linux-r2-20261218.json)

```text
Gate handoff: solrj-cloud-boundary-mutation-linux-r2-20261218
  assignment: records/assignment/solrj-cloud-boundary-mutation-linux-r2-20261218.json
  gate record: records/gate/solrj-cloud-boundary-mutation-linux-r2-20261218.json
  claim path: records/claim/solrj-cloud-boundary-mutation-linux-r2-20261218.json
  source: nick-boss-tech/solr branch solrj-cloud-replay-mutation-r2
  head: f6e13864cad76186380565715a997c35d7b5d497
  base: 5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3
  receipt path: records/receipt/solrj-cloud-boundary-mutation-linux-r2-20261218-receipt.json
```

### Cloud candidate formatting and non-test build

[Assignment](https://github.com/nick-boss-tech/solr/blob/4d9a0336d9634c2069168f9be1ef586712e6c51e/records/assignment/solrj-cloud-boundary-build-linux-r2-20261218.json) and [commands and evidence requirements](https://github.com/nick-boss-tech/solr/blob/4d9a0336d9634c2069168f9be1ef586712e6c51e/records/gate/solrj-cloud-boundary-build-linux-r2-20261218.json)

```text
Gate handoff: solrj-cloud-boundary-build-linux-r2-20261218
  assignment: records/assignment/solrj-cloud-boundary-build-linux-r2-20261218.json
  gate record: records/gate/solrj-cloud-boundary-build-linux-r2-20261218.json
  claim path: records/claim/solrj-cloud-boundary-build-linux-r2-20261218.json
  source: nick-boss-tech/solr branch solrj-cloud-replay-boundary-r2
  head: 5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3
  base: 4ddf60e1cf75c8c5b655dd2683ffbaaec546a619
  receipt path: records/receipt/solrj-cloud-boundary-build-linux-r2-20261218-receipt.json
```
