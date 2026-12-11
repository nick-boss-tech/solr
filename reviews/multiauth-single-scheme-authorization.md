# Single-scheme MultiAuth authorization review

- Branch `nick-boss-tech:multiauth-single-scheme-authorization`
- Reviewed head `808095bc246f7f3cfc29410def0e0454548584a4`
- Upstream `main` at `83cce6688542a23d2a29a2d5bce0e5208108df32`. Merge base `59b8570c3c312de0ce55dc622813aacd4f0559de`. Two commits ahead and two behind.
- Reviewer `windows-codex`, December 11, 2026.
- Verdict **No blocking source findings. The submission record still needs a receipt for the current head.**

## Branch review

The patch changes the authorization list validation to accept one or more schemes. A missing or non-list value still fails the type check. An empty list still fails the size check. Nonempty lists use the existing scheme loader, authorization and edit paths. The earlier documentation finding is resolved. The guide now limits the scheme-local `user-role` instruction to `RuleBasedAuthorizationPlugin`. The changelog identifies Nick Shanin and SOLR-18745. [Source diff](https://github.com/nick-boss-tech/solr/compare/59b8570c3c312de0ce55dc622813aacd4f0559de...808095bc246f7f3cfc29410def0e0454548584a4) · [Jira](https://issues.apache.org/jira/browse/SOLR-18745)

The standalone integration test exercises a real one-scheme Basic configuration. The administrator creates a reader, assigns the reader role, and reads it back under the scheme. The standalone handler reads that configuration from disk. The same role edit returns 403 for that reader. Empty-list rejection is confirmed by inspection of the guard. The integration regression covers one-item acceptance. [Test](https://github.com/nick-boss-tech/solr/blob/808095bc246f7f3cfc29410def0e0454548584a4/solr/core/src/test/org/apache/solr/security/MultiAuthPluginTest.java#L318-L356)

The fork ref matched the reviewed head, `git diff --check` passed, and the branch merged cleanly in a simulation with current `main`. Separate simulations with PR 4916 at `3f03a06d4119496a0047fe4881ed17f37f930927` and PR 5471 at `f55521a83062f3a22889f235c0861cde1ddfca04` also had no Git conflicts. Branch, issue-key and commit-association searches returned no existing PR for this patch. [PR 4916](https://github.com/apache/solr/pull/4916) · [PR 5471](https://github.com/apache/solr/pull/5471)

## Linux evidence

The round-one receipt at `457c7f50147a19b04d6b61ca0b374615514d4709` records clean tidy, 8 of 8 focused tests passing with no skips, and a successful root check with tests, guide site build and link checks excluded. Docker-dependent tests were unrun. I verified the archive SHA-256 and all three JUnit files. The fail-before test failed once with the original minimum-two-schemes diagnostic after Jetty started. [Receipt](https://github.com/nick-boss-tech/solr/blob/272a1bbb720ddd2191fa333f5633e54a1ff7183d/records/receipt/multiauth-single-scheme-authorization-linux-gate-r1-20261210-receipt.json) · [Evidence and checksum](https://github.com/nick-boss-tech/solr/tree/e951d482034dc5b904428bbe3c30681475148ee9/artifacts)

The submission head adds the guide clarification and changelog. Production and test files match the tested parent. The review assignment reports tidy, the same eight tests and the non-test root check passing at the submission head. The round-one receipt and raw archive cover only the parent. The submission record needs the rerun receipt at `808095bc246f7f3cfc29410def0e0454548584a4` before calling the head gate-verified. This review ran no builds or tests. [Review assignment](https://github.com/nick-boss-tech/solr/blob/272a1bbb720ddd2191fa333f5633e54a1ff7183d/records/assignment/multiauth-single-scheme-authorization-pr-review-20261210.json)

## Dev-list proposal

SOLR-18745 is a standalone prerequisite. A user can explicitly configure one named Basic scheme in both sections today with this patch. Existing file migration, v1 response compatibility, and scheme-addressed v2 routes are decisions for the wider proposal. The live v2 API PR still selects a scheme through the query parameter under MultiAuth. [SOLR-18745](https://issues.apache.org/jira/browse/SOLR-18745) · [V2 roles API at the reviewed PR head](https://github.com/apache/solr/blob/3f03a06d4119496a0047fe4881ed17f37f930927/solr/api/src/java/org/apache/solr/client/api/endpoint/AuthorizationRolesApi.java#L36-L51)

Gus's versioned-format proposal gives operators a conversion they can validate before deploying it. A compatibility window that reads legacy files and an explicit upgrade command would let operators stage the change without rewriting their config at startup. The design needs to define the v1 compatibility window, request handling for plugins such as `CertAuthPlugin` that use client certificates, and which Basic and JWT defaults the conversion preserves. Scheme-name matching and preservation of the configured spelling are covered by the changes in PR 5471. Rejecting names that differ only by case is still a separate policy and validation change. [Current MultiAuth routing](https://github.com/nick-boss-tech/solr/blob/808095bc246f7f3cfc29410def0e0454548584a4/solr/core/src/java/org/apache/solr/security/MultiAuthPlugin.java#L207-L246) · [PR 5471](https://github.com/apache/solr/pull/5471)

## Draft PR opened December 11, 2026

[Apache Solr PR 5487](https://github.com/apache/solr/pull/5487) is open as a draft from `nick-boss-tech:multiauth-single-scheme-authorization` into `apache/solr:main`. GitHub read-back confirmed the title, description, and head `808095bc246f7f3cfc29410def0e0454548584a4`. The PR description links the parent receipt and identifies the current-head receipt and human review as pending.

## Upgrade question on December 11, 2026

[Eric Pugh asked about upgrading a Solr 9 configuration](https://github.com/apache/solr/pull/5487#issuecomment-7624819842). The live head `808095bc246f7f3cfc29410def0e0454548584a4` permits a one-scheme MultiAuth authorization list. Conversion and format versioning are follow-up design work.

### Draft reply for owner review

🤖 *AI text below* 🤖

Upgrading an existing Solr 9 `security.json` would still need a migration step. This PR makes a MultiAuth config with one scheme valid, which gives that migration a working destination.

I like Gus’s format-version suggestion. I’d keep reading unversioned files as legacy and use a separate format marker when Solr writes the new shape. If MultiAuth becomes the default, I’d test that an upgrade preserves the existing users, role mappings, and permissions.

### Reply posted

[Approved upgrade reply](https://github.com/apache/solr/pull/5487#issuecomment-7624908679) posted by `nick-boss-tech` on December 11, 2026 at 15:13:26 UTC. GitHub read-back matched the draft. The PR head at posting was `808095bc246f7f3cfc29410def0e0454548584a4`.

[Eric also asked about making MultiAuth the default throughout the reference guide](https://github.com/apache/solr/pull/5487#issuecomment-7624861928). That separate request was outside the approved reply.

## PR title and description updated December 11, 2026

[Draft PR 5487](https://github.com/apache/solr/pull/5487) was updated at `2026-12-11T15:59:20Z` from “SOLR-18745: Allow a single scheme in MultiAuth rule-based authorization” to “SOLR-18745: Add single-scheme MultiAuth and migrate legacy Basic configs.” The description now covers guarded Basic migration, CLI setup, legacy edit payloads, and the secured rolling-upgrade and rollback test. It links pending round-four verification and records the earlier proof at its tested parent.

GitHub read-back matched the title and description exactly. The PR remained a draft at `1b5dff43d425eaa967426e904d0ee531e4170b13`, which already matched the fork and clean local checkout. The comment and review lists matched the pre-edit snapshot.

## PR description updated for explicit cutover and current-policy rollback

[Draft PR 5487](https://github.com/apache/solr/pull/5487) was updated at `2026-12-11T17:20:20Z` with the user's authorization. The description now explains that fresh enable writes legacy Basic, migration requires `--confirm-upgraded` and controls to prevent older nodes from joining, and `auth rollback` converts the current policy before older binaries start. It records the rollback test's `401` and `403` assertions and links the pending [round-five Linux verification plan](https://github.com/nick-boss-tech/solr/blob/ebd0fd95b9100c794417424e9857f7c76091b543/records/gate/multiauth-safe-cutover-docker-linux-gate-r5-20261211.json).

GitHub read-back matched the submitted body. The PR remained a draft with the same title, discussion, and source head `a1af39ce95daa66afc5b9a57939def45864cfb81`.
