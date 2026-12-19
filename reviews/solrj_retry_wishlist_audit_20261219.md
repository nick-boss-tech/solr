# SolrJ retry wishlist audit

**Working assessment · 19 December 2026 · AI-assisted**

This checks the [wishlist](solrj_retry_overhaul_assignment_wishlist_20261218.md). Packages 1 through
12 cover the original plan. Packages 13 through 15 follow the failed gate.
The wishlist describes a possible retry overhaul. The current
[PR candidate](https://github.com/nick-boss-tech/solr/commit/93ae9643f4f062adf2bb50558c0016d252f44f38)
is a narrower Cloud batch-replay change. A package can be useful without being
a prerequisite for that change.

**Assessment:** The branch, regression controls, design choices and PR draft
exist. Focused exact-head tests and the non-test check passed. The complete
check failed, and a paired run exposed a stale-route availability regression.
The candidate needs revision or an explicit maintainer decision. The exact-parent
mutation, human review, the 503 tradeoff and the release note remain.

The [field guide](solrj_retry_engineering_field_guide_20261219.md) maps the
behavior. The [decision playbook](solrj_retry_decision_playbook_20261219.md)
covers other possible directions.

The [r8 experiment](solrj_stale_404_decision_20261219.md#the-r8-experiment) has a
separate branch. Its [Linux comparison](https://github.com/nick-boss-tech/solr/blob/8e8b4b303b18288c33cb7939b4dd7977a3699352/records/gate/solrj-cloud-recreation-paired-linux-r8-20261219.json)
is pending. All passing counts below apply to earlier commits.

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
| 8 | Linux candidate verification | Core passed 21 tests, SolrJ passed 55, and the non-test repository check passed. The [paired receipt](https://github.com/nick-boss-tech/solr/blob/acf6a10799cfbb735b82eef4e9e0c7c40abb2bf2/records/receipt/solrj-taskmgmt-404-paired-linux-r7-20261219-receipt.json) records five candidate failures and a passing parent. | The complete check failed with 15 reported failures. A stale-route 404 regression needs resolution; the other failures remain unclassified. The [mutation](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solrj-cloud-pr-mutation-linux-r6-20261219.json) is pending. |
| 9 | Behavior and migration | The [PR draft](solrj_retry_pr_body_final_candidate_20261219.md) and Javadoc explain partial completion, caller retry risk and 503 behavior. The field guide covers concurrent writes. | Human review is unchecked. Solr's changelog uses YAML; this project's Markdown-only documentation instruction leaves the release-note requirement unresolved. Update verification claims after receipts. |
| 10 | Route-only recovery | The [playbook](solrj_retry_decision_playbook_20261219.md) compares retrying only B with stopping the batch. | No route-only implementation has been built or proven. Develop it if maintainers select that availability objective. |
| 11 | Durable deduplication | The playbook lists identity, retention, replication and failure cases for a separate design. | No server-side prototype or exactly-once guarantee exists. This is a research option, not a prerequisite for the scoped Cloud patch. |
| 12 | Linux evidence collection | Current gates request full heads, clean checkouts, separate logs, XML, manifest and canonical receipts. UI staging includes fresh checksum verification. | The standalone runner-repair assignment remains open. Previous reports often lacked canonical receipts or per-case artifacts. One root run used extra Antora exclusions and failed the UI checksum. Direct commands are a workaround, not proof that the old runner is repaired. |
| 13 | Collection recreation | The [prototype](https://github.com/nick-boss-tech/solr/commit/032badad9caf8446bcbbe0101ace0372bc626275) uses a local ZooKeeper observation to expire old routes. Tests cover two new leaders, removal alone and replacement during a refresh at the same version. | Check the control failures, revised sends and leader counters, and all nine original TLS cases. Review the new public method and cache costs. |
| 14 | Ambiguous failures and interruption | New tests inject a 404 after each real write, swap the two primary causes in a mock, and let blocked calls finish after interruption. | Obtain the paired receipt. The last two tests observe simulated outcomes. Real interruption effects remain open. |
| 15 | Changes after route selection | The [race matrix](solrj_retry_races_proof_matrix_20261219.md) identifies observable outcomes and existing controls. | Cover missed watcher events, a second change during refresh, changes after routing, late server effects and any reachable sequence of ambiguous then unsent endpoint attempts. |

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

1. Review the paired r8 result against the [404 decision note](solrj_stale_404_decision_20261219.md#how-to-read-the-comparison).
   Require fresh routes and both counters. If only the watcher-controlled
   cases pass, investigate the interval between deletion and dispatch in
   the TLS workload. Keep generic 404 replay blocked.
2. The core and SolrJ focused tests and the non-test check have receipts and
   verified evidence. The full check failed; do not describe the PR as green.
3. The queued mutation covers r6 only. Require the intended assertion and
   counters, plus the two passing controls. Repeat the relevant negative
   controls and repository checks on any proposed replacement head.
4. Review the diff and exception behavior with a human. Resolve the first-route
   503 tradeoff and Solr's release-note requirement.
5. Update the PR draft as evidence arrives. If maintainers request normal
   randomized down-replica coverage, route-only recovery, or the HTTP/2 fix,
   use the playbook and prepare a new exact-head plan.

A new public retry API or server-side deduplication is not a prerequisite for
this scoped Cloud candidate. Those wishlist packages are not complete. The
30 September plan to wait for PR 4829 is superseded for this focused candidate
by the user's later direction to proceed while crediting the earlier work.
Recheck the live PR before submission.
