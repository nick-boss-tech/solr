# Single-scheme MultiAuth authorization

## Jira search

Apache Jira returned no exact ticket for single-scheme MultiAuth authorization. The search covered MultiAuth terminology, the current error text, and the security.json standardization proposal.

[SOLR-18739](https://issues.apache.org/jira/browse/SOLR-18739) covers case-insensitive edits. [SOLR-12666](https://issues.apache.org/jira/browse/SOLR-12666) is the closed work that introduced concurrent authentication schemes. [SOLR-18611](https://issues.apache.org/jira/browse/SOLR-18611) covers bootstrapping security.json at startup.

## Jira issue draft

**Project** SOLR · **Type** Improvement · **Component** Security

**Summary** Allow a single scheme in MultiAuth rule-based authorization

```text
🤖 _AI text below_ 🤖

h2. Problem

{{MultiAuthPlugin}} accepts a single scheme. {{MultiAuthRuleBasedAuthorizationPlugin}} requires at least two, so Solr rejects a {{security.json}} that uses one Basic scheme in both sections. The authorization plugin reports {{requires at least two schemes!}}.

h2. Proposed change

Accept one or more authorization schemes. Keep rejecting an empty list. For the Basic configuration, keep the {{user-role}} map inside the scheme and permissions at the top level of the authorization section.

This gives the proposal discussed on dev@ on December 9 a working MultiAuth configuration for a single Basic setup. Migration of existing files, scheme-name rules, and new API paths are separate work.

h2. Acceptance criteria

* A single Basic scheme loads with MultiAuth authentication and authorization.
* An administrator can edit roles for that scheme. The edited role is stored under the scheme, and a user without the required permission receives HTTP 403 for the same edit.
* Empty authorization lists are rejected. Existing multi-scheme behavior continues to work.

Related: [SOLR-18739|https://issues.apache.org/jira/browse/SOLR-18739] covers case-insensitive scheme matching. [PR 4916|https://github.com/apache/solr/pull/4916] covers resource-oriented v2 APIs.

_AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution._
```

## Pull request draft

**Title** Allow a single scheme in MultiAuth rule-based authorization

The body below uses a temporary Jira URL placeholder.

🤖 *AI text below* 🤖

Draft status is deliberate. Linux verification is pending.

Jira: <JIRA_URL>

## What happens today

**Solr rejects the authorization section of a MultiAuth config with a single Basic scheme.**

Authentication already accepts a one-entry list. When the authorization list has one entry, `MultiAuthRuleBasedAuthorizationPlugin` reports `requires at least two schemes!`. This prevents a Basic-only setup from using the MultiAuth shape in both parts of `security.json`.

## What this change does

**Accept a single entry in the MultiAuth authorization scheme list.**

The plugin still rejects an empty list. With one Basic scheme, `RuleBasedAuthorizationPlugin` reads its user-role map from that scheme. Permissions stay at the top level of the authorization section. The reference guide documents the single-scheme option.

## Proof

**Linux verification is pending for this revision.**

<details>
<summary>Verification</summary>

Branch head: `457c7f50147a19b04d6b61ca0b374615514d4709`

`MultiAuthPluginTest.testMultiAuthWithSinglePlugin` checks that an admin can edit the Basic scheme’s user-role map, that the change persists, and that a user without the required permission receives HTTP 403. The Linux gate calls for this suite, the neighboring standalone Basic Auth tests, formatting and non-test checks, and a run with the original authorization guard.

[Round 1 Linux gate](https://github.com/nick-boss-tech/solr/blob/62c9a1a915c7ad4dd24eb4dc2864f487b7e5a7dd/records/gate/multiauth-single-scheme-authorization-linux-gate-r1-20261210.json)

</details>

## Related work

**The dev list proposal covers the wider config migration.**

[SOLR-18739](https://issues.apache.org/jira/browse/SOLR-18739) covers case-insensitive scheme matching. [PR 4916](https://github.com/apache/solr/pull/4916) adds resource-oriented v2 security APIs.

## Limits

**This change covers an explicitly configured one-scheme list.**

Conversion of existing `security.json` files, scheme-name rules, and changes to API paths and client tooling are separate work. The integration fixture covers standalone Basic authentication and rule-based authorization.

*AI-generated description. Nick Shanin directed the work and takes responsibility for this contribution.*

---

# Branch review

## Reviewed revision

| Item | Value |
| --- | --- |
| Fork branch | `nick-boss-tech:multiauth-single-scheme-authorization` |
| Head | `457c7f50147a19b04d6b61ca0b374615514d4709` |
| Upstream main and merge base | `59b8570c3c312de0ce55dc622813aacd4f0559de` |
| Scope | One commit ahead, zero behind. One production class, the existing Basic integration test and fixture, and one guide page. |

[GitHub comparison](https://github.com/apache/solr/compare/main...nick-boss-tech:multiauth-single-scheme-authorization)

## Findings

**Low. Qualify the guide’s user-role instruction.** The new sentence says to define user roles within the scheme. This applies to `RuleBasedAuthorizationPlugin`. The same section also documents `ExternalRoleRuleBasedAuthorizationPlugin`, which reads roles from the authenticated principal and explicitly rejects a `user-role` field. Suggested wording: “For `RuleBasedAuthorizationPlugin`, define the `user-role` mapping inside the scheme. Define permissions at the top level of the authorization configuration.” [Changed guide line](https://github.com/nick-boss-tech/solr/blob/457c7f50147a19b04d6b61ca0b374615514d4709/solr/solr-ref-guide/modules/deployment-guide/pages/rule-based-authorization-plugin.adoc#L222) · [External role plugin](https://github.com/nick-boss-tech/solr/blob/457c7f50147a19b04d6b61ca0b374615514d4709/solr/core/src/java/org/apache/solr/security/ExternalRoleRuleBasedAuthorizationPlugin.java#L32-L52)

## Code assessment

The change only affects the size check after the configuration has been validated as a list. Empty lists still fail. One-item lists use the existing loader and edit routing. The same loader and shared permission evaluation continue to apply to lists with multiple entries. No blocking code findings. [Authorization initialization](https://github.com/nick-boss-tech/solr/blob/457c7f50147a19b04d6b61ca0b374615514d4709/solr/core/src/java/org/apache/solr/security/MultiAuthRuleBasedAuthorizationPlugin.java#L51-L78)

The Basic fixture pairs one authentication scheme with one authorization scheme. The test uses the real standalone security endpoints to add a user, edit and read back a role in the scheme, and check that the same edit returns 403 for the non-admin. This exercises permission enforcement as well as successful loading. [Integration test](https://github.com/nick-boss-tech/solr/blob/457c7f50147a19b04d6b61ca0b374615514d4709/solr/core/src/test/org/apache/solr/security/MultiAuthPluginTest.java#L318-L356)

## Verification and disposition

The fork ref and the four-file diff matched the reviewed commit. `git diff --check` passed. The board had no Linux claim or receipt at the reviewed snapshot, so build, test, and fail-before results are pending. [Exact-head Linux assignment](https://github.com/nick-boss-tech/solr/blob/62c9a1a915c7ad4dd24eb4dc2864f487b7e5a7dd/records/assignment/multiauth-single-scheme-authorization-linux-gate-r1-20261210.json) · [Gate](https://github.com/nick-boss-tech/solr/blob/62c9a1a915c7ad4dd24eb4dc2864f487b7e5a7dd/records/gate/multiauth-single-scheme-authorization-linux-gate-r1-20261210.json)

Close after the guide wording is refined and the Linux proof covers the submission head. The checkout does not yet contain a changelog fragment. The upstream contribution instructions call for a Jira or PR identifier before adding one. The PR draft has a Jira URL placeholder and pending verification text.

## Publication and gate follow-up

- Jira [SOLR-18745](https://issues.apache.org/jira/browse/SOLR-18745) is Open. The published title and description match the draft apart from the opening AI marker. The footer still discloses AI authorship.
- [Round 1 receipt](https://github.com/nick-boss-tech/solr/blob/dbb5fcde401f41c454187f1e5c6b6b47d271f4aa/records/receipt/multiauth-single-scheme-authorization-linux-gate-r1-20261210-receipt.json) passed at `457c7f50147a19b04d6b61ca0b374615514d4709`. The archive SHA-256 matched. The JUnit XML shows 6 MultiAuth and 2 standalone Basic Auth tests passed with zero failures, errors or skips. The old guard failed the targeted test with the expected diagnostic. Tidy and the root non-test checks passed.
- [Fork head `808095bc246f7f3cfc29410def0e0454548584a4`](https://github.com/nick-boss-tech/solr/commit/808095bc246f7f3cfc29410def0e0454548584a4) qualifies the guide’s `user-role` instruction and adds the Jira-linked changelog. Core source, tests, and fixtures match the gated tree. `git diff --check` passed. The receipt still records the earlier head. The follow-up files have no exact-head gate receipt.
- Checked Apache Solr and the fork by Jira key, head branch, and commit. No matching PR or GitHub checks were available at review time. The PR body above is draft text.
