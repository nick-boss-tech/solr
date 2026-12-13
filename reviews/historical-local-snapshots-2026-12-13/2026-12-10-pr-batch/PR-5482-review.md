# PR 5482 code and description review

[Apache Solr PR 5482](https://github.com/apache/solr/pull/5482) is ready for maintainer review. The source review found no blocking changes. The body now includes the timeout compatibility detail found in review. Upstream CI remains incomplete.

## Reviewed revision and public state

| Item | Snapshot |
| --- | --- |
| Capture | December 10, 2026, 10:07 a.m. EST. [PR evidence](evidence/PR-5482/summary.txt) |
| Scope | [SOLR-16398](https://issues.apache.org/jira/browse/SOLR-16398), Move Replica v2 migration |
| PR state | Open for review, maintainer edits enabled, one SonarQube comment, zero human reviews or inline comments |
| Source | `nick-boss-tech:solr-16398-move-replica-spotless-fix` at `3aab55b5ad73019ac35f14ecf82a0a9c20f2042b`. The fetched fork ref and live PR matched. |
| Target | `apache/solr:main` at `59b8570c3c312de0ce55dc622813aacd4f0559de` |
| Merge base | `f7a583a096e90650795400bc1f2b670000afa256` |
| Diff | 4 commits, 10 files, 447 additions, 126 deletions. `git diff --check` passed. |
| GitHub merge state | `MERGEABLE` and `UNSTABLE` |

## Code assessment

- **Correctness and compatibility.** V2 checks shard membership before dispatch and resolves aliases when requested. The existing command handles movement, recovery and string result fields. V1 preserves the selectors, async ID, calling lock ID, dispatch timeout, response and exception. [V2 handler and v1 adapter](https://github.com/nick-boss-tech/solr/blob/3aab55b5ad73019ac35f14ecf82a0a9c20f2042b/solr/core/src/java/org/apache/solr/handler/admin/api/MoveReplica.java#L68-L145)
- **Architecture and reuse.** The resource follows Split Shard registration and Migrate Docs v1 delegation. The v1 and generated v2 SolrJ clients exercise the same collection command. The handler reuses `AdminAPIBase` for submission and async handling. The API suite reuses SolrCloud test infrastructure and `cloud-minimal`. [Split Shard](https://github.com/apache/solr/pull/5265) · [Migrate Docs](https://github.com/apache/solr/pull/5284)
- **Permission.** Jersey uses the resource's `COLL_EDIT_PERM` annotation, the same named permission as the legacy endpoint. This review checked the declaration and authorizer in source. [Jersey authorizer](https://github.com/apache/solr/blob/f7a583a096e90650795400bc1f2b670000afa256/solr/core/src/java/org/apache/solr/jersey/SolrRequestAuthorizer.java#L104-L124)

## Verification evidence and CI

- Round 3 passed all assigned legs at the PR head. The six suites produced 23 passes and one expected nightly skip. All five Move Replica API tests passed. The wrong-shard mutation produced the expected assertion failure after compile and setup. OpenAPI generation, Error Prone, changelog validation, tidy and root non-test checks including Spotless passed. The archive checksum matched. This review was static and uses the Linux run for runtime evidence. [Round 3 receipt](https://github.com/nick-boss-tech/solr/blob/ab3c463d1bb6bc5174d1dbfb48505c0b10096c37/records/receipt/solr-16398-move-replica-linux-gate-r3-20261208-receipt.json)
- SonarCloud passed. Five upstream workflows report `action_required`, including Solr Core Tests, Gradle Precommit and Validate Changelog. The labeler and PR Triage report `startup_failure` with zero jobs. All seven workflow runs refer to the reviewed SHA. [Checks](https://github.com/apache/solr/pull/5482/checks) · [Core Tests](https://github.com/apache/solr/actions/runs/48575202479) · [Labeler](https://github.com/apache/solr/actions/runs/48575202332) · [PR Triage](https://github.com/apache/solr/actions/runs/48575204582)

## Description findings

- At initial review, the published title and body matched the approved draft. The route, HTTP 400 and 404 behavior, v1 adapter, proof counts, limits and evidence links match the source and receipt. The body has 2,834 visible characters and includes the Jira and changelog links, AI disclosure and responsibility footer, and a closed proof block.
- **Low priority.** Mention that v2 now passes a caller-supplied `timeout` to the move command. The old v2 handler went through the v1 parameter list, which omitted it. The command can use it when waiting for a destination replica to become active. Suggested sentence under **What this change does**: “The v2 handler also passes a supplied `timeout` to the move command.” This behavior is established by the source. The Linux matrix covers other request options and does not include a custom timeout case. [Base parameter list](https://github.com/apache/solr/blob/f7a583a096e90650795400bc1f2b670000afa256/solr/core/src/java/org/apache/solr/handler/admin/CollectionsHandler.java#L1014-L1028) · [V2 forwarding](https://github.com/nick-boss-tech/solr/blob/3aab55b5ad73019ac35f14ecf82a0a9c20f2042b/solr/core/src/java/org/apache/solr/handler/admin/api/MoveReplica.java#L96-L107)

- **Published edit.** On 2026-12-10T15:26:26Z, added the timeout sentence under **What this change does**. A separate GitHub read-back matched the prepared body exactly. The PR head, title, base, state and discussion matched the pre-edit snapshot.

## Disposition

Author-side review complete. The timeout clarification is published and verified. The PR remains open for maintainer review and upstream CI.
