# Node-role migration: second premise pass

This reassesses the [initial review](https://github.com/nick-boss-tech/solr/blob/3d2bc1533bb59497078f8c3d79664d1e578281e9/reviews/2026-12-12-node-roles-pre-gate-review.md) at unchanged source head `4a69da81b9d859ec4acda6948460342e64744cb0` and base `b0bfef80742599c60c92037535873ca545bfa8b3`. Static analysis only; no Linux receipt, reproduction, tests, or public comments.

## Revised judgment

The initial review was right to request a real HTTP comparison for these already documented routes. It was too strong to make every response difference or hypothetical custom-handler behavior a condition of a passing gate before examining the practical contract. Compare and record outcomes, but classify them: a change to the documented default node-role data, routing, or required read permission needs investigation; an optional writer parameter or behavior under an unusual extension override may be a maintainer choice with its own evidence limits. Do not describe a narrower passing gate as proof of complete wire parity.

### `omitHeader`

The static trace still makes a difference plausible: the base's JSON writer consults `omitHeader`, whereas the migrated endpoint's Jersey JSON writer does not visibly consult it. This has not been reproduced. The documentation found is for common query parameters, not an explicit promise for node-role admin APIs. A search of the checked source and docs did not identify a node-role caller using this parameter; external use is unknown. Default behavior keeps the header, and clients receiving an extra header may simply ignore it; some consumers could nevertheless rely on its omission.

Keep a matched observation, but do not require a source fix or a failed overall gate merely because this optional case differs. Record the exact base and head outputs and ask maintainers whether cross-framework consistency or preserving this legacy option is preferred. A general Jersey fix benefits other APIs but has a wider compatibility surface; a local fix limits scope but can duplicate policy. Neither follows automatically from an observed difference.

### Custom handler registration

The baseline registers `ClusterAPI` directly; the patch contributes `NodeRolesAPI` via `CollectionsHandler.getJerseyResources()` and `registerV2()`. A custom collections handler that deliberately disables v2 or replaces the Jersey-resource list without inheriting the base list can therefore omit the migrated routes. The configuration extension itself is documented, but the in-tree CrossDC and test subclasses inspected do not override either hook, and no affected external handler has been identified. In particular, a handler returning `registerV2() == false` is deliberately opting its own endpoints out; whether the old independently registered cluster reads should remain available is a design question.

Do not require every Linux gate runner to build a bespoke custom-handler fixture, or treat this theoretical configuration as a proven P2. The alternative of independent `CoreContainer` registration also needs review: `PluginBag` normally associates Jersey resources with their handler for request metrics, and direct registration can lose that association. If maintainers need that extension to preserve old routing, test a representative supported custom handler and include permissions and metrics in the design. Until then, record the difference and uncertainty.

### What remains important

Actual node-role output and real node addresses are not hypothetical: the reference guide documents the five routes, and [an open upstream change](https://github.com/apache/solr/pull/5333) at head `058489571068d90b993d5726bcf11c134319aa36` uses the per-node route with a `host:port_context` name and anticipates another role. The existing head test checks a synthetic unknown role and mode; the permission test sends a real node name but only asserts a response exists. Matched checks of documented defaults, real and encoded node names, permissions, and unknown role/mode handling remain appropriate.

The old helper's empty-set return and unchecked cast may fail in an empty tree on both snapshots; that is not evidence of a new regression. Inspect the generated schema against observed outputs, but distinguish missing schema precision from a breaking wire result. The initial review's main conclusion stands: no newly introduced runtime defect is established yet, and the branch needs Linux verification.

## Gate recommendation

Retain the original exact-head build, generated-client, runtime, permission and checks legs. Retain one identical temporary base/head HTTP probe and archive its source, seed and output; use it to compare documented default results and to record the optional `omitHeader` observation. Do not require a synthetic custom-handler fixture in this gate; retain it as a possible follow-up if a real usage or maintainer requirement emerges. Preserve all actual differences and proof limitations in the receipt, and never equate green tests with full historical wire parity. Only replace the existing gate if it is still unclaimed; a new source head or an already running worker requires separate reconciliation.
