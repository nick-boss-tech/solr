# [PR 5549](https://github.com/apache/solr/pull/5549) · SQL table permissions

Merged. Head `72b1737db92a1485387e27786ee0a05528ab4811`; base and merge base `21c19ebc48efaef8e2e8f1cb11cb22846fa5bf0e`.

**Limited assessment; further authorization review is warranted.** The change filters the SQL table map through per-collection checks and verifies access before server-identity Luke metadata requests. It resolves aliases and checks each resolved collection. The included integration test exercises one allowed and one disallowed collection and metadata listing with rule-based authorization. Ten captured checks passed, including Search Modules and core tests.

The new shared authorization helper constructs a synthetic request context with the original HTTP call's handler and method, a selected `/select` or `/export` resource, and empty parameters. I have not established equivalence to every actual target request, especially custom authorization plugins, parameter-dependent rules, different methods, aliases changing during a statement, or requests without an HTTP context. This is an unassessed boundary, not a claim of a vulnerability or of a demonstrated bypass. A deeper, separately scoped assessment should trace those supported configurations and their actual execution requests before drawing a security conclusion. The patch leaves embedded requests without HTTP context restricted when authorization is enabled; its tests cover HTTP.

No local Solr build, tests or formatting ran on Windows. No upstream action was taken.
