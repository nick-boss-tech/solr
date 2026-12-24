# [PR 5550](https://github.com/apache/solr/pull/5550) · Wildcard authorization paths

Merged. Head `312c8c99ffb935990448d6d3b3cb7ef1852f1681`; base and merge base `21c19ebc48efaef8e2e8f1cb11cb22846fa5bf0e`.

**No actionable finding in the checked matching paths; this is not a complete security audit.** Exact paths are evaluated before whole-segment wildcard prefixes from longest to shortest, followed by pathless permissions. The [upgrade note](https://github.com/apache/solr/blob/312c8c99ffb935990448d6d3b3cb7ef1852f1681/solr/solr-ref-guide/modules/upgrade-notes/pages/major-changes-in-solr-10.adoc) correctly identifies that a segment-boundary change can allow some requests previously rejected, as well as cases newly restricted. The change therefore needs operator review of existing rules; that tradeoff is documented rather than hidden.

The added rule tests cover exact-plus-wildcard fallback, overlapping prefixes, bare star, segment boundaries and collection scope. I did not verify every combination of custom plugins, permission order, URL normalization and deployed rules, or reproduce a deployed policy migration. Nine captured checks passed including core suites. No local Solr build, tests or formatting ran on Windows, and no upstream action was taken.
