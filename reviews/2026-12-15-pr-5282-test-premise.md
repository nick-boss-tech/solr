# PR 5282 test coverage: premise check

Checked 2026-12-15 against PR head `31c7c1f184b444e748fe72c7afecf0235ff515ec` and base `0f9bb4c53762d7d6d2e3f821e1d5e335979cbd7a`. This is a recommendation, not a source change or a browser result.

## Recommendation

Prefer two small changes to existing browser tests if Nick decides to change the PR: make the fresh-start node-picker precondition deterministic, and assert the alias name, target collection(s) and property on the alias overview before the existing test navigates away. Neither requires restoring the large controlled-callback fixture. Any changed head needs a new exact-head Linux gate.

## Node picker

The intended user path—open or reload a core bookmark in a multi-node cluster without a selected node—is real and is the point of the new production code and test. Eric reports the test fails without the fix and that all affected browser suites passed locally. That is meaningful reported evidence, although the exact test environment and scheduling are not independently checked here.

The concern is narrower than a proven flaky or ineffective test: `@Before` opens the app and clears only storage; `driver.get` to a different fragment can keep that app alive. Its asynchronous core-page reset can select and persist the local node before the subsequent `refresh`. Therefore the code does not guarantee the refresh starts with empty storage; the risk and its frequency were not reproduced. The test can still cover in-app navigation, and it may exercise a cold reload in some schedules. Make an actual new app instance load the desired core route with empty storage as a guaranteed precondition, without allowing the old app to rewrite storage in between, and keep the existing visible assertions. If that requires substantial new harness machinery, the cost could outweigh the extra confidence; document the limitation instead.

## Alias overview

The normal user opens an alias from the selector and expects the overview to show its name, targets and properties. The PR changes that controller from a one-time copy to a watch, so delayed arrival is central rather than a contrived edge. Current `testAliasCollectionsAndPropertiesDisplay` opens that overview and verifies sidebar menu state, then navigates to the separate Collections administration view and checks details there. The same known alias, collection list and description are already available; checking the overview template before navigating away is a small, user-visible assertion. A green result would prove the normal loaded display, not all ordering or mutation cases. A base/head comparison can determine whether it discriminates the original bug; no such comparison was run here.

The earlier controlled-callback fixture covered more cases but was removed after [Eric raised its maintenance cost](https://github.com/apache/solr/pull/5282#discussion_r4461545941) and [Nick agreed to remove it after CI](https://github.com/apache/solr/pull/5282#issuecomment-6650639095). Reinstating the whole fixture or insisting on forced callback ordering as a merge condition would not respect that decision without a fresh maintainer discussion. Small additions to the existing test are a different, lower-cost option, but Eric can still reasonably prefer no further UI-test maintenance.

## State and limits

The route-selection change's [Linux gate](https://github.com/nick-boss-tech/solr/blob/55b69ffc594f2884ff11902bbbe970b5430a2318/records/gate/admin-menu-route-selection-linux-r1-20261215.json) is unclaimed and covers that exact head only; it does not establish the alias overview's delayed-update cases. Admin UI Tests, precommit, PR Signal and changelog workflow runs for the current head report `action_required`. No tests were added or run and no public write was made for this premise check.
