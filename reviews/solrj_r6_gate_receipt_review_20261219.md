# SolrJ r6 Linux gate receipt review

**Working assessment · 19 December 2026 · AI-assisted**

The four gates ran against candidate [93ae9643f4f062adf2bb50558c0016d252f44f38](https://github.com/nick-boss-tech/solr/commit/93ae9643f4f062adf2bb50558c0016d252f44f38). Three passed. The complete repository check failed and needs investigation. The fork branch still points at that commit.

## Gate results

| Gate | Result | Evidence and scope |
| --- | --- | --- |
| Cloud core | **Passed:** 16 routed-update cases and five replica failover cases, with no skips. | [Receipt](https://github.com/nick-boss-tech/solr/blob/a1683db3991d3e6579314e2b74a2dd4bcdd3dcc6/records/receipt/solrj-cloud-pr-core-tests-linux-r6-20261219-receipt.json), [traces](https://github.com/nick-boss-tech/solr/tree/0c7c09a1bb47068cccf2c15be05be1b2d40a3532). Both transient split-update cases show A=1, B=0 and a caller error. Route faults include controlled injection. |
| SolrJ suites | **Passed:** 55 tests in six suites, with no skips. | [Evidence](https://github.com/nick-boss-tech/solr/tree/de1a9c94205232c5b0a962d1a85c5a80e6abfe82) includes all six XML files. Cache tests use a mocked load balancer. |
| Non-test repository check | **Passed:** the requested check excluding tests. UI verification and Antora ran. | [Output](https://github.com/nick-boss-tech/solr/blob/bab3a6e58af63f4e3149d77ca421184bc785b43d/leg8-check-no-test/stdout.log), 550 actionable tasks. Error Prone was disabled by the non-CI default. Some normal tasks were skipped. |
| Complete repository check | **Failed:** 15 reported failures in core and streaming test tasks. The check did not finish. | [Test summary](https://github.com/nick-boss-tech/solr/blob/022726a2fea83dd0823d06add0063fe1769ee404/test-results-summary.txt) and [archive](https://github.com/nick-boss-tech/solr/tree/022726a2fea83dd0823d06add0063fe1769ee404). UI verification ran; Antora was not reached in this run. |

The full-check XML summary lists 9,199 tests and 569 skips across 1,417 XML suites. The streaming timeout appears as two failures: an abandoned test and a suite-timeout entry. These are two reported failures, not evidence of two independent timeout causes. The receipt notes a discrepancy between the Gradle core count of 6,947 and the XML total of 6,949.

## What was checked independently

The receipt heads and four evidence branch heads match their advertised commits. The core, SolrJ and non-test archives have 41, 43 and 85 manifest entries respectively; every entry was downloaded and its SHA-256 checked.

The full-check archive contains 1,417 XML files. Its 1,507 manifest paths match the committed file list, excluding the manifest itself. The result summary, Gradle stdout, five failing-suite XML files and five failing-suite output files were downloaded and their hashes checked. That is a targeted check of 12 files, not an independent checksum of every file in the 361 MB archive. The reported aggregate counts come from the archived summary; the five failing XML files were also parsed separately.

These receipts are more complete than several earlier reports: they include exact heads, commands, per-leg exits, XML and immutable evidence branches. Earlier recovery work also preserved useful individual traces. Receipt quality and test outcome are separate: the well-documented full check failed.

## The full-check failures

| Area | Reported failures | Observation |
| --- | --- | --- |
| TestTaskManagement | 8 | Setup received HTTP 404 while a Cloud client sent a multi-shard update. |
| TestTlogReplica | 3 | Replica recovery, leader change or synchronization assertions timed out or failed. |
| TestCoordinatorRole | 1 | A pull replica did not become active in time. |
| CoreAdminHandlerTest | 1 | A data directory remained after a failed reload/unload sequence. |
| StreamDecoratorTest | 2 | One test was abandoned when its suite exceeded the 300-second timeout. |

The [TestTaskManagement output](https://github.com/nick-boss-tech/solr/blob/022726a2fea83dd0823d06add0063fe1769ee404/modules/core/outputs/OUTPUT-org.apache.solr.search.TestTaskManagement.txt) is particularly relevant to the patch. The first test created shard 2 replica n1 on port 36045, used a Cloud client, then unloaded that core when it deleted the collection. The next test recreated the collection with shard 2 replica n2 on that port. Its setup update then received a 404 while addressing the old shard 2 replica n1. The test source creates and deletes the same collection in each test and sends a batch during setup.

The later paired run strengthens the connection: the candidate failed five of nine tests during setup while its exact parent passed all nine under matched settings. The [base implementation](https://github.com/nick-boss-tech/solr/blob/9bc9b0b167a336a5090169ea623ef63502762c6c/solr/solrj/src/java/org/apache/solr/client/solrj/impl/CloudSolrClient.java#L795-L811) can refresh and retry after a 404. A retry of the complete batch also carries the partial-success risk this patch is meant to prevent. The [404 decision note](solrj_stale_404_decision_20261219.md) maps both outcomes.

The paired result demonstrates a stale-route availability regression under its controlled settings. It does not establish the cause of every failure in the earlier full check. The other test classes need separate diagnosis if they reproduce or a reviewer requires it.

## Focused follow-up

The [paired receipt](https://github.com/nick-boss-tech/solr/blob/acf6a10799cfbb735b82eef4e9e0c7c40abb2bf2/records/receipt/solrj-taskmgmt-404-paired-linux-r7-20261219-receipt.json) records the same TestTaskManagement class on the exact candidate and parent, with the same seed, locale, time zone, UTF-8 and forced TLS. Candidate: nine tests, five setup failures. Parent: nine tests, no failures. The parent logged four stale-state retries. The test source is identical at both commits. All 81 published manifest entries matched in an independent checksum check.

The original failure occurred within a full-suite run. The class-only comparison forced TLS, so it is not an identical full-build reproduction. The server logs record two pre-handler 404s in each candidate failure. The client receives a generic 404; it does not expose a proven structured pre-handler marker. See the [decision note](solrj_stale_404_decision_20261219.md) before changing the retry rule.

The [exact-parent guard mutation](https://github.com/nick-boss-tech/solr/blob/coordination-v3/records/assignment/solrj-cloud-pr-mutation-linux-r6-20261219.json) remains a separate test-only job. Do not promote that branch.

## Antora instruction and current scope

The non-test receipt shows Antora actually ran. The full check stopped before Antora because test tasks failed. A later request to skip Antora cannot retroactively change either result. A worker reported an Antora rule in its own AGENTS.md. No such skip rule was found in the Windows project or Solr workspaces examined here. Future assignments must follow the instructions that apply to their actual execution environment and state any exclusions. The paired test above does not invoke Antora.
