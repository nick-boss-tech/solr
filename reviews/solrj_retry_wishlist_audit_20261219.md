# SolrJ retry wishlist audit

**Working assessment · 19 December 2026 · AI-assisted**

This checks the [12-package wishlist](solrj_retry_overhaul_assignment_wishlist_20261218.md).
The wishlist describes a possible retry overhaul. The current
[PR candidate](https://github.com/nick-boss-tech/solr/commit/93ae9643f4f062adf2bb50558c0016d252f44f38)
is a narrower Cloud batch-replay change. A package can be useful without being
a prerequisite for that change.

**Assessment:** The branch, regression controls, design choices and PR draft
exist. The candidate is not yet verified at its final commit. Exact-head Linux
checks are active, and the exact-parent mutation is assigned. Human review,
the first-route 503 tradeoff, and Solr's release-note requirement remain.
Broader transport and request-policy questions remain separate work.

The [field guide](solrj_retry_engineering_field_guide_20261219.md) maps the
behavior. The [decision playbook](solrj_retry_decision_playbook_20261219.md)
covers other possible directions.

## Status of each wishlist package

| # | Package | What we have | What remains |
| --- | --- | --- | --- |
| 1 | Design and integration | Field guide, request and writer matrix, [policy record](solrj-replay-policy-decision-r2.md), and a PR draft compare replay, stopping, and route-only recovery. The draft credits PR 4829. | Maintainers have not accepted the 503 tradeoff or a wider request policy. We have not compared the complete PR 4829 implementation with this candidate using the same tests on the same base. |
| 2 | Cloud regression and recovery controls | The assertBusy fixture was repaired. Baseline traces show A=2, B=1 and caller success. Final-head core XML has 16 routed tests and five replica tests passing. | Both mixed-route traces recorded ClosedChannelException as the primary cause. A mock cache test separately asserts both primary error codes for a stale-state case. A provider read alone does not prove the next write used a changed leader. |
| 3 | Cloud candidate | The fork branch contains the conservative guard, Javadoc, cache refresh handling and recovery controls. It exposes the first-route 503 cost. | Human review and final-head gates remain. The branch does not have a deterministic permanent regression in which normal randomized routing selects a failed replica. |
| 4 | Jetty transport signals | The repaired [protocol run](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/protocol3.log) reports nine tests successful on a separate diagnostic head. The [policy record](solrj-replay-policy-decision-r2.md) distinguishes zero bytes written from an unprocessed stream. | The archived summary lacks per-case events, XML and a canonical receipt. The synthetic peer does not establish end-to-end SolrJ failover. Sync, async and actual Jetty signal coverage remain incomplete. This PR adds no transport retry. |
| 5 | Shutdown race | A bounded fixture was prepared. An earlier six-test smoke command reported success. Separate actual Jetty 503 tests passed on a diagnostic candidate. | The immediate-close rate and onRequestCommit ordering question remain unresolved. The real-503 baseline recorded events but timed out in teardown. These are not final-head proof or universal HTTP/2 results. |
| 6 | Request and body contracts | The [policy record](solrj-replay-policy-decision-r2.md) covers materialized requests, iterators, streams, custom writers, version conditions and concurrent writers. Earlier body and intervening-write runs reported success. | Their per-case XML was not published in the recovered archive. No new public policy or body-reconstruction guarantee is in the candidate. Renew those tests if we propose such an API. |
| 7 | Budgets and concurrent work | The candidate stops whole-batch replay when a parallel wait is interrupted. A mock control checks the interrupt and outstanding routes. Existing Cloud and LB limits were inspected. | A shared deadline, retry multiplication model, and cancellation of outstanding writes are not designed or proven. They are separate from this focused patch unless its design changes. |
| 8 | Linux candidate verification | The [final-head core receipt](https://github.com/nick-boss-tech/solr/blob/a1683db3991d3e6579314e2b74a2dd4bcdd3dcc6/records/receipt/solrj-cloud-pr-core-tests-linux-r6-20261219-receipt.json) and XML record 21 passing tests with no skips. All 41 evidence-manifest hashes match. Four candidate gates are claimed by vm2, and the exact-parent mutation is queued. | SolrJ, non-test and complete checks still lack final receipts. The mutation has not run. A heartbeat, an earlier head, a timeout or a setup failure is not a pass. |
| 9 | Behavior and migration | The [PR draft](solrj_retry_pr_body_final_candidate_20261219.md) and Javadoc explain partial completion, caller retry risk and 503 behavior. The field guide covers concurrent writes. | Human review is unchecked. Solr's changelog uses YAML; this project's Markdown-only documentation instruction leaves the release-note requirement unresolved. Update verification claims after receipts. |
| 10 | Route-only recovery | The [playbook](solrj_retry_decision_playbook_20261219.md) compares retrying only B with stopping the batch. | No route-only implementation has been built or proven. Develop it if maintainers select that availability objective. |
| 11 | Durable deduplication | The playbook lists identity, retention, replication and failure cases for a separate design. | No server-side prototype or exactly-once guarantee exists. This is a research option, not a prerequisite for the scoped Cloud patch. |
| 12 | Linux evidence collection | Current gates request full heads, clean checkouts, separate logs, XML, manifest and canonical receipts. UI staging includes fresh checksum verification. | The standalone runner-repair assignment remains open. Previous reports often lacked canonical receipts or per-case artifacts. One root run used extra Antora exclusions and failed the UI checksum. Direct commands are a workaround, not proof that the old runner is repaired. |

## Newly recovered routing evidence

The [recovered XML](https://github.com/nick-boss-tech/solr/blob/29bf1b2e86034c208a9a468d450bc60a937d932a/recovery-r5/TEST-org.apache.solr.cloud.RecoveryRoutingObservationTest.xml)
and [inventory](https://github.com/nick-boss-tech/solr/blob/29bf1b2e86034c208a9a468d450bc60a937d932a/recovery-r5/INVENTORY.md)
contain eight cases at earlier head
5ee9db8e31f36fa5ecb9ab9874d26f9a809c9ff3. The XML reports eight tests,
zero failures and zero skips. Its SHA-256 matches the published manifest.

In two cases, the fixture deliberately preferred a follower and cut its
proxy. One used a fresh Cloud client and one a warmed Cloud client. The
recorded first attempt failed with connection refused. Each then attempted
the leader, returned success, and read the document directly from the leader.
These were real Cloud and load-balancer attempts in a single-shard fixture.

This is stronger than the earlier console summary. The cases use forced
preference, one run each, and an ordinary add. They do not prove random
selection, reuse of the same TCP connection, HTTP/2 behavior, a multi-shard
partial failure, or behavior at the final head. The fixture does not require
every cut case to recover, so do not describe it as a permanent guarantee.

## How the earlier comparison relates to the final code

A source comparison shows that:

- The base CloudSolrClient.java file is identical between the earlier
  reproduction base 58394005 and final base 9bc9b0b.
- The earlier candidate 5ee9db8 and final candidate 93ae964 differ in that
  production file only in explanatory Javadoc.
- The routed regression file differs from the earlier baseline in three
  Locale.ROOT diagnostic calls and formatting. Assertions and fault logic are
  unchanged.
- Other files changed between upstream bases. The final branch also changes
  the replica fixture's executor setup. Source similarity does not turn an
  old run into an exact-head pass.

The earlier [focused mutation](https://github.com/nick-boss-tech/solr/blob/4bc8129b7b7f4b801f9f025fcd5b3cf22e42f197/recovery-20261218/mutation.log#L549-L560)
reproduced A=2, B=1 and caller success when the sequential completed-shard
check was removed. One of three selected cases failed. To remove the
remaining exact-parent gap, the new
[test-only mutant](https://github.com/nick-boss-tech/solr/commit/b7546906cf36235fcd8944d69f97c93914a3b6a2)
starts at 93ae964 and removes only that check. Its
[Linux assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solrj-cloud-pr-mutation-linux-r6-20261219.json)
runs after the final candidate core gate succeeds. Never merge or promote the
mutant.

## What should happen next

1. The [core receipt](https://github.com/nick-boss-tech/solr/blob/a1683db3991d3e6579314e2b74a2dd4bcdd3dcc6/records/receipt/solrj-cloud-pr-core-tests-linux-r6-20261219-receipt.json) reports 21 passing cases. Its two XML
   files and all 41 manifest entries were checked. The sequential and parallel
   transient traces show A=1, B=0 and a caller error. Review the SolrJ receipt
   and per-test artifacts when they arrive.
2. Read the non-test and complete-check receipts. Verify what ran, any task
   skips and the UI checksum. The complete check has no requested exclusions.
3. Run the queued mutation only after the parent core gate is green. Require
   the intended assertion and counters, plus the two passing controls.
4. Review the diff and exception behavior with a human. Resolve whether the
   first-route 503 tradeoff is acceptable for the proposed patch, and how to
   supply Solr's release note under the project's documentation rules.
5. Update the PR draft with verified results. If maintainers request normal
   randomized down-replica coverage, route-only recovery, or the HTTP/2 fix,
   use the playbook and prepare a new exact-head plan.

A new public retry API or server-side deduplication is not a prerequisite for
this scoped Cloud candidate. Those wishlist packages are not complete. The
30 September plan to wait for PR 4829 is superseded for this focused candidate
by the user's later direction to proceed while crediting the earlier work.
Recheck the live PR before submission.
