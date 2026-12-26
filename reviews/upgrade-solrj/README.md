# Finish the writable upgrade and SolrJ delivery work

> **Workstream directions** Start with [the evidence review and two Linux handoffs](restart-20261225.md). The [pause packet](handoff-20261225/README.md) preserves the earlier decisions and unsent drafts. Use the direction in each row below, even when a job is open. No public submission or deployment is authorized.

**Two independent deliveries.** Keep one implementation in progress per track. A repair or proof run belongs to the same step. Finish either track as soon as its own evidence is ready. The shared experiment below can wait.

| Track | Work to follow first | Finish this round when |
| --- | --- | --- |
| **Writable UPGRADEINDEX** | **Active U6** · [Field preservation](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-u6-field-preservation-dev-20261226.json) follows [verified 6D](6d-full-r2-20261225.md). Round 6 remains closed. The [four-document Solr 9 input](https://github.com/nick-boss-tech/solr/blob/bf99dd2d5583fdb53e089b14291755ff722f2c5c/dev-tools/real-upgrade/CLOUD.md#four-document-preservation-input) and [comparison](https://github.com/nick-boss-tech/solr/blob/5bfc471a30373c9f5f937e46bb97aff858861e8b/dev-tools/real-upgrade/PRESERVATION.md) are published. Separate Linux proof is pending. | Compare ordered and repeated stored copy values on both replicas against an untouched restore and a stored-source twin. Require genuine old segments and rewritten versions. Stop on agreement or document a controlled difference for a preservation decision. |
| **SolrJ update delivery** | **Active J1** · [Request reuse](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solrj-cleared-request-regression-20261225.json) stays on the [test-only commit](https://github.com/nick-boss-tech/solr/commit/1c4092429d24508ab0048121505c45a3999ccc6a). A cache lock prevented [round one](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/receipt/solrj-cleared-request-linux-r1-20261225-receipt.json) from running tests. Use the [round two pool assignment](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solrj-cleared-request-linux-r2-20261226.json) and [gate](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/solrj-cleared-request-linux-r2-20261226.json). | One narrow delivery case has a tested, reviewable fix or a documented decision to stop. The separate partial-replay decision records what recovery would cost and what stays on hold. |

**Who owns what?** Generated SolrJ calls that submit and observe an upgrade stay in 6D. The SolrJ track owns document updates, including what the client sends and what it can confirm. The upgrade track owns internal re-adds, forwarding during a rewrite, replica convergence and cleanup. Capture shared evidence once and link it from the other track.

## Work in order

| Step | Owner and input | Deliverable and decision |
| --- | --- | --- |
| [6B · Reconnect](../writable-upgrade-2026-12-24/upgrade-coordinator-roadmap.md#6b-reconnect) | [Full two-mode evidence](6b-full-r3-20261225.md) on the repaired safety base | Compare delivered, lost, restore-failure and still-running child cases on genuine old segments. Require the full gate, including regression and build checks. Failed or incomplete proof stays here. |
| [6C · Refactor](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-r6c-refactor-r2-20261225.json) | Collections developer after the accepted 6B head | [Full two-mode comparison](6c-full-r2-20261225.md) of the extracted plan, shard executor and terminal results. [Acceptance](../writable-upgrade-2026-12-24/upgrade-coordinator-roadmap.md#6c-refactor) |
| [6D · Operator contract](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/writable-upgrade-r6d-contract-r2-20261225.json) | API, client and guide developer after accepted 6C | [HTTP and generated SolrJ results](6d-full-r2-20261225.md) · [Operator guide](https://github.com/nick-boss-tech/solr/blob/e5d2f9837a366c81ec2dacd1a25864ca63092791/solr/solr-ref-guide/modules/configuration-guide/pages/coreadmin-api.adoc#upgrading-an-index-in-solrcloud-mode) · [U7 decision](6d-full-r2-20261225.md#u7-decision). Finish here. [Acceptance](../writable-upgrade-2026-12-24/upgrade-coordinator-roadmap.md#6d-contract) |
| [U6 · Field preservation](miller-after-round-six-20261225.md#u6-needs-a-different-historical-input) | Fixture developer, then a Linux executor with both pinned inputs | [Compare both command modes](https://github.com/nick-boss-tech/solr/blob/5bfc471a30373c9f5f937e46bb97aff858861e8b/dev-tools/real-upgrade/PRESERVATION.md#decision) before choosing any restriction or fix. |
| [J1 · Reproduce](../solrj-retry-index.md#j1-request-reuse) | Linux pool after [cache and runner checks](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/gate/solrj-cleared-request-linux-r2-20261226.json) | Produce a discriminating regression and control result. A passing current base closes the old hypothesis if the fixture exercised the path. |
| [J2 · Decide and verify](../solrj-retry-index.md#j2-one-delivery-decision) | Client developer and independent reviewer after J1 | Fix only a reproduced, agreed omission. Otherwise deliver the evidence and one precise contract question or closure reason. |
| [J3 · Decide replay scope](../solrj-retry-index.md#j3-partial-replay) | Retry reviewer using existing split-write and availability evidence | Record the current default, proposed boundary, contrary evidence and next decision. A broader retry change requires its own selection and proof. |

## How to advance

1. Read the [live board](https://github.com/nick-boss-tech/solr/tree/coordination-v3/records), including the latest continuation and its actual gate. Run the [read-only status check](status.ps1) from the Windows workspace root, or use the verified v3 `census` and `show` commands. The table sets order. An open assignment may still be waiting. [Assignment routing and earlier IDs](backlog.md#board-routing) cover the old queue.
2. Before 6C, 6D or final acceptance, match the predecessor's report, live fork branch and complete passing Linux receipt to one full SHA. Check every required leg, evidence, skip and exclusion. J2 may investigate a precise J1 assertion failure. That is baseline evidence only. A focused pass, an expired lease or a release cannot advance an upgrade. Check actual execution and host locks before takeover.
3. On failure, keep the first failing assertion or setup error and the old evidence. Repair the smallest responsible step. Publish any new head and issue a separate superseding gate. On uncertainty, record the missing observation. Never resolve a lost reply by repeating a write.
4. At handoff update **only the first table and the affected step link** here. Put exact heads, commands, results and limits in the board and linked evidence. Publish the next assignment only when it has a concrete input, owner role and exit test. Preserve the older plans as references. Separate fork readiness, human review, upstream submission and deployment.

### Read the linked jobs

Run `reviews\upgrade-solrj\status.ps1` from a copy of the review branch using the Windows Solr workspace as the working directory. Use `-Track Upgrade` or `-Track SolrJ` to narrow the output. It verifies this checkout against the live plan and checks the board tool. It shows the board state, lease expiry, gate scope, literal command coverage and any linked successors. A stale plan leaves direction unknown. A matching command list still requires review of exits, evidence and the current branch.

To pause a track, change its bold direction in the first table to `**Paused**`. To restart it, reconcile the last claim, actual execution and proof, then change that cell to `**Active 6B**` or the corresponding step. Update its assignment and gate links together. The first table is the source of the hold. The helper grants no permission to start work.

## Using the reference branch

[Which tests fit each PR](reference-checks.md) links the existing jobs and the conditions for using them. Use the route comparison for J3 and the admission example for the 6D guide. Both use existing evidence. Keep the ConfigSet port separate. It creates a distributed runner in both modes, which would invalidate the 6B mode check.

## Where the tracks meet

After 6D, if conditional updates matter to the intended workload, use one disposable comparison. The upgrade owner establishes which old IDs were rewritten. The SolrJ owner checks which edits the response identifies. Compare no rewrite, rewrite only, and a real competing edit. Keep submitted versions, assigned versions, skipped edits and unknowns separate. Run the direct versus forwarded response control on main first. No shared retry patch, combined release or new service is required.

[Six follow-ups and when to schedule them](backlog.md) · [Upgrade verification](../writable-upgrade-2026-12-24/upgrade-coordinator-roadmap.md#verification-and-handoff) · [SolrJ evidence](../solrj-retry-index.md) · [Workstream boundaries](../writable-upgrade-solrj-retry-scope-map-2026-12-24.md)

Planning baseline · 25 December 2026 · [Board snapshot](https://github.com/nick-boss-tech/solr/tree/9675f820e1d2a30602a8bf25af171b5f5a5748c9/records). Consult the linked live records before starting. Windows prepares source and documentation. Separate, qualified Linux workers claim and execute proof. Shared TEST, production, upstream writes and automated replay remain outside this plan.
