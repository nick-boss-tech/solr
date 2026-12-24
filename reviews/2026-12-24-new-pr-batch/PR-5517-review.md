# [PR 5517](https://github.com/apache/solr/pull/5517) · Join parallelism guidance

Merged. Head `fba2a869eeef47f3035fb78b4d9f0992e50c5b40`; GitHub base `fea01890fda970a7f6609d801f4ea455bc577590`; merge base `58394005b2cb595be3d4df1e22855ba4ccf7d476`.

**No actionable finding in the documentation change.** The new wording describes enabling segment-level parallelism on the `to` side with an executor and `multiThreaded=true`, rather than promising both sides use multiple threads. `QueryComponent` reads the request flag and the searcher config creates the executor. This source review did not benchmark the join or independently establish every query shape's scheduling. Five captured checks passed and one approval check was skipped. No Solr test or formatting ran on Windows; no upstream action was taken.
