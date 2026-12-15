# PR 5282 deeper review

Reviewed 2026-12-15 at head `31c7c1f184b444e748fe72c7afecf0235ff515ec`, base `0f9bb4c53762d7d6d2e3f821e1d5e335979cbd7a`. [PR](https://github.com/apache/solr/pull/5282). This is a follow-up premise and realistic-use pass after the original review and subsequent route-selection fix.

## Verdict

No additional substantiated product defect found by source inspection. The previous Back-navigation mismatch is addressed at source level: a collection-page `resetMenu` now clears a retained selection if its name differs from the new route, while retaining a matching selection. The exact-head Linux browser gate is still open; source inspection is not proof that the Chosen control renders correctly in all callback orders.

## New test-coverage observation

The new [node-picker test](https://github.com/apache/solr/blob/31c7c1f184b444e748fe72c7afecf0235ff515ec/solr/webapp/src/test/org/apache/solr/webapp/AdminUiNodePickerTest.java#L120-L134) says it boots directly on a core page with no selection, but its `@Before` has already opened the UI and removes only the `sessionStorage` key, not the in-memory `NodeTarget` state. The subsequent `driver.get()` may be a same-document fragment navigation into that existing app before `refresh()`. Depending on timing, the app can select the local node and persist it before the reload; in that execution the reload does not start with an empty selection. This limits what a green result proves; no browser run was performed to establish frequency or a flaky failure.

The test still exercises a useful core-page workflow, and Eric reports that it fails without the node-selection change. For a deterministic cold-start claim, arrange for a fresh app instance to load the core route with storage known empty at that instant, and check that precondition. Existing `openPage` explicitly avoids relying on fragment navigation alone to make a fresh app. This is a coverage issue, not a demonstrated product defect.

The existing [alias test](https://github.com/apache/solr/blob/31c7c1f184b444e748fe72c7afecf0235ff515ec/solr/webapp/src/test/org/apache/solr/webapp/AdminUiCollectionsScreenTest.java#L134-L169) opens the alias overview and checks the menu, but its collection-link and property assertions refer to the separate Collections screen. It does not establish that the overview itself updates its details after a delayed list response, route change, alias removal or failure. The removed callback-ordering test and the unclaimed exact-head gate leave those behaviors without focused automated proof in the current diff.

## Premise checks

- Menu callbacks: generation invalidation at route start and guards in system, node, core, collection and alias callbacks prevent old requests from publishing into a new generation. On matching routes, retaining previous data on failure is intentional; it can show stale alias details alongside the error and should not be described as fresh server state.
- Node picker: a successful live-node lookup selects the UI-serving local node only on a core page when multiple nodes require a selection. Existing remote selection still triggers the base redirect; the patch does not establish that a bookmark overrides a persisted remote choice.
- Alias wire format: `details.name` matches `@JsonProperty("name")` on `GetAliasByNameResponse`, even though its Java field is named `alias`. The map value has collections and properties as used. This is not an alias-name bug.
- `$q.all`: the per-node resource promises settle to success/error markers and Angular schedules the aggregate callback within a digest, unlike the previous native aggregate. No independent regression was established; request ordering and metric extraction beyond the changed scheduling were already present.
- Old-browser syntax: the new optional chaining raises a compatibility question for browsers lacking that syntax. The legacy polyfill comment mentions IE 11, but base already ships arrow functions, template literals and `const` in eagerly included scripts. No current browser support promise or affected supported environment was established, so this is not a finding.

## Proof and status

At the time checked, upstream Admin UI Tests, Gradle Precommit, PR Signal and Validate Changelog runs for this head were `action_required`; SonarCloud was green. Eric reported 38 browser tests passing locally for an earlier head. The PR body calls earlier `739997e9...` CI proof current, so the statement is stale for this head. Its checked human-review box also conflicts with its opening statement that human review and understanding are unconfirmed; the discrepancy does not establish what review actually occurred.

The [Linux gate](https://github.com/nick-boss-tech/solr/blob/55b69ffc594f2884ff11902bbbe970b5430a2318/records/gate/admin-menu-route-selection-linux-r1-20261215.json) remains unclaimed and includes browser checks for the route-selection fix and existing node suites. It does not by itself establish the alias overview timing cases described above. No tests were added or run for this review; no source changes or public comments were made.
